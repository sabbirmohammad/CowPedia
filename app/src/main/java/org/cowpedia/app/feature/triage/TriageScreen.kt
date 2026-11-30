package org.cowpedia.app.feature.triage

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import org.cowpedia.app.R
import org.cowpedia.app.feature.organizer.ObservationOrganizer
import org.cowpedia.app.feature.organizer.OrganizerViewModel
import org.cowpedia.app.ui.*

@Composable
internal fun Triage(organizer: OrganizerViewModel, openReading: (Int) -> Unit) {
    val symptoms = listOf(R.string.appetite, R.string.movement, R.string.behavior)
    var selected by rememberSaveable { mutableStateOf(intArrayOf()) }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    var copied by rememberSaveable { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    var organizing by rememberSaveable { mutableStateOf(false) }
    val chosen = symptoms.filter { it in selected }.map { stringResource(it) }
    BackHandler(reviewing) {
        if (organizing) {
            organizer.clear()
            organizing = false
        } else reviewing = false
    }
    if (organizing) {
        ObservationOrganizer(chosen, organizer, openReading)
        return
    }
    Page {
        LinearProgressIndicator(
            progress = { if (reviewing) 1f else 0.5f },
            modifier = Modifier.fillMaxWidth()
        )
        if (reviewing) {
            Text(stringResource(R.string.vetnote), style = MaterialTheme.typography.headlineSmall)
            val heading = stringResource(R.string.vetnote)
            val summary = chosen.map { "• " + it }.joinToString("\n", prefix = "$heading\n")
            symptoms.filter { it in selected }.forEach { InfoPanel(it, icon = R.drawable.pulse) }
            HandoffSuggestions(buildSet {
                if (R.string.appetite in selected) add("eating")
                if (R.string.movement in selected) add("movement")
                if (R.string.behavior in selected) add("behavior")
            }, openReading)
            InfoPanel(R.string.next_step, R.string.handoff, R.drawable.journal)
            Button(
                onClick = {
                    clipboard.setText(AnnotatedString(summary))
                    copied = true
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(if (copied) R.string.copied_summary else R.string.copy_summary)) }
            OutlinedButton(onClick = { organizing = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.gemini_title))
            }
            OutlinedButton({ reviewing = false }) { Text(stringResource(R.string.edit)) }
        } else {
            InfoPanel(R.string.sample, R.string.triagedesc, R.drawable.pulse)
            symptoms.forEach { id ->
                val checked = id in selected
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (checked) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Row(
                        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) { enabled ->
                            selected = if (enabled) selected + id else selected.filter { it != id }.toIntArray()
                        }.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked, null)
                        Text(stringResource(id), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Button({ copied = false; reviewing = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = selected.isNotEmpty()) { Text(stringResource(R.string.summary)) }
        }
    }
}
