package dev.voltdm.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class VoltAccentOption(val label: String) {
    SIGNAL_ORANGE("Signal Orange"),
    PRECISION_COBALT("Precision Cobalt")
}

enum class VoltThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

/**
 * Swiss Precision Graphite Design Tokens (Step 2 Specification)
 * Strict anti-slop rules:
 * - Zero gradients, zero forbidden Indigo/Violet/Purple hues, no #000000 or full-screen #FFFFFF canvas.
 */
@Immutable
data class VoltThemeTokens(
    val bgCanvas: Color,
    val bgSurface: Color,
    val bgElevated: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accentPrimary: Color,
    val accentOnPrimary: Color,
    val statusDownloading: Color,
    val statusDownloadingTrack: Color,
    val statusComplete: Color,
    val statusPaused: Color,
    val statusError: Color,
    val statusWarning: Color,
    val isDark: Boolean,
    val accentOption: VoltAccentOption
) {
    // Backwards-compatible aliases used across existing audit screens
    val success: Color get() = statusComplete
    val warning: Color get() = statusWarning
    val danger: Color get() = statusError
    val successContainer: Color get() = if (isDark) Color(0xFF14291E) else Color(0xFFDCFCE7)
    val warningContainer: Color get() = if (isDark) Color(0xFF2B2110) else Color(0xFFFEF3C7)
    val dangerContainer: Color get() = if (isDark) Color(0xFF2C1618) else Color(0xFFFEE2E2)
}

typealias VoltSemanticColors = VoltThemeTokens

// ---- 2.1 Neutral Surface & Text Tokens ----
private val LightBgCanvas = Color(0xFFF3F4F6)
private val DarkBgCanvas = Color(0xFF111315)

private val LightBgSurface = Color(0xFFFFFFFF)
private val DarkBgSurface = Color(0xFF191C20)

private val LightBgElevated = Color(0xFFE9ECEF)
private val DarkBgElevated = Color(0xFF22262C)

private val LightBorderSubtle = Color(0xFFE2E5E9)
private val DarkBorderSubtle = Color(0xFF2A2F37)

private val LightTextPrimary = Color(0xFF111827)
private val DarkTextPrimary = Color(0xFFF3F4F6)

private val LightTextSecondary = Color(0xFF4B5563)
private val DarkTextSecondary = Color(0xFF9CA3AF)

private val LightTextTertiary = Color(0xFF6B7280)
private val DarkTextTertiary = Color(0xFF64748B)

// ---- 2.2 Brand Accent & Functional Transfer Tokens ----
private val LightAccentOrange = Color(0xFFE85D04)
private val DarkAccentOrange = Color(0xFFF97316)

private val LightAccentCobalt = Color(0xFF0057FF)
private val DarkAccentCobalt = Color(0xFF3B82F6)

private val AccentOnPrimaryWhite = Color(0xFFFFFFFF)

private val LightStatusDownloading = Color(0xFF0057FF)
private val DarkStatusDownloading = Color(0xFF3B82F6)

private val LightStatusDownloadingTrack = Color(0xFFDBEAFE)
private val DarkStatusDownloadingTrack = Color(0xFF1E293B)

private val LightStatusComplete = Color(0xFF15803D)
private val DarkStatusComplete = Color(0xFF22C55E)

private val LightStatusPaused = Color(0xFF6B7280)
private val DarkStatusPaused = Color(0xFF64748B)

private val LightStatusError = Color(0xFFDC2626)
private val DarkStatusError = Color(0xFFEF4444)

private val LightStatusWarning = Color(0xFFB45309)
private val DarkStatusWarning = Color(0xFFF59E0B)

fun voltTokensFor(isDark: Boolean, accentOption: VoltAccentOption = VoltAccentOption.SIGNAL_ORANGE): VoltThemeTokens {
    val accentPrimary = when (accentOption) {
        VoltAccentOption.SIGNAL_ORANGE -> if (isDark) DarkAccentOrange else LightAccentOrange
        VoltAccentOption.PRECISION_COBALT -> if (isDark) DarkAccentCobalt else LightAccentCobalt
    }
    return if (isDark) {
        VoltThemeTokens(
            bgCanvas = DarkBgCanvas,
            bgSurface = DarkBgSurface,
            bgElevated = DarkBgElevated,
            borderSubtle = DarkBorderSubtle,
            textPrimary = DarkTextPrimary,
            textSecondary = DarkTextSecondary,
            textTertiary = DarkTextTertiary,
            accentPrimary = accentPrimary,
            accentOnPrimary = AccentOnPrimaryWhite,
            statusDownloading = DarkStatusDownloading,
            statusDownloadingTrack = DarkStatusDownloadingTrack,
            statusComplete = DarkStatusComplete,
            statusPaused = DarkStatusPaused,
            statusError = DarkStatusError,
            statusWarning = DarkStatusWarning,
            isDark = true,
            accentOption = accentOption
        )
    } else {
        VoltThemeTokens(
            bgCanvas = LightBgCanvas,
            bgSurface = LightBgSurface,
            bgElevated = LightBgElevated,
            borderSubtle = LightBorderSubtle,
            textPrimary = LightTextPrimary,
            textSecondary = LightTextSecondary,
            textTertiary = LightTextTertiary,
            accentPrimary = accentPrimary,
            accentOnPrimary = AccentOnPrimaryWhite,
            statusDownloading = LightStatusDownloading,
            statusDownloadingTrack = LightStatusDownloadingTrack,
            statusComplete = LightStatusComplete,
            statusPaused = LightStatusPaused,
            statusError = LightStatusError,
            statusWarning = LightStatusWarning,
            isDark = false,
            accentOption = accentOption
        )
    }
}

fun voltColorSchemeFor(isDark: Boolean, accentOption: VoltAccentOption = VoltAccentOption.SIGNAL_ORANGE): ColorScheme {
    val t = voltTokensFor(isDark = isDark, accentOption = accentOption)
    val accentContainer = when (accentOption) {
        VoltAccentOption.SIGNAL_ORANGE -> if (isDark) Color(0xFF331C0E) else Color(0xFFFFEDD5)
        VoltAccentOption.PRECISION_COBALT -> if (isDark) Color(0xFF17253D) else Color(0xFFDBEAFE)
    }
    val onAccentContainer = when (accentOption) {
        VoltAccentOption.SIGNAL_ORANGE -> if (isDark) Color(0xFFFED7AA) else Color(0xFF7C2D12)
        VoltAccentOption.PRECISION_COBALT -> if (isDark) Color(0xFFDBEAFE) else Color(0xFF1E3A8A)
    }
    return if (isDark) {
        darkColorScheme(
            primary = t.accentPrimary,
            onPrimary = t.accentOnPrimary,
            primaryContainer = accentContainer,
            onPrimaryContainer = onAccentContainer,
            secondary = t.statusDownloading,
            onSecondary = t.accentOnPrimary,
            secondaryContainer = t.bgElevated,
            onSecondaryContainer = t.textPrimary,
            tertiary = t.statusComplete,
            onTertiary = t.accentOnPrimary,
            tertiaryContainer = t.successContainer,
            onTertiaryContainer = t.textPrimary,
            background = t.bgCanvas,
            onBackground = t.textPrimary,
            surface = t.bgSurface,
            onSurface = t.textPrimary,
            surfaceVariant = t.bgElevated,
            onSurfaceVariant = t.textSecondary,
            surfaceContainerLowest = t.bgSurface,
            surfaceContainerLow = t.bgCanvas,
            surfaceContainer = t.bgSurface,
            surfaceContainerHigh = t.bgElevated,
            surfaceContainerHighest = t.borderSubtle,
            outline = t.textTertiary,
            outlineVariant = t.borderSubtle,
            error = t.statusError,
            onError = t.accentOnPrimary,
            errorContainer = t.dangerContainer,
            onErrorContainer = Color(0xFFFEE2E2)
        )
    } else {
        lightColorScheme(
            primary = t.accentPrimary,
            onPrimary = t.accentOnPrimary,
            primaryContainer = accentContainer,
            onPrimaryContainer = onAccentContainer,
            secondary = t.statusDownloading,
            onSecondary = t.accentOnPrimary,
            secondaryContainer = t.bgElevated,
            onSecondaryContainer = t.textPrimary,
            tertiary = t.statusComplete,
            onTertiary = t.accentOnPrimary,
            tertiaryContainer = t.successContainer,
            onTertiaryContainer = t.textPrimary,
            background = t.bgCanvas,
            onBackground = t.textPrimary,
            surface = t.bgSurface,
            onSurface = t.textPrimary,
            surfaceVariant = t.bgElevated,
            onSurfaceVariant = t.textSecondary,
            surfaceContainerLowest = t.bgSurface,
            surfaceContainerLow = t.bgCanvas,
            surfaceContainer = t.bgSurface,
            surfaceContainerHigh = t.bgElevated,
            surfaceContainerHighest = t.borderSubtle,
            outline = t.textTertiary,
            outlineVariant = t.borderSubtle,
            error = t.statusError,
            onError = t.accentOnPrimary,
            errorContainer = t.dangerContainer,
            onErrorContainer = Color(0xFF7F1D1D)
        )
    }
}

val DarkVoltColorScheme: ColorScheme = voltColorSchemeFor(isDark = true, VoltAccentOption.SIGNAL_ORANGE)
val LightVoltColorScheme: ColorScheme = voltColorSchemeFor(isDark = false, VoltAccentOption.SIGNAL_ORANGE)
val DarkSemanticColors: VoltThemeTokens = voltTokensFor(isDark = true, VoltAccentOption.SIGNAL_ORANGE)
val LightSemanticColors: VoltThemeTokens = voltTokensFor(isDark = false, VoltAccentOption.SIGNAL_ORANGE)

val LocalVoltTokens = staticCompositionLocalOf { DarkSemanticColors }
val LocalVoltSemanticColors = LocalVoltTokens
