package org.cowpedia.app.ui


import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val daylight = lightColorScheme(
    primary = Color(0xFF205943), onPrimary = Color.White,
    primaryContainer = Color(0xFFDFEEE0), onPrimaryContainer = Color(0xFF204D37),
    secondaryContainer = Color(0xFFE1EBD5), onSecondaryContainer = Color(0xFF233921),
    tertiaryContainer = Color(0xFFF6E8CD), onTertiaryContainer = Color(0xFF59431D),
    background = Color(0xFFF7F8F3), surface = Color(0xFFF7F8F3),
    onSurface = Color(0xFF18281C), onSurfaceVariant = Color(0xFF4D5D50),
    surfaceContainer = Color(0xFFEAEFE6), surfaceContainerLow = Color(0xFFF0F3EB),
    surfaceContainerLowest = Color(0xFFFFFFFF), outlineVariant = Color(0xFFD7E1D6)
)
private val night = darkColorScheme(
    primary = Color(0xFFA9D8B9), onPrimary = Color(0xFF142D1F),
    primaryContainer = Color(0xFF264B36), onPrimaryContainer = Color(0xFFD3EFD8),
    secondaryContainer = Color(0xFF34452F), onSecondaryContainer = Color(0xFFDEEBD5),
    tertiaryContainer = Color(0xFF524222), onTertiaryContainer = Color(0xFFF3DFBB),
    background = Color(0xFF141D17), surface = Color(0xFF141D17),
    onSurface = Color(0xFFE4EBE2), onSurfaceVariant = Color(0xFFBFCCBD),
    surfaceContainer = Color(0xFF253128), surfaceContainerLow = Color(0xFF1C291F),
    surfaceContainerLowest = Color(0xFF1B271E), outlineVariant = Color(0xFF38493B)
)
private val defaults = Typography()
private val typography = defaults.copy(
    headlineMedium = defaults.headlineMedium.copy(fontSize = 31.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold),
    headlineSmall = defaults.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = defaults.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = defaults.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    bodySmall = defaults.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp)
)

internal fun cowPediaColors(dark: Boolean) = if (dark) night else daylight

@Composable
fun CowPediaTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = cowPediaColors(dark),
        typography = typography,
        content = content
    )
}
