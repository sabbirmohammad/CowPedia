package org.cowpedia.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.cowpedia.app.feature.updates.ReleaseUpdates
import org.json.JSONException

internal sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data object Failed : UpdateCheckState
    data class Ready(val release: ReleaseUpdates.UpdateAvailability) : UpdateCheckState
}

internal class UpdateCheckViewModel(private val lookup: suspend () -> ReleaseUpdates.UpdateAvailability) : ViewModel() {
    private val mutableState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val state = mutableState.asStateFlow()

    fun check() {
        if (mutableState.value == UpdateCheckState.Checking) return
        mutableState.value = UpdateCheckState.Checking
        viewModelScope.launch {
            mutableState.value = try {
                UpdateCheckState.Ready(lookup())
            } catch (_: IOException) {
                UpdateCheckState.Failed
            } catch (_: JSONException) {
                UpdateCheckState.Failed
            } catch (_: IllegalArgumentException) {
                UpdateCheckState.Failed
            }
        }
    }
}
