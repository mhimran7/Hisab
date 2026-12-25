package com.hisabnest.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImportFileTypeTest {

    @Test
    fun jpegIsImageNeverCsv() {
        // The reported bug: 1.jpeg was parsed as 1108 CSV rows.
        val jpeg = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()
        ) + ByteArray(200) { (it * 37 % 251).toByte() }
        assertEquals(
            ImportFileKind.IMAGE,
            ImportFileType.detect("1.jpeg", jpeg)
        )
        // Magic wins even when the name lies.
        assertEquals(
            ImportFileKind.IMAGE,
            ImportFileType.detect("statement.csv", jpeg)
        )
        assertNull(ImportFileType.decodeText(jpeg))
    }

    @Test
    fun otherImageMagics() {
        val png = byteArrayOf(
            0x89.toByte(), 'P'.code.toByte(),
            'N'.code.toByte(), 'G'.code.toByte()
        ) + ByteArray(32)
        assertEquals(
            ImportFileKind.IMAGE,
            ImportFileType.detect("statement.png", png)
        )
        val webp = "RIFF".toByteArray() + ByteArray(4) +
            "WEBP".toByteArray() + ByteArray(16)
        assertEquals(
            ImportFileKind.IMAGE,
            ImportFileType.detect("statement.webp", webp)
        )
        val heic = ByteArray(4) + "ftypheic".toByteArray() +
            ByteArray(16)
        assertEquals(
            ImportFileKind.IMAGE,
            ImportFileType.detect("IMG_1.heic", heic)
        )
    }

    @Test
    fun binaryAndUnsupportedRefused() {
        // Old .xls (OLE), .docx (zip but not a spreadsheet),
        // a renamed video and plain binary garbage.
        val ole = byteArrayOf(
            0xD0.toByte(), 0xCF.toByte(), 0x11.toByte(), 0xE0.toByte()
        ) + ByteArray(64) { it.toByte() }
        assertEquals(
            ImportFileKind.UNKNOWN,
            ImportFileType.detect("statement.xls", ole)
        )
        val zip = byteArrayOf(
            'P'.code.toByte(), 'K'.code.toByte(), 3, 4
        ) + ByteArray(64)
        assertEquals(
            ImportFileKind.UNKNOWN,
            ImportFileType.detect("letter.docx", zip)
        )
        assertEquals(
            ImportFileKind.XLSX,
            ImportFileType.detect("statement.xlsx", zip)
        )
        // .xlsx name without zip content is not a spreadsheet.
        assertEquals(
            ImportFileKind.UNKNOWN,
            ImportFileType.detect(
                "statement.xlsx", "not a zip".toByteArray()
            )
        )
        val garbage = ByteArray(128) { (it * 91 % 256).toByte() }
        assertEquals(
            ImportFileKind.UNKNOWN,
            ImportFileType.detect("records.csv", garbage)
        )
        assertEquals(
            ImportFileKind.UNKNOWN,
            ImportFileType.detect("empty.csv", ByteArray(0))
        )
    }

    @Test
    fun textFormatsStillDetected() {
        val csv = "Date,Amount,Note\n01/12/2026,500,Cha\n"
        assertEquals(
            ImportFileKind.CSV,
            ImportFileType.detect("records.csv", csv.toByteArray())
        )
        // Excel UTF-16 "Unicode text" export.
        val utf16 = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            csv.toByteArray(Charsets.UTF_16LE)
        assertEquals(
            ImportFileKind.CSV,
            ImportFileType.detect("records.txt", utf16)
        )
        assertEquals(csv, ImportFileType.decodeText(utf16))
        val json = """[{"date":"2026-12-01","amount":500}]"""
        assertEquals(
            ImportFileKind.JSON,
            ImportFileType.detect("records.json", json.toByteArray())
        )
        val pdf = "%PDF-1.7\n".toByteArray() + ByteArray(32)
        assertEquals(
            ImportFileKind.PDF,
            ImportFileType.detect("statement.pdf", pdf)
        )
        // No delimiter, no columns: not a records file.
        assertEquals(
            ImportFileKind.UNKNOWN,
            ImportFileType.detect(
                "notes.txt", "just some words".toByteArray()
            )
        )
    }
}
