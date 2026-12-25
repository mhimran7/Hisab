package com.hisabnest.app.domain

import com.hisabnest.app.core.Currencies
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * M6 pure data-port logic: CSV / JSON / XLSX formats, backup encryption
 * and import parsing. No Android or Room types here, so every format is
 * unit-testable. Money stays Long minor units; decimal text is produced
 * from minor units with BigDecimal, never Float/Double formatting.
 */

// ---------------------------------------------------------------- JSON

/** Minimal strict JSON reader/writer (objects, arrays, strings, numbers). */
object JsonMini {

    fun write(value: Any?): String {
        val out = StringBuilder()
        writeValue(value, out)
        return out.toString()
    }

    private fun writeValue(value: Any?, out: StringBuilder) {
        when (value) {
            null -> out.append("null")
            is Boolean -> out.append(if (value) "true" else "false")
            is Int -> out.append(value)
            is Long -> out.append(value)
            is Double -> {
                require(value.isFinite()) { "Non-finite number cannot be written as JSON" }
                out.append(BigDecimal.valueOf(value).stripTrailingZeros().toPlainString())
            }
            is String -> writeString(value, out)
            is Map<*, *> -> {
                out.append('{')
                var first = true
                for ((key, item) in value) {
                    if (!first) out.append(',')
                    first = false
                    writeString(key.toString(), out)
                    out.append(':')
                    writeValue(item, out)
                }
                out.append('}')
            }
            is Iterable<*> -> {
                out.append('[')
                var first = true
                for (item in value) {
                    if (!first) out.append(',')
                    first = false
                    writeValue(item, out)
                }
                out.append(']')
            }
            else -> throw IllegalArgumentException(
                "Unsupported JSON value type: ${value.javaClass.simpleName}"
            )
        }
    }

    private fun writeString(text: String, out: StringBuilder) {
        out.append('"')
        for (ch in text) {
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                else -> {
                    if (ch.code < 0x20) {
                        out.append(String.format(Locale.ROOT, "\\u%04x", ch.code))
                    } else {
                        out.append(ch)
                    }
                }
            }
        }
        out.append('"')
    }

    /** Parses strictly; trailing content or malformed input throws. */
    fun parse(text: String): Any? {
        val parser = Parser(text)
        parser.skipWhitespace()
        val value = parser.parseValue()
        parser.skipWhitespace()
        require(parser.atEnd()) { "Trailing content after JSON value" }
        return value
    }

    private class Parser(private val text: String) {
        private var index = 0

        fun atEnd(): Boolean = index >= text.length

        fun skipWhitespace() {
            while (index < text.length && text[index] in " \t\n\r") index++
        }

        fun parseValue(depth: Int = 0): Any? {
            require(depth <= 100) { "JSON is nested too deeply" }
            require(index < text.length) { "Unexpected end of JSON" }
            return when (text[index]) {
                '{' -> parseObject(depth)
                '[' -> parseArray(depth)
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                else -> parseNumber()
            }
        }

        private fun parseLiteral(word: String, value: Any?): Any? {
            require(text.startsWith(word, index)) { "Invalid JSON literal" }
            index += word.length
            return value
        }

        private fun parseObject(depth: Int): Map<String, Any?> {
            index++ // {
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (index < text.length && text[index] == '}') {
                index++
                return map
            }
            while (true) {
                skipWhitespace()
                require(index < text.length && text[index] == '"') {
                    "JSON object key must be a string"
                }
                val key = parseString()
                skipWhitespace()
                require(index < text.length && text[index] == ':') {
                    "Expected ':' in JSON object"
                }
                index++
                skipWhitespace()
                map[key] = parseValue(depth + 1)
                skipWhitespace()
                require(index < text.length) { "Unterminated JSON object" }
                when (text[index]) {
                    ',' -> index++
                    '}' -> {
                        index++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' in JSON")
                }
            }
        }

        private fun parseArray(depth: Int): List<Any?> {
            index++ // [
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (index < text.length && text[index] == ']') {
                index++
                return list
            }
            while (true) {
                skipWhitespace()
                list += parseValue(depth + 1)
                skipWhitespace()
                require(index < text.length) { "Unterminated JSON array" }
                when (text[index]) {
                    ',' -> index++
                    ']' -> {
                        index++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' in JSON")
                }
            }
        }

        private fun parseString(): String {
            index++ // opening quote
            val out = StringBuilder()
            while (index < text.length) {
                val ch = text[index++]
                when (ch) {
                    '"' -> return out.toString()
                    '\\' -> {
                        require(index < text.length) { "Unterminated JSON escape" }
                        when (val esc = text[index++]) {
                            '"' -> out.append('"')
                            '\\' -> out.append('\\')
                            '/' -> out.append('/')
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000C')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'u' -> {
                                require(index + 4 <= text.length) {
                                    "Bad unicode escape in JSON"
                                }
                                val hex = text.substring(index, index + 4)
                                index += 4
                                out.append(hex.toInt(16).toChar())
                            }
                            else -> throw IllegalArgumentException(
                                "Bad JSON escape: \\$esc"
                            )
                        }
                    }
                    else -> {
                        require(ch.code >= 0x20) { "Control character in JSON string" }
                        out.append(ch)
                    }
                }
            }
            throw IllegalArgumentException("Unterminated JSON string")
        }

        private fun parseNumber(): Any {
            val start = index
            if (index < text.length && text[index] == '-') index++
            var sawDigit = false
            var isDecimal = false
            while (index < text.length) {
                val ch = text[index]
                when {
                    ch.isDigit() -> {
                        sawDigit = true
                        index++
                    }
                    ch == '.' || ch == 'e' || ch == 'E' || ch == '+' || ch == '-' -> {
                        if (ch == '.' || ch == 'e' || ch == 'E') isDecimal = true
                        index++
                    }
                    else -> break
                }
            }
            require(sawDigit) { "Invalid JSON number" }
            val raw = text.substring(start, index)
            return if (isDecimal) {
                raw.toDoubleOrNull()
                    ?: throw IllegalArgumentException("Invalid JSON number: $raw")
            } else {
                raw.toLongOrNull()
                    ?: raw.toDoubleOrNull()
                    ?: throw IllegalArgumentException("Invalid JSON number: $raw")
            }
        }
    }
}

// ----------------------------------------------------------------- CSV

object CsvFormat {

    /** UTF-8 BOM so Excel shows Bangla text correctly. */
    const val BOM = "\uFEFF"

    fun write(rows: List<List<String>>, delimiter: Char = ','): String {
        val out = StringBuilder()
        out.append(BOM)
        for (row in rows) {
            out.append(row.joinToString(delimiter.toString()) { escape(it, delimiter) })
            out.append("\r\n")
        }
        return out.toString()
    }

    fun escape(field: String, delimiter: Char = ','): String {
        val safe = if (field.firstOrNull() in listOf('=', '+', '-', '@')) {
            "'" + field
        } else field
        val needsQuotes = safe.any {
            it == delimiter || it == '"' || it == '\n' || it == '\r'
        }
        if (!needsQuotes) return safe
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }

    /** Full CSV parser: quoted fields, embedded delimiters/newlines, CRLF. */
    fun parse(text: String, delimiter: Char = ','): List<List<String>> {
        val input = text.removePrefix(BOM)
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        var field = StringBuilder()
        var inQuotes = false
        var fieldQuoted = false
        var i = 0
        fun endField() {
            row += field.toString()
            field = StringBuilder()
            fieldQuoted = false
        }
        fun endRow() {
            endField()
            if (row.size > 1 || row.firstOrNull()?.isNotEmpty() == true) {
                rows += row
            }
            row = mutableListOf()
        }
        while (i < input.length) {
            val ch = input[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < input.length && input[i + 1] == '"') {
                            field.append('"')
                            i += 2
                        } else {
                            inQuotes = false
                            i++
                        }
                    } else {
                        field.append(ch)
                        i++
                    }
                }
                ch == '"' && field.isEmpty() && !fieldQuoted -> {
                    inQuotes = true
                    fieldQuoted = true
                    i++
                }
                ch == delimiter -> {
                    endField()
                    i++
                }
                ch == '\r' -> {
                    endRow()
                    i++
                    if (i < input.length && input[i] == '\n') i++
                }
                ch == '\n' -> {
                    endRow()
                    i++
                }
                else -> {
                    field.append(ch)
                    i++
                }
            }
        }
        require(!inQuotes) { "Unterminated quoted CSV field" }
        if (field.isNotEmpty() || row.isNotEmpty() || fieldQuoted) endRow()
        return rows
    }

    /** Picks the delimiter that yields the most columns on the first line. */
    fun detectDelimiter(text: String): Char {
        val firstLine = text.removePrefix(BOM).lineSequence().firstOrNull().orEmpty()
        return listOf(',', ';', '\t', '|')
            .maxByOrNull { candidate ->
                runCatching { parse(firstLine, candidate).firstOrNull()?.size ?: 0 }
                    .getOrDefault(0)
            } ?: ','
    }
}

// ------------------------------------------------------- money as text

object DecimalText {

    /** Exact decimal string for minor units, e.g. 120050 BDT -> "1200.50". */
    fun minorToDecimal(minor: Long, currency: String): String {
        val units = Currencies.of(currency).minorUnits
        return BigDecimal.valueOf(minor, units).toPlainString()
    }

    /** Converts Bangla / Arabic-Indic digits to ASCII digits. */
    fun normalizeDigits(text: String): String {
        val out = StringBuilder(text.length)
        for (ch in text) {
            out.append(
                when (ch) {
                    in '০'..'৯' -> ('0' + (ch - '০'))
                    in '٠'..'٩' -> ('0' + (ch - '٠'))
                    in '۰'..'۹' -> ('0' + (ch - '۰'))
                    else -> ch
                }
            )
        }
        return out.toString()
    }

    /**
     * Parses an imported amount: "1,200.50", "1200", "-350", "(350)",
     * "৳1,200", "১,২০০.৫০", "1200.50 BDT", decimal comma "1200,50".
     * Returns signed minor units, or null when not a number.
     */
    fun parseAmountMinor(raw: String, currency: String): Long? {
        var text = normalizeDigits(raw).trim()
        if (text.isEmpty()) return null
        var negative = false
        if (text.startsWith("(") && text.endsWith(")")) {
            negative = true
            text = text.substring(1, text.length - 1).trim()
        }
        // Strip currency symbols and trailing/leading currency words.
        text = text.replace(Regex("[৳$€£₹¥]"), "").trim()
        text = text.replace(
            Regex("(?i)^(BDT|USD|EUR|GBP|INR|TK|TAKA)\\s*"), ""
        ).replace(
            Regex("(?i)\\s*(BDT|USD|EUR|GBP|INR|TK|TAKA)$"), ""
        ).trim()
        text = text.replace(" ", "").replace("\u00A0", "")
        if (text.startsWith("+")) text = text.substring(1)
        if (text.startsWith("-")) {
            negative = true
            text = text.substring(1)
        }
        if (text.isEmpty() || text.any { !it.isDigit() && it != ',' && it != '.' }) {
            return null
        }
        val normalized = when {
            text.contains(',') && text.contains('.') -> text.replace(",", "")
            text.contains(',') -> {
                val parts = text.split(',')
                if (parts.size == 2 && parts[1].length in 1..2) {
                    parts[0] + "." + parts[1] // decimal comma
                } else {
                    text.replace(",", "") // thousands separators
                }
            }
            else -> text
        }
        val decimal = runCatching { BigDecimal(normalized) }.getOrNull() ?: return null
        val units = Currencies.of(currency).minorUnits
        val minor = runCatching {
            decimal.setScale(units, RoundingMode.HALF_UP)
                .movePointRight(units)
                .longValueExact()
        }.getOrNull() ?: return null
        return if (negative) -minor else minor
    }
}

// ------------------------------------------------------------ XLSX I/O

/**
 * Hand-written OOXML spreadsheet (no library). Writer emits inline
 * strings + numeric cells; reader understands shared strings, inline
 * strings and plain values from Excel/LibreOffice/Google Sheets files.
 */
object XlsxFormat {

    data class Sheet(val name: String, val rows: List<List<String>>, val numericColumns: Set<Int> = emptySet())

    fun write(sheets: List<Sheet>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun entry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            entry("[Content_Types].xml", contentTypes(sheets.size))
            entry("_rels/.rels", rootRels())
            entry("xl/workbook.xml", workbook(sheets))
            entry("xl/_rels/workbook.xml.rels", workbookRels(sheets.size))
            entry("xl/styles.xml", styles())
            sheets.forEachIndexed { index, sheet ->
                entry("xl/worksheets/sheet${index + 1}.xml", sheetXml(sheet))
            }
        }
        return out.toByteArray()
    }

    private fun contentTypes(sheetCount: Int): String {
        val sheets = (1..sheetCount).joinToString("") {
            "<Override PartName=\"/xl/worksheets/sheet$it.xml\" " +
                "ContentType=\"application/vnd.openxmlformats-officedocument." +
                "spreadsheetml.worksheet+xml\"/>"
        }
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
            "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-" +
            "package.relationships+xml\"/>" +
            "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
            "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd." +
            "openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
            "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd." +
            "openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
            sheets + "</Types>"
    }

    private fun rootRels(): String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/" +
            "relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas." +
            "openxmlformats.org/officeDocument/2006/relationships/officeDocument\" " +
            "Target=\"xl/workbook.xml\"/></Relationships>"

    private fun workbook(sheets: List<Sheet>): String {
        val entries = sheets.mapIndexed { index, sheet ->
            "<sheet name=\"${xmlEscape(sheet.name.take(31))}\" sheetId=\"${index + 1}\" " +
                "r:id=\"rId${index + 1}\"/>"
        }.joinToString("")
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
            "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
            "<sheets>$entries</sheets></workbook>"
    }

    private fun workbookRels(sheetCount: Int): String {
        val sheets = (1..sheetCount).joinToString("") {
            "<Relationship Id=\"rId$it\" Type=\"http://schemas.openxmlformats.org/" +
                "officeDocument/2006/relationships/worksheet\" " +
                "Target=\"worksheets/sheet$it.xml\"/>"
        }
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/" +
            "relationships\">$sheets" +
            "<Relationship Id=\"rId${sheetCount + 1}\" Type=\"http://schemas." +
            "openxmlformats.org/officeDocument/2006/relationships/styles\" " +
            "Target=\"styles.xml\"/></Relationships>"
    }

    private fun styles(): String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
            "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
            "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>" +
            "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill>" +
            "<fill><patternFill patternType=\"gray125\"/></fill></fills>" +
            "<borders count=\"1\"><border/></borders>" +
            "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" " +
            "borderId=\"0\"/></cellStyleXfs>" +
            "<cellXfs count=\"2\">" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
            "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" " +
            "applyFont=\"1\"/></cellXfs></styleSheet>"

    private fun sheetXml(sheet: Sheet): String {
        val out = StringBuilder()
        out.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        out.append(
            "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
        )
        out.append("<sheetViews><sheetView workbookViewId=\"0\">" +
            "<pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" " +
            "state=\"frozen\"/></sheetView></sheetViews>")
        out.append("<sheetData>")
        sheet.rows.forEachIndexed { rowIndex, row ->
            out.append("<row r=\"${rowIndex + 1}\">")
            row.forEachIndexed { colIndex, value ->
                val ref = columnLetters(colIndex) + (rowIndex + 1)
                val style = if (rowIndex == 0) " s=\"1\"" else ""
                val numeric = rowIndex > 0 && colIndex in sheet.numericColumns &&
                    value.isNotEmpty() &&
                    runCatching { BigDecimal(value) }.isSuccess
                if (numeric) {
                    out.append("<c r=\"$ref\"$style><v>$value</v></c>")
                } else if (value.isEmpty()) {
                    out.append("<c r=\"$ref\"$style/>")
                } else {
                    out.append(
                        "<c r=\"$ref\"$style t=\"inlineStr\"><is><t xml:space=\"preserve\">" +
                            xmlEscape(value) + "</t></is></c>"
                    )
                }
            }
            out.append("</row>")
        }
        out.append("</sheetData></worksheet>")
        return out.toString()
    }

    fun columnLetters(index: Int): String {
        var remaining = index
        val letters = StringBuilder()
        do {
            letters.append('A' + (remaining % 26))
            remaining = remaining / 26 - 1
        } while (remaining >= 0)
        return letters.reverse().toString()
    }

    fun columnIndex(letters: String): Int {
        var result = 0
        for (ch in letters) {
            if (ch !in 'A'..'Z') break
            result = result * 26 + (ch - 'A' + 1)
            require(result <= 256) { "Spreadsheet has too many columns" }
        }
        return result - 1
    }

    fun xmlEscape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    fun xmlUnescape(text: String): String {
        var result = text
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
        result = Regex("&#x([0-9a-fA-F]+);").replace(result) {
            it.groupValues[1].toInt(16).toChar().toString()
        }
        result = Regex("&#(\\d+);").replace(result) {
            it.groupValues[1].toInt().toChar().toString()
        }
        return result.replace("&amp;", "&")
    }

    /** Reads the first sheet of an .xlsx file into rows of strings. */
    fun readFirstSheet(bytes: ByteArray): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            var count = 0
            while (entry != null) {
                count++
                require(count <= 200) { "Spreadsheet has too many parts" }
                if (!entry.isDirectory) {
                    val out = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        total += read
                        require(total <= 32L * 1024 * 1024) {
                            "Spreadsheet part is too large"
                        }
                        out.write(buffer, 0, read)
                    }
                    entries[entry.name] = out.toByteArray()
                }
                entry = zip.nextEntry
            }
        }
        require(entries.isNotEmpty()) { "Not a valid XLSX file" }
        val sharedStrings = entries["xl/sharedStrings.xml"]
            ?.toString(Charsets.UTF_8)
            ?.let { parseSharedStrings(it) }
            ?: emptyList()
        val sheetPath = firstSheetPath(entries)
            ?: throw IllegalArgumentException("No worksheet found in XLSX file")
        val sheetXml = entries[sheetPath]?.toString(Charsets.UTF_8)
            ?: throw IllegalArgumentException("Worksheet is missing in XLSX file")
        return parseSheet(sheetXml, sharedStrings)
    }

    private fun firstSheetPath(entries: Map<String, ByteArray>): String? {
        val workbook = entries["xl/workbook.xml"]?.toString(Charsets.UTF_8)
        val rels = entries["xl/_rels/workbook.xml.rels"]?.toString(Charsets.UTF_8)
        if (workbook != null && rels != null) {
            val sheetTag = Regex("<sheet\\b[^>]*>").find(workbook)?.value
            val relId = sheetTag?.let {
                Regex("r:id=\"([^\"]+)\"").find(it)?.groupValues?.get(1)
            }
            if (relId != null) {
                for (rel in Regex("<Relationship\\b[^>]*>").findAll(rels)) {
                    val tag = rel.value
                    val id = Regex("Id=\"([^\"]+)\"").find(tag)?.groupValues?.get(1)
                    if (id == relId) {
                        val target = Regex("Target=\"([^\"]+)\"")
                            .find(tag)?.groupValues?.get(1)
                        if (target != null) {
                            val normalized = target.removePrefix("/")
                                .removePrefix("xl/")
                            return "xl/$normalized"
                        }
                    }
                }
            }
        }
        return entries.keys
            .filter { it.startsWith("xl/worksheets/") && it.endsWith(".xml") }
            .sorted()
            .firstOrNull()
    }

    private fun parseSharedStrings(xml: String): List<String> {
        val result = mutableListOf<String>()
        for (si in Regex("(?s)<si>(.*?)</si>").findAll(xml)) {
            val text = Regex("(?s)<t[^>]*>(.*?)</t>")
                .findAll(si.groupValues[1])
                .joinToString("") { xmlUnescape(it.groupValues[1]) }
            result += text
        }
        return result
    }

    private fun parseSheet(xml: String, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val rowRegex = Regex("(?s)<row\\b[^>]*>(.*?)</row>|<row\\b[^>]*/>")
        val cellRegex = Regex("(?s)<c\\b([^>]*)>(.*?)</c>|<c\\b([^>]*)/>")
        for (rowMatch in rowRegex.findAll(xml)) {
            val rowBody = rowMatch.groupValues[1]
            val cells = mutableMapOf<Int, String>()
            var nextColumn = 0
            for (cellMatch in cellRegex.findAll(rowBody)) {
                val attrs = cellMatch.groupValues[1].ifEmpty { cellMatch.groupValues[3] }
                val body = cellMatch.groupValues[2]
                val ref = Regex("r=\"([A-Z]+)\\d+\"").find(attrs)?.groupValues?.get(1)
                val column = ref?.let { columnIndex(it) } ?: nextColumn
                nextColumn = column + 1
                val type = Regex("t=\"([^\"]+)\"").find(attrs)?.groupValues?.get(1)
                val value = when (type) {
                    "s" -> {
                        val index = Regex("(?s)<v>(.*?)</v>").find(body)
                            ?.groupValues?.get(1)?.trim()?.toIntOrNull()
                        index?.let { sharedStrings.getOrNull(it) } ?: ""
                    }
                    "inlineStr" -> Regex("(?s)<t[^>]*>(.*?)</t>")
                        .findAll(body)
                        .joinToString("") { xmlUnescape(it.groupValues[1]) }
                    "str", "e" -> Regex("(?s)<v>(.*?)</v>").find(body)
                        ?.let { xmlUnescape(it.groupValues[1]) } ?: ""
                    "b" -> {
                        val raw = Regex("(?s)<v>(.*?)</v>").find(body)
                            ?.groupValues?.get(1)?.trim()
                        if (raw == "1") "TRUE" else "FALSE"
                    }
                    else -> Regex("(?s)<v>(.*?)</v>").find(body)
                        ?.groupValues?.get(1)?.trim() ?: ""
                }
                cells[column] = value
            }
            val width = (cells.keys.maxOrNull() ?: -1) + 1
            val row = (0 until width).map { cells[it] ?: "" }
            if (row.any { it.isNotBlank() }) rows += row
        }
        return rows
    }
}

// ------------------------------------------------------- backup crypto

/**
 * Password encryption for .bak files: PBKDF2-HMAC-SHA256 (210k rounds)
 * deriving an AES-256-GCM key. Salt and IV travel in the file header,
 * so the backup restores on any phone with the password alone.
 */
object BackupCrypto {
    const val ITERATIONS = 210_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    data class Encrypted(val salt: ByteArray, val iv: ByteArray, val cipherText: ByteArray) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Encrypted) return false
            return salt.contentEquals(other.salt) && iv.contentEquals(other.iv) &&
                cipherText.contentEquals(other.cipherText)
        }

        override fun hashCode(): Int =
            salt.contentHashCode() * 31 + iv.contentHashCode() * 7 +
                cipherText.contentHashCode()
    }

    fun encrypt(plain: ByteArray, password: CharArray): Encrypted {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            deriveKey(password, salt, ITERATIONS),
            GCMParameterSpec(GCM_TAG_BITS, iv)
        )
        return Encrypted(salt, iv, cipher.doFinal(plain))
    }

    /** Throws AEADBadTagException on a wrong password or corrupt file. */
    fun decrypt(
        cipherText: ByteArray,
        password: CharArray,
        salt: ByteArray,
        iv: ByteArray,
        iterations: Int = ITERATIONS
    ): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            deriveKey(password, salt, iterations),
            GCMParameterSpec(GCM_TAG_BITS, iv)
        )
        return cipher.doFinal(cipherText)
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int) =
        SecretKeySpec(
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(PBEKeySpec(password, salt, iterations, KEY_BITS))
                .encoded,
            "AES"
        )

    fun toBase64(bytes: ByteArray): String =
        Base64.getEncoder().withoutPadding().encodeToString(bytes)

    fun fromBase64(text: String): ByteArray =
        Base64.getMimeDecoder().decode(text)
}

// --------------------------------------------------------- import help

enum class ImportDateFormat { AUTO, DMY, MDY, YMD, EXCEL_SERIAL }

object ImportParse {

    /**
     * Parses an imported date. AUTO tries ISO, day-first, month-name and
     * epoch forms, then an Excel serial number. Returns epoch millis at
     * local midnight (or the parsed time when present), or null.
     */
    fun parseDateMillis(
        raw: String,
        format: ImportDateFormat = ImportDateFormat.AUTO,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        val text = DecimalText.normalizeDigits(raw).trim()
        if (text.isEmpty()) return null

        // Epoch seconds / millis.
        if (Regex("^\\d{10}$").matches(text)) {
            return text.toLongOrNull()?.times(1000L)
        }
        if (Regex("^\\d{13}$").matches(text)) {
            return text.toLongOrNull()
        }

        if (format == ImportDateFormat.EXCEL_SERIAL ||
            (format == ImportDateFormat.AUTO && isExcelSerial(text))
        ) {
            excelSerialToMillis(text, timeZone)?.let { return it }
            if (format == ImportDateFormat.EXCEL_SERIAL) return null
        }

        val patterns = when (format) {
            ImportDateFormat.DMY -> listOf(
                "dd/MM/yyyy HH:mm", "dd/MM/yyyy", "dd-MM-yyyy HH:mm", "dd-MM-yyyy",
                "dd.MM.yyyy", "d/M/yyyy", "d-M-yyyy"
            )
            ImportDateFormat.MDY -> listOf(
                "MM/dd/yyyy HH:mm", "MM/dd/yyyy", "M/d/yyyy", "MM-dd-yyyy"
            )
            ImportDateFormat.YMD -> listOf(
                "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd",
                "yyyy/MM/dd HH:mm", "yyyy/MM/dd"
            )
            else -> listOf(
                "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd",
                "yyyy/MM/dd HH:mm", "yyyy/MM/dd",
                "dd/MM/yyyy HH:mm", "dd/MM/yyyy", "dd-MM-yyyy HH:mm", "dd-MM-yyyy",
                "dd.MM.yyyy", "d/M/yyyy", "d-M-yyyy",
                "dd MMM yyyy", "d MMM yyyy", "MMM dd, yyyy", "MMM d, yyyy",
                "dd MMMM yyyy", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm"
            )
        }
        for (pattern in patterns) {
            val parser = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                isLenient = false
                this.timeZone = timeZone
            }
            val parsed = runCatching { parser.parse(text) }.getOrNull()
            if (parsed != null) return parsed.time
        }
        return null
    }

    private fun isExcelSerial(text: String): Boolean {
        val value = text.toDoubleOrNull() ?: return false
        // 20000 = 1954, 80000 = 2119; plain years/counts stay out.
        return value in 20000.0..80000.0 && text.contains('.')
    }

    fun excelSerialToMillis(text: String, timeZone: TimeZone): Long? {
        val serial = text.toDoubleOrNull() ?: return null
        if (serial < 1.0 || serial > 200000.0) return null
        // Excel epoch 1899-12-30 (absorbs the 1900 leap-year bug).
        val base = Calendar.getInstance(timeZone).apply {
            clear()
            set(1899, Calendar.DECEMBER, 30, 0, 0, 0)
        }
        val millis = (serial * 24.0 * 60.0 * 60.0 * 1000.0).toLong()
        return base.timeInMillis + millis
    }

    /** Maps free-text type values (English/Bangla) to a record type. */
    fun parseType(raw: String, signedAmountMinor: Long?): String? {
        val text = raw.trim().lowercase(Locale.ROOT)
        if (text.isEmpty()) {
            return when {
                signedAmountMinor == null -> null
                signedAmountMinor < 0 -> "EXPENSE"
                signedAmountMinor > 0 -> "INCOME"
                else -> null
            }
        }
        return when {
            text in setOf(
                "expense", "exp", "debit", "dr", "out", "payment", "spend",
                "খরচ", "ব্যয়", "পেমেন্ট"
            ) -> "EXPENSE"
            text in setOf(
                "income", "inc", "credit", "cr", "in", "receipt", "deposit",
                "আয়", "জমা", "প্রাপ্তি"
            ) -> "INCOME"
            text in setOf(
                "transfer", "trf", "move", "ট্রান্সফার", "স্থানান্তর"
            ) -> "TRANSFER"
            text.contains("expense") || text.contains("debit") -> "EXPENSE"
            text.contains("income") || text.contains("credit") -> "INCOME"
            text.contains("transfer") -> "TRANSFER"
            else -> null
        }
    }

    /** Stable key for duplicate detection across import and existing data. */
    fun duplicateKey(
        dayBucketMillis: Long,
        type: String,
        amountMinor: Long,
        walletName: String,
        categoryName: String,
        note: String
    ): String = listOf(
        dayBucketMillis.toString(),
        type.uppercase(Locale.ROOT),
        amountMinor.toString(),
        walletName.trim().lowercase(Locale.ROOT),
        categoryName.trim().lowercase(Locale.ROOT),
        note.trim().lowercase(Locale.ROOT)
    ).joinToString("|")

    fun dayBucket(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /** Guesses which header column holds which field (English/Bangla). */
    fun guessColumn(headers: List<String>, field: String): Int {
        val keywords = when (field) {
            "date" -> listOf("date", "তারিখ", "time", "সময়")
            "amount" -> listOf("amount", "পরিমাণ", "টাকা", "value", "total", "debit", "credit")
            "type" -> listOf("type", "ধরন", "kind")
            "category" -> listOf("category", "ক্যাটাগরি", "খাত", "head")
            "wallet" -> listOf("wallet", "account", "ওয়ালেট", "অ্যাকাউন্ট", "হিসাব")
            "note" -> listOf("note", "description", "নোট", "বিবরণ", "details", "memo")
            "payee" -> listOf("payee", "person", "contact", "name", "নাম", "ব্যক্তি")
            else -> emptyList()
        }
        val normalized = headers.map { it.trim().lowercase(Locale.ROOT) }
        for (keyword in keywords) {
            val exact = normalized.indexOfFirst { it == keyword }
            if (exact >= 0) return exact
        }
        for (keyword in keywords) {
            val partial = normalized.indexOfFirst { it.contains(keyword) }
            if (partial >= 0) return partial
        }
        return -1
    }
}

// ------------------------------------------------------------ PDF math

object PdfLayout {
    const val PAGE_WIDTH = 595 // A4 at 72dpi
    const val PAGE_HEIGHT = 842
    const val MARGIN = 34 // ~12mm
    const val ROW_HEIGHT = 16
    const val HEADER_HEIGHT = 20

    fun rowsPerPage(firstPage: Boolean): Int {
        val top = if (firstPage) 210 else MARGIN + 28
        val bottom = PAGE_HEIGHT - MARGIN - 18
        return ((bottom - top - HEADER_HEIGHT) / ROW_HEIGHT).coerceAtLeast(1)
    }

    fun pageCount(rowCount: Int, walletSections: Int): Int =
        pageCount(rowCount, walletSections, summaryWalletLines = 0)

    /**
     * Simulates PdfExporter pagination: first page carries the title
     * block plus one summary line per wallet (capped by the exporter),
     * section titles consume a row slot, later pages repeat the header.
     */
    fun pageCount(
        rowCount: Int,
        walletSections: Int,
        summaryWalletLines: Int
    ): Int {
        val bottom = PAGE_HEIGHT - MARGIN - 18
        var pages = 1
        // y after first-page title block, summary lines and table header.
        var y = 178 + 14 * summaryWalletLines.coerceIn(0, 13)
        fun ensureSpace() {
            if (y + ROW_HEIGHT > bottom) {
                pages++
                y = MARGIN + 14 + 18 + HEADER_HEIGHT
            }
        }
        repeat(walletSections) {
            ensureSpace()
            y += ROW_HEIGHT + 2
        }
        // Rows are distributed across sections; section titles already
        // accounted above, order does not change the page total by more
        // than the ensureSpace checks interleaved in the renderer.
        repeat(rowCount) {
            ensureSpace()
            y += ROW_HEIGHT
        }
        return pages
    }
}
