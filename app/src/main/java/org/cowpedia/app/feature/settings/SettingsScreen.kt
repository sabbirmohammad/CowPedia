package org.cowpedia.app.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.cowpedia.app.R
import org.cowpedia.app.data.settings.Appearance
import org.cowpedia.app.ui.*

@Composable
internal fun Settings(appearance: Appearance, changeAppearance: (Appearance) -> Unit, changeLanguage: (String) -> Unit) {
    val language = LocalConfiguration.current.locales[0].language
    Page {
        Text(stringResource(R.string.lang), style = MaterialTheme.typography.titleLarge)
        listOf("bn" to R.string.bengali, "en" to R.string.english).forEach { (tag, label) ->
            val active = if (tag == "bn") language == "bn" else language != "bn"
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (active) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Row(Modifier.fillMaxWidth().selectable(active, role = Role.RadioButton,
                    onClick = { if (!active) changeLanguage(tag) }).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(active, null)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        Text(stringResource(R.string.appearance), style = MaterialTheme.typography.titleLarge)
        listOf(
            Appearance.SYSTEM to R.string.theme_system,
            Appearance.LIGHT to R.string.theme_light,
            Appearance.DARK to R.string.theme_dark
        )
            .forEach { (mode, label) ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (mode == appearance) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Row(
                        Modifier.fillMaxWidth().selectable(mode == appearance, role = Role.RadioButton,
                            onClick = { changeAppearance(mode) }).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(mode == appearance, null)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        InfoPanel(R.string.local, R.string.localdesc, R.drawable.journal)
    }
}
