package dev.voltdm.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class VoltPalette(
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val borderInput: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val accentText: Color,
    val onAccent: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val isDark: Boolean
)

val DarkVoltPalette = VoltPalette(
    bg = Color(0xFF090B0F),
    surface = Color(0xFF12161E),
    surfaceElevated = Color(0xFF191F2B),
    border = Color(0xFF262F42),
    borderInput = Color(0xFF687693),
    text = Color(0xFFF4F7FB),
    textMuted = Color(0xFF96A3BA),
    accent = Color(0xFF00B4FF),
    accentText = Color(0xFF45CCFF),
    onAccent = Color(0xFF04131F),
    success = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    danger = Color(0xFFF87171),
    isDark = true
)

val LightVoltPalette = VoltPalette(
    bg = Color(0xFFF4F6FA),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEAEEF5),
    border = Color(0xFFD6DCE8),
    borderInput = Color(0xFF6A778E),
    text = Color(0xFF0F141E),
    textMuted = Color(0xFF4E5B70),
    accent = Color(0xFF0088CC),
    accentText = Color(0xFF006CA3),
    onAccent = Color(0xFFFFFFFF),
    success = Color(0xFF0D9468),
    warning = Color(0xFFB45309),
    danger = Color(0xFFDC2626),
    isDark = false
)

val LocalVoltPalette = staticCompositionLocalOf { DarkVoltPalette }

val VoltTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun VoltTheme(
    useLightTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = if (useLightTheme) LightVoltPalette else DarkVoltPalette
    val colorScheme = if (useLightTheme) {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textMuted,
            outline = palette.border,
            error = palette.danger
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textMuted,
            outline = palette.border,
            error = palette.danger
        )
    }

    CompositionLocalProvider(LocalVoltPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VoltTypography,
            content = content
        )
    }
}
