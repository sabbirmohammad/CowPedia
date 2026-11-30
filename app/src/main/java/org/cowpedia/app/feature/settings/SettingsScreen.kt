package org.cowpedia.app.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.cowpedia.app.BuildConfig
import org.cowpedia.app.R
import org.cowpedia.app.data.settings.Appearance
import org.cowpedia.app.ui.Page
import org.cowpedia.app.ui.cowPediaColors

private val languages = listOf(null to R.string.language_from_device, "bn" to R.string.bengali, "en" to R.string.english)
private val appearances = listOf(
    Appearance.SYSTEM to R.string.theme_system,
    Appearance.LIGHT to R.string.theme_light,
    Appearance.DARK to R.string.theme_dark
)

@Composable
internal fun Settings(
    updates: UpdateCheckViewModel,
    appearance: Appearance,
    language: String?,
    changeAppearance: (Appearance) -> Unit,
    changeLanguage: (String?) -> Unit
) {
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    var linkFailed by rememberSaveable { mutableStateOf(false) }
    val links = LocalUriHandler.current
    val updateState by updates.state.collectAsStateWithLifecycle()
    val checking = updateState == UpdateCheckState.Checking

    Page {
        SettingsSection(R.string.lang, selectable = true) {
            languages.forEachIndexed { index, (tag, label) ->
                if (index > 0) SettingDivider()
                SettingOption(label, selected = language == tag) { changeLanguage(tag) }
            }
        }

        SettingsSection(R.string.appearance, selectable = true) {
            appearances.forEachIndexed { index, (mode, label) ->
                if (index > 0) SettingDivider()
                SettingOption(label, selected = mode == appearance, preview = { ThemePreview(mode) }) {
                    changeAppearance(mode)
                }
            }
        }

        SettingsSection(R.string.settings_app_section) {
            SettingsLink(
                R.string.settings_check_update,
                stringResource(R.string.settings_app_version, BuildConfig.VERSION_NAME),
                R.drawable.pulse,
                enabled = !checking
            ) { updates.check() }
            if (checking) LinearProgressIndicator(Modifier.fillMaxWidth())
            (updateState as? UpdateCheckState.Ready)?.release?.let { release ->
                Text(
                    stringResource(if (release.newer) R.string.settings_update_new else R.string.settings_update_current,
                        release.published),
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (updateState == UpdateCheckState.Failed) Text(stringResource(R.string.settings_update_failed),
                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            SettingDivider()
            SettingsLink(
                R.string.settings_data_privacy,
                stringResource(R.string.settings_data_summary),
                R.drawable.journal
            ) { showPrivacy = true }
            SettingDivider()
            SettingsLink(
                R.string.settings_release_history,
                stringResource(R.string.settings_release_summary),
                R.drawable.book
            ) {
                try {
                    links.openUri("https://github.com/sabbirmohammad/CowPedia/releases")
                    linkFailed = false
                } catch (_: IllegalArgumentException) {
                    linkFailed = true
                }
            }
        }
        if (linkFailed) Text(
            stringResource(R.string.settings_open_failed), color = MaterialTheme.colorScheme.error
        )
    }

    if (showPrivacy) AlertDialog(
        onDismissRequest = { showPrivacy = false },
        title = { Text(stringResource(R.string.settings_data_privacy)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                PrivacyDetail(R.string.local, R.string.localdesc)
                PrivacyDetail(R.string.settings_optional_gemini, R.string.settings_gemini_explanation)
            }
        },
        confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text(stringResource(R.string.close)) } }
    )
}

@Composable
private fun SettingsSection(title: Int, selectable: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), Modifier.padding(horizontal = 2.dp), style = MaterialTheme.typography.titleLarge)
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(if (selectable) Modifier.selectableGroup() else Modifier, content = content)
        }
    }
}

@Composable
private fun SettingOption(
    title: Int,
    selected: Boolean,
    preview: (@Composable () -> Unit)? = null,
    onSelect: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .background(if (selected) colors.primaryContainer else colors.surfaceContainerLowest)
            .selectable(selected = selected, onClick = { if (!selected) onSelect() }, role = Role.RadioButton)
            .heightIn(min = 52.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        preview?.invoke()
        Text(
            stringResource(title),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) colors.onPrimaryContainer else colors.onSurface
        )
        RadioButton(selected, onClick = null)
    }
}

@Composable
private fun ThemePreview(mode: Appearance) {
    Surface(
        modifier = Modifier.size(width = 46.dp, height = 30.dp),
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row {
            if (mode != Appearance.DARK) ThemeSwatch(false, Modifier.weight(1f))
            if (mode != Appearance.LIGHT) ThemeSwatch(true, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ThemeSwatch(dark: Boolean, modifier: Modifier) {
    val colors = cowPediaColors(dark)
    Column(
        modifier.fillMaxHeight().background(colors.background).padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Spacer(Modifier.width(10.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(colors.primary))
        Spacer(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(2.dp)).background(colors.primaryContainer))
        Spacer(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(colors.surfaceContainer))
    }
}

@Composable
private fun SettingsLink(title: Int, summary: String, icon: Int, enabled: Boolean = true, onClick: () -> Unit) {
    Surface(onClick = onClick, enabled = enabled, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Icon(painterResource(icon), null, Modifier.padding(8.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun PrivacyDetail(title: Int, message: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(message))
    }
}
