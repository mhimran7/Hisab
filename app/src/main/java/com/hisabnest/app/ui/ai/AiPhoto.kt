package com.hisabnest.app.ui.ai

import android.graphics.Bitmap
import android.util.Base64
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * AI chat photo upload helpers: on-device OCR (unbundled ML Kit
 * text recognition, Latin script — the same Play-services model
 * delivery as the loyalty barcode scanner) and the downscale +
 * JPEG compression applied before a photo may go to Gemini.
 * Nothing here uploads anything; the caller decides.
 */

/** True when ML Kit's unbundled OCR model is still downloading. */
internal fun isOcrModelPreparing(error: Throwable): Boolean =
    error is MlKitException &&
        error.errorCode == MlKitException.UNAVAILABLE

/**
 * Reads all text in [bitmap] on-device. Returns the recognized
 * text (possibly blank when the photo has no readable text) and
 * throws on a real OCR failure, so the caller can tell the user
 * instead of failing silently. The recognizer is always closed.
 */
internal suspend fun recognizePhotoText(bitmap: Bitmap): String {
    val recognizer = TextRecognition.getClient(
        TextRecognizerOptions.DEFAULT_OPTIONS
    )
    try {
        return suspendCancellableCoroutine { continuation ->
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { text ->
                    if (continuation.isActive) {
                        continuation.resume(text.text)
                    }
                }
                .addOnFailureListener { error ->
                    if (continuation.isActive) {
                        continuation.resumeWithException(error)
                    }
                }
        }
    } finally {
        recognizer.close()
    }
}

/**
 * Downscales so the long side is at most [maxSide] px and
 * compresses to JPEG, returning base64 for Gemini inlineData.
 * The caller's bitmap (the chat preview) is never recycled; only
 * a scaled copy made here is.
 */
internal fun photoJpegBase64(
    bitmap: Bitmap,
    maxSide: Int = 1600,
    quality: Int = 80
): String {
    val longSide = maxOf(bitmap.width, bitmap.height)
    val scaled = if (longSide > maxSide) {
        val scale = maxSide.toFloat() / longSide
        Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true
        )
    } else {
        bitmap
    }
    try {
        val out = ByteArrayOutputStream()
        check(
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        ) { "Photo could not be compressed" }
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } finally {
        if (scaled !== bitmap) scaled.recycle()
    }
}
