package id.tukangkilat.app.ui.components

import android.animation.ValueAnimator
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Duration tokens. Keep motion short: feedback under 200ms, screens around 300ms. */
object TKMotionDurations {
    const val Short = 160
    const val Medium = 220
    const val Long = 320
    const val Screen = 300
}

/** Material 3 emphasis curves: entrances decelerate, exits accelerate. */
object TKMotionEasing {
    val Emphasized = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val Accelerate = CubicBezierEasing(0.3f, 0f, 1f, 1f)
}

/** Shared springs so every surface settles with the same physics. */
object TKMotionSprings {
    val Press: AnimationSpec<Float> = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.85f)
    val Enter: AnimationSpec<Float> = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 1f)
    val Pop: AnimationSpec<Float> = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.7f)
}

/** True when the user asked the system to remove animations. */
@Composable
fun rememberReduceMotion(): Boolean = remember { !ValueAnimator.areAnimatorsEnabled() }

/** Duration that collapses to zero when the user reduced motion. */
@Composable
fun rememberMotionDuration(baseMillis: Int): Int {
    val reduce = rememberReduceMotion()
    return if (reduce) 0 else baseMillis
}

/** Light tactile tick for primary actions (tap, toggle, star). No-op on desktop tests. */
@Composable
fun rememberTkHaptics(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    return remember(haptics) {
        { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }
}

/** Small tactile press feedback. Transform only, no layout pass. */
fun Modifier.tkPressScale(
    source: MutableInteractionSource,
    pressedScale: Float = 0.97f
): Modifier = composed {
    val reduce = rememberReduceMotion()
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduce) pressedScale else 1f,
        animationSpec = TKMotionSprings.Press,
        label = "pressScale"
    )
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Screen entrance: fade plus a small upward settle. */
fun Modifier.tkScreenEnter(): Modifier = composed {
    val reduce = rememberReduceMotion()
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val progress by animateFloatAsState(
        targetValue = if (visible || reduce) 1f else 0f,
        animationSpec = TKMotionSprings.Enter,
        label = "screenEnter"
    )
    val offsetPx = with(LocalDensity.current) { 18.dp.toPx() }
    graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * offsetPx
    }
}

/**
 * One item of a staggered entrance (login blocks, service cards).
 * Delay is capped so a long list never feels slow; reduce-motion shows items instantly.
 * Pass animate = false for items that already entered once (recycled lazy rows) so
 * scrolling back does not replay the entrance. The flag is captured on first composition.
 */
fun Modifier.tkStaggeredEnter(index: Int, animate: Boolean = true): Modifier = composed {
    val reduce = rememberReduceMotion()
    val shouldAnimate = remember { animate }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(index) {
        if (shouldAnimate && !reduce) delay((index.coerceIn(0, 8) * 35).toLong())
        visible = true
    }
    val progress by animateFloatAsState(
        targetValue = if (visible || reduce || !shouldAnimate) 1f else 0f,
        animationSpec = TKMotionSprings.Enter,
        label = "staggeredEnter"
    )
    val offsetPx = with(LocalDensity.current) { 16.dp.toPx() }
    graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * offsetPx
        val scale = 0.98f + 0.02f * progress
        scaleX = scale
        scaleY = scale
    }
}

/** Playful pop for success marks and state icons on mount: slight overshoot, then settle. */
fun Modifier.tkPopIn(): Modifier = composed {
    val reduce = rememberReduceMotion()
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val progress by animateFloatAsState(
        targetValue = if (visible || reduce) 1f else 0f,
        animationSpec = TKMotionSprings.Pop,
        label = "popIn"
    )
    graphicsLayer {
        alpha = progress.coerceIn(0f, 1f)
        val scale = 0.7f + 0.3f * progress
        scaleX = scale
        scaleY = scale
    }
}

