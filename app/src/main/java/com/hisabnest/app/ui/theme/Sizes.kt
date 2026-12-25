package com.hisabnest.app.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp

/**
 * One compact sizing scale for every tappable option in the app, so
 * buttons, chips and rows that sit side by side are always the same
 * height (the History bulk Delete / Category / Label row mixed
 * three heights before this existed) without looking oversized.
 * Heights are minimums: large font / two-line Bangla labels grow
 * the control instead of clipping.
 *
 * Use these instead of literal dp heights on interactive elements:
 *  - [ButtonHeight] primary / secondary / dialog / bulk buttons
 *  - [ChipHeight] filter / sort / choice chips
 *  - [RowHeight] settings-style option rows (title + caption)
 *  - [ListRowHeight] single-line list / picker rows
 *  - [IconButtonSize] icon-only buttons (touch target)
 * Non-interactive sizes (chart bars, wallet cards, spacers, images)
 * keep their own values.
 */
object Sizes {
    val ButtonHeight = 40.dp
    val ChipHeight = 34.dp
    val RowHeight = 54.dp
    val ListRowHeight = 46.dp
    val IconButtonSize = 40.dp

    /**
     * Bottom content clearance on the four tab pages: the glass
     * pill floats OVER the page (transparent scaffold strip, no
     * black band behind it), so tab lists pad their end by this
     * much and the last item can scroll clear of the pill +
     * system navigation inset.
     */
    val BottomBarClearance = 120.dp

    /** Horizontal padding inside buttons. */
    val ButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)

    /** Horizontal padding inside chips. */
    val ChipPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)

    /**
     * Widest the main content column may grow on a tablet /
     * landscape window before it centres with margins instead of
     * stretching (see ui/common/Adaptive.kt). Phones are narrower
     * than this, so they stay full width.
     */
    val ContentMaxWidth = 680.dp

    /** Widest a dialog may grow on a wide window. */
    val DialogMaxWidth = 560.dp

    /** Widest a bottom sheet may grow on a wide window. */
    val SheetMaxWidth = 640.dp
}
