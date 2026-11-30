package org.cowpedia.app.feature.organizer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.cowpedia.app.R
import org.cowpedia.app.data.gemini.OrganizerFailure
import org.cowpedia.app.ui.InfoPanel
import org.cowpedia.app.feature.triage.HandoffSuggestions
import org.cowpedia.app.ui.Page

private val categories = linkedMapOf(
    "timing" to R.string.gemini_timing, "eating" to R.string.gemini_eating,
    "movement" to R.string.gemini_movement, "behavior" to R.string.gemini_behavior,
    "other" to R.string.gemini_other
)

@Composable
internal fun ObservationOrganizer(initial: List<String>, model: OrganizerViewModel, openReading: (Int) -> Unit) {
    var notes by rememberSaveable { mutableStateOf(initial.joinToString("\n")) }
    var server by rememberSaveable { mutableStateOf(model.defaultServer) }
    var token by remember { mutableStateOf("") }
    var rememberCode by rememberSaveable { mutableStateOf(false) }
    var savedCode by remember { mutableStateOf(false) }
    val state by model.state.collectAsStateWithLifecycle()
    val busy = state.busy
    val result = state.lines
    val error = when (state.failure) {
        OrganizerFailure.AUTHORIZATION -> R.string.gemini_auth_error
        OrganizerFailure.BUSY -> R.string.gemini_busy
        OrganizerFailure.SERVICE -> R.string.gemini_error
        OrganizerFailure.NETWORK -> R.string.gemini_network_error
        OrganizerFailure.TEMPORARY -> R.string.gemini_temporary_error
        null -> 0
    }
    val clipboard = LocalClipboardManager.current
    val focus = LocalFocusManager.current
    val endpoint = model.endpoint(server)
    LaunchedEffect(server) {
        val stored = model.savedAccess(server)
        savedCode = stored != null
        if (stored != null && token.isEmpty()) {
            token = stored
            rememberCode = true
        }
    }
    val lines = notes.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
    val validNotes = lines.size in 1..12 && lines.all { it.length <= 300 }
    Page {
        Text(stringResource(R.string.gemini_title), style = MaterialTheme.typography.headlineSmall)
        InfoPanel(R.string.gemini_privacy_title, R.string.gemini_privacy, R.drawable.journal)
        if (model.managedServer.isBlank()) {
            if (server.isBlank()) Text(stringResource(R.string.gemini_setup_needed),
                style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                server, {
                    server = it.take(250)
                    token = ""
                    rememberCode = false
                    model.clear()
                }, Modifier.fillMaxWidth(),
                enabled = !busy, singleLine = true, isError = server.isNotBlank() && endpoint == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                label = { Text(stringResource(R.string.gemini_server)) }
            )
        }
        OutlinedTextField(
            token, { token = it.take(128); model.clear() }, Modifier.fillMaxWidth(),
            enabled = !busy, singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            label = { Text(stringResource(R.string.gemini_access)) }
        )
        if (model.canRemember(server)) {
            Row(Modifier.fillMaxWidth().toggleable(rememberCode, enabled = !busy, role = Role.Checkbox,
                onValueChange = { rememberCode = it }).padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Checkbox(rememberCode, null, enabled = !busy)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.gemini_remember_access))
            }
            if (savedCode) TextButton(onClick = {
                model.forget(server)
                token = ""
                rememberCode = false
                savedCode = false
                model.clear()
            }, enabled = !busy) { Text(stringResource(R.string.gemini_forget_access)) }
        }
        OutlinedTextField(
            notes, { notes = it.take(1800); model.clear() }, Modifier.fillMaxWidth(),
            enabled = !busy, minLines = 3, maxLines = 9, isError = notes.isNotBlank() && !validNotes,
            label = { Text(stringResource(R.string.gemini_notes)) },
            supportingText = { Text(stringResource(R.string.gemini_notes_hint)) }
        )
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.storageFailed) Text(stringResource(R.string.gemini_remember_failed),
            color = MaterialTheme.colorScheme.error)
        if (error != 0) Text(stringResource(error), color = MaterialTheme.colorScheme.error)
        Button(
            onClick = {
                focus.clearFocus()
                model.submit(server.trim(), token.trim(), lines, rememberCode)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy && endpoint != null && validNotes && token.trim().matches(Regex("[A-Za-z0-9_-]{32,128}"))
        ) { Text(stringResource(if (busy) R.string.gemini_working else R.string.gemini_send)) }
        if (result.isNotEmpty()) {
            LaunchedEffect(result) { savedCode = model.savedAccess(server) != null }
            Text(stringResource(R.string.gemini_result), style = MaterialTheme.typography.titleLarge)
            val grouped = result.groupBy { it.category }
            HandoffSuggestions(grouped.keys, openReading)
            val sections = categories.mapNotNull { (category, label) ->
                grouped[category]?.let { items -> stringResource(label) to items }
            }
            for ((label, items) in sections) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(label, style = MaterialTheme.typography.titleMedium)
                        items.forEach { Text("• " + it.text) }
                    }
                }
            }
            val copyText = sections.joinToString("\n\n") { (label, items) ->
                label + "\n" + items.joinToString("\n") { "• " + it.text }
            }
            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(copyText)) }) {
                Text(stringResource(R.string.copy_summary))
            }
        }
    }
}
