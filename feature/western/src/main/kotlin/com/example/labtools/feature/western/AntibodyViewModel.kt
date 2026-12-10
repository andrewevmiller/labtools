package com.example.labtools.feature.western

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.labtools.data.AntibodyDao
import com.example.labtools.data.AntibodyEntity
import com.example.labtools.data.AntibodyKind
import com.example.labtools.data.Settings
import com.example.labtools.data.SettingsRepository
import com.example.labtools.data.toDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.example.labtools.calc.western.BlockingAgent

/** The saved-antibody side of the screen: which entry is loaded, and the save-form fields. */
internal data class AntibodyDraft(
    val selectedId: Long? = null,
    val name: String = "",
    val host: String = "",
    val kind: AntibodyKind = AntibodyKind.PRIMARY,
    val nameError: String? = null,
    val message: String? = null,
)

internal data class AntibodyUiState(
    val form: AntibodyForm,
    val minPipetteUl: Double,
    val evaluation: AntibodyEvaluation,
    val saved: List<AntibodyEntity>,
    val draft: AntibodyDraft,
) {
    companion object {
        fun initial(): AntibodyUiState {
            val form = AntibodyForm()
            val min = Settings().minPipetteUl
            return AntibodyUiState(form, min, evaluateAntibody(form, min), emptyList(), AntibodyDraft())
        }
    }
}

/**
 * Antibody dilution screen state (spec §3.3). Takes its DAO and settings as
 * constructor parameters, with no DI framework.
 */
internal class AntibodyViewModel(
    private val dao: AntibodyDao,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val form = MutableStateFlow(AntibodyForm())
    private val draft = MutableStateFlow(AntibodyDraft())

    // onStart: edits show at once, without waiting for the database's first answer.
    val uiState: StateFlow<AntibodyUiState> = combine(
        form, draft, dao.observeAll().onStart { emit(emptyList()) }, settings.settings,
    ) { f, d, saved, s ->
        AntibodyUiState(f, s.minPipetteUl, evaluateAntibody(f, s.minPipetteUl), saved, d)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AntibodyUiState.initial())

    /** Changes the form. Example: `vm.edit { copy(ratio = "5000") }`. */
    fun edit(transform: AntibodyForm.() -> AntibodyForm) {
        form.update { it.transform() }
    }

    fun setDraftName(name: String) = draft.update { it.copy(name = name, nameError = null) }

    fun setDraftHost(host: String) = draft.update { it.copy(host = host) }

    fun setDraftKind(kind: AntibodyKind) = draft.update { it.copy(kind = kind) }

    /** Loads a saved antibody into the form and the save fields. */
    fun select(entity: AntibodyEntity) {
        form.update { loadForm(entity, it) }
        draft.update {
            AntibodyDraft(
                selectedId = entity.id, name = entity.name, host = entity.host, kind = entity.kind,
                message = "Loaded ${entity.name}.",
            )
        }
    }

    fun clearSelection() = draft.update { AntibodyDraft(message = null) }

    fun saveAsNew() {
        viewModelScope.launch { persist(existingId = null) }
    }

    fun updateSelected() {
        val id = draft.value.selectedId ?: return
        viewModelScope.launch { persist(existingId = id) }
    }

    fun deleteSelected() {
        val id = draft.value.selectedId ?: return
        viewModelScope.launch {
            dao.deleteById(id)
            draft.value = AntibodyDraft(message = "Deleted.")
        }
    }

    private suspend fun persist(existingId: Long?) {
        val d = draft.value
        val name = d.name.trim()
        if (name.isEmpty()) {
            draft.update { it.copy(nameError = "Enter a name for the antibody.", message = null) }
            return
        }
        val errors = LinkedHashMap<String, String>()
        val f = form.value
        val mode = parseDilution(f, errors)
        val pct = parseBlocking(f.blockingPct, errors)
        if (mode == null || errors.isNotEmpty()) {
            draft.update { it.copy(message = "Fix the dilution before saving.") }
            return
        }
        val old = existingId?.let { dao.get(it) }
        if (existingId != null && old == null) {
            draft.update { it.copy(message = "That antibody no longer exists.") }
            return
        }
        val entity = AntibodyEntity(
            id = existingId ?: 0L,
            name = name,
            host = d.host.trim(),
            dilution = mode.toDto(),
            blockingAgent = if (pct != null) f.blockingAgent else null,
            blockingPct = pct,
            kind = d.kind,
            notes = old?.notes ?: "",
        )
        val id = if (existingId == null) dao.insert(entity) else {
            dao.update(entity)
            existingId
        }
        draft.update {
            it.copy(
                selectedId = id, nameError = null,
                message = if (existingId == null) "Saved $name." else "Updated $name.",
            )
        }
    }
}

/** The form that a saved antibody loads into. Keeps the volume and membrane count the user has entered. */
internal fun loadForm(entity: AntibodyEntity, current: AntibodyForm): AntibodyForm {
    val base = current.copy(
        blockingPct = entity.blockingPct?.toString() ?: "",
        blockingAgent = entity.blockingAgent ?: BlockingAgent.MILK,
    )
    return when (val d = entity.dilution) {
        is com.example.labtools.data.AntibodyDilutionDto.Ratio ->
            base.copy(kind = DilutionKind.RATIO, ratio = d.n.toString())
        is com.example.labtools.data.AntibodyDilutionDto.Concentration -> base.copy(
            kind = DilutionKind.CONCENTRATION,
            stock = com.example.labtools.core.ui.QuantityEntry(d.stockMgPerMl.toString(), com.example.labtools.calc.common.ConcUnit.MG_PER_ML),
            target = com.example.labtools.core.ui.QuantityEntry(d.targetUgPerMl.toString(), com.example.labtools.calc.common.ConcUnit.UG_PER_ML),
        )
    }
}
