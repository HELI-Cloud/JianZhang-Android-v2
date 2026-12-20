package com.jianzhang.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

val LocalTiltEnabled = staticCompositionLocalOf { false }
val LocalJzMotionEnabled = staticCompositionLocalOf { true }

object JzMotion {
    const val recordEnter = 220
    const val recordExit = 170
    const val tab = 165
    const val pressIn = 80
    const val pressOut = 125
    val settle = CubicBezierEasing(0.16f, 1f, 0.30f, 1f)
}

/** Read the animated value in the layer so input doesn't recompose the parent per frame. */
@Composable
fun Modifier.jzPress(interaction: MutableInteractionSource): Modifier {
    if (!LocalJzMotionEnabled.current) return this
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = tween(if (pressed) JzMotion.pressIn else JzMotion.pressOut, easing = JzMotion.settle),
        label = "jz-press",
    )
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
