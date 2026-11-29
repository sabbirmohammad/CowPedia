package org.cowpedia.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import android.database.sqlite.SQLiteException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class FarmViewModel(app: Application, private val state: SavedStateHandle) : AndroidViewModel(app) {
    private val repository = (app as CowPedia).farm
    val records = repository.observations
    val animal = state.getStateFlow("animal", "")
    val note = state.getStateFlow("note", "")
    var saving = MutableStateFlow(false)
        private set
    var failed = MutableStateFlow(false)
        private set

    fun animal(value: String) { if (!saving.value) state["animal"] = value.take(RecordRules.animalLimit) }
    fun note(value: String) { if (!saving.value) state["note"] = value.take(RecordRules.noteLimit) }

    fun save() {
        val tag = animal.value
        val text = note.value
        if (saving.value || !RecordRules.valid(tag, text)) return
        saving.value = true
        failed.value = false
        viewModelScope.launch {
            try {
                repository.save(tag, text)
                state["animal"] = ""
                state["note"] = ""
            } catch (_: SQLiteException) {
                failed.value = true
            } finally {
                saving.value = false
            }
        }
    }
}
