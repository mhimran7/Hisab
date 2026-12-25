package com.hisabnest.app.ui.ai

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hisabnest.app.R
import com.hisabnest.app.ui.common.adaptiveSheetSize
import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.theme.cardBorder
import kotlin.math.abs

/**
 * In-app voice listening sheet, themed like the rest of
 * HisabNest (Emerald Glass sheet surface, rounded top, custom
 * colour aware) instead of the phone maker's voice popup.
 *
 * Shows the live partial transcript exactly as the recognizer
 * returns it — Bangla speech in Bangla script, English in
 * English, mixed speech as Banglish — plus a level meter fed
 * by the microphone RMS so it is obvious how loud/quiet the
 * voice is. There is no language selector: the recognizer is
 * always given Bangla + English together and detects the
 * spoken language itself. Done sends the transcript, Cancel sends
 * nothing. On error the sheet stays open with Retry, and the
 * phone's own voice screen is only a button here, never
 * launched automatically.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VoiceListeningSheet(
    transcript: String,
    level: Float,
    listening: Boolean,
    error: String?,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    onRetry: () -> Unit,
    onSystemFallback: () -> Unit
) {
    val sheetState =
        rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    // Smooth the raw RMS level so bars/pulse move like a meter,
    // not a flicker. Read in graphicsLayer/size only.
    val animatedLevel by animateFloatAsState(
        targetValue = if (listening) level.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 90),
        label = "voiceLevel"
    )
    ModalBottomSheet(
        onDismissRequest = onCancel,
        modifier = Modifier.adaptiveSheetSize(),
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.surfaceContainerHigh,
        tonalElevation = Depth.DialogElevation
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Pulsing mic disc: grows with voice level.
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .graphicsLayer {
                        val scale = 1f + animatedLevel * 0.18f
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(CircleShape)
                    .background(
                        if (error != null) {
                            colors.errorContainer
                        } else {
                            colors.primaryContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Mic,
                    contentDescription = null,
                    tint = if (error != null) {
                        colors.onErrorContainer
                    } else {
                        colors.onPrimaryContainer
                    },
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.ai_voice_listening),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(14.dp))
            // Live transcript area: fixed minimum height so the
            // sheet does not jump as words arrive.
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp),
                shape = RoundedCornerShape(18.dp),
                color = colors.surface,
                border = cardBorder()
            ) {
                Box(
                    modifier = Modifier.padding(
                        horizontal = 16.dp, vertical = 14.dp
                    ),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (transcript.isBlank()) {
                        Text(
                            text = stringResource(R.string.ai_voice_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = transcript,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurface
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            VoiceLevelMeter(level = animatedLevel)
            Spacer(Modifier.height(16.dp))
            // Error slot always reserved at fixed height so the
            // sheet never jumps when an error appears/clears.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(top = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.error,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        stringResource(R.string.cancel),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (error != null) {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(R.string.ai_retry),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Button(
                        onClick = onDone,
                        enabled = listening,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(R.string.ai_action_done),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            // Fallback slot reserved too (same height with or
            // without error) so buttons never shift.
            Box(
                modifier = Modifier.height(Sizes.ButtonHeight),
                contentAlignment = Alignment.Center
            ) {
                if (error != null) {
                    TextButton(
                        onClick = onSystemFallback,
                        modifier = Modifier.heightIn(
                            min = Sizes.ButtonHeight
                        ),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(
                                R.string.ai_voice_system_fallback
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** Waveform-style level meter: centre bars rise most. */
@Composable
private fun VoiceLevelMeter(level: Float) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.ai_voice_level)
    val barCount = 28
    Row(
        modifier = Modifier
            .height(44.dp)
            .semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(barCount) { index ->
            val centreDistance =
                abs(index - (barCount - 1) / 2f) / (barCount / 2f)
            val shape = 1f - centreDistance * 0.72f
            val barHeight = 5f + 37f * level * shape
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(barHeight.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        colors.primary.copy(
                            alpha = 0.30f + 0.70f * level * shape
                        )
                    )
            )
        }
    }
}

