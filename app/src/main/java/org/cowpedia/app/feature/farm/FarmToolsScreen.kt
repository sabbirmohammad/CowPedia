package org.cowpedia.app.feature.farm

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Date
import kotlinx.coroutines.delay
import org.cowpedia.app.R
import org.cowpedia.app.data.farm.normalizedDialNumber
import org.cowpedia.app.data.farm.nextFarmDay
import org.cowpedia.app.data.farm.validVetPhone
import org.cowpedia.app.ui.InfoPanel
import org.cowpedia.app.ui.Page

@Composable
internal fun FarmTools(model: FarmToolsViewModel) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(R.string.farm_reminders, R.string.farm_vet, R.string.farm_backup).forEachIndexed { index, label ->
            FilterChip(selected = selected == index, onClick = { selected = index },
                label = { Text(stringResource(label)) }, modifier = Modifier.weight(1f))
        }
    }
    // The caller supplies a column so the active pane owns all remaining layout space.
    when (selected) {
        0 -> ReminderList(model)
        1 -> VetContact(model)
        else -> FarmBackup(model)
    }
}

@Composable
private fun ReminderList(model: FarmToolsViewModel) {
    val reminders by model.reminders.collectAsStateWithLifecycle()
    val cattle by model.cattle.collectAsStateWithLifecycle()
    val status by model.status.collectAsStateWithLifecycle()
    val dateFormat = rememberFarmDateFormat()
    val context = LocalContext.current
    val cattleById = cattle.associateBy { it.id }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var enabled by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        model.refreshNotifications()
    }
    val system = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        model.refreshNotifications()
    }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000)
        }
    }
    val tomorrow = remember(now) { nextFarmDay(now) }
    val due = reminders.count { !it.done && it.at < tomorrow && cattleById[it.cattleId]?.archived == false }
    FarmList {
        item {
            Text(stringResource(R.string.reminders_today, due), style = MaterialTheme.typography.titleLarge)
        }
        if (!enabled) item {
            OutlinedButton(onClick = {
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
                    try { system.launch(intent) } catch (_: ActivityNotFoundException) {}
                }
            }) { Text(stringResource(R.string.enable_farm_notifications)) }
        }
        if (reminders.isEmpty()) item { InfoPanel(R.string.reminders_empty, icon = R.drawable.journal) }
        items(reminders, key = { it.id }) { reminder ->
            val profile = cattleById[reminder.cattleId]
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(reminder.note, style = MaterialTheme.typography.titleMedium)
                    profile?.let { Text(it.title, style = MaterialTheme.typography.bodyMedium) }
                    Text(dateFormat.format(Date(reminder.at)), style = MaterialTheme.typography.labelMedium)
                    val state = when {
                        reminder.done -> R.string.reminder_done
                        profile?.archived == true -> R.string.cattle_archived
                        reminder.at <= now -> R.string.reminder_overdue
                        else -> R.string.reminder_upcoming
                    }
                    Text(stringResource(state), color = if (state == R.string.reminder_overdue)
                        MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    if (!reminder.done) OutlinedButton({ model.complete(reminder.id) }, enabled = status != FarmToolStatus.BUSY) {
                        Text(stringResource(R.string.complete_reminder))
                    }
                }
            }
        }
        if (status == FarmToolStatus.FAILED) item { Text(stringResource(R.string.farm_operation_failed)) }
    }
}

@Composable
private fun VetContact(model: FarmToolsViewModel) {
    val saved by model.vet.collectAsStateWithLifecycle()
    val status by model.status.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(saved) {
        if (!editing) {
            name = saved?.name.orEmpty()
            phone = saved?.phone.orEmpty()
        }
    }
    Page {
        Text(stringResource(R.string.farm_vet_contact), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(name, { editing = true; name = it.take(80) }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(stringResource(R.string.cattle_name_optional)) })
        OutlinedTextField(phone, { editing = true; phone = it.take(28) }, Modifier.fillMaxWidth(), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            label = { Text(stringResource(R.string.farm_vet_phone)) })
        Button(onClick = {
            editing = false
            model.saveVet(name, phone)
        }, enabled = status != FarmToolStatus.BUSY && (validVetPhone(phone.trim()) || (phone.isBlank() && saved != null))) {
            Text(stringResource(R.string.save_vet))
        }
        if (saved != null) OutlinedButton(onClick = {
            val number = normalizedDialNumber(saved?.phone.orEmpty())
            try { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))) }
            catch (_: ActivityNotFoundException) { Toast.makeText(context, R.string.farm_operation_failed, Toast.LENGTH_LONG).show() }
        }) { Text(stringResource(R.string.dial_vet)) }
        if (status == FarmToolStatus.FAILED) Text(stringResource(R.string.farm_operation_failed))
    }
}

@Composable
private fun FarmBackup(model: FarmToolsViewModel) {
    val status by model.status.collectAsStateWithLifecycle()
    val preview by model.preview.collectAsStateWithLifecycle()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) model.export(uri)
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.inspect(uri)
    }
    val busy = status == FarmToolStatus.BUSY
    Page {
        InfoPanel(R.string.farm_backup, R.string.farm_backup_contents, R.drawable.journal)
        Button(onClick = { export.launch("CowPedia-backup.json") }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
            Text(stringResource(R.string.export_farm_backup))
        }
        OutlinedButton(onClick = { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
            modifier = Modifier.fillMaxWidth(), enabled = !busy) {
            Text(stringResource(R.string.restore_farm_backup))
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        val message = when (status) {
            FarmToolStatus.BACKUP_SAVED -> R.string.farm_backup_saved
            FarmToolStatus.RESTORED -> R.string.farm_backup_restored
            FarmToolStatus.FAILED -> R.string.farm_backup_failed
            else -> null
        }
        message?.let { Text(stringResource(it)) }
    }
    preview?.let { archive ->
        AlertDialog(onDismissRequest = model::cancelPreview, title = { Text(stringResource(R.string.preview_farm_backup)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.farm_backup_counts, archive.cattle.size, archive.observations.size,
                        archive.events.size, archive.photos.size))
                    Text(stringResource(R.string.farm_backup_replace_warning))
                }
            },
            confirmButton = {
                TextButton(model::restore, enabled = !busy) { Text(stringResource(R.string.replace_farm_data)) }
            },
            dismissButton = {
                TextButton(model::cancelPreview, enabled = !busy) { Text(stringResource(R.string.cancel)) }
            })
    }
}
