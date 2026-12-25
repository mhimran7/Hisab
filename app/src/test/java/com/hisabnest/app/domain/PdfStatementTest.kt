package com.hisabnest.app.domain

import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfStatementTest {

    @Test
    fun debitCreditBalanceColumns() {
        val rows = PdfStatementParser.parse(
            listOf(
                "Date\tDescription\tDebit\tCredit\tBalance",
                "01/12/2026\tOpening salary\t\t50,000.00\t50,000.00",
                "02/12/2026\tATM withdrawal\t5,000.00\t\t45,000.00",
                "03/12/2026\tBkash payment\t1,200.50\t\t43,799.50"
            )
        )
        assertEquals(3, rows.size)
        assertEquals("INCOME", rows[0].type)
        assertEquals(5_000_000L, rows[0].amountMinor)
        assertEquals("EXPENSE", rows[1].type)
        assertEquals(500_000L, rows[1].amountMinor)
        assertEquals(4_379_950L, rows[2].balanceMinor)
        assertEquals("Bkash payment", rows[2].description)
    }

    @Test
    fun plainLinesUseBalanceDeltaAndDrCr() {
        val rows = PdfStatementParser.parse(
            listOf(
                "Opening balance 10,000.00",
                "05-Dec-2026 Salary received 40,000.00 50,000.00",
                "06-Dec-2026 POS purchase 2,500.00 47,500.00",
                "07-Dec-2026 Bank charge 115.00 Dr",
                "08-Dec-2026 Interest 250.00 Cr"
            )
        )
        assertEquals(4, rows.size)
        assertEquals("INCOME", rows[0].type)
        assertEquals("EXPENSE", rows[1].type)
        assertEquals(250_000L, rows[1].amountMinor)
        assertEquals("EXPENSE", rows[2].type)
        assertEquals("INCOME", rows[3].type)
    }

    @Test
    fun wrappedDescriptionAndReferenceNumbersIgnored() {
        val rows = PdfStatementParser.parse(
            listOf(
                "09/12/2026 Transfer to savings account ref 123456789",
                "monthly deposit 10,000.00 60,000.00"
            )
        )
        // Amount on the wrapped line is not a dated row by itself.
        assertTrue(rows.isEmpty())
        val dated = PdfStatementParser.parse(
            listOf(
                "09/12/2026 Transfer 10,000.00 60,000.00",
                "to savings account"
            )
        )
        assertEquals(1, dated.size)
        assertTrue(dated[0].description.contains("savings"))
    }

    @Test
    fun statementPhotoOcrLines() {
        // Dutch-Bangla style statement photo, OCR lines with tabs
        // where the table columns have wide gaps. Summary lines
        // above the table must not become transactions.
        val rows = PdfStatementParser.parse(
            listOf(
                "Dutch - Bangla Bank Limited",
                "Bank Statement",
                "Cash Deposit\t200.00",
                "Withdrawals\t1000.00",
                "Closing Balance BDT 200 on Nov 28",
                "Date\tDetails\tWithdrawals\tDeposits\tBalance",
                "10-11-2022\tCash Withdrawals\t1000.00\t\t200.00",
                "10-11-2022\tCash Deposit\t\t1000.00\t1000.00",
                "10-11-2022\tCash Deposit\t\t200.00\t200.00",
                "Closing Balance\tBDT 200"
            )
        )
        assertEquals(3, rows.size)
        assertEquals("EXPENSE", rows[0].type)
        assertEquals(100_000L, rows[0].amountMinor)
        assertEquals("INCOME", rows[1].type)
        assertEquals(100_000L, rows[1].amountMinor)
        assertEquals("INCOME", rows[2].type)
        assertEquals(20_000L, rows[2].amountMinor)
    }

    @Test
    fun embeddedTextExtraction() {
        val content = "BT 72 720 Td (Date Description Debit Credit Balance) Tj " +
            "0 -14 Td (01/12/2026) Tj 90 0 Td (Salary) Tj " +
            "120 0 Td (50,000.00) Tj ET"
        val pdf = buildPdf(content, compress = true)
        assertTrue(PdfTextExtractor.isPdf(pdf))
        val lines = PdfTextExtractor.extractLines(pdf)
        assertTrue(lines.any { it.contains("Salary") })
        assertTrue(lines.any { it.contains("50,000.00") })
    }

    @Test
    fun encryptedPdfDetected() {
        val pdf = "%PDF-1.7\n<< /Encrypt 5 0 R >>\n".toByteArray()
        assertTrue(PdfTextExtractor.isEncrypted(pdf))
    }

    private fun buildPdf(content: String, compress: Boolean): ByteArray {
        val raw = content.toByteArray(Charsets.ISO_8859_1)
        val stream = if (compress) {
            val deflater = Deflater()
            deflater.setInput(raw)
            deflater.finish()
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(1024)
            while (!deflater.finished()) {
                val count = deflater.deflate(buffer)
                out.write(buffer, 0, count)
            }
            deflater.end()
            out.toByteArray()
        } else {
            raw
        }
        val head = "%PDF-1.4\n4 0 obj\n<< /Length ${stream.size} " +
            (if (compress) "/Filter /FlateDecode " else "") +
            ">>\nstream\n"
        val tail = "\nendstream\nendobj\n%%EOF\n"
        return head.toByteArray(Charsets.ISO_8859_1) + stream +
            tail.toByteArray(Charsets.ISO_8859_1)
    }
}
