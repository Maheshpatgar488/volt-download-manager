package dev.voltdm.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

val MaterialTheme.voltSpacing: VoltSpacing
    @Composable
    @ReadOnlyComposable
    get() = LocalVoltSpacing.current

val MaterialTheme.voltSemantics: VoltSemanticColors
    @Composable
    @ReadOnlyComposable
    get() = LocalVoltSemanticColors.current

@Composable
fun VoltTheme(
    useLightTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (useLightTheme) LightVoltColorScheme else DarkVoltColorScheme
    val semantics = if (useLightTheme) LightSemanticColors else DarkSemanticColors
    val spacing = VoltSpacing()

    CompositionLocalProvider(
        LocalVoltSemanticColors provides semantics,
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
