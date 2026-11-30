package org.cowpedia.app.feature.farm

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.DateFormat
import java.util.Date
import org.cowpedia.app.R
import org.cowpedia.app.data.farm.FarmRecord
import org.cowpedia.app.data.farm.RecordRules
import org.cowpedia.app.ui.InfoPanel

@Composable
internal fun FarmRecords(model: FarmViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    val state by model.uiState.collectAsStateWithLifecycle()
    val (records, animal, note, selectedId) = state
    val saving = state.saving
    val failed = state.failed
    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale) }
    val matches = records.filter {
        val term = query.trim()
        it.animal.contains(term, ignoreCase = true) || it.note.contains(term, ignoreCase = true)
    }
    val selected = records.firstOrNull { it.id == selectedId }
    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text(stringResource(R.string.new_observation), style = MaterialTheme.typography.titleLarge) }
        item {
            OutlinedTextField(animal, model::animal, Modifier.fillMaxWidth(), singleLine = true,
                shape = RoundedCornerShape(16.dp), enabled = !saving, label = { Text(stringResource(R.string.animal)) })
        }
        item {
            OutlinedTextField(note, model::note, Modifier.fillMaxWidth(), minLines = 3,
                shape = RoundedCornerShape(16.dp), enabled = !saving, label = { Text(stringResource(R.string.note)) })
        }
        item {
            Button(model::save, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = !saving && RecordRules.valid(animal, note)) {
                Text(stringResource(if (saving) R.string.saving_record else R.string.save))
            }
        }
        if (failed) item { Text(stringResource(R.string.error), color = MaterialTheme.colorScheme.error) }
        item { Text(stringResource(R.string.recent), style = MaterialTheme.typography.titleLarge) }
        if (records.isEmpty()) item { InfoPanel(R.string.empty, icon = R.drawable.journal) }
        if (records.isNotEmpty()) item {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                shape = RoundedCornerShape(16.dp), leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Clear, stringResource(R.string.clear_search))
                    }
                },
                label = { Text(stringResource(R.string.search_records)) }
            )
        }
        if (matches.isEmpty() && records.isNotEmpty()) item {
            InfoPanel(R.string.no_records_found, icon = R.drawable.journal)
        }
        items(matches, key = { it.id }) { record ->
            ElevatedCard(onClick = {
                model.select(record.id)
            }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(record.animal, style = MaterialTheme.typography.titleMedium)
                    Text(record.note, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(dateFormat.format(Date(record.createdAt)), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
    if (selected != null) key(selected.id) {
        RecordDetails(selected, model, saving, failed) {
            model.select(0)
        }
    }

}


@Composable
private fun RecordDetails(record: FarmRecord, model: FarmViewModel, saving: Boolean, failed: Boolean, close: () -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    var animal by rememberSaveable { mutableStateOf(record.animal) }
    var note by rememberSaveable { mutableStateOf(record.note) }
    AlertDialog(
        onDismissRequest = {
            if (!saving) {
                when {
                    confirmingDelete -> confirmingDelete = false
                    editing -> editing = false
                    else -> close()
                }
                model.clearError()
            }
        },
        title = { Text(stringResource(when {
            confirmingDelete -> R.string.delete_record
            editing -> R.string.edit_record
            else -> R.string.record_details
        })) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    confirmingDelete -> Text(stringResource(R.string.delete_confirmation, record.animal))
                    editing -> {
                        OutlinedTextField(animal, { animal = it.take(RecordRules.animalLimit) },
                            enabled = !saving, singleLine = true, label = { Text(stringResource(R.string.animal)) })
                        OutlinedTextField(note, { note = it.take(RecordRules.noteLimit) },
                            enabled = !saving, minLines = 3, label = { Text(stringResource(R.string.note)) })
                    }
                    else -> {
                        Text(record.animal, style = MaterialTheme.typography.titleMedium)
                        Text(record.note)
                    }
                }
                if (failed) Text(stringResource(R.string.record_change_error), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            when {
                confirmingDelete -> TextButton(onClick = { model.delete(record.id) }, enabled = !saving) {
                    Text(stringResource(R.string.delete_action), color = MaterialTheme.colorScheme.error)
                }
                editing -> TextButton(
                    onClick = { model.update(record.id, animal, note) },
                    enabled = !saving && RecordRules.valid(animal, note)
                ) { Text(stringResource(R.string.save_changes)) }
                else -> TextButton(onClick = {
                    animal = record.animal
                    note = record.note
                    editing = true
                }) { Text(stringResource(R.string.edit_record)) }
            }
        },
        dismissButton = {
            Row {
                if (!editing && !confirmingDelete) TextButton(onClick = { confirmingDelete = true }) {
                    Text(stringResource(R.string.delete_action))
                }
                TextButton(onClick = {
                    when {
                        confirmingDelete -> confirmingDelete = false
                        editing -> editing = false
                        else -> close()
                    }
                    model.clearError()
                }, enabled = !saving) {
                    Text(stringResource(if (editing || confirmingDelete) R.string.cancel else R.string.close))
                }
            }
        }
    )
}
