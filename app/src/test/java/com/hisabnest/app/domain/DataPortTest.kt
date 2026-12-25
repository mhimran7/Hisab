package com.hisabnest.app.domain

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class DataPortTest {

    @Test
    fun csvQuotingRoundTrip() {
        val rows = listOf(
            listOf("Date", "Note", "Amount"),
            listOf("2026-12-21", "Bazar, \"special\" offer", "1,200.50"),
            listOf("2026-12-22", "Line one\nLine two", "350"),
            listOf("2026-12-23", "বাজার খরচ", "৫০০")
        )
        val text = CsvFormat.write(rows)
        assertTrue(text.startsWith(CsvFormat.BOM))
        assertEquals(rows, CsvFormat.parse(text))
    }

    @Test
    fun csvDelimiterDetection() {
        assertEquals(';', CsvFormat.detectDelimiter("Date;Amount;Note"))
        assertEquals('\t', CsvFormat.detectDelimiter("Date\tAmount\tNote"))
        assertEquals(',', CsvFormat.detectDelimiter("Date,Amount,Note"))
        val parsed = CsvFormat.parse("a;b\n1;2", ';')
        assertEquals(listOf(listOf("a", "b"), listOf("1", "2")), parsed)
    }

    @Test
    fun jsonRoundTrip() {
        val value = linkedMapOf<String, Any?>(
            "name" to "বিকাশ \"wallet\"",
            "amountMinor" to 120050L,
            "rate" to 12.5,
            "active" to true,
            "missing" to null,
            "rows" to listOf(
                mapOf("id" to "a", "value" to 1L),
                mapOf("id" to "b", "value" to -2L)
            )
        )
        val parsed = JsonMini.parse(JsonMini.write(value))
        assertEquals(value, parsed)
    }

    @Test
    fun jsonRejectsTrailingContent() {
        try {
            JsonMini.parse("{\"a\":1} garbage")
            fail("Trailing content must be rejected")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun minorToDecimalIsExact() {
        assertEquals("1200.50", DecimalText.minorToDecimal(120050L, "BDT"))
        assertEquals("-0.05", DecimalText.minorToDecimal(-5L, "BDT"))
        assertEquals("500", DecimalText.minorToDecimal(500L, "JPY"))
        assertEquals("1.234", DecimalText.minorToDecimal(1234L, "KWD"))
        assertEquals("0.00", DecimalText.minorToDecimal(0L, "BDT"))
    }

    @Test
    fun importAmountParsing() {
        assertEquals(120050L, DecimalText.parseAmountMinor("1,200.50", "BDT"))
        assertEquals(120000L, DecimalText.parseAmountMinor("1200", "BDT"))
        assertEquals(-35000L, DecimalText.parseAmountMinor("-350", "BDT"))
        assertEquals(-35000L, DecimalText.parseAmountMinor("(350)", "BDT"))
        assertEquals(120050L, DecimalText.parseAmountMinor("১,২০০.৫০", "BDT"))
        assertEquals(120050L, DecimalText.parseAmountMinor("৳1,200.50", "BDT"))
        assertEquals(120050L, DecimalText.parseAmountMinor("1200,50", "BDT"))
        assertEquals(120000L, DecimalText.parseAmountMinor("1,200", "BDT"))
        assertEquals(500L, DecimalText.parseAmountMinor("500", "JPY"))
        assertNull(DecimalText.parseAmountMinor("abc", "BDT"))
        assertNull(DecimalText.parseAmountMinor("", "BDT"))
    }

    @Test
    fun importDateParsing() {
        val utc = TimeZone.getTimeZone("UTC")
        val iso = ImportParse.parseDateMillis("2026-12-21", timeZone = utc)
        assertNotNull(iso)
        assertEquals(
            iso,
            ImportParse.parseDateMillis(
                "21/12/2026", ImportDateFormat.DMY, utc
            )
        )
        assertEquals(
            iso,
            ImportParse.parseDateMillis(
                "12/21/2026", ImportDateFormat.MDY, utc
            )
        )
        assertEquals(
            iso,
            ImportParse.parseDateMillis("21 Dec 2026", timeZone = utc)
        )
        assertEquals(
            iso,
            ImportParse.parseDateMillis("২১/১২/২০২৬", ImportDateFormat.DMY, utc)
        )
        // Excel serial for 2026-12-21 is 46377 (1899-12-30 epoch).
        assertEquals(
            iso,
            ImportParse.parseDateMillis(
                "46377", ImportDateFormat.EXCEL_SERIAL, utc
            )
        )
        assertNull(ImportParse.parseDateMillis("not a date", timeZone = utc))
        assertNull(
            ImportParse.parseDateMillis(
                "32/13/2026", ImportDateFormat.DMY, utc
            )
        )
    }

    @Test
    fun importTypeParsing() {
        assertEquals("EXPENSE", ImportParse.parseType("Expense", 100L))
        assertEquals("EXPENSE", ImportParse.parseType("Debit", 100L))
        assertEquals("EXPENSE", ImportParse.parseType("খরচ", 100L))
        assertEquals("INCOME", ImportParse.parseType("Credit", 100L))
        assertEquals("INCOME", ImportParse.parseType("আয়", 100L))
        assertEquals("TRANSFER", ImportParse.parseType("Transfer", 100L))
        assertEquals("EXPENSE", ImportParse.parseType("", -100L))
        assertEquals("INCOME", ImportParse.parseType("", 100L))
        assertNull(ImportParse.parseType("Something", 100L))
    }

    @Test
    fun duplicateKeyIsStable() {
        val first = ImportParse.duplicateKey(
            1000L, "EXPENSE", 50000L, " Cash ", "Food", "Bazar"
        )
        val second = ImportParse.duplicateKey(
            1000L, "expense", 50000L, "cash", "food", " bazar "
        )
        assertEquals(first, second)
    }

    @Test
    fun xlsxWriterReaderRoundTrip() {
        val bytes = XlsxFormat.write(
            listOf(
                XlsxFormat.Sheet(
                    name = "Records",
                    rows = listOf(
                        listOf("Date", "Wallet", "Amount", "Note"),
                        listOf("2026-12-21 10:00", "বিকাশ", "1200.50", "Bazar & co"),
                        listOf("2026-12-22 11:00", "Cash", "-350.00", "")
                    ),
                    numericColumns = setOf(2)
                ),
                XlsxFormat.Sheet(
                    name = "Summary",
                    rows = listOf(
                        listOf("Wallet", "Closing"),
                        listOf("Cash", "850.50")
                    ),
                    numericColumns = setOf(1)
                )
            )
        )
        // ZIP signature and required OOXML parts.
        assertEquals('P'.code.toByte(), bytes[0])
        assertEquals('K'.code.toByte(), bytes[1])
        val rows = XlsxFormat.readFirstSheet(bytes)
        assertEquals(3, rows.size)
        assertEquals(listOf("Date", "Wallet", "Amount", "Note"), rows[0])
        assertEquals("বিকাশ", rows[1][1])
        assertEquals("1200.50", rows[1][2])
        assertEquals("Bazar & co", rows[1][3])
        assertEquals("-350.00", rows[2][2])
    }

    @Test
    fun xlsxColumnLetters() {
        assertEquals("A", XlsxFormat.columnLetters(0))
        assertEquals("Z", XlsxFormat.columnLetters(25))
        assertEquals("AA", XlsxFormat.columnLetters(26))
        assertEquals("AB", XlsxFormat.columnLetters(27))
        assertEquals(27, XlsxFormat.columnIndex("AB"))
    }

    @Test
    fun backupCryptoRoundTripAndWrongPassword() {
        val plain = "{\"hello\":\"বাংলা\"}".toByteArray(Charsets.UTF_8)
        val encrypted = BackupCrypto.encrypt(plain, "secret123".toCharArray())
        val decrypted = BackupCrypto.decrypt(
            encrypted.cipherText,
            "secret123".toCharArray(),
            encrypted.salt,
            encrypted.iv
        )
        assertEquals(plain.toList(), decrypted.toList())
        try {
            BackupCrypto.decrypt(
                encrypted.cipherText,
                "wrong-password".toCharArray(),
                encrypted.salt,
                encrypted.iv
            )
            fail("Wrong password must fail")
        } catch (expected: Exception) {
            // AEADBadTagException expected
        }
    }

    @Test
    fun pdfPageMath() {
        assertEquals(1, PdfLayout.pageCount(0, 0))
        assertEquals(1, PdfLayout.pageCount(5, 1))
        val firstCapacity = PdfLayout.rowsPerPage(firstPage = true)
        assertTrue(firstCapacity > 0)
        assertTrue(PdfLayout.rowsPerPage(firstPage = false) > firstCapacity)
        assertEquals(2, PdfLayout.pageCount(firstCapacity + 5, 0))
    }

    @Test
    fun guessImportColumns() {
        val headers = listOf("Date", "Description", "Amount", "Wallet", "Category")
        assertEquals(0, ImportParse.guessColumn(headers, "date"))
        assertEquals(2, ImportParse.guessColumn(headers, "amount"))
        assertEquals(3, ImportParse.guessColumn(headers, "wallet"))
        assertEquals(4, ImportParse.guessColumn(headers, "category"))
        assertEquals(1, ImportParse.guessColumn(headers, "note"))
        assertEquals(-1, ImportParse.guessColumn(headers, "payee"))
    }
}
