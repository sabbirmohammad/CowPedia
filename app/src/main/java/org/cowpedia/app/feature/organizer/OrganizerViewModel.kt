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
    val failure: OrganizerFailure? = null,
    val storageFailed: Boolean = false
)

internal class OrganizerViewModel(
    private val repository: ObservationRepository,
    private val settings: AppSettings,
    private val access: OrganizerAccessStore,
    val managedServer: String,
    private val allowLoopback: Boolean
) : ViewModel() {
    private val mutableState = MutableStateFlow(OrganizerUiState())
    val state = mutableState.asStateFlow()
    val defaultServer get() = managedServer.ifEmpty {
        settings.organizerServer ?: if (allowLoopback) "http://127.0.0.1:8787" else ""
    }
    private var submission: Job? = null

    fun endpoint(server: String) = serverEndpoint(managedServer.ifEmpty { server }, allowLoopback)

    fun canRemember(server: String) = endpoint(server)?.scheme.equals("https", ignoreCase = true)

    suspend fun savedAccess(server: String): String? =
        endpoint(server)?.takeIf { it.scheme.equals("https", ignoreCase = true) }?.let { access.read(it.toString()) }

    fun forget(server: String) {
        endpoint(server)?.let { access.forget(it.toString()) }
    }

    fun submit(server: String, token: String, lines: List<String>, rememberCode: Boolean) {
        val destination = endpoint(server) ?: return
        if (mutableState.value.busy) return
        mutableState.value = OrganizerUiState(busy = true)
        submission = viewModelScope.launch {
            mutableState.value = try {
                val result = repository.organize(destination, token, lines)
                if (managedServer.isBlank()) settings.organizerServer = server
                val storageFailed = if (canRemember(server)) {
                    if (rememberCode) !access.remember(destination.toString(), token)
                    else {
                        access.forget(destination.toString())
                        false
                    }
                } else false
                OrganizerUiState(lines = result, storageFailed = storageFailed)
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
