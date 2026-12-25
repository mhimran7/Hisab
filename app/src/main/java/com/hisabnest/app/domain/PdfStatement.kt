package com.hisabnest.app.domain

import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.zip.Inflater

/**
 * Bank PDF statement import (on-device only).
 *
 * Two extraction paths feed [PdfStatementParser]:
 *  1. [PdfTextExtractor] reads the embedded text layer of a digital
 *     PDF (FlateDecode content streams, Tj/TJ operators) - exact text,
 *     no OCR errors, no new library.
 *  2. When there is no usable text layer (scanned statement), the
 *     caller renders pages with PdfRenderer and OCRs them with the
 *     existing ML Kit model, passing lines (tab = column gap) here.
 *
 * Honest limits: password-protected PDFs cannot be opened (the user
 * must remove the password first); PDFs whose fonts use a custom
 * encoding with no ToUnicode map extract as gibberish and fall back
 * to OCR; scanned/blurry pages may misread digits, which is why the
 * import always goes through the preview + confirmation step.
 * Nothing is uploaded anywhere.
 */
data class PdfStatementRow(
    val dateText: String,
    /** Positive amount in minor units (2 decimal places assumed). */
    val amountMinor: Long,
    /** "INCOME" or "EXPENSE" (customer account view: Dr = out). */
    val type: String,
    val description: String,
    val balanceMinor: Long?
)

object PdfStatementParser {

    private val monthNames =
        "jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec"
    private val dateRegex = Regex(
        """(?i)\b\d{4}[-/]\d{1,2}[-/]\d{1,2}\b""" +
            """|\b\d{1,2}[-/.]\d{1,2}[-/.]\d{2,4}\b""" +
            """|\b\d{1,2}[- ](?:$monthNames)[a-z]*\.?[- ,]+\d{2,4}\b""" +
            """|\b(?:$monthNames)[a-z]*\.?\s+\d{1,2},?\s+\d{4}\b"""
    )
    // Money-shaped numbers only: grouped thousands or 2 decimals, so
    // reference / account / cheque numbers are not taken as amounts.
    private val amountRegex = Regex(
        """\(?-?\d{1,3}(?:,\d{3})+(?:\.\d{1,2})?\)?\s*(?:Dr|Cr)?\b""" +
            """|\(?-?\d+\.\d{2}\)?\s*(?:Dr|Cr)?\b""",
        RegexOption.IGNORE_CASE
    )

    private val incomeWords = listOf(
        "salary", "deposit", "credited", "credit transfer", "received",
        "inward", "refund", "interest credit", "cash in", "remittance",
        "profit credit", "dividend", "reversal credit"
    )
    private val expenseWords = listOf(
        "withdrawal", "atm", "purchase", "payment", "debited",
        "charge", "fee", "excise", "vat", "cash out", "pos ",
        "transfer out", "standing instruction", "loan installment",
        "emi", "bill pay", "utility"
    )

    fun parse(rawLines: List<String>): List<PdfStatementRow> {
        val rows = mutableListOf<PdfStatementRow>()
        var headerCells: List<String>? = null
        var prevBalance: Long? = null

        for (raw in rawLines) {
            val line = DecimalText.normalizeDigits(raw)
                .replace('|', '\t').trim()
            if (line.isBlank()) continue
            val lower = line.lowercase(Locale.ROOT)

            if (isHeader(lower)) {
                headerCells = line.split('\t').map { it.trim() }
                    .ifEmpty { listOf(line) }
                continue
            }
            if (lower.contains("opening balance") ||
                lower.contains("balance brought forward") ||
                lower.contains("balance b/f")
            ) {
                amountRegex.findAll(line).lastOrNull()?.let {
                    prevBalance = parseMoney(it.value)
                }
                continue
            }
            if (lower.startsWith("closing balance") ||
                lower.startsWith("total") ||
                lower.contains("page ") && lower.length < 24
            ) {
                continue
            }

            val dateMatch = dateRegex.find(line)
            if (dateMatch == null) {
                // Wrapped description line belonging to the last row.
                val last = rows.lastOrNull()
                if (last != null && line.length in 3..90 &&
                    amountRegex.find(line) == null &&
                    !lower.contains("statement") &&
                    !lower.contains("account number") &&
                    !lower.contains("account no") &&
                    !lower.contains("account holder")
                ) {
                    rows[rows.lastIndex] = last.copy(
                        description = (last.description + " " + line)
                            .trim().take(160)
                    )
                }
                continue
            }

            val row = parseRow(
                line = line,
                dateText = dateMatch.value,
                headerCells = headerCells,
                prevBalance = prevBalance
            ) ?: continue
            rows += row
            if (row.balanceMinor != null) prevBalance = row.balanceMinor
        }
        return rows
    }

    private fun isHeader(lower: String): Boolean =
        lower.contains("date") &&
            (lower.contains("debit") || lower.contains("credit") ||
                lower.contains("withdrawal") || lower.contains("deposit") ||
                lower.contains("balance") || lower.contains("amount")) &&
            dateRegex.find(lower) == null

    private fun parseRow(
        line: String,
        dateText: String,
        headerCells: List<String>?,
        prevBalance: Long?
    ): PdfStatementRow? {
        // Tab-separated cells (OCR column gaps / embedded text cells)
        // let the header name the debit / credit / balance columns.
        if (line.contains('\t') && headerCells != null &&
            headerCells.size > 1
        ) {
            parseCells(line, dateText, headerCells, prevBalance)
                ?.let { return it }
        }

        val amounts = amountRegex.findAll(line).toList()
        if (amounts.isEmpty()) return null
        val values = amounts.map { parseMoney(it.value) }
        if (values.any { it == null }) return null
        val money = values.filterNotNull()

        var balance: Long? = null
        var amount: Long
        var type: String? = null
        when {
            money.size >= 3 -> {
                // Debit | Credit | Balance (one side usually 0.00).
                val debit = kotlin.math.abs(money[money.size - 3])
                val credit = kotlin.math.abs(money[money.size - 2])
                balance = money.last()
                when {
                    credit > 0 && debit == 0L -> {
                        amount = credit; type = "INCOME"
                    }
                    debit > 0 && credit == 0L -> {
                        amount = debit; type = "EXPENSE"
                    }
                    else -> {
                        amount = maxOf(debit, credit)
                        type = if (credit >= debit) "INCOME" else "EXPENSE"
                    }
                }
            }
            money.size == 2 -> {
                amount = money[0]
                balance = money[1]
            }
            else -> amount = money[0]
        }
        if (amount == 0L) return null

        val amountToken = amounts.firstOrNull {
            kotlin.math.abs(parseMoney(it.value) ?: 0L) ==
                kotlin.math.abs(amount)
        }?.value.orEmpty()
        if (type == null) {
            type = typeFromBalance(prevBalance, balance, amount)
                ?: typeFromSuffix(amountToken)
                ?: typeFromSign(amount)
                ?: typeFromWords(line)
                ?: "EXPENSE"
        }

        var description = line
        for (match in amounts.asReversed()) {
            description = description.removeRange(match.range)
        }
        description = dateRegex.replace(description, " ")
            .replace(Regex("""\b(Dr|Cr)\b""", RegexOption.IGNORE_CASE), " ")
            .replace('\t', ' ')
            .replace(Regex("\\s+"), " ")
            .trim(' ', '-', ':', '|')
        if (description.isBlank()) description = "Bank transaction"
        return PdfStatementRow(
            dateText = dateText,
            amountMinor = kotlin.math.abs(amount),
            type = type,
            description = description.take(160),
            balanceMinor = balance
        )
    }

    private fun parseCells(
        line: String,
        dateText: String,
        headerCells: List<String>,
        prevBalance: Long?
    ): PdfStatementRow? {
        val cells = line.split('\t').map { it.trim() }
        fun columnOf(vararg names: String): Int =
            headerCells.indexOfFirst { header ->
                names.any { header.lowercase(Locale.ROOT).contains(it) }
            }
        fun moneyAt(index: Int): Long? =
            if (index in cells.indices) parseMoney(cells[index]) else null

        val debit = moneyAt(columnOf("debit", "withdrawal", "dr"))
        val credit = moneyAt(columnOf("credit", "deposit", "cr"))
        val balance = moneyAt(columnOf("balance"))
        val single = moneyAt(columnOf("amount"))
        val amount: Long
        val type: String
        when {
            credit != null && credit != 0L &&
                (debit == null || debit == 0L) -> {
                amount = kotlin.math.abs(credit); type = "INCOME"
            }
            debit != null && debit != 0L &&
                (credit == null || credit == 0L) -> {
                amount = kotlin.math.abs(debit); type = "EXPENSE"
            }
            single != null && single != 0L -> {
                amount = kotlin.math.abs(single)
                type = typeFromBalance(prevBalance, balance, single)
                    ?: typeFromSign(single)
                    ?: typeFromWords(line)
                    ?: "EXPENSE"
            }
            else -> return null
        }
        val descriptionCells = cells.filterIndexed { index, cell ->
            cell.isNotBlank() &&
                dateRegex.find(cell) == null &&
                parseMoney(cell) == null &&
                index != columnOf("date")
        }
        val description = descriptionCells.joinToString(" ")
            .replace(Regex("\\s+"), " ").trim()
            .ifBlank { "Bank transaction" }
        return PdfStatementRow(
            dateText = dateText,
            amountMinor = amount,
            type = type,
            description = description.take(160),
            balanceMinor = balance
        )
    }

    /** Parses "1,200.50", "(350.00)", "-350.00 Dr" to signed minor. */
    fun parseMoney(raw: String): Long? {
        var text = DecimalText.normalizeDigits(raw).trim()
            .replace(Regex("""(?i)\b(Dr|Cr)\b"""), "").trim()
        if (text.isEmpty() || text == "-" || text == "--") return null
        var negative = false
        if (text.startsWith("(") && text.endsWith(")")) {
            negative = true
            text = text.substring(1, text.length - 1).trim()
        }
        if (text.startsWith("-")) {
            negative = true
            text = text.substring(1).trim()
        }
        if (text.startsWith("+")) text = text.substring(1).trim()
        val value = DecimalText.parseAmountMinor(text, "BDT") ?: return null
        return if (negative) -kotlin.math.abs(value) else value
    }

    private fun typeFromBalance(
        prevBalance: Long?,
        balance: Long?,
        amount: Long
    ): String? {
        if (prevBalance == null || balance == null) return null
        val delta = balance - prevBalance
        val abs = kotlin.math.abs(amount)
        return when {
            kotlin.math.abs(delta - abs) <= 1L -> "INCOME"
            kotlin.math.abs(delta + abs) <= 1L -> "EXPENSE"
            else -> null
        }
    }

    private fun typeFromSuffix(token: String): String? {
        val lower = token.lowercase(Locale.ROOT)
        return when {
            lower.contains("dr") -> "EXPENSE"
            lower.contains("cr") -> "INCOME"
            else -> null
        }
    }

    private fun typeFromSign(amount: Long): String? =
        if (amount < 0) "EXPENSE" else null

    private fun typeFromWords(line: String): String? {
        val lower = line.lowercase(Locale.ROOT)
        return when {
            incomeWords.any { lower.contains(it) } -> "INCOME"
            expenseWords.any { lower.contains(it) } -> "EXPENSE"
            else -> null
        }
    }
}

/**
 * Minimal embedded-text extraction for digital PDFs: inflates
 * FlateDecode streams and reads Tj / TJ / ' / " text-showing
 * operators, using Td / Tm movement for spaces, column tabs and
 * new lines. No rendering, no library, fully on-device.
 */
object PdfTextExtractor {

    fun isPdf(bytes: ByteArray): Boolean =
        bytes.size > 5 &&
            bytes.copyOfRange(0, 5).toString(Charsets.US_ASCII) == "%PDF-"

    fun isEncrypted(bytes: ByteArray): Boolean =
        bytes.toString(Charsets.ISO_8859_1).contains("/Encrypt")

    /** Extracted lines, or empty when there is no usable text layer. */
    fun extractLines(bytes: ByteArray): List<String> {
        val lines = mutableListOf<String>()
        for (stream in streams(bytes)) {
            val content = inflate(stream) ?: stream
            val text = content.toString(Charsets.ISO_8859_1)
            if (!text.contains("BT")) continue
            lines += extractFromContent(content)
        }
        return lines.map { it.trim() }.filter { it.isNotBlank() }
    }

    private fun streams(bytes: ByteArray): List<ByteArray> {
        val marker = "stream".toByteArray(Charsets.US_ASCII)
        val endMarker = "endstream".toByteArray(Charsets.US_ASCII)
        val result = mutableListOf<ByteArray>()
        var from = 0
        while (true) {
            val start = indexOf(bytes, marker, from)
            if (start < 0) break
            // Skip "endstream" hits and require a line break after.
            if (start >= 3 &&
                bytes.copyOfRange(start - 3, start)
                    .toString(Charsets.US_ASCII) == "end"
            ) {
                from = start + marker.size
                continue
            }
            var dataStart = start + marker.size
            if (dataStart < bytes.size && bytes[dataStart] == '\r'.code.toByte()) {
                dataStart++
            }
            if (dataStart < bytes.size && bytes[dataStart] == '\n'.code.toByte()) {
                dataStart++
            }
            val end = indexOf(bytes, endMarker, dataStart)
            if (end < 0) break
            var dataEnd = end
            while (dataEnd > dataStart &&
                (bytes[dataEnd - 1] == '\n'.code.toByte() ||
                    bytes[dataEnd - 1] == '\r'.code.toByte())
            ) {
                dataEnd--
            }
            if (dataEnd > dataStart) {
                result += bytes.copyOfRange(dataStart, dataEnd)
            }
            from = end + endMarker.size
        }
        return result
    }

    private fun indexOf(
        bytes: ByteArray,
        needle: ByteArray,
        from: Int
    ): Int {
        if (needle.isEmpty() || from >= bytes.size) return -1
        outer@ for (i in from..bytes.size - needle.size) {
            for (j in needle.indices) {
                if (bytes[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun inflate(data: ByteArray): ByteArray? {
        for (nowrap in listOf(false, true)) {
            try {
                val inflater = Inflater(nowrap)
                inflater.setInput(data)
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (!inflater.finished()) {
                    val count = inflater.inflate(buffer)
                    if (count == 0) break
                    out.write(buffer, 0, count)
                    if (out.size() > 32 * 1024 * 1024) break
                }
                inflater.end()
                if (out.size() > 0) return out.toByteArray()
            } catch (error: Exception) {
                // Not deflate data; try the other wrapping, then raw.
            }
        }
        return null
    }

    private sealed interface Token {
        data class Str(val text: String) : Token
        data class Arr(val parts: List<Any>) : Token
        data class Num(val value: Double) : Token
        data class Op(val name: String) : Token
    }

    private fun extractFromContent(content: ByteArray): List<String> {
        val tokens = tokenize(content)
        val lines = mutableListOf<String>()
        val current = StringBuilder()
        val operands = mutableListOf<Token>()
        var lastTmY: Double? = null

        fun newline() {
            if (current.isNotBlank()) lines += current.toString()
            current.setLength(0)
        }
        fun separator(tab: Boolean) {
            if (current.isNotEmpty() &&
                !current.endsWith(" ") && !current.endsWith("\t")
            ) {
                current.append(if (tab) '\t' else ' ')
            }
        }
        fun appendText(text: String) {
            if (text.isNotEmpty()) current.append(text)
        }

        for (token in tokens) {
            if (token !is Token.Op) {
                operands += token
                continue
            }
            when (token.name) {
                "Tj", "'", "\"" -> {
                    if (token.name != "Tj") newline()
                    (operands.lastOrNull() as? Token.Str)?.let {
                        appendText(it.text)
                    }
                }
                "TJ" -> {
                    (operands.lastOrNull() as? Token.Arr)?.let { array ->
                        for (part in array.parts) {
                            when (part) {
                                is String -> appendText(part)
                                is Double -> if (part < -120) separator(false)
                            }
                        }
                    }
                }
                "Td", "TD" -> {
                    val nums = operands.filterIsInstance<Token.Num>()
                    val tx = nums.getOrNull(nums.size - 2)?.value ?: 0.0
                    val ty = nums.lastOrNull()?.value ?: 0.0
                    if (kotlin.math.abs(ty) > 2.0) {
                        newline()
                    } else if (kotlin.math.abs(tx) > 24.0) {
                        separator(true)
                    } else if (tx != 0.0) {
                        separator(false)
                    }
                }
                "Tm" -> {
                    val nums = operands.filterIsInstance<Token.Num>()
                    val y = nums.lastOrNull()?.value
                    if (y != null && lastTmY != null &&
                        kotlin.math.abs(y - lastTmY!!) > 2.0
                    ) {
                        newline()
                    } else {
                        separator(true)
                    }
                    if (y != null) lastTmY = y
                }
                "T*", "ET" -> newline()
            }
            operands.clear()
        }
        newline()
        return lines
    }

    private fun tokenize(content: ByteArray): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        fun isSpace(byte: Byte): Boolean =
            byte == ' '.code.toByte() || byte == '\n'.code.toByte() ||
                byte == '\r'.code.toByte() || byte == '\t'.code.toByte() ||
                byte == 0.toByte()
        while (i < content.size) {
            val byte = content[i]
            when {
                isSpace(byte) -> i++
                byte == '%'.code.toByte() -> {
                    while (i < content.size &&
                        content[i] != '\n'.code.toByte()
                    ) {
                        i++
                    }
                }
                byte == '('.code.toByte() -> {
                    val (text, next) = readLiteralString(content, i)
                    tokens += Token.Str(text)
                    i = next
                }
                byte == '<'.code.toByte() &&
                    i + 1 < content.size &&
                    content[i + 1] != '<'.code.toByte() -> {
                    val end = indexOf(
                        content, ">".toByteArray(Charsets.US_ASCII), i
                    )
                    if (end < 0) {
                        i = content.size
                    } else {
                        val hex = content.copyOfRange(i + 1, end)
                            .toString(Charsets.US_ASCII)
                            .filter { !it.isWhitespace() }
                        tokens += Token.Str(decodeHex(hex))
                        i = end + 1
                    }
                }
                byte == '['.code.toByte() -> {
                    val (array, next) = readArray(content, i)
                    tokens += array
                    i = next
                }
                else -> {
                    var j = i
                    while (j < content.size && !isSpace(content[j]) &&
                        content[j] != '('.code.toByte() &&
                        content[j] != '['.code.toByte() &&
                        content[j] != '<'.code.toByte() &&
                        content[j] != ']'.code.toByte()
                    ) {
                        j++
                    }
                    if (j == i) {
                        i++
                        continue
                    }
                    val word = content.copyOfRange(i, j)
                        .toString(Charsets.US_ASCII)
                    val number = word.toDoubleOrNull()
                    tokens += if (number != null) {
                        Token.Num(number)
                    } else {
                        Token.Op(word)
                    }
                    i = j
                }
            }
        }
        return tokens
    }

    private fun readArray(
        content: ByteArray,
        start: Int
    ): Pair<Token.Arr, Int> {
        val parts = mutableListOf<Any>()
        var i = start + 1
        while (i < content.size && content[i] != ']'.code.toByte()) {
            when {
                content[i] == '('.code.toByte() -> {
                    val (text, next) = readLiteralString(content, i)
                    parts += text
                    i = next
                }
                content[i] == '<'.code.toByte() -> {
                    val end = indexOf(
                        content, ">".toByteArray(Charsets.US_ASCII), i
                    )
                    if (end < 0) break
                    val hex = content.copyOfRange(i + 1, end)
                        .toString(Charsets.US_ASCII)
                        .filter { !it.isWhitespace() }
                    parts += decodeHex(hex)
                    i = end + 1
                }
                content[i] == ' '.code.toByte() ||
                    content[i] == '\n'.code.toByte() ||
                    content[i] == '\r'.code.toByte() ||
                    content[i] == '\t'.code.toByte() -> i++
                else -> {
                    var j = i
                    while (j < content.size &&
                        content[j] != ' '.code.toByte() &&
                        content[j] != ']'.code.toByte() &&
                        content[j] != '('.code.toByte()
                    ) {
                        j++
                    }
                    content.copyOfRange(i, j)
                        .toString(Charsets.US_ASCII)
                        .toDoubleOrNull()?.let { parts += it }
                    i = if (j == i) i + 1 else j
                }
            }
        }
        return Token.Arr(parts) to minOf(i + 1, content.size)
    }

    private fun readLiteralString(
        content: ByteArray,
        start: Int
    ): Pair<String, Int> {
        val bytes = ByteArrayOutputStream()
        var depth = 1
        var i = start + 1
        while (i < content.size && depth > 0) {
            val byte = content[i]
            when {
                byte == '\\'.code.toByte() && i + 1 < content.size -> {
                    val next = content[i + 1]
                    when (next.toInt().toChar()) {
                        'n' -> { bytes.write('\n'.code); i += 2 }
                        'r' -> { bytes.write('\r'.code); i += 2 }
                        't' -> { bytes.write('\t'.code); i += 2 }
                        '(', ')', '\\' -> {
                            bytes.write(next.toInt()); i += 2
                        }
                        in '0'..'7' -> {
                            var value = 0
                            var digits = 0
                            var k = i + 1
                            while (k < content.size && digits < 3 &&
                                content[k].toInt().toChar() in '0'..'7'
                            ) {
                                value = value * 8 +
                                    (content[k].toInt() - '0'.code)
                                k++; digits++
                            }
                            bytes.write(value)
                            i = k
                        }
                        '\n' -> i += 2
                        '\r' -> {
                            i += 2
                            if (i < content.size &&
                                content[i] == '\n'.code.toByte()
                            ) {
                                i++
                            }
                        }
                        else -> { bytes.write(next.toInt()); i += 2 }
                    }
                }
                byte == '('.code.toByte() -> {
                    depth++; bytes.write(byte.toInt()); i++
                }
                byte == ')'.code.toByte() -> {
                    depth--
                    if (depth > 0) bytes.write(byte.toInt())
                    i++
                }
                else -> { bytes.write(byte.toInt()); i++ }
            }
        }
        return decodeBytes(bytes.toByteArray()) to i
    }

    private fun decodeHex(hex: String): String {
        val padded = if (hex.length % 2 == 1) hex + "0" else hex
        val bytes = ByteArray(padded.length / 2)
        for (index in bytes.indices) {
            bytes[index] = padded.substring(index * 2, index * 2 + 2)
                .toIntOrNull(16)?.toByte() ?: 0
        }
        return decodeBytes(bytes)
    }

    private fun decodeBytes(bytes: ByteArray): String {
        if (bytes.size >= 2 &&
            bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()
        ) {
            return bytes.copyOfRange(2, bytes.size)
                .toString(Charsets.UTF_16BE)
        }
        // UTF-16BE without BOM: every second byte is zero.
        if (bytes.size >= 4 && bytes.size % 2 == 0 &&
            bytes.indices.step(2).all { bytes[it] == 0.toByte() }
        ) {
            return bytes.toString(Charsets.UTF_16BE)
        }
        return bytes.toString(Charsets.ISO_8859_1)
    }
}
