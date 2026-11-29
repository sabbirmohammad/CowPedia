package org.cowpedia.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.DateFormat
import java.util.Date

@Composable
fun Library(diseases: Boolean) {
    val entries = if (diseases) listOf(R.string.resp, R.string.digest) else listOf(R.string.oral, R.string.topical)
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    Page {
        Text(stringResource(R.string.sample), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.sampledesc))
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(stringResource(R.string.search)) })
        val matches = entries.map { it to stringResource(it) }.filter { it.second.contains(query.trim(), ignoreCase = true) }
        if (matches.isEmpty()) Text(stringResource(R.string.nomatch))
        matches.forEach { (id, _) ->
            ActionCard(id, R.string.profile, if (diseases) R.drawable.book else R.drawable.capsule) { selected = id }
        }
    }
    if (selected != 0) AlertDialog(onDismissRequest = { selected = 0 },
        title = { Text(stringResource(selected)) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.profile), color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.review), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.pending))
            }
        }, confirmButton = { TextButton({ selected = 0 }) { Text(stringResource(R.string.close)) } })
}

@Composable
fun Triage() {
    val symptoms = listOf(R.string.appetite, R.string.movement, R.string.behavior)
    var selected by rememberSaveable { mutableStateOf(intArrayOf()) }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    BackHandler(reviewing) { reviewing = false }
    Page {
        Text(stringResource(R.string.sample), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        if (reviewing) {
            Text(stringResource(R.string.vetnote), style = MaterialTheme.typography.headlineSmall)
            symptoms.filter { it in selected }.forEach { Text("• " + stringResource(it)) }
            Text(stringResource(R.string.handoff))
            OutlinedButton({ reviewing = false }) { Text(stringResource(R.string.edit)) }
        } else {
            Text(stringResource(R.string.triagedesc))
            symptoms.forEach { id ->
                val checked = id in selected
                Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) { enabled ->
                    selected = if (enabled) selected + id else selected.filter { it != id }.toIntArray()
                }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked, null)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(id))
                }
            }
            Button({ reviewing = true }, enabled = selected.isNotEmpty()) { Text(stringResource(R.string.summary)) }
        }
    }
}

@Composable
fun FarmRecords(model: FarmViewModel) {
    val records by model.records.collectAsStateWithLifecycle(initialValue = emptyList())
    val animal by model.animal.collectAsStateWithLifecycle()
    val note by model.note.collectAsStateWithLifecycle()
    val saving by model.saving.collectAsStateWithLifecycle()
    val failed by model.failed.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale) }
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            OutlinedTextField(animal, model::animal, Modifier.fillMaxWidth(), singleLine = true,
                enabled = !saving, label = { Text(stringResource(R.string.animal)) })
        }
        item {
            OutlinedTextField(note, model::note, Modifier.fillMaxWidth(), minLines = 3,
                enabled = !saving, label = { Text(stringResource(R.string.note)) })
        }
        item { Button(model::save, enabled = !saving && RecordRules.valid(animal, note)) { Text(stringResource(R.string.save)) } }
        if (failed) item { Text(stringResource(R.string.error), color = MaterialTheme.colorScheme.error) }
        item { Text(stringResource(R.string.recent), style = MaterialTheme.typography.titleLarge) }
        if (records.isEmpty()) item { Text(stringResource(R.string.empty)) }
        items(records, key = { it.id }) { record ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(record.animal, style = MaterialTheme.typography.titleMedium)
                    Text(record.note)
                    Text(dateFormat.format(Date(record.createdAt)), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun Settings(changeLanguage: (String) -> Unit) {
    val language = LocalConfiguration.current.locales[0].language
    Page {
        Text(stringResource(R.string.lang), style = MaterialTheme.typography.titleLarge)
        listOf("bn" to R.string.bengali, "en" to R.string.english).forEach { (tag, label) ->
            val active = if (tag == "bn") language == "bn" else language != "bn"
            Row(Modifier.fillMaxWidth().selectable(active, role = Role.RadioButton,
                onClick = { changeLanguage(tag) }).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(active, null)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(label))
            }
        }
        HorizontalDivider()
        Text(stringResource(R.string.local), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.localdesc))
    }
}
