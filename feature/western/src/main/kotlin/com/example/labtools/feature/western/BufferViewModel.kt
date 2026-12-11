package com.example.labtools.feature.western

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.core.ui.QuantityEntry
import com.example.labtools.data.BufferRecipeDao
import com.example.labtools.data.BufferRecipeEntity
import com.example.labtools.data.toBufferRecipe
import com.example.labtools.data.toEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The recipe editor: the loaded recipe (or a new one), the scale, and the last message. */
internal data class BufferEditor(
    val selectedId: Long? = null,
    val name: String = "",
    val components: List<ComponentDraft> = emptyList(),
    val finalVol: QuantityEntry<VolumeUnit> = QuantityEntry("1", VolumeUnit.L),
    val concText: String = "1",
    val nextKey: Long = 1L,
    val nameError: String? = null,
    val message: String? = null,
)

internal data class BufferUiState(
    val recipes: List<BufferRecipeEntity>,
    val editor: BufferEditor,
    val evaluation: BufferEvaluation,
) {
    companion object {
        fun initial(): BufferUiState {
            val e = BufferEditor()
            return BufferUiState(emptyList(), e, evaluateBuffer(e.components, e.name, e.finalVol, e.concText))
        }
    }
}

/**
 * Buffer scaler state (spec §3.4). Takes its DAO as a constructor parameter, with no DI
 * framework. The scaler needs no settings.
 */
internal class BufferViewModel(private val dao: BufferRecipeDao) : ViewModel() {

    private val editor = MutableStateFlow(BufferEditor())

    // onStart: edits show at once, without waiting for the database's first answer.
    val uiState: StateFlow<BufferUiState> = combine(dao.observeAll().onStart { emit(emptyList()) }, editor) { list, e ->
        BufferUiState(list, e, evaluateBuffer(e.components, e.name, e.finalVol, e.concText))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, BufferUiState.initial())

    fun newRecipe() {
        editor.update { BufferEditor(finalVol = it.finalVol, concText = it.concText) }
    }

    /** Loads a saved recipe into the editor. The scale stays as it was. */
    fun select(entity: BufferRecipeEntity) {
        val recipe = entity.toBufferRecipe()
        editor.update { current ->
            var key = 1L
            val drafts = recipe.components.map { comp -> comp.toDraft(key++) }
            BufferEditor(
                selectedId = entity.id,
                name = entity.name,
                components = drafts,
                finalVol = current.finalVol,
                concText = current.concText,
                nextKey = key,
                message = "Loaded ${entity.name}.",
            )
        }
    }

    fun setName(name: String) = editor.update { it.copy(name = name, nameError = null) }

    fun setFinalVol(entry: QuantityEntry<VolumeUnit>) = editor.update { it.copy(finalVol = entry) }

    fun setConcentration(text: String) = editor.update { it.copy(concText = text) }

    fun addComponent() = editor.update {
        it.copy(components = it.components + ComponentDraft(key = it.nextKey), nextKey = it.nextKey + 1)
    }

    fun removeComponent(key: Long) = editor.update { e -> e.copy(components = e.components.filterNot { it.key == key }) }

    fun editComponent(key: Long, transform: ComponentDraft.() -> ComponentDraft) = editor.update { e ->
        e.copy(components = e.components.map { if (it.key == key) it.transform() else it })
    }

    /** Saves: updates the loaded recipe, or inserts a new one when none is loaded. */
    fun save() {
        viewModelScope.launch { persist(editor.value.selectedId) }
    }

    fun saveAsNew() {
        viewModelScope.launch { persist(existingId = null) }
    }

    fun deleteSelected() {
        val id = editor.value.selectedId ?: return
        viewModelScope.launch {
            dao.deleteById(id)
            editor.value = BufferEditor(message = "Deleted.")
        }
    }

    private suspend fun persist(existingId: Long?) {
        val e = editor.value
        val ev = evaluateBuffer(e.components, e.name, e.finalVol, e.concText)
        val nameError = if (e.name.isBlank()) "Name the recipe." else null
        val recipe = ev.recipe
        if (nameError != null || recipe == null || ev.recipeErrors.isNotEmpty()) {
            editor.update { it.copy(nameError = nameError, message = "Fix the recipe before saving.") }
            return
        }
        val entity = if (existingId == null) {
            recipe.toEntity()
        } else {
            val old = dao.get(existingId) ?: run {
                editor.update { it.copy(message = "That recipe no longer exists.") }
                return
            }
            recipe.toEntity(id = existingId, note = old.note).copy(isDefault = old.isDefault, seedKey = old.seedKey)
        }
        val id = if (existingId == null) dao.insert(entity) else {
            dao.update(entity)
            existingId
        }
        editor.update {
            it.copy(
                selectedId = id, nameError = null,
                message = if (existingId == null) "Saved ${recipe.name}." else "Updated ${recipe.name}.",
            )
        }
    }
}
