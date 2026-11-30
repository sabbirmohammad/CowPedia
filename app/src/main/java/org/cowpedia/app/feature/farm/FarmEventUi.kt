package org.cowpedia.app.feature.farm

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Calendar
import java.util.Date
import java.util.Locale
import org.cowpedia.app.R
import org.cowpedia.app.data.farm.FarmEventKind
import org.cowpedia.app.data.farm.farmAmount
import org.cowpedia.app.data.farm.validFarmEvent

internal fun FarmEventKind.label() = when (this) {
    FarmEventKind.MILK -> R.string.farm_milk
    FarmEventKind.WEIGHT -> R.string.farm_weight
    FarmEventKind.BREEDING -> R.string.farm_breeding
    FarmEventKind.CALVING -> R.string.farm_calving
    FarmEventKind.REMINDER -> R.string.add_farm_reminder
}

@Composable
internal fun FarmEventDialog(model: CattleViewModel, kind: FarmEventKind) {
    val context = LocalContext.current
    val status by model.status.collectAsStateWithLifecycle()
    val saving = status == CattleWrite.SAVING
    val reminder = kind == FarmEventKind.REMINDER
    val numeric = kind == FarmEventKind.MILK || kind == FarmEventKind.WEIGHT
    var amount by rememberSaveable(kind) { mutableStateOf("") }
    var note by rememberSaveable(kind) { mutableStateOf("") }
    var at by rememberSaveable(kind) { mutableLongStateOf(System.currentTimeMillis() + if (reminder) 3_600_000 else 0) }
    val dateFormat = rememberFarmDateFormat()
    val number = if (numeric) farmAmount(amount) else null
    val valid = validFarmEvent(kind, number, note) && (!reminder || at > System.currentTimeMillis())
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        model.notificationsChanged()
    }
    AlertDialog(
        onDismissRequest = model::dismissEvent,
        title = { Text(stringResource(kind.label())) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(dateFormat.format(Date(at)), style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = {
                    val calendar = Calendar.getInstance().apply { timeInMillis = at }
                    DatePickerDialog(context, { _, year, month, day ->
                        calendar.set(year, month, day)
                        at = calendar.timeInMillis
                    }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
                }, enabled = !saving) { Text(stringResource(R.string.choose_farm_date)) }
                if (reminder) OutlinedButton(onClick = {
                    val calendar = Calendar.getInstance().apply { timeInMillis = at }
                    TimePickerDialog(context, { _, hours, minutes ->
                        calendar.set(Calendar.HOUR_OF_DAY, hours)
                        calendar.set(Calendar.MINUTE, minutes)
                        calendar.set(Calendar.SECOND, 0)
                        at = calendar.timeInMillis
                    }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE),
                        android.text.format.DateFormat.is24HourFormat(context)).show()
                }, enabled = !saving) { Text(stringResource(R.string.choose_farm_time)) }
                if (numeric) OutlinedTextField(amount, { amount = it.take(18) }, Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text(stringResource(if (kind == FarmEventKind.MILK) R.string.farm_litres else R.string.farm_kg)) },
                    singleLine = true, enabled = !saving)
                OutlinedTextField(note, { note = it.take(1000) }, Modifier.fillMaxWidth(), minLines = 2, maxLines = 5,
                    enabled = !saving, label = { Text(stringResource(if (reminder) R.string.reminder_task_name else R.string.event_note)) })
                if (reminder && at <= System.currentTimeMillis()) Text(stringResource(R.string.choose_future_time))
                if (status == CattleWrite.FAILED) Text(stringResource(R.string.error), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                model.saveEvent(kind, at, number, note)
                if (reminder && Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }, enabled = valid && !saving) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(model::dismissEvent, enabled = !saving) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
internal fun BirthDateButton(value: String, change: (String) -> Unit, enabled: Boolean) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            val default = Calendar.getInstance()
            val parts = value.split('-').mapNotNull(String::toIntOrNull)
            if (parts.size == 3) default.set(parts[0], parts[1] - 1, parts[2])
            DatePickerDialog(context, { _, year, month, day ->
                change(String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, day))
            }, default.get(Calendar.YEAR), default.get(Calendar.MONTH), default.get(Calendar.DAY_OF_MONTH)).apply {
                datePicker.maxDate = System.currentTimeMillis()
            }.show()
        }, enabled = enabled) { Text(if (value.isBlank()) stringResource(R.string.birth_date) else value) }
        if (value.isNotBlank()) TextButton({ change("") }, enabled = enabled) { Text(stringResource(R.string.clear_farm_date)) }
    }
}
