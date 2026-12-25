package com.hisabnest.app.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hisabnest.app.data.prefs.ThemeMode

/** No ripple / rectangular press highlight anywhere. Uses the
 * Modifier.Node API (IndicationNodeFactory): the old
 * IndicationInstance / rememberUpdatedInstance path is a
 * deprecation error on this Compose version. The node only
 * draws the content, so presses show no highlight at all. */
private object NoIndication : IndicationNodeFactory {
    override fun create(
        interactionSource: InteractionSource
    ): DelegatableNode = NoIndicationNode()

    override fun equals(other: Any?): Boolean = this === other

    override fun hashCode(): Int = System.identityHashCode(this)

    private class NoIndicationNode : Modifier.Node(), DrawModifierNode {
        override fun ContentDrawScope.draw() {
            drawContent()
        }
    }
}

/** Design tokens from APP BUILD KIT Part 10.1. */
object HisabColors {
    /** Set by HisabNestTheme; semantic colors switch for dark mode
     * so text keeps WCAG contrast on dark surfaces. */
    var dark by mutableStateOf(false)
        internal set
    /** User-chosen accent; set by HisabNestTheme. */
    var accent by mutableStateOf(Color(0xFF0B7A63))
        internal set
    val Primary: Color
        get() = if (dark) blend(accent, Color.White, 0.30f)
        else blend(accent, Color.Black, 0.10f)
    val PrimaryDeep = Color(0xFF064E42)
    /** Emerald Glass identity colours (direction 1). The aura and
     * glass highlights blend the user's accent toward these, so a
     * custom colour still drives the glow while the default reads
     * rich emerald/teal instead of flat green. */
    val Emerald = Color(0xFF0B7A63)
    val EmeraldBright = Color(0xFF14A37E)
    val TealGlow = Color(0xFF0E7490)
    val Income: Color get() = if (dark) DarkIncome else Color(0xFF067647)
    val IncomeGraphic: Color
        get() = if (dark) Color(0xFF3FA97F) else Color(0xFF2E8B6E)
    val Expense: Color get() = if (dark) DarkExpense else Color(0xFFB42318)
    val ExpenseGraphic: Color
        get() = if (dark) Color(0xFFC96A5E) else Color(0xFFC05A4E)
    val Warning: Color
        get() = if (dark) Color(0xFFFDBA74) else Color(0xFFB54708)
    val Transfer: Color
        get() = if (dark) Color(0xFF84ADFF) else Color(0xFF4A6FA5)
    val Purple: Color
        get() = if (dark) Color(0xFFBDB4FE) else Color(0xFF5B3FD1)
    val Ink = Color(0xFF0E1F1A)
    val Muted = Color(0xFF52665E)
    val Divider = Color(0xFFCBDDD3)
    // Mint-white base: a touch deeper than before so near-white
    // glass cards separate from it without a heavier shadow.
    val Background = Color(0xFFE9F3ED)

    val DarkBackground = Color(0xFF12181A)
    // Eye-comfort base stays exactly #12181A; surfaces above it
    // carry a faint teal cast so cards read as tinted glass.
    val DarkSurface = Color(0xFF1A2428)
    val DarkSurfaceVariant = Color(0xFF222F33)
    val DarkPrimary = Color(0xFF4FD1A5)
    val DarkText = Color(0xFFE9F2ED)
    val DarkMuted = Color(0xFF9FB4AC)
    val DarkOutline = Color(0xFF3A4D52)
    val DarkIncome = Color(0xFF6FC79B)
    val DarkExpense = Color(0xFFE58A7C)
}

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0A6E59),
    onPrimary = Color(0xFFF2FAF6),
    primaryContainer = Color(0xFFC6EBD7),
    onPrimaryContainer = Color(0xFF054737),
    secondary = Color(0xFF2E8B6E),
    onSecondary = Color(0xFFF2FAF6),
    secondaryContainer = Color(0xFFC6EBD7),
    onSecondaryContainer = Color(0xFF054737),
    // Darkened from C07A2C (3.0:1 on tertiaryContainer) for AA text/icon use.
    tertiary = Color(0xFF9C6114),
    onTertiary = HisabColors.Ink,
    tertiaryContainer = Color(0xFFFFEFC9),
    onTertiaryContainer = Color(0xFF8A5A00),
    background = HisabColors.Background,
    onBackground = HisabColors.Ink,
    // Glass layering: each container step is visibly distinct
    // (near-white card -> mint well) so depth comes from tone,
    // not from bigger shadows.
    surface = Color(0xFFFCFEFD),
    onSurface = HisabColors.Ink,
    surfaceVariant = Color(0xFFDCEAE2),
    onSurfaceVariant = HisabColors.Muted,
    surfaceDim = Color(0xFFDCEAE2),
    surfaceBright = Color(0xFFFCFEFD),
    surfaceContainerLowest = Color(0xFFFCFEFD),
    surfaceContainerLow = Color(0xFFF4FAF6),
    surfaceContainer = Color(0xFFEDF5F0),
    surfaceContainerHigh = Color(0xFFE2EEE7),
    surfaceContainerHighest = Color(0xFFD6E7DC),
    scrim = Color(0xFF0E1F1A),
    outline = Color(0xFFA3C2B2),
    outlineVariant = Color(0xFFC4DAD0),
    error = Color(0xFFB42318),
    onError = Color(0xFFFFF6F4),
    errorContainer = Color(0xFFFDE1DE),
    onErrorContainer = Color(0xFFB42318)
)

private val DarkColorScheme = darkColorScheme(
    primary = HisabColors.DarkPrimary,
    onPrimary = Color(0xFF052620),
    primaryContainer = Color(0xFF0F4A3E),
    onPrimaryContainer = Color(0xFFC9F2E3),
    secondary = HisabColors.DarkIncome,
    onSecondary = Color(0xFF052E1B),
    secondaryContainer = Color(0xFF123F31),
    onSecondaryContainer = Color(0xFFC9F2E3),
    tertiary = Color(0xFFD9A45B),
    onTertiary = Color(0xFF3A2503),
    tertiaryContainer = Color(0xFF5C3D05),
    onTertiaryContainer = Color(0xFFFFEFC9),
    background = HisabColors.DarkBackground,
    onBackground = HisabColors.DarkText,
    surface = HisabColors.DarkSurface,
    onSurface = HisabColors.DarkText,
    surfaceVariant = HisabColors.DarkSurfaceVariant,
    onSurfaceVariant = HisabColors.DarkMuted,
    surfaceDim = Color(0xFF0E1416),
    surfaceBright = Color(0xFF2E3D42),
    surfaceContainerLowest = Color(0xFF0E1416),
    surfaceContainerLow = Color(0xFF1A2428),
    surfaceContainer = Color(0xFF1E2A2E),
    surfaceContainerHigh = Color(0xFF243237),
    surfaceContainerHighest = Color(0xFF2C3B40),
    scrim = Color(0xFF0A0F10),
    outline = HisabColors.DarkOutline,
    outlineVariant = Color(0xFF2A3A3F),
    error = HisabColors.DarkExpense,
    onError = Color(0xFF3A0A06),
    errorContainer = Color(0xFF5C1A12),
    onErrorContainer = Color(0xFFFDE1DE)
)

/**
 * Inter + Hind Siliguri are the target fonts (Part 10.1). M1 uses the system
 * font family as the Part 11 E5 fallback so the build never depends on a
 * font file; downloadable fonts can be added without changing call sites.
 */
private val HisabTypography = Typography(
    // Premium type: heavier display/headline weights and a
    // little more line-height breathing room. Letter-spacing is
    // only tightened on display/headline (amounts, app name):
    // tracking on body/label text can break Bangla conjunct
    // shaping, so those styles keep natural spacing.
    displayLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 41.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp
    ),
    // Was falling back to the Material default (24sp); define
    // it so the hierarchy under headlineMedium is intentional.
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 15.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 15.sp
    )
)

private val HisabShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/** Mix [color] toward [target] by [fraction] (0..1). Used to
 * derive eye-comfort shades from the user's accent colour. */
internal fun blend(color: Color, target: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = color.red + (target.red - color.red) * f,
        green = color.green + (target.green - color.green) * f,
        blue = color.blue + (target.blue - color.blue) * f,
        alpha = 1f
    )
}

/** Softens a raw picked colour so it never glares: pulls very
 * saturated / very bright picks toward a calmer shade. */
internal fun softenAccent(color: Color): Color {
    val luminance = 0.299f * color.red + 0.587f * color.green +
        0.114f * color.blue
    var result = color
    if (luminance > 0.72f) result = blend(result, Color.Black, 0.28f)
    if (luminance < 0.08f) result = blend(result, Color.White, 0.22f)
    // Desaturate slightly toward its own grey for eye comfort.
    val grey = Color(luminance, luminance, luminance)
    return blend(result, grey, 0.07f)
}

@Composable
fun HisabNestTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentColor: Int = 0xFF0B7A63.toInt(),
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    HisabColors.dark = darkTheme
    // Remembered: a fresh colour scheme on every recomposition
    // (e.g. toggling hide-balance in the parent) would invalidate
    // every MaterialTheme.colorScheme reader in the tree.
    val accent = remember(accentColor) { softenAccent(Color(accentColor)) }
    HisabColors.accent = accent
    val base = if (darkTheme) DarkColorScheme else LightColorScheme
    val colorScheme = remember(darkTheme, accent) {
        // The picked colour drives primary AND the glass tint of
        // surfaces/outline (and, via primary, the AppShell aura),
        // softened by softenAccent above. Tints are small
        // fractions computed once here in remember, so they cost
        // nothing per frame. Dark background stays #12181A.
        if (darkTheme) {
        base.copy(
            primary = blend(accent, Color.White, 0.30f),
            onPrimary = blend(accent, Color.Black, 0.72f),
            primaryContainer = blend(accent, Color.Black, 0.55f),
            onPrimaryContainer = blend(accent, Color.White, 0.78f),
            secondary = blend(accent, Color.White, 0.22f),
            secondaryContainer = blend(accent, Color.Black, 0.62f),
            onSecondaryContainer = blend(accent, Color.White, 0.78f),
            surface = blend(base.surface, accent, 0.06f),
            surfaceVariant = blend(base.surfaceVariant, accent, 0.07f),
            surfaceContainerLow = blend(base.surfaceContainerLow, accent, 0.05f),
            surfaceContainer = blend(base.surfaceContainer, accent, 0.06f),
            surfaceContainerHigh = blend(base.surfaceContainerHigh, accent, 0.07f),
            surfaceContainerHighest = blend(base.surfaceContainerHighest, accent, 0.08f),
            outline = blend(base.outline, accent, 0.22f),
            surfaceTint = blend(accent, Color.White, 0.30f),
            inversePrimary = blend(accent, Color.Black, 0.25f)
        )
    } else {
        base.copy(
            primary = blend(accent, Color.Black, 0.10f),
            onPrimary = Color(0xFFF7FBF8),
            primaryContainer = blend(accent, Color.White, 0.78f),
            onPrimaryContainer = blend(accent, Color.Black, 0.42f),
            secondary = blend(accent, Color.Black, 0.02f),
            secondaryContainer = blend(accent, Color.White, 0.78f),
            onSecondaryContainer = blend(accent, Color.Black, 0.42f),
            background = blend(base.background, accent, 0.05f),
            surface = blend(base.surface, accent, 0.02f),
            surfaceVariant = blend(base.surfaceVariant, accent, 0.05f),
            surfaceContainerLow = blend(base.surfaceContainerLow, accent, 0.03f),
            surfaceContainer = blend(base.surfaceContainer, accent, 0.04f),
            surfaceContainerHigh = blend(base.surfaceContainerHigh, accent, 0.05f),
            surfaceContainerHighest = blend(base.surfaceContainerHighest, accent, 0.06f),
            outline = blend(base.outline, accent, 0.18f),
            surfaceTint = blend(accent, Color.Black, 0.10f),
            inversePrimary = blend(accent, Color.White, 0.45f)
        )
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        // Keyed effect, not SideEffect: the window backdrop only
        // changes with the theme, so do not re-apply it (and
        // allocate a ColorDrawable) on every recomposition.
        LaunchedEffect(darkTheme, colorScheme.background) {
            val window = (view.context as? Activity)?.window
                ?: return@LaunchedEffect
            // Forced light/dark can differ from system night mode;
            // keep the window (status-bar strip, transition backdrop)
            // on the same tone as the Compose background.
            window.setBackgroundDrawable(
                ColorDrawable(colorScheme.background.toArgb())
            )
            // System-bar style (transparent bars, icon
            // appearance, decorFitsSystemWindows) is owned in
            // ONE place: MainActivity.enableEdgeToEdge. This
            // effect used to re-apply its own bar colours /
            // contrast / appearance on top of that, and the
            // layered calls fought each other -- the result on
            // the user's phone was a black strip above and
            // below the page (video 2026-12-22). Only the
            // window backdrop stays here, matching the page
            // background so any uncovered edge is page colour.
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = HisabTypography,
        shapes = HisabShapes
    ) {
      // No ripple / rectangular press highlight anywhere: plain
      // clickable/toggleable rows get no indication, press feedback
      // is press-scale only (pressClickable / pressToggleable).
      CompositionLocalProvider(LocalIndication provides NoIndication) {
        // No aura/background layer here: every destination (and
        // the gate / lock / onboarding) paints its own opaque
        // background + aura in AppShell. Painting a second
        // full-screen radial gradient under them was pure
        // overdraw on every frame.
        content()
      }
    }
}
