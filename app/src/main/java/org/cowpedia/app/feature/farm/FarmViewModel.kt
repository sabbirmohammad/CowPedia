package org.cowpedia.app.feature.farm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.cowpedia.app.data.farm.FarmRecord
import org.cowpedia.app.data.farm.FarmRepository
import org.cowpedia.app.data.farm.FarmStorageException
import org.cowpedia.app.data.farm.RecordRules

internal enum class WriteStatus { IDLE, WRITING, FAILED }

internal data class FarmUiState(
    val records: List<FarmRecord> = emptyList(),
    val animal: String = "",
    val note: String = "",
    val selectedId: Long = 0,
    val writeStatus: WriteStatus = WriteStatus.IDLE
) {
    val saving get() = writeStatus == WriteStatus.WRITING
    val failed get() = writeStatus == WriteStatus.FAILED
}

internal class FarmViewModel(private val repository: FarmRepository, private val state: SavedStateHandle) : ViewModel() {
    private val animal = state.getStateFlow("animal", "")
    private val note = state.getStateFlow("note", "")
    private val selectedId = state.getStateFlow("recordId", 0L)
    private val status = MutableStateFlow(WriteStatus.IDLE)
    val uiState = combine(repository.records, animal, note, selectedId, status, ::FarmUiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FarmUiState())

    fun animal(value: String) {
        if (status.value != WriteStatus.WRITING) state["animal"] = value.take(RecordRules.animalLimit)
    }

    fun note(value: String) {
        if (status.value != WriteStatus.WRITING) state["note"] = value.take(RecordRules.noteLimit)
    }

    fun select(id: Long) {
        if (status.value == WriteStatus.WRITING) return
        clearError()
        state["recordId"] = id
    }

    fun clearError() {
        if (status.value == WriteStatus.FAILED) status.value = WriteStatus.IDLE
    }

    fun save() {
        val tag = animal.value
        val text = note.value
        if (!RecordRules.valid(tag, text)) return
        write {
            repository.save(tag, text)
            state["animal"] = ""
            state["note"] = ""
        }
    }

    fun update(id: Long, tag: String, text: String) {
        if (!RecordRules.valid(tag, text)) return
        write {
            if (repository.update(id, tag, text)) state["recordId"] = 0L
            else status.value = WriteStatus.FAILED
        }
    }

    fun delete(id: Long) = write {
        repository.delete(id)
        state["recordId"] = 0L
    }

    private fun write(operation: suspend () -> Unit) {
        if (status.value == WriteStatus.WRITING) return
        status.value = WriteStatus.WRITING
        viewModelScope.launch {
            try {
                operation()
            } catch (_: FarmStorageException) {
                status.value = WriteStatus.FAILED
            } finally {
                if (status.value == WriteStatus.WRITING) status.value = WriteStatus.IDLE
            }
        }
    }
}
