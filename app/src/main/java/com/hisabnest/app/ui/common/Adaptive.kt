package com.hisabnest.app.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hisabnest.app.ui.theme.Sizes
import kotlin.math.floor

/**
 * Adaptive layout helpers for small / large phones, tablets,
 * foldables and landscape. One rule everywhere: content may use
 * the full width of a phone, but on a wide window it stops at
 * [Sizes.ContentMaxWidth] and centres, so rows, cards and forms
 * never stretch edge to edge on a tablet. Dialogs and sheets get
 * their own narrower caps, and their scrollable area is sized
 * from the actual window height so landscape (short height)
 * scrolls instead of clipping.
 *
 * Widths come from the layout constraints / window configuration,
 * never from a fixed device assumption, so split-screen and
 * foldable postures follow the window the app really has.
 */
object Adaptive {
    /** Wide-window breakpoint (large phone landscape / small tablet). */
    val WideBreakpoint = 600.dp

    /** Expanded-window breakpoint (tablet / unfolded foldable). */
    val ExpandedBreakpoint = 840.dp
}

/**
 * Fill the available width up to [maxWidth], centred when the
 * window is wider. On a phone this is exactly full width, so
 * existing screens look unchanged; on tablet / landscape the
 * content column stops growing and stays in the middle.
 */
fun Modifier.adaptiveContentWidth(
    maxWidth: Dp = Sizes.ContentMaxWidth
): Modifier = this
    .fillMaxWidth()
    .wrapContentWidth(Alignment.CenterHorizontally)
    .widthIn(max = maxWidth)

/**
 * Full-size container whose content is capped at [maxWidth] and
 * centred horizontally (see [adaptiveContentWidth]). The shell
 * wraps every destination in this; screens may also use it
 * directly for a centred column inside a wider parent.
 */
@Composable
fun AdaptiveContent(
    modifier: Modifier = Modifier,
    maxWidth: Dp = Sizes.ContentMaxWidth,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .adaptiveContentWidth(maxWidth),
            content = content
        )
    }
}

/**
 * How many [minCellWidth] cells fit in [availableWidth] (the
 * `maxWidth` from a BoxWithConstraints), clamped to
 * [minColumns]..[maxColumns]. Use for grids / chip rows so the
 * column count follows the real width instead of a fixed number
 * that is cramped on a small phone and sparse on a tablet.
 */
fun adaptiveColumns(
    availableWidth: Dp,
    minCellWidth: Dp,
    spacing: Dp = 0.dp,
    minColumns: Int = 1,
    maxColumns: Int = Int.MAX_VALUE
): Int {
    if (availableWidth == Dp.Infinity || minCellWidth <= 0.dp) {
        return maxColumns.coerceAtLeast(minColumns)
    }
    val fit = floor(
        ((availableWidth + spacing) / (minCellWidth + spacing)).toDouble()
    ).toInt()
    return fit.coerceIn(minColumns, maxColumns)
}

/** True when the window is at least [Adaptive.WideBreakpoint] wide. */
@Composable
fun isWideWindow(): Boolean =
    LocalConfiguration.current.screenWidthDp.dp >= Adaptive.WideBreakpoint

/** True in landscape (window wider than it is tall). */
@Composable
fun isLandscapeWindow(): Boolean {
    val configuration = LocalConfiguration.current
    return configuration.screenWidthDp > configuration.screenHeightDp
}

/**
 * Tallest a dialog may grow: 84% of the window height (was 88%;
 * tall popups like Filters / Add warranty reached into the
 * system navigation bar, user screenshots 2026-12-22), so in
 * landscape the dialog fits on screen and its scrollable text /
 * list area shrinks (and scrolls) instead of pushing the buttons
 * off screen. Never below 240dp, so a very short split-screen
 * window still shows title, some content and the buttons.
 */
@Composable
fun adaptiveDialogMaxHeight(): Dp {
    val windowHeight = LocalConfiguration.current.screenHeightDp.dp
    return (windowHeight * 0.84f).coerceAtLeast(240.dp)
}

/**
 * Height cap for a scrollable list inside a dialog / sheet:
 * about half the window height, between 180dp and 420dp. In
 * landscape this leaves room for the title and buttons; in
 * portrait on a tablet it stops the list becoming a full-height
 * wall. The list itself still scrolls past the cap.
 */
@Composable
fun adaptiveListMaxHeight(): Dp {
    val windowHeight = LocalConfiguration.current.screenHeightDp.dp
    return (windowHeight * 0.55f).coerceIn(180.dp, 420.dp)
}

/**
 * Dialog sizing: no wider than [Sizes.DialogMaxWidth] on a
 * tablet, no taller than [adaptiveDialogMaxHeight] in landscape.
 * Pair with scrollable dialog text / lists so nothing clips.
 */
@Composable
fun Modifier.adaptiveDialogSize(): Modifier = this
    .widthIn(max = Sizes.DialogMaxWidth)
    .heightIn(max = adaptiveDialogMaxHeight())

/** Sheet sizing: no wider than [Sizes.SheetMaxWidth] on a tablet. */
fun Modifier.adaptiveSheetSize(): Modifier =
    this.widthIn(max = Sizes.SheetMaxWidth)
