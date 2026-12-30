package dev.voltdm.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ---- Dark Palette (Deep Navy & Electric Blue — VoltDM Design Package) ----
private val DarkBackground = Color(0xFF0B1020)
private val DarkSurfaceLowest = Color(0xFF080C18)
private val DarkSurfaceLow = Color(0xFF0F1627)
private val DarkSurface = Color(0xFF121A2B)
private val DarkSurfaceContainer = Color(0xFF151F33)
private val DarkSurfaceHigh = Color(0xFF1A2538)
private val DarkSurfaceHighest = Color(0xFF223047)

private val DarkPrimary = Color(0xFF6EA8FE)
private val DarkOnPrimary = Color(0xFF061936)
private val DarkPrimaryContainer = Color(0xFF1C3966)
private val DarkOnPrimaryContainer = Color(0xFFDCE9FF)

private val DarkSecondary = Color(0xFF42D6C5)
private val DarkOnSecondary = Color(0xFF032420)
private val DarkSecondaryContainer = Color(0xFF1A2B4C)
private val DarkOnSecondaryContainer = Color(0xFFDCE9FF)

private val DarkOnSurface = Color(0xFFF4F7FB)
private val DarkOnSurfaceVariant = Color(0xFFA8B3C7)
private val DarkOutline = Color(0xFF5C6C87)
private val DarkOutlineVariant = Color(0xFF29364B)

private val DarkSuccess = Color(0xFF36C98F)
private val DarkOnSuccess = Color(0xFF052417)
private val DarkSuccessContainer = Color(0xFF11332A)
private val DarkWarning = Color(0xFFF5B84B)
private val DarkOnWarning = Color(0xFF2B1B00)
private val DarkWarningContainer = Color(0xFF382B13)
private val DarkError = Color(0xFFFF6B75)
private val DarkOnError = Color(0xFF3B070C)
private val DarkErrorContainer = Color(0xFF441A23)
private val DarkOnErrorContainer = Color(0xFFFFDADD)

// ---- Light Palette (Cool Architectural Canvas — VoltDM Design Package) ----
private val LightBackground = Color(0xFFF5F7FB)
private val LightSurfaceLowest = Color(0xFFFFFFFF)
private val LightSurfaceLow = Color(0xFFF9FAFD)
private val LightSurface = Color(0xFFFFFFFF)
private val LightSurfaceContainer = Color(0xFFEEF2F8)
private val LightSurfaceHigh = Color(0xFFE5EBF4)
private val LightSurfaceHighest = Color(0xFFDCE3EE)

private val LightPrimary = Color(0xFF245FC7)
private val LightOnPrimary = Color(0xFFFFFFFF)
private val LightPrimaryContainer = Color(0xFFDCE8FF)
private val LightOnPrimaryContainer = Color(0xFF0D2B63)

private val LightSecondary = Color(0xFF087F78)
private val LightOnSecondary = Color(0xFFFFFFFF)
private val LightSecondaryContainer = Color(0xFFE3ECFC)
private val LightOnSecondaryContainer = Color(0xFF0D2B63)

private val LightOnSurface = Color(0xFF172033)
private val LightOnSurfaceVariant = Color(0xFF58657A)
private val LightOutline = Color(0xFF68768E)
private val LightOutlineVariant = Color(0xFFE1E6EF)

private val LightSuccess = Color(0xFF16865B)
private val LightOnSuccess = Color(0xFFFFFFFF)
private val LightSuccessContainer = Color(0xFFD3F3E4)
private val LightWarning = Color(0xFF9B6500)
private val LightOnWarning = Color(0xFFFFFFFF)
private val LightWarningContainer = Color(0xFFFCECC9)
private val LightError = Color(0xFFC73543)
private val LightOnError = Color(0xFFFFFFFF)
private val LightErrorContainer = Color(0xFFFCE1E4)
private val LightOnErrorContainer = Color(0xFF590C15)

val DarkVoltColorScheme: ColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkSuccess,
    onTertiary = DarkOnSuccess,
    tertiaryContainer = DarkSuccessContainer,
    onTertiaryContainer = DarkOnSurface,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceLowest,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer
)

val LightVoltColorScheme: ColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightSuccess,
    onTertiary = LightOnSuccess,
    tertiaryContainer = LightSuccessContainer,
    onTertiaryContainer = LightOnSurface,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceLowest,
    surfaceContainerLow = LightSurfaceLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer
)

@Immutable
data class VoltSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val danger: Color,
    val onDanger: Color,
    val dangerContainer: Color,
    val isDark: Boolean
)

val DarkSemanticColors = VoltSemanticColors(
    success = DarkSuccess,
    onSuccess = DarkOnSuccess,
    successContainer = DarkSuccessContainer,
    warning = DarkWarning,
    onWarning = DarkOnWarning,
    warningContainer = DarkWarningContainer,
    danger = DarkError,
    onDanger = DarkOnError,
    dangerContainer = DarkErrorContainer,
    isDark = true
)

val LightSemanticColors = VoltSemanticColors(
    success = LightSuccess,
    onSuccess = LightOnSuccess,
    successContainer = LightSuccessContainer,
    warning = LightWarning,
    onWarning = LightOnWarning,
    warningContainer = LightWarningContainer,
    danger = LightError,
    onDanger = LightOnError,
    dangerContainer = LightErrorContainer,
    isDark = false
)

val LocalVoltSemanticColors = staticCompositionLocalOf { DarkSemanticColors }
