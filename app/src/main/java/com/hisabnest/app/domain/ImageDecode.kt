package com.hisabnest.app.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer

/**
 * Shared photo decoding for receipt/warranty images.
 *
 * ImageDecoder (API 28+) handles HEIC/HEIF, WebP and EXIF
 * orientation and downscales while decoding, so a 50MP camera
 * photo never lands in memory at full size. Older phones fall
 * back to sampled BitmapFactory plus manual EXIF rotation.
 * Returns null only when the image truly cannot be read.
 */
object ImageDecode {

    fun decodeScaled(
        context: Context,
        uri: Uri,
        maxSide: Int = 1600
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= 28) {
            runCatching {
                val source =
                    ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val longSide = maxOf(info.size.width, info.size.height)
                    if (longSide > maxSide) {
                        val scale = maxSide.toFloat() / longSide
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt()
                                .coerceAtLeast(1),
                            (info.size.height * scale).toInt()
                                .coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull()?.let { return it }
        }
        return decodeWithBitmapFactory(context, uri, maxSide)
    }

    /** Same scaled decode for an image already read into memory. */
    fun decodeScaledBytes(
        bytes: ByteArray,
        maxSide: Int = 2400
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= 28) {
            runCatching {
                val source =
                    ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val longSide = maxOf(info.size.width, info.size.height)
                    if (longSide > maxSide) {
                        val scale = maxSide.toFloat() / longSide
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt()
                                .coerceAtLeast(1),
                            (info.size.height * scale).toInt()
                                .coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull()?.let { return it }
        }
        var sample = 1
        repeat(4) {
            val bitmap = runCatching {
                val bounds = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeByteArray(
                    bytes, 0, bytes.size, bounds
                )
                var needed = sample
                while (maxOf(bounds.outWidth, bounds.outHeight) /
                    needed > maxSide
                ) {
                    needed *= 2
                }
                BitmapFactory.decodeByteArray(
                    bytes, 0, bytes.size,
                    BitmapFactory.Options().apply {
                        inSampleSize = needed
                    }
                )
            }.getOrNull()
            if (bitmap != null) {
                return applyExifOrientation(bytes, bitmap)
                    .let { scaleDown(it, maxSide) }
            }
            sample *= 2
        }
        return null
    }

    private fun applyExifOrientation(
        bytes: ByteArray,
        bitmap: Bitmap
    ): Bitmap {
        val orientation = runCatching {
            ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 ->
                matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 ->
                matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 ->
                matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL ->
                matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL ->
                matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
            )
        }.getOrDefault(bitmap)
    }

    private fun decodeWithBitmapFactory(
        context: Context,
        uri: Uri,
        maxSide: Int
    ): Bitmap? {
        var sample = 1
        // Retry with a bigger sample on OOM / huge images.
        repeat(4) {
            val bitmap = runCatching {
                val bounds = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var needed = sample
                while (maxOf(bounds.outWidth, bounds.outHeight) /
                    needed > maxSide
                ) {
                    needed *= 2
                }
                val options = BitmapFactory.Options().apply {
                    inSampleSize = needed
                }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, options)
                }
            }.getOrNull()
            if (bitmap != null) {
                return applyExifOrientation(context, uri, bitmap)
                    .let { scaleDown(it, maxSide) }
            }
            sample *= 2
        }
        return null
    }

    private fun applyExifOrientation(
        context: Context,
        uri: Uri,
        bitmap: Bitmap
    ): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 ->
                matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 ->
                matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 ->
                matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL ->
                matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL ->
                matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
            )
        }.getOrDefault(bitmap)
    }

    private fun scaleDown(bitmap: Bitmap, maxSide: Int): Bitmap {
        val longSide = maxOf(bitmap.width, bitmap.height)
        if (longSide <= maxSide) return bitmap
        val scale = maxSide.toFloat() / longSide
        return runCatching {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        }.getOrDefault(bitmap)
    }
}
