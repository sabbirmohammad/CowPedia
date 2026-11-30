package org.cowpedia.app.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.cowpedia.app.R
import org.cowpedia.app.ui.*

@Composable
fun Library(diseases: Boolean) {
    val entries = if (diseases) listOf(R.string.resp, R.string.digest) else listOf(R.string.oral, R.string.topical)
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val icon = if (diseases) R.drawable.book else R.drawable.capsule
    BackHandler(selected != 0) { selected = 0 }
    if (selected != 0) {
        val overview = when (selected) {
            R.string.resp -> R.string.resp_overview
            R.string.digest -> R.string.digest_overview
            R.string.oral -> R.string.oral_overview
            else -> R.string.topical_overview
        }
        Page {
            Text(stringResource(R.string.profile), color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge)
            Text(stringResource(selected), style = MaterialTheme.typography.headlineMedium)
            InfoPanel(R.string.overview, overview, icon)
            InfoPanel(R.string.review, R.string.pending, R.drawable.journal)
            OutlinedButton(onClick = { selected = 0 }) { Text(stringResource(R.string.close)) }
        }
        return
    }
    Page {
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            shape = RoundedCornerShape(18.dp),
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                    Icon(Icons.Default.Clear, stringResource(R.string.clear_search))
                }
            },
            label = { Text(stringResource(R.string.search)) }
        )
        InfoPanel(R.string.sample, R.string.sampledesc, R.drawable.book)
        val matches = entries.map { it to stringResource(it) }.filter { it.second.contains(query.trim(), ignoreCase = true) }
        if (matches.isEmpty()) InfoPanel(R.string.nomatch, icon = R.drawable.book)
        matches.forEach { (id, _) ->
            ActionCard(id, R.string.profile, if (diseases) R.drawable.book else R.drawable.capsule) { selected = id }
        }
    }

}
