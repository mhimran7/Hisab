package com.hisabnest.app.ui.common

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlin.math.max

/**
 * Pinch-zoom photo with clamped pan: the image can never be dragged
 * outside its frame. At fit scale (1x) pan is locked to centre;
 * zoomed in, pan is limited to the overflow on each axis.
 * Double tap toggles fit / 2.5x and recentres.
 */
@Composable
fun ZoomableImage(
    bitmap: Bitmap,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    fun clamp(value: Offset, forScale: Float): Offset {
        if (containerSize.width == 0 || containerSize.height == 0) {
            return Offset.Zero
        }
        val maxX = max(0f, (containerSize.width * forScale -
            containerSize.width) / 2f)
        val maxY = max(0f, (containerSize.height * forScale -
            containerSize.height) / 2f)
        return Offset(
            value.x.coerceIn(-maxX, maxX),
            value.y.coerceIn(-maxY, maxY)
        )
    }

    val transformState = rememberTransformableState { zoomChange,
        panChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 6f)
        scale = newScale
        offset = clamp(offset + panChange, newScale)
    }

    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    Image(
        bitmap = imageBitmap,
        contentDescription = contentDescription,
        modifier = modifier
            .onSizeChanged { containerSize = it }
            // Layer-phase reads: pinch/pan updates the layer
            // without recomposing the image every gesture frame.
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    if (scale > 1f) {
                        scale = 1f
                        offset = Offset.Zero
                    } else {
                        scale = 2.5f
                        offset = clamp(Offset.Zero, 2.5f)
                    }
                })
            }
            .transformable(transformState),
        contentScale = ContentScale.Fit
    )
}
