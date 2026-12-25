package com.hisabnest.app.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import android.graphics.Rect
import android.view.Gravity
import android.view.WindowManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.theme.cardBorder
import kotlin.math.max


/**
 * Measured keyboard height inside a Compose Dialog window,
 * as bottom padding the caller adds below the dialog.
 *
 * Why manual: on the user's MIUI phone the dialog still sat
 * under the keyboard after decorFitsSystemWindows=false +
 * SOFT_INPUT_ADJUST_RESIZE + Compose imePadding() (Filters /
 * Add warranty, 2026-12-22 21:16) — the IME inset simply
 * never reached the Compose content, so imePadding stayed 0
 * and the 84%-of-window height cap kept Cancel / Save
 * behind the keyboard.
 *
 * Robust instead: the dialog window is full-size, top
 * anchored and ADJUST_NOTHING (the system neither pans nor
 * resizes it), and the keyboard height is measured two
 * independent ways on the dialog decor view — the IME
 * window inset, and the visible display frame (which
 * shrinks above the keyboard even on OEMs that swallow the
 * inset) — taking the larger. The caller pads the dialog
 * area by this amount, so the height cap becomes
 * window - status - navigation - keyboard, the form
 * scrolls in the middle and the buttons stay pinned above
 * the keyboard. Returns 0dp while the keyboard is closed.
 */
@Composable
fun dialogImeBottomPadding(): Dp {
    val view = LocalView.current
    val density = LocalDensity.current
    var imeBottomPx by remember(view) { mutableIntStateOf(0) }
    DisposableEffect(view) {
        val window =
            (view.parent as? DialogWindowProvider)?.window
        if (window == null) {
            onDispose { }
        } else {
            WindowCompat.setDecorFitsSystemWindows(
                window, false
            )
            window.setSoftInputMode(
                WindowManager.LayoutParams
                    .SOFT_INPUT_ADJUST_NOTHING
            )
            window.setGravity(Gravity.TOP)
            window.setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT
            )
            val decor = window.decorView
            fun measure(passed: WindowInsetsCompat? = null) {
                val rootInsets = passed
                    ?: ViewCompat.getRootWindowInsets(decor)
                val insetIme = rootInsets
                    ?.getInsets(WindowInsetsCompat.Type.ime())
                    ?.bottom ?: 0
                val navBottom = rootInsets
                    ?.getInsets(
                        WindowInsetsCompat.Type.navigationBars()
                    )?.bottom ?: 0
                val frame = Rect()
                decor.getWindowVisibleDisplayFrame(frame)
                val frameIme = if (decor.height > 0) {
                    (decor.height - frame.bottom - navBottom)
                        .coerceAtLeast(0)
                } else {
                    0
                }
                // Both measures are keyboard-only height:
                // callers already add navigationBarsPadding,
                // and the raw IME inset includes the nav
                // area below the keyboard on 3-button nav.
                imeBottomPx = max(
                    (insetIme - navBottom).coerceAtLeast(0),
                    frameIme
                )
            }
            ViewCompat.setOnApplyWindowInsetsListener(decor) {
                _, insets ->
                measure(insets)
                insets
            }
            val layoutListener =
                android.view.ViewTreeObserver
                    .OnGlobalLayoutListener { measure() }
            decor.viewTreeObserver
                .addOnGlobalLayoutListener(layoutListener)
            ViewCompat.requestApplyInsets(decor)
            onDispose {
                ViewCompat.setOnApplyWindowInsetsListener(
                    decor, null
                )
                if (decor.viewTreeObserver.isAlive) {
                    decor.viewTreeObserver
                        .removeOnGlobalLayoutListener(
                            layoutListener
                        )
                }
            }
        }
    }
    return with(density) { imeBottomPx.toDp() }
}

/**
 * App-wide replacement for Material3 AlertDialog (same call
 * shape, so every dialog in the app uses this).
 *
 * Why not AlertDialog: its content column does not scroll and
 * has no height cap, so a tall form dialog (rule editor,
 * warranty / category editors, long lists) grew past the
 * bottom of the screen and Cancel / Save were half hidden
 * behind the gesture bar (user screenshot 2026-12-22, and
 * "onek screen a pop-up kata porche evabe nicher dike").
 *
 * Here the dialog is capped at [adaptiveDialogMaxHeight],
 * the title stays pinned at the top, the text / form area
 * scrolls in the middle, and the buttons stay pinned and
 * fully visible at the bottom. The window also pads for the
 * status bar, navigation bar and keyboard (IME), so opening
 * the keyboard shrinks the scroll area instead of covering
 * the buttons. Tapping outside still dismisses.
 *
 * Look matches the old AlertDialog: extraLarge shape,
 * surfaceContainerHigh, headlineSmall title, bodyMedium text,
 * 24dp padding, buttons end-aligned (stacked full-width when
 * they cannot fit side by side, like Material does).
 */
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    tonalElevation: Dp = Depth.DialogElevation
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        // decorFitsSystemWindows = false is what lets the
        // status / navigation / IME insets below actually
        // reach this window: with the default (true) the
        // dialog window reported zero insets, imePadding()
        // did nothing, and the keyboard covered Cancel /
        // Save (Add profile screenshot, 2026-12-22).
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val imeBottom = dialogImeBottomPadding()
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember {
                        MutableInteractionSource()
                    },
                    indication = null,
                    onClick = onDismissRequest
                )
                .padding(
                    start = 16.dp, end = 16.dp,
                    top = 16.dp,
                    // Extra bottom margin on top of
                    // navigationBarsPadding: tall popups
                    // (Filters, Add warranty) sat right
                    // against / over the system navigation
                    // buttons (2026-12-22 screenshots).
                    // Measured keyboard height: dialog
                    // area ends above the IME, so the
                    // pinned buttons are never covered.
                    bottom = 28.dp + imeBottom
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = modifier
                    .widthIn(
                        min = 280.dp,
                        max = Sizes.DialogMaxWidth
                    )
                    // Never taller than the space left above
                    // the keyboard: the 84%-of-window cap
                    // alone let a tall form stay full height
                    // and slide under the IME. With this, the
                    // scroll area shrinks and the pinned
                    // buttons stay visible above the keyboard.
                    .heightIn(
                        max = minOf(
                            adaptiveDialogMaxHeight(),
                            maxHeight
                        )
                    )
                    // Consume taps so tapping the dialog itself
                    // does not fall through to the outside-tap
                    // dismiss on the surrounding Box.
                    .clickable(
                        interactionSource = remember {
                            MutableInteractionSource()
                        },
                        indication = null,
                        onClick = {}
                    ),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme
                    .surfaceContainerHigh,
                tonalElevation = tonalElevation,
                border = cardBorder()
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    if (icon != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                        ) {
                            CompositionLocalProvider(
                                LocalContentColor provides
                                    MaterialTheme.colorScheme.primary
                            ) {
                                icon()
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                    if (title != null) {
                        CompositionLocalProvider(
                            LocalTextStyle provides
                                MaterialTheme.typography.headlineSmall,
                            LocalContentColor provides
                                MaterialTheme.colorScheme.onSurface
                        ) {
                            title()
                        }
                        Spacer(
                            Modifier.height(
                                if (text != null) 16.dp else 24.dp
                            )
                        )
                    }
                    if (text != null) {
                        // Scrollable middle: takes only the height
                        // left between the pinned title and the
                        // pinned buttons, never pushes them off.
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(
                                    rememberScrollState()
                                )
                                // Safety cap INSIDE the scroll:
                                // verticalScroll measures its
                                // content with infinite height, so
                                // a nested scrollable in the text
                                // (its own verticalScroll /
                                // LazyColumn) crashed with
                                // "measured with an infinity
                                // maximum height" (History filter,
                                // 2026-12-22). This finite cap is
                                // far taller than any dialog form,
                                // so normal content still scrolls
                                // fully, but a nested scrollable
                                // can never be measured unbounded.
                                .heightIn(max = 4096.dp)
                        ) {
                            CompositionLocalProvider(
                                LocalTextStyle provides
                                    MaterialTheme.typography
                                        .bodyMedium,
                                LocalContentColor provides
                                    MaterialTheme.colorScheme
                                        .onSurfaceVariant
                            ) {
                                text()
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                    DialogButtons(
                        modifier = Modifier.align(Alignment.End),
                        dismissButton = dismissButton,
                        confirmButton = confirmButton
                    )
                }
            }
        }
    }
}

/**
 * Dismiss + confirm buttons: side by side, end-aligned, when
 * they fit; stacked (confirm above dismiss) when they do not
 * — e.g. a confirm slot holding a full-width column of
 * choices. Always fully inside the dialog.
 */
@Composable
private fun DialogButtons(
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)?,
    confirmButton: @Composable () -> Unit
) {
    Layout(
        modifier = modifier,
        content = {
            // Finite height cap: the dialog Column measures
            // unweighted children unbounded, so a scrollable
            // inside a button slot would crash the same way.
            Box(Modifier.heightIn(max = 4096.dp)) {
                dismissButton?.invoke()
            }
            Box(Modifier.heightIn(max = 4096.dp)) {
                confirmButton()
            }
        }
    ) { measurables, constraints ->
        val loose = Constraints(
            minWidth = 0,
            maxWidth = constraints.maxWidth,
            minHeight = 0,
            maxHeight = constraints.maxHeight
        )
        val dismiss = measurables[0].measure(loose)
        val confirm = measurables[1].measure(loose)
        val gap = if (
            dismiss.width > 0 && confirm.width > 0
        ) {
            8.dp.roundToPx()
        } else {
            0
        }
        if (dismiss.width + gap + confirm.width <=
            constraints.maxWidth
        ) {
            val width = dismiss.width + gap + confirm.width
            val height = max(dismiss.height, confirm.height)
            layout(width, height) {
                dismiss.placeRelative(
                    0,
                    (height - dismiss.height) / 2
                )
                confirm.placeRelative(
                    dismiss.width + gap,
                    (height - confirm.height) / 2
                )
            }
        } else {
            val width = max(dismiss.width, confirm.width)
            val height = confirm.height + gap + dismiss.height
            layout(width, height) {
                confirm.placeRelative(
                    width - confirm.width,
                    0
                )
                dismiss.placeRelative(
                    width - dismiss.width,
                    confirm.height + gap
                )
            }
        }
    }
}
