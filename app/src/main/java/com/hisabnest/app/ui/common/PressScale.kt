package com.hisabnest.app.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role

/**
 * Premium press feedback: the element shrinks slightly under the
 * finger and springs back, with no ripple (MHUSIQ-style). Use in
 * place of Modifier.clickable for tiles, cards and icon buttons.
 */
@Composable
fun Modifier.pressClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    onClick: () -> Unit
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Hoisted out of the animation target: calling the composable
    // inside the `if` made it enter/leave composition on every
    // press, re-querying the Settings provider each time.
    val reducedMotion = rememberReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) pressedScale else 1f,
        // Two springs, one per direction (see Motion): pressing
        // in is critically damped so the shrink lands fast with
        // no bounce; releasing is softer and slightly
        // under-damped so it springs back with a hint of
        // overshoot, then settles — springy but quick, and the
        // layer stops redrawing as soon as it is still. Swapping
        // the spec mid-flight keeps the current value/velocity,
        // so a fast tap never jumps.
        animationSpec = if (pressed) Motion.PressInSpring
        else Motion.PressOutSpring,
        label = "pressScale"
    )
    // Stable click lambda: callers pass a fresh lambda on every
    // recomposition, which would otherwise rebuild the clickable
    // modifier (and re-run its layout/draw nodes) each time.
    val currentOnClick = rememberUpdatedState(onClick)
    val stableOnClick = remember { { currentOnClick.value() } }
    return this
        .graphicsLayer {
            // Read in the layer block, not composition: animating
            // the scale redraws this element only, it does not
            // recompose its content.
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = stableOnClick
        )
}

/**
 * Toggle-row press feedback: same press-scale as [pressClickable],
 * no ripple / rectangular highlight. Replaces Modifier.toggleable
 * for switch rows app-wide.
 */
@Composable
fun Modifier.pressToggleable(
    value: Boolean,
    enabled: Boolean = true,
    role: Role? = null,
    onValueChange: (Boolean) -> Unit
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reducedMotion = rememberReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.98f else 1f,
        animationSpec = if (pressed) Motion.PressInSpring else Motion.PressOutSpring,
        label = "pressToggleScale"
    )
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    val stableOnValueChange = remember { { v: Boolean -> currentOnValueChange.value(v) } }
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .toggleable(
            value = value,
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = role,
            onValueChange = stableOnValueChange
        )
}
