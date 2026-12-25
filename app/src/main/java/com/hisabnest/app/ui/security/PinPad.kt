package com.hisabnest.app.ui.security

import com.hisabnest.app.ui.common.pressClickable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalConfiguration

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hisabnest.app.R

/**
 * PIN dots + numeric keypad shared by the lock screen and the Settings
 * PIN flows. [entered] is the current digit count; the PIN text itself
 * is held by the caller and never displayed.
 *
 * Wrong-PIN feedback: while [error] is true every dot is filled with
 * the error colour, and each increment of [shakeKey] shakes the row
 * once (skipped when the system animator duration scale is 0, i.e.
 * animations/reduced motion are off). The caller holds the entered
 * digits briefly, then clears them and [error].
 */
@Composable
fun PinDots(
    entered: Int,
    length: Int,
    modifier: Modifier = Modifier,
    error: Boolean = false,
    shakeKey: Int = 0
) {
    val context = LocalContext.current
    val animationsEnabled = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) != 0f
    }
    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(shakeKey) {
        if (shakeKey > 0 && animationsEnabled) {
            listOf(-12f, 12f, -8f, 8f, 0f).forEach { target ->
                shakeOffset.animateTo(target, tween(durationMillis = 70))
            }
        }
    }
    Row(
        // Offset lambda: shake frames relayout only, without
        // recomposing the dots on every animation frame.
        modifier = modifier.offset {
            androidx.compose.ui.unit.IntOffset(
                shakeOffset.value.dp.roundToPx(), 0
            )
        },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(length) { index ->
            val filled = index < entered
            Box(
                modifier = Modifier
                    .size(width = 26.dp, height = 8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .then(
                        when {
                            error -> Modifier.background(
                                MaterialTheme.colorScheme.error
                            )
                            filled -> Modifier.background(
                                MaterialTheme.colorScheme.primary
                            )
                            else -> Modifier.background(
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        }
                    )
            )
        }
    }
}

@Composable
fun PinKeypad(
    enabled: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
    onBiometric: (() -> Unit)? = null
) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9')
    )
    // Short windows (landscape phones) get smaller keys so the whole
    // pad fits without scrolling; keys stay uniform either way.
    val keySize =
        if (LocalConfiguration.current.screenHeightDp < 500) 52.dp else 64.dp
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { digit ->
                    PinKey(
                        keySize = keySize,
                        label = digit.toString(),
                        enabled = enabled,
                        onClick = { onDigit(digit) }
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (onBiometric != null) {
                PinKey(
                    keySize = keySize,
                    label = null,
                    enabled = enabled,
                    contentDescription = stringResource(R.string.use_biometric),
                    onClick = onBiometric
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fingerprint,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            } else {
                Spacer(Modifier.size(keySize))
            }
            PinKey(
                keySize = keySize,
                label = "0",
                enabled = enabled,
                onClick = { onDigit('0') }
            )
            PinKey(
                keySize = keySize,
                label = null,
                enabled = enabled,
                contentDescription = stringResource(R.string.pin_backspace),
                onClick = onBackspace
            ) {
                Icon(
                    imageVector = Icons.Filled.Backspace,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun PinKey(
    keySize: Dp,
    label: String?,
    enabled: Boolean,
    onClick: () -> Unit,
    contentDescription: String? = label,
    content: @Composable (() -> Unit)? = null
) {
    val description = contentDescription
    Box(
        modifier = Modifier
            .size(keySize)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                RoundedCornerShape(20.dp)
            )
            .then(
                if (enabled) Modifier.pressClickable(onClick = onClick) else Modifier
            )
            .semantics {
                role = Role.Button
                if (description != null) {
                    this.contentDescription = description
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (content != null) {
            content()
        } else if (label != null) {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

/** Full-width error/info line under the dots, fixed height to avoid jumps. */
@Composable
fun PinMessage(text: String?, isError: Boolean = true) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        if (!text.isNullOrBlank()) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isError) FontWeight.SemiBold else null,
                color = if (isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
