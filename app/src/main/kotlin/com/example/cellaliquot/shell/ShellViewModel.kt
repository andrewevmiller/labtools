package com.example.cellaliquot.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import com.example.labtools.data.LogEntryEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One screen on the back stack. [id] is unique for the life of the shell. */
data class Entry(val id: Int, val destination: Destination, val handoff: ResultHandoff? = null)

/**
 * The hand-rolled navigation: a back stack of [Entry], kept here so it survives
 * rotation. Each entry gets its own [ViewModelStoreOwner], so a tool opened
 * twice gets a fresh ViewModel (and its prefill), and a popped tool's state is
 * dropped. Also owns favourites and "Save to log".
 */
class ShellViewModel(private val container: AppContainer) : ViewModel() {

    private var nextId = 1
    private val _stack = MutableStateFlow(listOf(Entry(0, Destination.Home)))
    val stack: StateFlow<List<Entry>> = _stack.asStateFlow()

    val favourites: StateFlow<Set<String>> = container.favourites.favourites
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _message = MutableStateFlow<String?>(null)
    /** A one-off line for the snackbar. */
    val message: StateFlow<String?> = _message.asStateFlow()

    private val owners = HashMap<Int, EntryOwner>()

    private class EntryOwner : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    /** The ViewModel owner for [entryId]. */
    fun ownerFor(entryId: Int): ViewModelStoreOwner = owners.getOrPut(entryId) { EntryOwner() }

    fun push(destination: Destination, handoff: ResultHandoff? = null) {
        if (destination == Destination.Home) {
            goHome()
            return
        }
        _stack.update { it + Entry(nextId++, destination, handoff) }
    }

    /** Opens the handoff's target with the values prefilled. */
    fun deliver(handoff: ResultHandoff) = push(handoff.target, handoff)

    fun pop() {
        val s = _stack.value
        if (s.size <= 1) return
        _stack.value = s.dropLast(1)
        owners.remove(s.last().id)?.viewModelStore?.clear()
    }

    fun goHome() {
        val s = _stack.value
        _stack.value = s.take(1)
        s.drop(1).forEach { owners.remove(it.id)?.viewModelStore?.clear() }
    }

    fun toggleFavourite(toolId: String) {
        viewModelScope.launch { container.favourites.toggle(toolId) }
    }

    /** Adds a log entry for [tool] (spec §4.2) and says so. */
    fun saveToLog(tool: String, inputsJson: String, protocolText: String) {
        viewModelScope.launch {
            container.db.logEntryDao().insert(
                LogEntryEntity(
                    dateMillis = container.clock(),
                    tool = tool,
                    inputsJson = inputsJson,
                    protocolText = protocolText,
                ),
            )
            _message.value = "Saved to log"
        }
    }

    fun showMessage(text: String) {
        _message.value = text
    }

    fun consumeMessage() {
        _message.value = null
    }

    override fun onCleared() {
        owners.values.forEach { it.viewModelStore.clear() }
        owners.clear()
    }
}
