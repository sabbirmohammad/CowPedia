package org.cowpedia.app.feature.farm

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.cowpedia.app.FarmReminderScheduler
import org.cowpedia.app.data.farm.*

internal enum class CattleWrite { IDLE, SAVING, DUPLICATE_TAG, FAILED }

internal class CattleViewModel(
    private val repository: FarmRepository,
    private val scheduler: FarmReminderScheduler,
    private val reports: FarmReportService,
    private val state: SavedStateHandle
) : ViewModel() {
    val cattleId = state.get<Long>("cattleId")
    val cattle = repository.cattle.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000),
        emptyList<CattleProfile>())
    val timeline = (cattleId?.let(repository::timeline) ?: flowOf(emptyList()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val events = (cattleId?.let(repository::events) ?: flowOf(emptyList()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val farms = repository.farms.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val addingFarm = state.getStateFlow("addingFarm", false)
    val farmName = state.getStateFlow("farmName", "")
    val selectedFarm = state.getStateFlow<Long?>("selectedFarm", null)
    val tag = state.getStateFlow("tag", "")
    val name = state.getStateFlow("name", "")
    val birthDate = state.getStateFlow("birthDate", "")
    val note = state.getStateFlow("note", "")
    val editing = state.getStateFlow("editingProfile", false)
    val savedProfilePhoto = state.getStateFlow<String?>("savedProfilePhoto", null)
    val removeSavedPhoto = state.getStateFlow("removeSavedPhoto", false)
    val eventDialog = state.getStateFlow<String?>("eventDialog", null)
    private val mutableStatus = MutableStateFlow(CattleWrite.IDLE)
    val status = mutableStatus.asStateFlow()

    private val draftProfilePhoto = MutableStateFlow<ByteArray?>(null)
    val profilePhoto = draftProfilePhoto.asStateFlow()
    private val draftObservationPhoto = MutableStateFlow<ByteArray?>(null)
    val observationPhoto = draftObservationPhoto.asStateFlow()
    private val reading = MutableStateFlow(false)
    val readingPhoto = reading.asStateFlow()
    private val photoProblem = MutableStateFlow(false)
    val photoFailed = photoProblem.asStateFlow()
    private val reportResult = MutableStateFlow<Uri?>(null)
    val reportUri = reportResult.asStateFlow()

    fun tag(value: String) = updateDraft("tag", value, RecordRules.animalLimit)
    fun name(value: String) = updateDraft("name", value, RecordRules.animalLimit)
    fun note(value: String) = updateDraft("note", value, RecordRules.noteLimit)
    fun birthDate(value: String) = updateDraft("birthDate", value, 10)
    suspend fun photo(id: String) = repository.photo(id)

    private fun updateDraft(key: String, value: String, limit: Int) {
        if (mutableStatus.value == CattleWrite.SAVING) return
        state[key] = value.take(limit)
        mutableStatus.value = CattleWrite.IDLE
    }

    fun choosePhoto(uri: Uri, forProfile: Boolean) {
        if (reading.value || mutableStatus.value == CattleWrite.SAVING) return
        reading.value = true
        photoProblem.value = false
        viewModelScope.launch {
            try {
                val bytes = repository.copyPhoto(uri)
                if (forProfile) {
                    draftProfilePhoto.value = bytes
                    state["removeSavedPhoto"] = false
                } else draftObservationPhoto.value = bytes
            } catch (_: IOException) {
                photoProblem.value = true
            } catch (_: SecurityException) {
                photoProblem.value = true
            } finally {
                reading.value = false
            }
        }
    }

    fun clearPhoto(forProfile: Boolean) {
        photoProblem.value = false
        if (forProfile) {
            draftProfilePhoto.value = null
            state["removeSavedPhoto"] = true
        } else draftObservationPhoto.value = null
    }

    fun showEdit(profile: CattleProfile? = null, initialFarm: Long? = null) {
        state["selectedFarm"] = profile?.farmId ?: initialFarm
        state["tag"] = profile?.tag.orEmpty()
        state["name"] = profile?.name.orEmpty()
        state["birthDate"] = profile?.birthDate.orEmpty()
        state["savedProfilePhoto"] = profile?.photoId
        state["removeSavedPhoto"] = false
        draftProfilePhoto.value = null
        photoProblem.value = false
        mutableStatus.value = CattleWrite.IDLE
        state["editingProfile"] = true
    }

    fun dismissEdit() {
        if (mutableStatus.value == CattleWrite.SAVING || reading.value) return
        state["editingProfile"] = false
        draftProfilePhoto.value = null
        photoProblem.value = false
        mutableStatus.value = CattleWrite.IDLE
    }

    fun saveCattle() {
        val draft = ProfileDraft(tag.value, name.value, birthDate.value.ifBlank { null },
            draftProfilePhoto.value, removeSavedPhoto.value, selectedFarm.value)
        if (draft.tag.isBlank() || (draft.birthDate != null && !validFarmDate(draft.birthDate))) return
        write {
            if (!repository.saveProfile(cattleId, draft)) CattleWrite.DUPLICATE_TAG
            else {
                state["editingProfile"] = false
                draftProfilePhoto.value = null
                CattleWrite.IDLE
            }
        }
    }

    fun selectFarm(id: Long?) { state["selectedFarm"] = id }

    fun showAddFarm() {
        state["farmName"] = ""
        mutableStatus.value = CattleWrite.IDLE
        state["addingFarm"] = true
    }

    fun dismissAddFarm() {
        if (mutableStatus.value == CattleWrite.SAVING) return
        state["addingFarm"] = false
        mutableStatus.value = CattleWrite.IDLE
    }

    fun farmName(value: String) = updateDraft("farmName", value, 80)

    fun saveFarm() {
        val value = farmName.value
        if (value.isBlank()) return
        write {
            if (repository.addFarm(value) == null) CattleWrite.DUPLICATE_TAG
            else {
                state["addingFarm"] = false
                CattleWrite.IDLE
            }
        }
    }

    fun archive(archived: Boolean) {
        val id = cattleId ?: return
        write {
            repository.archive(id, archived)
            if (archived) scheduler.pauseProfile(id) else scheduler.refresh()
            CattleWrite.IDLE
        }
    }

    fun saveObservation() {
        val id = cattleId ?: return
        val text = note.value
        if (text.isBlank()) return
        write {
            if (!repository.saveForCattle(id, text, draftObservationPhoto.value)) CattleWrite.FAILED
            else {
                state["note"] = ""
                draftObservationPhoto.value = null
                photoProblem.value = false
                CattleWrite.IDLE
            }
        }
    }

    fun showEvent(kind: FarmEventKind) {
        mutableStatus.value = CattleWrite.IDLE
        state["eventDialog"] = kind.name
    }

    fun dismissEvent() {
        if (mutableStatus.value == CattleWrite.SAVING) return
        state["eventDialog"] = null
        mutableStatus.value = CattleWrite.IDLE
    }

    fun saveEvent(kind: FarmEventKind, at: Long, amount: Double?, note: String) {
        val id = cattleId ?: return
        if (at <= 0 || !validFarmEvent(kind, amount, note)) return
        write {
            if (repository.addEvent(id, kind, at, amount, note) == null) CattleWrite.FAILED
            else {
                state["eventDialog"] = null
                if (kind == FarmEventKind.REMINDER) scheduler.refresh()
                CattleWrite.IDLE
            }
        }
    }

    fun notificationsChanged() {
        viewModelScope.launch { scheduler.refresh() }
    }

    fun report(labels: FarmReportLabels, locale: Locale) {
        val id = cattleId ?: return
        write {
            val report = repository.report(id) ?: return@write CattleWrite.FAILED
            reportResult.value = reports.create(report, labels, locale)
            CattleWrite.IDLE
        }
    }

    fun reportOpened() { reportResult.value = null }

    private fun write(operation: suspend () -> CattleWrite) {
        if (mutableStatus.value == CattleWrite.SAVING || reading.value) return
        mutableStatus.value = CattleWrite.SAVING
        viewModelScope.launch {
            mutableStatus.value = try {
                operation()
            } catch (_: FarmStorageException) {
                CattleWrite.FAILED
            } catch (_: IOException) {
                CattleWrite.FAILED
            }
        }
    }
}
