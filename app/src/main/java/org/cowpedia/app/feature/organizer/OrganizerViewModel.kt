package org.cowpedia.app.feature.organizer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.cowpedia.app.data.gemini.*
import org.cowpedia.app.data.settings.AppSettings

internal data class OrganizerUiState(
    val busy: Boolean = false,
    val lines: List<OrganizedLine> = emptyList(),
    val failure: OrganizerFailure? = null
)

internal class OrganizerViewModel(
    private val repository: ObservationRepository,
    private val settings: AppSettings,
    private val allowLoopback: Boolean
) : ViewModel() {
    private val mutableState = MutableStateFlow(OrganizerUiState())
    val state = mutableState.asStateFlow()
    val defaultServer get() = settings.organizerServer ?: if (allowLoopback) "http://127.0.0.1:8787" else ""
    private var submission: Job? = null

    fun endpoint(server: String) = serverEndpoint(server, allowLoopback)

    fun submit(server: String, token: String, lines: List<String>) {
        val destination = endpoint(server) ?: return
        if (mutableState.value.busy) return
        mutableState.value = OrganizerUiState(busy = true)
        submission = viewModelScope.launch {
            mutableState.value = try {
                val result = repository.organize(destination, token, lines)
                settings.organizerServer = server
                OrganizerUiState(lines = result)
            } catch (failure: OrganizerError) {
                OrganizerUiState(failure = failure.failure)
            } catch (_: IOException) {
                OrganizerUiState(failure = OrganizerFailure.NETWORK)
            }
        }
    }

    fun clear() {
        submission?.cancel()
        submission = null
        mutableState.value = OrganizerUiState()
    }
}
