package org.cowpedia.app.feature.triage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.cowpedia.app.R

internal enum class HandoffPrompt(val label: Int) {
    ONSET(R.string.suggest_onset),
    EATING(R.string.suggest_eating),
    MOVEMENT(R.string.suggest_movement),
    BEHAVIOR(R.string.suggest_behavior)
}

internal fun handoffSuggestions(categories: Set<String>): List<HandoffPrompt> = buildList {
    if ("timing" !in categories) add(HandoffPrompt.ONSET)
    if ("eating" in categories) add(HandoffPrompt.EATING)
    if ("movement" in categories) add(HandoffPrompt.MOVEMENT)
    if ("behavior" in categories) add(HandoffPrompt.BEHAVIOR)
}

@Composable
internal fun HandoffSuggestions(categories: Set<String>, openReading: (Int) -> Unit) {
    val prompts = handoffSuggestions(categories)
    if (prompts.isEmpty()) return
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.smart_suggestions), style = MaterialTheme.typography.titleMedium)
            prompts.forEach { Text("• " + stringResource(it.label), style = MaterialTheme.typography.bodyMedium) }
            val chapters = androidx.compose.ui.res.stringArrayResource(R.array.lesson_chapters)
            val reading = listOf("eating" to 7, "movement" to 16, "behavior" to 18)
                .filter { (category, _) -> category in categories }
            if (reading.isNotEmpty()) Text(stringResource(R.string.related_study))
            reading.forEach { (_, chapter) ->
                androidx.compose.material3.OutlinedButton({ openReading(chapter) }) { Text(chapters[chapter - 1]) }
            }
        }
    }
}
