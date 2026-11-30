package org.cowpedia.app.feature.farm

import android.net.Uri
import java.io.IOException
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import org.cowpedia.app.data.farm.nextFarmDay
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
    val cattle = repository.cattle.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val dueReminders = combine(repository.reminders, cattle, flow {
        while (true) {
            emit(nextFarmDay(System.currentTimeMillis()))
            delay(30_000)
        }
    }) { reminders, profiles, cutoff ->
        val active = profiles.filterNot { it.archived }.map { it.id }.toHashSet()
        reminders.count { !it.done && it.at < cutoff && it.cattleId in active }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val photoDraft = MutableStateFlow<ByteArray?>(null)
    val draftPhoto = photoDraft.asStateFlow()
    private val readingPhoto = MutableStateFlow(false)
    val photoLoading = readingPhoto.asStateFlow()
    private val mutablePhotoFailed = MutableStateFlow(false)
    val photoFailed = mutablePhotoFailed.asStateFlow()

    fun choosePhoto(uri: Uri) {
        if (readingPhoto.value || status.value == WriteStatus.WRITING) return
        mutablePhotoFailed.value = false
        readingPhoto.value = true
        viewModelScope.launch {
            try {
                photoDraft.value = repository.copyPhoto(uri)
            } catch (_: IOException) {
                mutablePhotoFailed.value = true
            } catch (_: SecurityException) {
                mutablePhotoFailed.value = true
            } finally {
                readingPhoto.value = false
            }
        }
    }

    fun removePhoto() {
        photoDraft.value = null
        mutablePhotoFailed.value = false
    }

    suspend fun photo(id: String) = repository.photo(id)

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
        if (readingPhoto.value || !RecordRules.valid(tag, text)) return
        write {
            repository.save(tag, text, photoDraft.value)
            removePhoto()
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

    fun link(id: Long, cattleId: Long) = write {
        if (repository.link(id, cattleId)) state["recordId"] = 0L
        else status.value = WriteStatus.FAILED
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
