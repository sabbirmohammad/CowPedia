package org.cowpedia.app.feature.farm

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalConfiguration
import java.text.NumberFormat
import org.cowpedia.app.data.farm.FarmEventKind
import org.cowpedia.app.data.farm.FarmReportLabels
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Date
import org.cowpedia.app.R
import org.cowpedia.app.FarmEntity
import org.cowpedia.app.data.farm.CattleProfile
import org.cowpedia.app.ui.InfoPanel

@Composable
internal fun CattleRoster(model: CattleViewModel, openProfile: (Long) -> Unit) {
    val cattle by model.cattle.collectAsStateWithLifecycle()
    val editing by model.editing.collectAsStateWithLifecycle()
    val farms by model.farms.collectAsStateWithLifecycle()
    val addingFarm by model.addingFarm.collectAsStateWithLifecycle()
    var farmFilter by rememberSaveable { mutableStateOf<Long?>(null) }
    var archived by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val search = query.trim()
    val visibleFilter = farmFilter.takeIf { it == 0L || farms.any { farm -> farm.id == it } }
    val group = cattle.filter {
        it.archived == archived && (visibleFilter == null || visibleFilter == (it.farmId ?: 0L))
    }
    val matches = group.filter { it.tag.contains(search, true) || it.name.contains(search, true) }
    FarmList {
        item {
            Button({ model.showEdit(initialFarm = visibleFilter?.takeIf { it > 0 }) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Default.Add, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.add_cattle))
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.farm_groups), style = MaterialTheme.typography.titleMedium)
                if (farms.isNotEmpty()) FarmPicker(farms, visibleFilter, modelEnabled = true,
                    isFilter = true, select = { farmFilter = it })
                OutlinedButton(onClick = model::showAddFarm) { Text(stringResource(R.string.add_farm)) }
            }
        }
        if (cattle.any { it.archived }) item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !archived, onClick = { archived = false }, label = { Text(stringResource(R.string.cattle_active)) })
                FilterChip(selected = archived, onClick = { archived = true }, label = { Text(stringResource(R.string.cattle_archived)) })
            }
        }
        if (group.isEmpty()) item { InfoPanel(if (archived) R.string.archive_empty
            else if (visibleFilter != null) R.string.farm_empty_cattle else R.string.cattle_empty, icon = R.drawable.journal) }
        else {
            item {
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.search_cattle)) }
                )
            }
            if (matches.isEmpty()) item { InfoPanel(R.string.no_cattle_found, icon = R.drawable.journal) }
            items(matches, key = { it.id }) { profile ->
                Surface(onClick = { openProfile(profile.id) }, shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                    ProfileIdentity(profile, model::photo, farmName = farms.firstOrNull { it.id == profile.farmId }?.name, trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) })
                }
            }
        }
    }
    if (editing) EditCattleDialog(model)
    if (addingFarm) AddFarmDialog(model)
}

@Composable
private fun AddFarmDialog(model: CattleViewModel) {
    val name by model.farmName.collectAsStateWithLifecycle()
    val status by model.status.collectAsStateWithLifecycle()
    val busy = status == CattleWrite.SAVING
    AlertDialog(
        onDismissRequest = model::dismissAddFarm,
        title = { Text(stringResource(R.string.add_farm)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, model::farmName, Modifier.fillMaxWidth(), singleLine = true,
                    enabled = !busy, label = { Text(stringResource(R.string.farm_name)) })
                if (status == CattleWrite.DUPLICATE_TAG || status == CattleWrite.FAILED) {
                    Text(stringResource(if (status == CattleWrite.DUPLICATE_TAG) R.string.farm_duplicate else R.string.error),
                        color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(model::saveFarm, enabled = !busy && name.isNotBlank()) { Text(stringResource(R.string.save_farm)) }
        },
        dismissButton = { TextButton(model::dismissAddFarm, enabled = !busy) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun FarmPicker(
    farms: List<FarmEntity>, selected: Long?, modelEnabled: Boolean, isFilter: Boolean, select: (Long?) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val selectedName = farms.firstOrNull { it.id == selected }?.name ?: stringResource(
        if (isFilter && selected == null) R.string.farm_all else R.string.farm_unassigned
    )
    Box {
        OutlinedButton(onClick = { open = true }, enabled = modelEnabled) {
            Text(stringResource(R.string.farm_selector, selectedName))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 300.dp)) {
            if (isFilter) DropdownMenuItem(text = { Text(stringResource(R.string.farm_all)) }, onClick = {
                select(null)
                open = false
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.farm_unassigned)) }, onClick = {
                select(if (isFilter) 0L else null)
                open = false
            })
            for (farm in farms) DropdownMenuItem(text = { Text(farm.name) }, onClick = {
                select(farm.id)
                open = false
            })
        }
    }
}

@Composable
private fun EditCattleDialog(model: CattleViewModel) {
    val farms by model.farms.collectAsStateWithLifecycle()
    val selectedFarm by model.selectedFarm.collectAsStateWithLifecycle()
    val tag by model.tag.collectAsStateWithLifecycle()
    val name by model.name.collectAsStateWithLifecycle()
    val status by model.status.collectAsStateWithLifecycle()
    val saving = status == CattleWrite.SAVING
    val birthDate by model.birthDate.collectAsStateWithLifecycle()
    val draftPhoto by model.profilePhoto.collectAsStateWithLifecycle()
    val savedPhoto by model.savedProfilePhoto.collectAsStateWithLifecycle()
    val removeSaved by model.removeSavedPhoto.collectAsStateWithLifecycle()
    val loading by model.readingPhoto.collectAsStateWithLifecycle()
    val photoFailed by model.photoFailed.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = model::dismissEdit,
        title = { Text(stringResource(if (model.cattleId == null) R.string.add_cattle else R.string.edit_cattle)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    tag, model::tag, Modifier.fillMaxWidth(), singleLine = true, enabled = !saving,
                    label = { Text(stringResource(R.string.cattle_tag)) }, isError = status == CattleWrite.DUPLICATE_TAG
                )
                OutlinedTextField(
                    name, model::name, Modifier.fillMaxWidth(), singleLine = true, enabled = !saving,
                    label = { Text(stringResource(R.string.cattle_name_optional)) }
                )
                if (farms.isNotEmpty()) FarmPicker(farms, selectedFarm, modelEnabled = !saving,
                    isFilter = false, select = model::selectFarm)
                BirthDateButton(birthDate, model::birthDate, !saving)
                PhotoAttachment(draftPhoto, savedPhoto.takeUnless { removeSaved }, model::photo,
                    loading, photoFailed, !saving, { model.choosePhoto(it, true) }, { model.clearPhoto(true) })
                if (status == CattleWrite.DUPLICATE_TAG || status == CattleWrite.FAILED) {
                    Text(
                        stringResource(if (status == CattleWrite.DUPLICATE_TAG) R.string.cattle_duplicate else R.string.cattle_save_failed),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(model::saveCattle, enabled = tag.isNotBlank() && !saving && !loading) {
                Text(stringResource(R.string.save_cattle))
            }
        },
        dismissButton = {
            TextButton(model::dismissEdit, enabled = !saving && !loading) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
internal fun CattleTimeline(model: CattleViewModel) {
    val cattle by model.cattle.collectAsStateWithLifecycle()
    val timeline by model.timeline.collectAsStateWithLifecycle()
    val farms by model.farms.collectAsStateWithLifecycle()
    val draft by model.note.collectAsStateWithLifecycle()
    val status by model.status.collectAsStateWithLifecycle()
    val events by model.events.collectAsStateWithLifecycle()
    val editing by model.editing.collectAsStateWithLifecycle()
    val eventDialog by model.eventDialog.collectAsStateWithLifecycle()
    val draftPhoto by model.observationPhoto.collectAsStateWithLifecycle()
    val reading by model.readingPhoto.collectAsStateWithLifecycle()
    val photoFailed by model.photoFailed.collectAsStateWithLifecycle()
    val reportUri by model.reportUri.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val number = remember(locale) { NumberFormat.getNumberInstance(locale) }
    val dateFormat = rememberFarmDateFormat()
    val profile = cattle.firstOrNull { it.id == model.cattleId } ?: return
    var archivedPrompt by rememberSaveable { mutableStateOf(false) }
    var reportPrompt by rememberSaveable { mutableStateOf(false) }
    var eventMenu by remember { mutableStateOf(false) }
    val saving = status == CattleWrite.SAVING
    val reportLabels = FarmReportLabels(stringResource(R.string.farm_vet_report),
        stringResource(R.string.cattle_tag_value, profile.tag),
        stringResource(R.string.cattle_timeline), stringResource(R.string.empty))
    FarmList {
        item {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(22.dp)) {
                ProfileIdentity(profile, model::photo, farmName = farms.firstOrNull { it.id == profile.farmId }?.name)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { model.showEdit(profile) }, enabled = !saving) {
                    Text(stringResource(R.string.edit_cattle))
                }
                TextButton(onClick = { archivedPrompt = true }, enabled = !saving) {
                    Text(stringResource(if (profile.archived) R.string.restore_cattle else R.string.archive_cattle))
                }
            }
        }
        if (!profile.archived) {
            item { Text(stringResource(R.string.new_observation), style = MaterialTheme.typography.titleLarge) }
            item {
                OutlinedTextField(
                    draft, model::note, Modifier.fillMaxWidth(), minLines = 3, maxLines = 6,
                    enabled = !saving, label = { Text(stringResource(R.string.note)) }
                )
            }
            item { PhotoAttachment(draftPhoto, photo = model::photo, reading = reading, failed = photoFailed,
                enabled = !saving, select = { model.choosePhoto(it, false) }, remove = { model.clearPhoto(false) }) }
            item {
                Button(model::saveObservation, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = draft.isNotBlank() && !saving && !reading) {
                    Text(stringResource(if (saving) R.string.saving_record else R.string.save))
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        Button(onClick = { eventMenu = true }, enabled = !saving) {
                            Text(stringResource(R.string.add_farm_event))
                        }
                        DropdownMenu(expanded = eventMenu, onDismissRequest = { eventMenu = false }) {
                            FarmEventKind.entries.filter { it != FarmEventKind.REMINDER }.forEach { kind ->
                                DropdownMenuItem(text = { Text(stringResource(kind.label())) }, onClick = {
                                    eventMenu = false
                                    model.showEvent(kind)
                                })
                            }
                        }
                    }
                    OutlinedButton(onClick = { model.showEvent(FarmEventKind.REMINDER) }, enabled = !saving) {
                        Text(stringResource(R.string.add_farm_reminder))
                    }
                }
            }
        } else item { InfoPanel(R.string.archived_description, icon = R.drawable.journal) }
        item {
            OutlinedButton(onClick = { reportPrompt = true }, enabled = !saving) {
                Text(stringResource(R.string.farm_vet_report))
            }
        }
        if (status == CattleWrite.FAILED) item {
            Text(stringResource(R.string.error), color = MaterialTheme.colorScheme.error)
        }
        item { Text(stringResource(R.string.cattle_timeline), style = MaterialTheme.typography.titleLarge) }
        if (timeline.isEmpty()) item { InfoPanel(R.string.empty, icon = R.drawable.journal) }
        items(timeline, key = { "observation-${it.id}" }) { record ->
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(dateFormat.format(Date(record.createdAt)), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary)
                    Text(record.note, style = MaterialTheme.typography.bodyLarge)
                    record.photoId?.let { StoredFarmPhoto(it, model::photo, Modifier.fillMaxWidth().heightIn(max = 240.dp)) }
                }
            }
        }
        if (events.isNotEmpty()) item {
            Text(stringResource(R.string.farm_event_history), style = MaterialTheme.typography.titleLarge)
        }
        items(events, key = { "event-${it.id}" }) { entry ->
            val kind = FarmEventKind.valueOf(entry.kind)
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(kind.label()), style = MaterialTheme.typography.titleMedium)
                    Text(dateFormat.format(Date(entry.at)), style = MaterialTheme.typography.labelMedium)
                    entry.amount?.let {
                        Text(stringResource(if (kind == FarmEventKind.MILK) R.string.farm_amount_l else R.string.farm_amount_kg, number.format(it)))
                    }
                    if (entry.note.isNotBlank()) Text(entry.note)
                }
            }
        }
    }
    if (editing) EditCattleDialog(model)
    eventDialog?.let { FarmEventDialog(model, FarmEventKind.valueOf(it)) }
    if (archivedPrompt) {
        AlertDialog(onDismissRequest = { archivedPrompt = false },
            title = { Text(stringResource(if (profile.archived) R.string.restore_cattle else R.string.archive_cattle)) },
            text = { Text(stringResource(if (profile.archived) R.string.restore_cattle_message else R.string.archive_cattle_message)) },
            confirmButton = { TextButton({
                model.archive(!profile.archived)
                archivedPrompt = false
            }) { Text(stringResource(if (profile.archived) R.string.restore_cattle else R.string.archive_cattle)) } },
            dismissButton = { TextButton({ archivedPrompt = false }) { Text(stringResource(R.string.cancel)) } })
    }
    reportUri?.let { FarmReportPreview(it, model::reportOpened) }
    if (reportPrompt) {
        AlertDialog(onDismissRequest = { reportPrompt = false },
            title = { Text(stringResource(R.string.farm_vet_report)) },
            text = { Text(stringResource(R.string.farm_report_contents)) },
            confirmButton = { TextButton({
                model.report(reportLabels, locale)
                reportPrompt = false
            }) { Text(stringResource(R.string.farm_report_preview)) } },
            dismissButton = { TextButton({ reportPrompt = false }) { Text(stringResource(R.string.cancel)) } })
    }
}

@Composable
private fun ProfileIdentity(
    profile: CattleProfile, photo: suspend (String) -> ByteArray?, farmName: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
            val id = profile.photoId
            if (id == null) Icon(painterResource(R.drawable.journal), null, Modifier.padding(10.dp))
            else StoredFarmPhoto(id, photo, Modifier.size(48.dp), maxDimension = 160)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(profile.title, style = MaterialTheme.typography.titleMedium)
            if (profile.name.isNotBlank()) Text(stringResource(R.string.cattle_tag_value, profile.tag),
                style = MaterialTheme.typography.bodyMedium)
            farmName?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            profile.birthDate?.let { Text(stringResource(R.string.birth_date_value, it), style = MaterialTheme.typography.bodySmall) }
        }
        trailing?.invoke()
    }
}
