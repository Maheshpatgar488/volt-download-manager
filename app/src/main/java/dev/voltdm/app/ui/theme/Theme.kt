package dev.voltdm.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

val MaterialTheme.voltSpacing: VoltSpacing
    @Composable
    @ReadOnlyComposable
    get() = LocalVoltSpacing.current

val MaterialTheme.voltTokens: VoltThemeTokens
    @Composable
    @ReadOnlyComposable
    get() = LocalVoltTokens.current

val MaterialTheme.voltSemantics: VoltSemanticColors
    @Composable
    @ReadOnlyComposable
    get() = LocalVoltTokens.current

@Composable
fun VoltTheme(
    useLightTheme: Boolean = false,
    themeMode: VoltThemeMode? = null,
    accentOption: VoltAccentOption = VoltAccentOption.SIGNAL_ORANGE,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        VoltThemeMode.SYSTEM -> isSystemInDarkTheme()
        VoltThemeMode.LIGHT -> false
        VoltThemeMode.DARK -> true
        null -> !useLightTheme
    }
    val tokens = voltTokensFor(isDark = isDark, accentOption = accentOption)
    val colorScheme = voltColorSchemeFor(isDark = isDark, accentOption = accentOption)
    val spacing = VoltSpacing()

    CompositionLocalProvider(
        LocalVoltTokens provides tokens,
        LocalVoltSpacing provides spacing
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VoltTypography,
            shapes = VoltShapes,
            content = content
        )
    }
}
