package org.cowpedia.app.feature.farm

import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.cowpedia.app.FarmReminderScheduler
import org.cowpedia.app.data.farm.*
import org.json.JSONException

internal enum class FarmToolStatus { IDLE, BUSY, FAILED, BACKUP_SAVED, RESTORED }

internal class FarmToolsViewModel(
    private val repository: FarmRepository,
    private val archive: FarmArchiveService,
    private val scheduler: FarmReminderScheduler
) : ViewModel() {
    val reminders = repository.reminders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val cattle = repository.cattle.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val vet = repository.vet.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    private val mutableStatus = MutableStateFlow(FarmToolStatus.IDLE)
    val status = mutableStatus.asStateFlow()
    private val pending = MutableStateFlow<FarmArchive?>(null)
    val preview = pending.asStateFlow()

    fun complete(id: Long) = operation {
        repository.completeReminder(id)
        scheduler.cancel(id)
        FarmToolStatus.IDLE
    }

    fun saveVet(name: String, phone: String) = operation {
        repository.saveVet(name, phone)
        FarmToolStatus.IDLE
    }

    fun export(uri: Uri) = operation {
        archive.export(uri)
        FarmToolStatus.BACKUP_SAVED
    }

    fun inspect(uri: Uri) = operation {
        pending.value = archive.preview(uri)
        FarmToolStatus.IDLE
    }

    fun cancelPreview() {
        if (mutableStatus.value != FarmToolStatus.BUSY) pending.value = null
    }

    fun restore() {
        val source = pending.value ?: return
        operation {
            archive.restore(source)
            pending.value = null
            scheduler.refresh(replace = true)
            FarmToolStatus.RESTORED
        }
    }

    fun refreshNotifications() {
        viewModelScope.launch { scheduler.refresh() }
    }

    private fun operation(run: suspend () -> FarmToolStatus) {
        if (mutableStatus.value == FarmToolStatus.BUSY) return
        mutableStatus.value = FarmToolStatus.BUSY
        viewModelScope.launch {
            mutableStatus.value = try {
                run()
            } catch (_: FarmStorageException) {
                FarmToolStatus.FAILED
            } catch (_: SQLiteException) {
                FarmToolStatus.FAILED
            } catch (_: IOException) {
                FarmToolStatus.FAILED
            } catch (_: JSONException) {
                FarmToolStatus.FAILED
            } catch (_: SecurityException) {
                FarmToolStatus.FAILED
            } catch (_: IllegalArgumentException) {
                FarmToolStatus.FAILED
            }
        }
    }
}
