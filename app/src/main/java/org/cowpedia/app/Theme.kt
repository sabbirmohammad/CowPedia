package org.cowpedia.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val daylight = lightColorScheme(
    primary = Color(0xFF155B4D), onPrimary = Color.White,
    primaryContainer = Color(0xFFD0EBDD), onPrimaryContainer = Color(0xFF103D33),
    background = Color(0xFFF7F8F3), surface = Color(0xFFF7F8F3),
    surfaceContainerLow = Color(0xFFF0F3EB), surfaceContainerLowest = Color.White,
    outlineVariant = Color(0xFFCED9CE)
)
private val night = darkColorScheme(
    primary = Color(0xFFA0D6BE), primaryContainer = Color(0xFF224E41),
    onPrimaryContainer = Color(0xFFC6EDDA), background = Color(0xFF111A17),
    surface = Color(0xFF111A17), surfaceContainerLow = Color(0xFF19231E),
    surfaceContainerLowest = Color(0xFF131D18)
)

@Composable
fun CowPediaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) night else daylight, content = content)
}
