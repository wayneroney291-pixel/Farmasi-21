package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.FormatUtils
import com.example.data.model.AppSettings
import com.example.data.model.CashTransaction
import com.example.data.model.TransactionStatus
import java.io.File
import java.io.FileOutputStream

object ReportExportUtils {

    /**
     * Generates a real Excel-compatible SpreadsheetML (.xls) file with headers,
     * styling, numeric Rupiah cells, and summary totals.
     */
    fun generateExcelFile(
        context: Context,
        title: String,
        periodLabel: String,
        transactions: List<CashTransaction>,
        settings: AppSettings
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "Laporan_Farmasi21_${FormatUtils.todayDateKeyWib()}_${System.currentTimeMillis() % 10000}.xls"
        val file = File(exportDir, fileName)

        val successTxs = transactions.filter { it.statusEnum() == TransactionStatus.BERHASIL }
        val totalNominal = successTxs.sumOf { it.nominal }
        val totalAdmin = successTxs.sumOf { it.adminFee }
        val totalPayment = successTxs.sumOf { it.totalPayment }

        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.append("""<?mso-application progid="Excel.Sheet"?>""")
        sb.append("""<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">""")
        sb.append("""<Styles>""")
        sb.append("""<Style ss:ID="Title"><Font ss:Bold="1" ss:Size="14" ss:Color="#0B1F44"/></Style>""")
        sb.append("""<Style ss:ID="Header"><Font ss:Bold="1" ss:Color="#FFFFFF"/><Interior ss:Color="#0B1F44" ss:Pattern="Solid"/></Style>""")
        sb.append("""<Style ss:ID="Money"><NumberFormat ss:Format="#,##0"/></Style>""")
        sb.append("""<Style ss:ID="Total"><Font ss:Bold="1"/><Interior ss:Color="#E8F0FE" ss:Pattern="Solid"/><NumberFormat ss:Format="#,##0"/></Style>""")
        sb.append("""</Styles>""")
        sb.append("""<Worksheet ss:Name="Laporan Transaksi"><Table>""")

        fun textCell(value: String, styleId: String? = null): String {
            val s = if (styleId != null) """ ss:StyleID="$styleId"""" else ""
            return """<Cell$s><Data ss:Type="String">${FormatUtils.escapeXml(value)}</Data></Cell>"""
        }

        fun numCell(value: Long, styleId: String = "Money"): String =
            """<Cell ss:StyleID="$styleId"><Data ss:Type="Number">$value</Data></Cell>"""

        sb.append("<Row>").append(textCell("${settings.businessName.ifBlank { "FARMASI 21" }} - $title", "Title")).append("</Row>")
        sb.append("<Row>").append(textCell("Periode: $periodLabel | Dicetak: ${FormatUtils.formatDateTimeWib(System.currentTimeMillis())}")).append("</Row>")
        sb.append("<Row/>")

        val headers = listOf("No. Transaksi", "Tanggal (WIB)", "Pelanggan", "No. HP", "Jenis", "Sumber", "Tujuan", "Nominal", "Admin", "Total Bayar", "Operator", "Status", "Catatan")
        sb.append("<Row>")
        headers.forEach { sb.append(textCell(it, "Header")) }
        sb.append("</Row>")

        transactions.forEach { tx ->
            sb.append("<Row>")
            sb.append(textCell(tx.txNumber))
            sb.append(textCell(FormatUtils.formatDateTimeWib(tx.txEpochMillis)))
            sb.append(textCell(tx.customerName))
            sb.append(textCell(tx.customerPhone ?: "-"))
            sb.append(textCell(tx.typeEnum().label))
            sb.append(textCell(tx.sourceAccountName))
            sb.append(textCell(tx.destAccountName))
            sb.append(numCell(tx.nominal))
            sb.append(numCell(tx.adminFee))
            sb.append(numCell(tx.totalPayment))
            sb.append(textCell(tx.operatorName))
            sb.append(textCell(tx.statusEnum().label))
            sb.append(textCell(tx.notes ?: ""))
            sb.append("</Row>")
        }

        sb.append("<Row/>")
        sb.append("<Row>")
        sb.append(textCell("TOTAL BERHASIL (${successTxs.size} tx)", "Total"))
        repeat(6) { sb.append(textCell("", "Total")) }
        sb.append(numCell(totalNominal, "Total"))
        sb.append(numCell(totalAdmin, "Total"))
        sb.append(numCell(totalPayment, "Total"))
        sb.append("</Row>")
        sb.append("</Table></Worksheet></Workbook>")

        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    /**
     * Generates a paginated executive PDF financial report using Android PdfDocument.
     */
    fun generatePdfFile(
        context: Context,
        title: String,
        periodLabel: String,
        transactions: List<CashTransaction>,
        settings: AppSettings
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "Laporan_Farmasi21_${FormatUtils.todayDateKeyWib()}_${System.currentTimeMillis() % 10000}.pdf"
        val file = File(exportDir, fileName)

        val pageWidth = 842 // A4 Landscape for clean financial columns
        val pageHeight = 595
        val pdf = PdfDocument()

        val navyPaint = Paint().apply { color = Color.parseColor("#0B1F44") }
        val lightBluePaint = Paint().apply { color = Color.parseColor("#EFF6FF") }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        val whiteTitle = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val whiteSub = Paint().apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 10f
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.5f
            isAntiAlias = true
        }
        val boldBody = Paint().apply {
            color = Color.parseColor("#0B1F44")
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val kpiValuePaint = Paint().apply {
            color = Color.parseColor("#0B1F44")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val successTxs = transactions.filter { it.statusEnum() == TransactionStatus.BERHASIL }
        val totalNominal = successTxs.sumOf { it.nominal }
        val totalAdmin = successTxs.sumOf { it.adminFee }
        val totalIn = successTxs.sumOf { it.totalPayment }

        val colX = listOf(30f, 130f, 225f, 325f, 415f, 515f, 600f, 675f, 760f)
        val headers = listOf("No. Transaksi", "Tanggal", "Pelanggan", "Jenis", "Alur", "Nominal", "Admin", "Operator", "Status")

        fun drawHeader(canvas: Canvas, pageNum: Int) {
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 66f, navyPaint)
            canvas.drawText(settings.businessName.ifBlank { "FARMASI 21" }, 30f, 30f, whiteTitle)
            canvas.drawText("$title • Periode: $periodLabel", 30f, 48f, whiteSub)
            canvas.drawText("Hal. $pageNum • ${FormatUtils.formatDateTimeWib(System.currentTimeMillis())}", pageWidth - 200f, 48f, whiteSub)
        }

        fun drawTableHeader(canvas: Canvas, y: Float) {
            canvas.drawRect(24f, y - 13f, pageWidth - 24f, y + 6f, navyPaint)
            val hPaint = Paint(whiteSub).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 8.5f
            }
            headers.forEachIndexed { idx, label ->
                canvas.drawText(label, colX[idx], y, hPaint)
            }
        }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        drawHeader(canvas, pageNum)

        // KPI summary strip
        canvas.drawRect(24f, 78f, pageWidth - 24f, 122f, lightBluePaint)
        canvas.drawText("Transaksi Berhasil", 36f, 94f, bodyPaint)
        canvas.drawText("${successTxs.size} Transaksi", 36f, 111f, kpiValuePaint)

        canvas.drawText("Total Uang Keluar", 220f, 94f, bodyPaint)
        canvas.drawText(FormatUtils.formatRupiah(totalNominal), 220f, 111f, kpiValuePaint)

        canvas.drawText("Total Uang Masuk", 430f, 94f, bodyPaint)
        canvas.drawText(FormatUtils.formatRupiah(totalIn), 430f, 111f, kpiValuePaint)

        canvas.drawText("Pendapatan Admin", 640f, 94f, bodyPaint)
        canvas.drawText(FormatUtils.formatRupiah(totalAdmin), 640f, 111f, Paint(kpiValuePaint).apply { color = Color.parseColor("#047857") })

        var y = 148f
        drawTableHeader(canvas, y)
        y += 20f

        transactions.forEach { tx ->
            if (y > pageHeight - 40f) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                drawHeader(canvas, pageNum)
                y = 92f
                drawTableHeader(canvas, y)
                y += 20f
            }
            canvas.drawText(tx.txNumber.take(18), colX[0], y, bodyPaint)
            canvas.drawText(FormatUtils.formatShortDateFromKey(tx.dateKey) + " " + FormatUtils.formatTimeWib(tx.txEpochMillis).take(5), colX[1], y, bodyPaint)
            canvas.drawText(tx.customerName.take(18), colX[2], y, bodyPaint)
            canvas.drawText(tx.typeEnum().shortLabel, colX[3], y, bodyPaint)
            canvas.drawText("${tx.sourceAccountName.take(6)}→${tx.destAccountName.take(6)}", colX[4], y, bodyPaint)
            canvas.drawText(FormatUtils.formatRupiah(tx.nominal), colX[5], y, bodyPaint)
            canvas.drawText(FormatUtils.formatRupiah(tx.adminFee), colX[6], y, bodyPaint)
            canvas.drawText(tx.operatorName.take(14), colX[7], y, bodyPaint)
            canvas.drawText(tx.statusEnum().label, colX[8], y, boldBody)
            canvas.drawLine(24f, y + 5f, pageWidth - 24f, y + 5f, linePaint)
            y += 18f
        }

        if (transactions.isEmpty()) {
            canvas.drawText("Tidak ada transaksi pada periode ini.", 36f, y + 12f, bodyPaint)
        }

        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
