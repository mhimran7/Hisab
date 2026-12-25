package com.hisabnest.app.data.repo

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.hisabnest.app.core.Money
import com.hisabnest.app.domain.PdfLayout
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * M6 printable PDF statement (kit 5.22) with android.graphics.pdf:
 * A4, header, summary, per-wallet tables with running balance, repeat
 * header row on every page, page numbers and a footer disclaimer.
 */
object PdfExporter {

    data class Labels(
        val appName: String,
        val statement: String,
        val period: String,
        val generated: String,
        val summary: String,
        val opening: String,
        val income: String,
        val expense: String,
        val closing: String,
        val entries: String,
        val date: String,
        val description: String,
        val category: String,
        val debit: String,
        val credit: String,
        val balance: String,
        val footer: String,
        val page: String
    )

    fun build(
        summary: ExportSummary,
        labels: Labels,
        userName: String,
        periodText: String,
        generatedAt: Long = System.currentTimeMillis()
    ): ByteArray {
        val document = PdfDocument()
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(11, 77, 85)
            textSize = 20f
            isFakeBoldText = true
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 32, 29)
            textSize = 12f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 32, 29)
            textSize = 9.5f
        }
        val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(91, 107, 103)
            textSize = 8.5f
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9f
            isFakeBoldText = true
        }
        val headerBg = Paint().apply { color = Color.rgb(15, 107, 91) }
        val linePaint = Paint().apply {
            color = Color.rgb(220, 228, 226)
            strokeWidth = 0.6f
        }
        val rightPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightHeaderPaint = Paint(headerPaint).apply {
            textAlign = Paint.Align.RIGHT
        }

        val margin = PdfLayout.MARGIN.toFloat()
        val width = PdfLayout.PAGE_WIDTH.toFloat()
        val height = PdfLayout.PAGE_HEIGHT.toFloat()
        val contentRight = width - margin

        // Column x positions: date | description | category | debit | credit | balance
        val colDate = margin
        val colDesc = margin + 62f
        val colCategory = margin + 222f
        val colDebit = contentRight - 168f
        val colCredit = contentRight - 112f
        val colBalance = contentRight

        val sections = summary.entries.groupBy { it.walletId }
            .entries
            .sortedBy { (_, rows) -> rows.firstOrNull()?.walletName.orEmpty() }
        val summaryLines = minOf(summary.wallets.size, 12) +
            if (summary.wallets.size > 12) 1 else 0
        val totalPages = PdfLayout.pageCount(
            summary.entries.size,
            sections.size,
            summaryLines
        ).coerceAtLeast(1)

        var pageNumber = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = 0f

        fun footer() {
            val c = canvas ?: return
            c.drawText(
                labels.footer,
                margin,
                height - margin + 16f,
                smallPaint
            )
            val pageText = labels.page + " " + pageNumber + " / " + totalPages
            val paint = Paint(smallPaint).apply { textAlign = Paint.Align.RIGHT }
            c.drawText(pageText, contentRight, height - margin + 16f, paint)
        }

        fun tableHeader() {
            val c = canvas ?: return
            c.drawRect(
                margin, y - 13f, contentRight,
                y - 13f + PdfLayout.HEADER_HEIGHT, headerBg
            )
            val baseline = y + 1f
            c.drawText(labels.date, colDate + 4f, baseline, headerPaint)
            c.drawText(labels.description, colDesc, baseline, headerPaint)
            c.drawText(labels.category, colCategory, baseline, headerPaint)
            c.drawText(labels.debit, colDebit + 50f, baseline, rightHeaderPaint)
            c.drawText(labels.credit, colCredit + 50f, baseline, rightHeaderPaint)
            c.drawText(labels.balance, colBalance - 4f, baseline, rightHeaderPaint)
            y += PdfLayout.HEADER_HEIGHT
        }

        fun startPage(first: Boolean) {
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(
                PdfLayout.PAGE_WIDTH, PdfLayout.PAGE_HEIGHT, pageNumber
            ).create()
            page = document.startPage(info)
            canvas = page!!.canvas
            val c = canvas!!
            if (first) {
                y = margin + 18f
                c.drawText(labels.appName, margin, y, titlePaint)
                y += 20f
                c.drawText(labels.statement, margin, y, headingPaint)
                if (userName.isNotBlank()) {
                    val paint = Paint(headingPaint).apply {
                        textAlign = Paint.Align.RIGHT
                    }
                    c.drawText(userName, contentRight, y, paint)
                }
                y += 16f
                c.drawText(
                    labels.period + ": " + periodText, margin, y, smallPaint
                )
                y += 13f
                val generatedText = labels.generated + ": " +
                    SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault())
                        .format(Date(generatedAt))
                c.drawText(generatedText, margin, y, smallPaint)
                y += 22f
                c.drawText(labels.summary, margin, y, headingPaint)
                y += 15f
                for (wallet in summary.wallets.take(12)) {
                    val line = wallet.walletName + "  ·  " +
                        labels.opening + " " +
                        Money(wallet.openingMinor, wallet.currency).format() +
                        "  ·  " + labels.income + " " +
                        Money(wallet.incomeMinor, wallet.currency).format() +
                        "  ·  " + labels.expense + " " +
                        Money(wallet.expenseMinor, wallet.currency).format() +
                        "  ·  " + labels.closing + " " +
                        Money(wallet.closingMinor, wallet.currency).format()
                    c.drawText(ellipsize(line, bodyPaint, contentRight - margin), margin, y, bodyPaint)
                    y += 14f
                }
                if (summary.wallets.size > 12) {
                    c.drawText(
                        "+ " + (summary.wallets.size - 12) + " more wallets",
                        margin, y, smallPaint
                    )
                    y += 14f
                }
                val totalsLine = labels.entries + ": " + summary.entries.size +
                    summary.incomeByCurrency.entries.joinToString("") { (currency, minor) ->
                        "  ·  " + labels.income + " " +
                            Money(minor, currency).format()
                    } +
                    summary.expenseByCurrency.entries.joinToString("") { (currency, minor) ->
                        "  ·  " + labels.expense + " " +
                            Money(minor, currency).format()
                    }
                c.drawText(
                    ellipsize(totalsLine, bodyPaint, contentRight - margin),
                    margin, y, bodyPaint
                )
                y += 20f
            } else {
                y = margin + 14f
                c.drawText(
                    labels.appName + " · " + labels.statement,
                    margin, y, headingPaint
                )
                y += 18f
            }
            tableHeader()
        }

        fun finishPage() {
            footer()
            page?.let { document.finishPage(it) }
            page = null
            canvas = null
        }

        fun ensureSpace() {
            if (y + PdfLayout.ROW_HEIGHT > height - margin - 18f) {
                finishPage()
                startPage(first = false)
            }
        }

        startPage(first = true)
        val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        for ((_, rows) in sections) {
            ensureSpace()
            val first = rows.first()
            canvas!!.drawText(
                first.walletName + " (" + first.currency + ")",
                margin, y + 3f, headingPaint
            )
            y += PdfLayout.ROW_HEIGHT + 2f
            for (entry in rows) {
                ensureSpace()
                val c = canvas!!
                val baseline = y + 3f
                c.drawText(dateFormat.format(Date(entry.dateTime)), colDate + 4f, baseline, bodyPaint)
                c.drawText(
                    ellipsize(entry.description, bodyPaint, colCategory - colDesc - 8f),
                    colDesc, baseline, bodyPaint
                )
                c.drawText(
                    ellipsize(entry.categoryName, bodyPaint, colDebit - colCategory - 56f),
                    colCategory, baseline, bodyPaint
                )
                if (entry.debitMinor > 0) {
                    c.drawText(
                        Money(entry.debitMinor, entry.currency)
                            .format(showSymbol = false),
                        colDebit + 50f, baseline, rightPaint
                    )
                }
                if (entry.creditMinor > 0) {
                    c.drawText(
                        Money(entry.creditMinor, entry.currency)
                            .format(showSymbol = false),
                        colCredit + 50f, baseline, rightPaint
                    )
                }
                c.drawText(
                    Money(entry.runningBalanceMinor, entry.currency)
                        .format(showSymbol = false),
                    colBalance - 4f, baseline, rightPaint
                )
                y += PdfLayout.ROW_HEIGHT
                c.drawLine(margin, y - 4f, contentRight, y - 4f, linePaint)
            }
            y += 8f
        }
        finishPage()

        val out = ByteArrayOutputStream()
        document.writeTo(out)
        document.close()
        return out.toByteArray()
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var result = text
        while (result.isNotEmpty() &&
            paint.measureText(result + "…") > maxWidth
        ) {
            result = result.dropLast(1)
        }
        return result + "…"
    }
}
