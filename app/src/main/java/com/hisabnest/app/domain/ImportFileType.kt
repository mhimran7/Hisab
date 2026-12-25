package com.hisabnest.app.domain

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.Locale

/** What an import file actually is, judged by content, not name. */
enum class ImportFileKind { CSV, XLSX, JSON, PDF, IMAGE, UNKNOWN }

/**
 * Import file validation.
 *
 * The picker used to accept every file and anything that was not
 * PDF/XLSX/JSON fell through to the CSV reader, so a JPEG statement
 * photo was decoded as text and shown as a thousand garbage rows.
 * Detection is by magic bytes first (a renamed file still works),
 * then by extension, and text formats must really decode as text:
 * binary content is refused instead of being parsed as CSV.
 */
object ImportFileType {

    fun detect(sourceName: String, bytes: ByteArray): ImportFileKind {
        if (bytes.isEmpty()) return ImportFileKind.UNKNOWN
        val extension = sourceName.substringAfterLast('.', "")
            .lowercase(Locale.ROOT)

        // Magic bytes win over the name.
        if (PdfTextExtractor.isPdf(bytes)) return ImportFileKind.PDF
        if (isImage(bytes)) return ImportFileKind.IMAGE
        if (isZip(bytes)) {
            // XLSX is a zip; a .docx/.zip/.apk is also a zip but is
            // not a spreadsheet, so only spreadsheet-looking names
            // (or no name at all) go to the XLSX reader, which then
            // verifies the workbook structure itself.
            return if (extension == "xlsx" || extension.isEmpty()) {
                ImportFileKind.XLSX
            } else {
                ImportFileKind.UNKNOWN
            }
        }

        // A known binary extension whose magic did not match above
        // is a broken or misnamed binary file, never CSV text.
        if (extension in binaryExtensions) return ImportFileKind.UNKNOWN

        val text = decodeText(bytes) ?: return ImportFileKind.UNKNOWN
        val first = text.firstOrNull { !it.isWhitespace() }
        if (extension == "json" || first == '{' || first == '[') {
            return ImportFileKind.JSON
        }
        if (extension in textExtensions || extension.isEmpty()) {
            // A records file needs columns: at least one delimiter.
            val hasDelimiter = text.any {
                it == ',' || it == ';' || it == '\t' || it == '|'
            }
            return if (hasDelimiter) {
                ImportFileKind.CSV
            } else {
                ImportFileKind.UNKNOWN
            }
        }
        return ImportFileKind.UNKNOWN
    }

    private val binaryExtensions = setOf(
        "pdf", "xlsx", "xls", "jpg", "jpeg", "png", "webp", "gif",
        "bmp", "heic", "heif", "avif", "zip", "docx", "pptx", "apk",
        "mp3", "mp4", "mov", "avi", "mkv", "exe", "bin", "gz", "rar"
    )

    private val textExtensions = setOf("csv", "tsv", "txt")

    /** Decodable statement-photo formats, by magic bytes. */
    fun isImage(bytes: ByteArray): Boolean {
        fun byteAt(index: Int): Int =
            if (index in bytes.indices) bytes[index].toInt() and 0xFF else -1
        fun ascii(from: Int, text: String): Boolean =
            bytes.size >= from + text.length &&
                bytes.copyOfRange(from, from + text.length)
                    .toString(Charsets.US_ASCII) == text

        // JPEG
        if (byteAt(0) == 0xFF && byteAt(1) == 0xD8 && byteAt(2) == 0xFF) {
            return true
        }
        // PNG
        if (byteAt(0) == 0x89 && ascii(1, "PNG")) return true
        // GIF
        if (ascii(0, "GIF87a") || ascii(0, "GIF89a")) return true
        // WebP: RIFF....WEBP
        if (ascii(0, "RIFF") && ascii(8, "WEBP")) return true
        // BMP: "BM" plus zero reserved bytes (so CSV text starting
        // with the letters BM is not taken for an image).
        if (ascii(0, "BM") && bytes.size > 26 &&
            byteAt(6) == 0 && byteAt(7) == 0 &&
            byteAt(8) == 0 && byteAt(9) == 0
        ) {
            return true
        }
        // HEIC / HEIF / AVIF: ISO-BMFF ftyp brand.
        if (ascii(4, "ftyp")) {
            val brand = if (bytes.size >= 12) {
                bytes.copyOfRange(8, 12).toString(Charsets.US_ASCII)
            } else {
                ""
            }
            if (brand in heifBrands) return true
        }
        return false
    }

    private val heifBrands = setOf(
        "heic", "heix", "hevc", "hevx", "heim", "heis",
        "mif1", "mif2", "msf1", "avif", "avis"
    )

    private fun isZip(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 'P'.code.toByte() &&
            bytes[1] == 'K'.code.toByte() &&
            (bytes[2] == 3.toByte() || bytes[2] == 5.toByte() ||
                bytes[2] == 7.toByte())

    /**
     * Strict text decoding for CSV/JSON: UTF-8 (BOM allowed) or
     * UTF-16 with BOM (Excel's "Unicode text"). Returns null for
     * binary content - malformed UTF-8, NUL bytes or other control
     * characters - so it can be refused instead of parsed.
     */
    fun decodeText(bytes: ByteArray): String? {
        if (bytes.isEmpty()) return null
        val charset: java.nio.charset.Charset
        val offset: Int
        when {
            bytes.size >= 2 &&
                bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() -> {
                charset = Charsets.UTF_16LE; offset = 2
            }
            bytes.size >= 2 &&
                bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() -> {
                charset = Charsets.UTF_16BE; offset = 2
            }
            bytes.size >= 3 &&
                bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() &&
                bytes[2] == 0xBF.toByte() -> {
                charset = Charsets.UTF_8; offset = 3
            }
            else -> {
                charset = Charsets.UTF_8; offset = 0
            }
        }
        val text = try {
            charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(
                    ByteBuffer.wrap(bytes, offset, bytes.size - offset)
                )
                .toString()
        } catch (error: Exception) {
            return null
        }
        if (text.isBlank()) return null
        val hasBinaryControl = text.any { char ->
            (char.code < 0x20 && char != '\t' && char != '\n' &&
                char != '\r' && char != '\u000C') ||
                char.code == 0x7F
        }
        return if (hasBinaryControl) null else text
    }
}
