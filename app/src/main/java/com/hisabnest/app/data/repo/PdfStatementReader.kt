package com.hisabnest.app.data.repo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.hisabnest.app.domain.ImageDecode
import com.hisabnest.app.domain.ImportFileType
import com.hisabnest.app.domain.PdfStatementParser
import com.hisabnest.app.domain.PdfStatementRow
import com.hisabnest.app.domain.PdfTextExtractor
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** Why a statement could not be read; UI maps to a message. */
enum class PdfImportError { PASSWORD, NO_ROWS, IMAGE_NO_ROWS, UNREADABLE }

class PdfImportException(val error: PdfImportError) :
    IllegalArgumentException(error.name)

/**
 * Reads a bank PDF statement fully on-device:
 *  1. Embedded text layer first (digital PDFs - exact).
 *  2. Scanned PDFs: pages rendered with PdfRenderer and OCRed with
 *     the existing unbundled ML Kit text model; line bounding boxes
 *     rebuild table rows, wide gaps become tab column separators.
 *
 * Limits: password-protected PDFs are refused (remove the password
 * first); at most [MAX_PAGES] pages are OCRed; blurry scans can
 * misread digits - the import preview is the confirmation step.
 * The PDF never leaves the phone.
 */
object PdfStatementReader {

    private const val MAX_PAGES = 30
    private const val TARGET_WIDTH = 1800
    private const val MAX_HEIGHT = 2600

    suspend fun read(context: Context, bytes: ByteArray): List<PdfStatementRow> {
        if (!PdfTextExtractor.isPdf(bytes)) {
            throw PdfImportException(PdfImportError.UNREADABLE)
        }
        if (PdfTextExtractor.isEncrypted(bytes)) {
            throw PdfImportException(PdfImportError.PASSWORD)
        }
        val embedded = PdfStatementParser.parse(
            PdfTextExtractor.extractLines(bytes)
        )
        if (embedded.isNotEmpty()) return embedded

        val ocrLines = try {
            ocrLines(context, bytes)
        } catch (error: PdfImportException) {
            throw error
        } catch (error: Exception) {
            throw PdfImportException(PdfImportError.UNREADABLE)
        }
        val rows = PdfStatementParser.parse(ocrLines)
        if (rows.isEmpty()) {
            throw PdfImportException(PdfImportError.NO_ROWS)
        }
        return rows
    }

    /**
     * Reads a statement photo/screenshot (JPEG, PNG, WebP, HEIC…)
     * with the same on-device OCR + row parser as scanned PDFs.
     * The image never leaves the phone; the import preview is the
     * confirmation step, since a blurry photo can misread digits.
     */
    suspend fun readImage(bytes: ByteArray): List<PdfStatementRow> {
        if (!ImportFileType.isImage(bytes)) {
            throw PdfImportException(PdfImportError.UNREADABLE)
        }
        val decoded = ImageDecode.decodeScaledBytes(bytes, 2400)
            ?: throw PdfImportException(PdfImportError.UNREADABLE)
        // Small screenshots OCR better enlarged towards page width.
        val bitmap = if (decoded.width in 1 until 1600) {
            val scale = minOf(1600f / decoded.width, 2.5f)
            runCatching {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            }.getOrDefault(decoded)
        } else {
            decoded
        }
        val recognizer = TextRecognition.getClient(
            TextRecognizerOptions.DEFAULT_OPTIONS
        )
        try {
            val lines = try {
                recognizeLines(recognizer, bitmap)
            } catch (error: Exception) {
                throw PdfImportException(PdfImportError.UNREADABLE)
            }
            val rows = PdfStatementParser.parse(lines)
            if (rows.isEmpty()) {
                throw PdfImportException(PdfImportError.IMAGE_NO_ROWS)
            }
            return rows
        } finally {
            recognizer.close()
            if (bitmap !== decoded) decoded.recycle()
            bitmap.recycle()
        }
    }

    private suspend fun ocrLines(
        context: Context,
        bytes: ByteArray
    ): List<String> {
        val temp = File.createTempFile(
            "statement", ".pdf", context.cacheDir
        )
        val recognizer = TextRecognition.getClient(
            TextRecognizerOptions.DEFAULT_OPTIONS
        )
        try {
            temp.writeBytes(bytes)
            val descriptor = ParcelFileDescriptor.open(
                temp, ParcelFileDescriptor.MODE_READ_ONLY
            )
            val renderer = try {
                PdfRenderer(descriptor)
            } catch (error: Exception) {
                descriptor.close()
                // PdfRenderer refuses password-protected files.
                throw PdfImportException(PdfImportError.PASSWORD)
            }
            try {
                val lines = mutableListOf<String>()
                val pageCount = minOf(renderer.pageCount, MAX_PAGES)
                for (index in 0 until pageCount) {
                    val page = renderer.openPage(index)
                    try {
                        val bitmap = renderPage(page)
                        try {
                            lines += recognizeLines(recognizer, bitmap)
                        } finally {
                            bitmap.recycle()
                        }
                    } finally {
                        page.close()
                    }
                }
                return lines
            } finally {
                renderer.close()
                descriptor.close()
            }
        } finally {
            recognizer.close()
            temp.delete()
        }
    }

    private fun renderPage(page: PdfRenderer.Page): Bitmap {
        val scale = TARGET_WIDTH.toFloat() /
            page.width.coerceAtLeast(1)
        val width = TARGET_WIDTH
        val height = (page.height * scale).toInt()
            .coerceIn(1, MAX_HEIGHT)
        val bitmap = Bitmap.createBitmap(
            width, height, Bitmap.Config.ARGB_8888
        )
        bitmap.eraseColor(Color.WHITE)
        page.render(
            bitmap, null, null,
            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
        )
        return bitmap
    }

    private data class OcrLine(
        val text: String,
        val left: Int,
        val right: Int,
        val centerY: Int,
        val height: Int
    )

    private suspend fun recognizeLines(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        bitmap: Bitmap
    ): List<String> {
        val text = suspendCancellableCoroutine { continuation ->
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { result ->
                    if (continuation.isActive) {
                        continuation.resume(result)
                    }
                }
                .addOnFailureListener { error ->
                    if (continuation.isActive) {
                        continuation.resumeWithException(error)
                    }
                }
        }
        val ocrLines = text.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val box = line.boundingBox ?: return@mapNotNull null
                OcrLine(
                    text = line.text.trim(),
                    left = box.left,
                    right = box.right,
                    centerY = box.centerY(),
                    height = box.height().coerceAtLeast(1)
                )
            }
        }.filter { it.text.isNotBlank() }
            .sortedWith(compareBy({ it.centerY }, { it.left }))

        // Group lines sharing a table row (similar vertical centre),
        // order left-to-right, wide horizontal gaps become tabs so
        // the parser can use the header's debit/credit columns.
        val rows = mutableListOf<MutableList<OcrLine>>()
        for (line in ocrLines) {
            val row = rows.lastOrNull()
            val anchor = row?.firstOrNull()
            if (row != null && anchor != null &&
                kotlin.math.abs(line.centerY - anchor.centerY) <=
                maxOf(anchor.height, line.height) * 3 / 5
            ) {
                row += line
            } else {
                rows += mutableListOf(line)
            }
        }
        return rows.map { row ->
            val sorted = row.sortedBy { it.left }
            val builder = StringBuilder()
            var previous: OcrLine? = null
            for (line in sorted) {
                val prev = previous
                if (prev != null) {
                    val gap = line.left - prev.right
                    builder.append(if (gap > 48) '\t' else ' ')
                }
                builder.append(line.text)
                previous = line
            }
            builder.toString()
        }
    }
}
