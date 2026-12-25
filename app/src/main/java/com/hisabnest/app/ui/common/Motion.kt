package com.hisabnest.app.ui.common

import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateValueAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset

/**
 * Shared motion language: one set of durations, curves and
 * springs for the whole app, so every screen moves the same
 * way. The feel is "fast start, soft landing": entering
 * things decelerate hard at the end (most of the distance is
 * covered in the first frames, so the tap reads as instant),
 * leaving things accelerate away, and springs are stiff with
 * damping close to 1 so they settle without overshoot jank.
 * Everything here animates transform/alpha only (graphicsLayer
 * or the transition layer), never layout, so it holds 60/120fps
 * and never recomposes content per frame.
 */
object Motion {
    // Durations (ms): smooth, never sluggish. Front-loaded
    // easing makes these read shorter than the raw number.
    const val Fast = 180
    const val Standard = 240
    const val Emphasis = 320

    /**
     * Material 3 emphasized curves. [Decelerate] for anything
     * entering or settling, [Accelerate] for anything leaving,
     * [StandardEasing] for moves that stay on screen.
     */
    val Decelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val Accelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val StandardEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /**
     * Press feedback springs. Pressing in is critically damped
     * and very stiff: the shrink lands in ~60ms with no bounce.
     * Releasing is a touch softer and under-damped, so the
     * element springs back with a barely-there overshoot
     * (~0.2% of scale) and settles in ~150ms — springy, but it
     * never wobbles. The small visibility threshold stops the
     * layer redrawing once movement is sub-perceptual.
     */
    val PressInSpring: SpringSpec<Float> = spring(
        dampingRatio = 1f,
        stiffness = 3200f,
        visibilityThreshold = 0.001f
    )
    val PressOutSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.68f,
        stiffness = 1300f,
        visibilityThreshold = 0.001f
    )

    /**
     * Sliding indicator (bottom-bar selected oval): damping
     * 0.9 glides to the next tab and stops dead — no overshoot
     * past the cell, no second bounce. Perceived travel is
     * ~200ms even across the centre FAB gap.
     */
    val IndicatorSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.9f,
        stiffness = 620f,
        // px: half a pixel from target counts as arrived.
        visibilityThreshold = 0.5f
    )

    /**
     * Same glide feel as [IndicatorSpring] for unitless values
     * (selected-icon scale), where a 0.5 threshold would end
     * the animation before it starts.
     */
    val SelectSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.85f,
        stiffness = 700f,
        visibilityThreshold = 0.001f
    )

    /**
     * Lazy-list item placement (Modifier.animateItem): items
     * glide to their new slot instead of teleporting when a
     * row above is added/removed. Cheap — placement is a layer
     * transform, and only moved items animate.
     * Usage: Modifier.animateItem(
     *     fadeInSpec = Motion.ItemFadeIn,
     *     placementSpec = Motion.ItemPlacement,
     *     fadeOutSpec = Motion.ItemFadeOut)
     */
    val ItemFadeIn: TweenSpec<Float> = tween(Fast, easing = Decelerate)
    val ItemPlacement: SpringSpec<IntOffset> = spring(
        dampingRatio = 0.9f,
        stiffness = 520f,
        visibilityThreshold = IntOffset(1, 1)
    )
    val ItemFadeOut: TweenSpec<Float> = tween(140, easing = Accelerate)

    /**
     * Dialog enter/exit for AnimatedVisibility-style dialogs:
     * fade with a 4% settle-scale from centre, one transform.
     * (Material3 AlertDialog/ModalBottomSheet run their own
     * window/sheet animation and do not take these specs.)
     */
    val DialogEnter: EnterTransition =
        fadeIn(tween(Fast, easing = Decelerate)) +
            scaleIn(
                tween(Fast, easing = Decelerate),
                initialScale = 0.96f,
                transformOrigin = TransformOrigin.Center
            )
    val DialogExit: ExitTransition =
        fadeOut(tween(140, easing = Accelerate)) +
            scaleOut(
                tween(140, easing = Accelerate),
                targetScale = 0.97f,
                transformOrigin = TransformOrigin.Center
            )

    /**
     * Page transition, WiStream-style (user-directed
     * 2026-12-25): ~320ms, small travel (~28dp = width/12
     * on a phone), 0.985 start scale, gentle eye ease.
     * The leaving page exits with NO transition (gone
     * instantly), so only one page is ever on screen and
     * text can never overlap or ghost -- the new page
     * fades/slides in over the opaque shell background.
     * Forward (open) slides from the right, back (pop)
     * from the left. Tab-to-tab stays instant in AppShell.
     */
    val PageEase: Easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)

    val PageEnterForward: EnterTransition =
        fadeIn(tween(Emphasis, easing = PageEase)) +
            slideInHorizontally(tween(Emphasis, easing = PageEase)) {
                it / 12
            } +
            scaleIn(
                tween(Emphasis, easing = PageEase),
                initialScale = 0.985f,
                transformOrigin = TransformOrigin.Center
            )

    val PageEnterBack: EnterTransition =
        fadeIn(tween(Emphasis, easing = PageEase)) +
            slideInHorizontally(tween(Emphasis, easing = PageEase)) {
                -it / 12
            } +
            scaleIn(
                tween(Emphasis, easing = PageEase),
                initialScale = 0.985f,
                transformOrigin = TransformOrigin.Center
            )

    /** Tween for entering/settling content. */
    fun <T> enterTween(
        durationMillis: Int = Standard,
        delayMillis: Int = 0
    ): TweenSpec<T> = tween(durationMillis, delayMillis, Decelerate)

    /** Tween for leaving content. */
    fun <T> exitTween(
        durationMillis: Int = Fast,
        delayMillis: Int = 0
    ): TweenSpec<T> = tween(durationMillis, delayMillis, Accelerate)
}

// Process-wide cache: this is read by every pressClickable
// instance, and a Settings provider query per instance (i.e. per
// list row entering composition while scrolling) is a main-thread
// IPC hitch. Re-checked at most every 10s so toggling animator
// scale in developer options still takes effect shortly after.
@Volatile
private var reducedMotionCache: Boolean? = null

@Volatile
private var reducedMotionCheckedAtMs: Long = 0L

/**
 * True when the user turned system animations off (animator
 * duration scale 0). Callers then snap instead of animating:
 * press scale stays at 1, page transitions are instant, the
 * tab indicator jumps. Intermediate animator scales (0.5x/2x)
 * are applied by Compose's own motion-duration-scale handling
 * on top of the specs above.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val now = android.os.SystemClock.elapsedRealtime()
        val cached = reducedMotionCache
        if (cached != null && now - reducedMotionCheckedAtMs < 10_000L) {
            cached
        } else {
            val value = try {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                ) == 0f
            } catch (e: Exception) {
                false
            }
            reducedMotionCache = value
            reducedMotionCheckedAtMs = now
            value
        }
    }
}

private val LongConverter = TwoWayConverter<Long, AnimationVector1D>(
    convertToVector = { AnimationVector1D(it.toFloat()) },
    convertFromVector = { it.value.toLong() }
)

/** Subtle count animation for money minor units; instant if reduced motion. */
@Composable
fun animatedMinor(target: Long): Long {
    val reduced = rememberReducedMotion()
    val value by animateValueAsState(
        targetValue = target,
        typeConverter = LongConverter,
        // Decelerate: the number rushes most of the way, then
        // eases onto the exact value instead of stopping dead.
        animationSpec = Motion.enterTween(if (reduced) 0 else Motion.Emphasis),
        label = "animatedMinor"
    )
    return value
}
