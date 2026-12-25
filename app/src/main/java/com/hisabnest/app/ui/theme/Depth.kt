package com.hisabnest.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Shared visual-depth tokens (Emerald Glass). Depth comes from
 * layered mint/teal surface tones, a tinted glass edge and a top
 * highlight — not from bigger shadows, which cost blur work on
 * every card in a scrolling list. Shadows therefore stay soft
 * and low (slightly lower than before); the 1dp tinted outline
 * does the separation in both themes, since shadows barely show
 * on the dark #12181A background anyway.
 */
object Depth {
    /** Resting cards / list containers. */
    val CardElevation = 1.5.dp

    /** Gap between stacked / side-by-side cards in a list. */
    val CardSpacing = 12.dp

    /** Hero cards (balance, wallet stack top). */
    val HeroElevation = 3.dp

    /** Dialogs and bottom sheets sit above everything else. */
    val DialogElevation = 8.dp

    /** Bottom navigation bar separation. */
    val BarElevation = 5.dp
}

/**
 * Glass edge for resting cards: the outline tinted toward the
 * (softened, user-picked) primary, lifted toward white in dark
 * mode so the edge catches light like a glass rim. Solid colour,
 * remembered — a gradient border would rebuild a shader per card
 * per frame while scrolling.
 */
@Composable
fun cardBorder(): BorderStroke {
    val outline = MaterialTheme.colorScheme.outline
    val primary = MaterialTheme.colorScheme.primary
    val dark = HisabColors.dark
    return remember(outline, primary, dark) {
        val tinted = blend(outline, primary, if (dark) 0.28f else 0.20f)
        val edge = if (dark) blend(tinted, Color.White, 0.10f) else tinted
        BorderStroke(1.dp, edge)
    }
}

/** Stronger glass edge for dialogs, sheets and selected states. */
@Composable
fun raisedBorder(): BorderStroke {
    val outline = MaterialTheme.colorScheme.outline
    val primary = MaterialTheme.colorScheme.primary
    val dark = HisabColors.dark
    return remember(outline, primary, dark) {
        val tinted = blend(outline, primary, if (dark) 0.40f else 0.32f)
        val edge = if (dark) blend(tinted, Color.White, 0.12f) else tinted
        BorderStroke(1.5.dp, edge)
    }
}

/** Divider between rows grouped inside one card / dialog list.
 *  Softer than the card edge (premium, less grid-like) but still
 *  clearly visible in both themes, unlike outlineVariant. */
@Composable
fun dividerColor(): Color {
    val outline = MaterialTheme.colorScheme.outline
    val primary = MaterialTheme.colorScheme.primary
    return remember(outline, primary) {
        blend(outline, primary, 0.15f).copy(alpha = 0.55f)
    }
}

/** Row divider using [dividerColor]. */
@Composable
fun RowDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, color = dividerColor())
}

/**
 * Emerald Glass top highlight: a single 1dp stroke around [shape]
 * whose vertical gradient is bright at the top edge (light
 * catching the glass rim) and fades to a faint tinted edge at the
 * bottom. The outline and brush/shader are built once per size
 * in drawWithCache and reused on every draw — no per-frame
 * allocation, no blur. Apply to hero/dialog/empty-state cards;
 * plain list rows keep the cheaper solid [cardBorder] only.
 */
@Composable
fun Modifier.glassTopHighlight(shape: Shape): Modifier {
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outline
    val dark = HisabColors.dark
    return this.drawWithCache {
        val highlight = if (dark) {
            Color.White.copy(alpha = 0.28f)
        } else {
            Color.White.copy(alpha = 0.90f)
        }
        val rim = blend(outline, primary, 0.25f)
            .copy(alpha = if (dark) 0.55f else 0.45f)
        val brush = Brush.verticalGradient(
            0f to highlight,
            0.35f to rim.copy(alpha = rim.alpha * 0.45f),
            1f to rim
        )
        val outlinePath = shape.createOutline(size, layoutDirection, this)
        val stroke = Stroke(width = 1.dp.toPx())
        onDrawWithContent {
            drawContent()
            when (val o = outlinePath) {
                is androidx.compose.ui.graphics.Outline.Rectangle ->
                    drawRect(brush = brush, topLeft = o.rect.topLeft, size = o.rect.size, style = stroke)
                is androidx.compose.ui.graphics.Outline.Rounded ->
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(o.roundRect.left, o.roundRect.top),
                        size = androidx.compose.ui.geometry.Size(o.roundRect.width, o.roundRect.height),
                        cornerRadius = o.roundRect.topLeftCornerRadius,
                        style = stroke
                    )
                is androidx.compose.ui.graphics.Outline.Generic ->
                    drawPath(path = o.path, brush = brush, style = stroke)
            }
        }
    }
}

/**
 * Emerald Glass aura: one cached radial-gradient layer (single
 * draw, shader built once per size/colour in drawWithCache).
 * The core blends the user's softened accent toward emerald/
 * teal so the default glow is rich teal-emerald, while a custom
 * colour still drives the aura. Paint over the opaque theme
 * background; do not stack a second aura layer under it.
 *
 * Note: AppShell currently paints its own aura from
 * colorScheme.primary/background (both enriched in Theme.kt),
 * so this is the drop-in replacement if that layer is rewired —
 * use one or the other, never both (overdraw).
 */
@Composable
fun Modifier.emeraldAura(): Modifier {
    val accent = HisabColors.accent
    val dark = HisabColors.dark
    return this.drawWithCache {
        val core = blend(accent, HisabColors.EmeraldBright, 0.35f)
        val mid = blend(accent, HisabColors.TealGlow, 0.30f)
        val coreAlpha = if (dark) 0.24f else 0.16f
        val center = Offset(size.width / 2f, 0f)
        // Cap by height too, so the glow does not balloon across
        // a landscape / tablet window.
        val radius = minOf(size.width, size.height * 1.6f) * 0.95f
        val brush = Brush.radialGradient(
            0f to core.copy(alpha = coreAlpha),
            0.45f to mid.copy(alpha = coreAlpha * 0.45f),
            0.75f to accent.copy(alpha = coreAlpha * 0.16f),
            1f to Color.Transparent,
            center = center,
            radius = radius
        )
        onDrawBehind {
            drawCircle(brush = brush, center = center, radius = radius)
        }
    }
}
