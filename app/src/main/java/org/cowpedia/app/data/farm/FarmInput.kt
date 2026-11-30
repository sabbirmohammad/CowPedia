package org.cowpedia.app.data.farm

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Calendar

internal fun validFarmDate(value: String): Boolean =
    value.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")) &&
        runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(value) }
            .getOrNull() != null

internal fun farmAmount(value: String): Double? = value.trim().map { char ->
    if (char == ',' || char == '٫') '.' else char.digitToIntOrNull()?.digitToChar() ?: char
}.joinToString("").toDoubleOrNull()

internal fun validFarmEvent(kind: FarmEventKind, amount: Double?, note: String): Boolean =
    note.length <= RecordRules.noteLimit && when (kind) {
        FarmEventKind.MILK, FarmEventKind.WEIGHT -> amount != null && amount > 0 && amount <= 100_000
        FarmEventKind.REMINDER -> amount == null && note.isNotBlank()
        FarmEventKind.BREEDING, FarmEventKind.CALVING -> amount == null
    }

internal fun validVetPhone(value: String): Boolean =
    value.matches(Regex("[+＋]?[0-9০-৯ ()-]{5,27}")) && value.count { it.isDigit() } >= 5

internal fun normalizedDialNumber(value: String) = value.mapNotNull {
    if (it == '+' || it == '＋') '+' else it.digitToIntOrNull()?.digitToChar()
}.joinToString("")

internal fun nextFarmDay(now: Long): Long = Calendar.getInstance().apply {
    timeInMillis = now
    add(Calendar.DATE, 1)
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis
