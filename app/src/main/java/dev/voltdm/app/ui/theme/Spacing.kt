package dev.voltdm.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Controlled spacing scale strictly derived from VoltDM Design System:
 * 4, 8, 12, 16, 20, 24, 32, 40, 48 dp.
 */
@Immutable
data class VoltSpacing(
    val none: Dp = 0.dp,
    val hairline: Dp = 1.dp,
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val xxxl: Dp = 40.dp,
    val huge: Dp = 48.dp,
    val touchTarget: Dp = 48.dp,
    val iconSm: Dp = 16.dp,
    val iconMd: Dp = 20.dp,
    val iconLg: Dp = 24.dp,
    val badgeBox: Dp = 40.dp,
    val progressThin: Dp = 4.dp,
    val progressMedium: Dp = 8.dp,
    val progressSegment: Dp = 12.dp,
    val chartHeight: Dp = 88.dp,
    val screenGutterCompact: Dp = 20.dp,
    val screenGutterExpanded: Dp = 24.dp,
    val maxModalWidth: Dp = 640.dp
)

val LocalVoltSpacing = staticCompositionLocalOf { VoltSpacing() }
