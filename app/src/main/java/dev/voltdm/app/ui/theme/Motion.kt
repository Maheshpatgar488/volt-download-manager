package dev.voltdm.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween

object MotionTokens {
    const val FastMs = 150
    const val StandardMs = 240
    const val SheetMs = 300

    val StandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    fun <T> standardTween() = tween<T>(durationMillis = StandardMs, easing = StandardEasing)
    fun <T> fastTween() = tween<T>(durationMillis = FastMs, easing = StandardEasing)
}
