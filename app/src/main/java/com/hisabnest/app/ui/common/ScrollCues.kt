package com.hisabnest.app.ui.common

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Scroll helpers. No side scrollbar and no chevron pill anywhere
 * (user direction); these keep the existing call sites working with
 * plain scrolling behaviour.
 */
@Composable
fun Modifier.scrollCue(state: ScrollState, showScrollbar: Boolean = false): Modifier = this

@Composable
fun Modifier.scrollCue(state: LazyListState, showScrollbar: Boolean = false): Modifier = this

@Composable
fun Modifier.scrollCue(state: LazyGridState, showScrollbar: Boolean = false): Modifier = this

/** verticalScroll drop-in replacement. */
@Composable
fun Modifier.verticalScrollWithCue(showScrollbar: Boolean = false): Modifier {
    val state = rememberScrollState()
    return verticalScroll(state)
}

/** Dialogs / bottom sheets / small popups. */
@Composable
fun Modifier.verticalScrollDialogCue(): Modifier = verticalScrollWithCue()

/** LazyColumn drop-in replacement. */
@Composable
fun CuedLazyColumn(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    showScrollbar: Boolean = false,
    state: LazyListState? = null,
    content: LazyListScope.() -> Unit
) {
    // Hoisted state lets the bottom bar scroll this list to the top
    // when its already-selected tab is tapped again.
    val listState = state ?: rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = contentPadding,
        verticalArrangement = verticalArrangement,
        content = content
    )
}

/**
 * Small edge fade for a horizontal chip row, like MHUSIQ: pills
 * dissolve over ~12dp at an edge instead of being cut with a sharp
 * vertical edge. The fade is an alpha mask (DstIn), not a coloured
 * overlay, so it matches whatever is behind the row — page aura,
 * card, dialog or custom colour — in light and dark alike.
 *
 * An edge only fades while more content lies beyond it: at the
 * start the first pill is fully solid, at the end the last one is,
 * and a row that fits without scrolling never fades. The fade
 * grows in over the first [fadeWidth] of scrolling so it does not
 * pop. Reads of the scroll state happen in the draw phase, so
 * scrolling only redraws this row and never recomposes it.
 */
fun Modifier.horizontalEdgeFade(
    state: ScrollState,
    fadeWidth: Dp = 12.dp
): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        val width = size.width
        if (width <= 0f) return@drawWithContent
        val max = state.maxValue
        // Before first layout maxValue is Int.MAX_VALUE; the row
        // is then redrawn with the real value, so skip the mask
        // rather than guess (avoids a wrong fade on frame one).
        if (max == Int.MAX_VALUE || max <= 0) return@drawWithContent
        val fadePx = fadeWidth.toPx().coerceAtMost(width / 2f)
        if (fadePx <= 0f) return@drawWithContent
        // How far the row has moved away from each end, 0..1.
        val fromStart = (state.value / fadePx).coerceIn(0f, 1f)
        val fromEnd = ((max - state.value) / fadePx).coerceIn(0f, 1f)
        if (fromStart <= 0f && fromEnd <= 0f) return@drawWithContent
        // In RTL the row starts at the right edge.
        val rtl = layoutDirection == LayoutDirection.Rtl
        val leftAlpha = 1f - 0.85f * (if (rtl) fromEnd else fromStart)
        val rightAlpha = 1f - 0.85f * (if (rtl) fromStart else fromEnd)
        val fadeFraction = fadePx / width
        drawRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0f to Color.Black.copy(alpha = leftAlpha),
                    fadeFraction to Color.Black,
                    1f - fadeFraction to Color.Black,
                    1f to Color.Black.copy(alpha = rightAlpha)
                )
            ),
            blendMode = BlendMode.DstIn
        )
    }

/**
 * Widens the row by [bleed] on both sides without changing the
 * space it reports to its parent, so a row sitting inside page /
 * card / dialog padding can still reach the container's edge.
 * The row is measured [bleed] wider each way and placed back by
 * the same amount; pair with an equal inner horizontal padding
 * (done in [horizontalScrollWithEdgeFade]) so the first chip
 * still starts exactly where it did before.
 */
private fun Modifier.fullBleedHorizontal(bleed: Dp): Modifier =
    layout { measurable, constraints ->
        val bleedPx = bleed.roundToPx()
        if (bleedPx <= 0 || !constraints.hasBoundedWidth) {
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) {
                placeable.placeRelative(0, 0)
            }
        } else {
            val width = constraints.maxWidth + bleedPx * 2
            val placeable = measurable.measure(
                constraints.copy(minWidth = width, maxWidth = width)
            )
            layout(constraints.maxWidth, placeable.height) {
                // placeRelative mirrors in RTL, which lands on
                // the same -bleedPx offset either way because
                // the child is exactly 2 * bleedPx wider.
                placeable.placeRelative(-bleedPx, 0)
            }
        }
    }

/**
 * horizontalScroll drop-in replacement with the edge fade above.
 *
 * [bleed] is the horizontal padding of the container the row
 * sits in (page 16dp, card 16dp, dialog 24dp). The scroll
 * viewport and the fade then extend through that padding to
 * the container's real edge — the screen edge for a page row —
 * instead of pills being cut, and fading, at the padding line
 * with empty background beyond (Stats screenshot, 2026-12-22:
 * "Fade ta screen er edge theke hobe"). An equal padding
 * inside the scroll keeps the first/last chip at the usual
 * inset at rest; chips only enter the padding zone while
 * scrolling, dissolving at the edge itself.
 */
@Composable
fun Modifier.horizontalScrollWithEdgeFade(
    fadeWidth: Dp = 12.dp,
    bleed: Dp = 0.dp
): Modifier {
    val state = rememberScrollState()
    return this
        .fullBleedHorizontal(bleed)
        .horizontalEdgeFade(state, fadeWidth)
        .horizontalScroll(state)
        .padding(horizontal = bleed)
}
