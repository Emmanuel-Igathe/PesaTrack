package com.example.pesatrack.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MonthlyReportData(
    val monthName: String,
    val currency: String,
    val totalIncome: Double,
    val totalExpense: Double,
    val netSavings: Double,
    val savingsRate: Int,
    val categoryBreakdown: List<Pair<String, Double>>,
    val goalsProgress: List<Triple<String, Double, Double>>, // title, current, target
    val aiInsight: String = "Keep tracking every transaction. Maintaining a positive cashflow is the foundation of long-term financial independence!"
)

object PdfReportGenerator {

    /**
     * Generates a branded monthly PDF financial statement on-device and returns its File.
     */
    fun generateMonthlyReportPdf(
        context: Context,
        data: MonthlyReportData
    ): File? {
        val pdfDocument = PdfDocument()

        // Standard A4 dimensions: 595 x 842 points at 72 DPI
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        // Paints
        val emeraldColor = Color.rgb(16, 185, 129) // #10B981
        val darkBgColor = Color.rgb(13, 17, 23)     // #0D1117
        val grayTextColor = Color.rgb(100, 116, 139)
        val borderGray = Color.rgb(226, 232, 240)

        val headerPaint = Paint().apply {
            color = emeraldColor
            style = Paint.Style.FILL
        }

        val textPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 12f
            isAntiAlias = true
        }

        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val linePaint = Paint().apply {
            color = borderGray
            strokeWidth = 1f
        }

        // 1. Draw Emerald Header Banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 110f, headerPaint)

        // Header Title
        canvas.drawText("PESATRACK", 40f, 50f, titlePaint)
        titlePaint.textSize = 14f
        canvas.drawText("Monthly Financial Statement", 40f, 75f, titlePaint)

        // Date right-aligned in header
        val dateText = "Period: ${data.monthName}"
        val textWidth = boldPaint.measureText(dateText)
        boldPaint.color = Color.WHITE
        canvas.drawText(dateText, pageWidth - textWidth - 40f, 55f, boldPaint)
        boldPaint.color = Color.BLACK

        val generatedDate = SimpleDateFormat("Generated: dd MMM yyyy", Locale.US).format(Date())
        val genWidth = textPaint.measureText(generatedDate)
        textPaint.color = Color.WHITE
        canvas.drawText(generatedDate, pageWidth - genWidth - 40f, 75f, textPaint)
        textPaint.color = Color.DKGRAY

        var currentY = 145f

        // 2. Executive Financial Summary Cards
        boldPaint.textSize = 16f
        canvas.drawText("1. Financial Performance Summary", 40f, currentY, boldPaint)
        currentY += 20f

        val boxWidth = (pageWidth - 80f - 20f) / 3f // 3 equal boxes
        val boxHeight = 70f

        val summaryCards = listOf(
            Triple("TOTAL INCOME", "${data.currency} ${String.format(Locale.US, "%,.2f", data.totalIncome)}", Color.rgb(16, 185, 129)),
            Triple("TOTAL EXPENSES", "${data.currency} ${String.format(Locale.US, "%,.2f", data.totalExpense)}", Color.rgb(239, 68, 68)),
            Triple("NET SAVINGS", "${data.currency} ${String.format(Locale.US, "%,.2f", data.netSavings)} (${data.savingsRate}%)", Color.rgb(59, 130, 246))
        )

        val cardBgPaint = Paint().apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }

        for (i in summaryCards.indices) {
            val left = 40f + i * (boxWidth + 10f)
            val card = summaryCards[i]

            canvas.drawRoundRect(left, currentY, left + boxWidth, currentY + boxHeight, 8f, 8f, cardBgPaint)

            textPaint.textSize = 10f
            textPaint.color = grayTextColor
            canvas.drawText(card.first, left + 12f, currentY + 24f, textPaint)

            boldPaint.textSize = 13f
            boldPaint.color = card.third
            canvas.drawText(card.second, left + 12f, currentY + 48f, boldPaint)
        }

        currentY += boxHeight + 35f
        boldPaint.color = Color.BLACK

        // 3. Category Breakdown Table
        boldPaint.textSize = 15f
        canvas.drawText("2. Expenses by Category", 40f, currentY, boldPaint)
        currentY += 15f

        // Table Header
        canvas.drawLine(40f, currentY, pageWidth - 40f, currentY, linePaint)
        currentY += 18f
        boldPaint.textSize = 11f
        canvas.drawText("CATEGORY", 45f, currentY, boldPaint)
        canvas.drawText("AMOUNT", 360f, currentY, boldPaint)
        canvas.drawText("SHARE", 480f, currentY, boldPaint)
        currentY += 10f
        canvas.drawLine(40f, currentY, pageWidth - 40f, currentY, linePaint)
        currentY += 18f

        textPaint.textSize = 11f
        textPaint.color = Color.DKGRAY

        if (data.categoryBreakdown.isEmpty()) {
            canvas.drawText("No recorded expenses for this statement period.", 45f, currentY, textPaint)
            currentY += 22f
        } else {
            for ((catName, amount) in data.categoryBreakdown) {
                val percentage = if (data.totalExpense > 0) ((amount / data.totalExpense) * 100).toInt() else 0
                canvas.drawText(catName, 45f, currentY, textPaint)
                canvas.drawText("${data.currency} ${String.format(Locale.US, "%,.2f", amount)}", 360f, currentY, textPaint)
                canvas.drawText("$percentage%", 480f, currentY, textPaint)
                currentY += 20f
                if (currentY > 700f) break // Protect page margin
            }
        }

        currentY += 15f

        // 4. Savings Goals Progress
        if (data.goalsProgress.isNotEmpty()) {
            boldPaint.textSize = 15f
            canvas.drawText("3. Active Savings Goals", 40f, currentY, boldPaint)
            currentY += 18f

            textPaint.textSize = 11f
            for ((title, current, target) in data.goalsProgress) {
                val percent = if (target > 0) ((current / target) * 100).toInt() else 0
                canvas.drawText("• $title: ${data.currency} ${String.format(Locale.US, "%,.2f", current)} / ${data.currency} ${String.format(Locale.US, "%,.2f", target)} ($percent% achieved)", 45f, currentY, textPaint)
                currentY += 18f
            }
            currentY += 15f
        }

        // 5. PesaBot AI Takeaway Box
        val aiBoxHeight = 85f
        val aiBoxPaint = Paint().apply {
            color = Color.rgb(240, 253, 244) // Light emerald tint
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(40f, currentY, pageWidth - 40f, currentY + aiBoxHeight, 8f, 8f, aiBoxPaint)

        boldPaint.color = emeraldColor
        boldPaint.textSize = 12f
        canvas.drawText("💡 PesaBot Monthly Financial Takeaway:", 55f, currentY + 25f, boldPaint)

        textPaint.color = Color.DKGRAY
        textPaint.textSize = 10.5f

        // Wrap AI insight text simply
        val words = data.aiInsight.split(" ")
        var line = ""
        var lineY = currentY + 45f
        for (w in words) {
            if (textPaint.measureText("$line $w") < (pageWidth - 120f)) {
                line = if (line.isEmpty()) w else "$line $w"
            } else {
                canvas.drawText(line, 55f, lineY, textPaint)
                lineY += 14f
                line = w
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line, 55f, lineY, textPaint)
        }

        // Footer
        textPaint.textSize = 9f
        textPaint.color = grayTextColor
        canvas.drawText("Generated locally and securely by PesaTrack. No sensitive banking credentials are stored.", 40f, pageHeight - 35f, textPaint)

        pdfDocument.finishPage(page)

        // Write to cache file
        return try {
            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val cleanMonth = data.monthName.replace(" ", "_")
            val pdfFile = File(reportsDir, "PesaTrack_Statement_$cleanMonth.pdf")
            val fos = FileOutputStream(pdfFile)
            pdfDocument.writeTo(fos)
            fos.close()
            pdfDocument.close()
            pdfFile
        } catch (e: Exception) {
            e.printStackTrace()
            pdfDocument.close()
            null
        }
    }

    /**
     * Opens Android System Share Sheet to let user save to Downloads, WhatsApp, Email, or Print.
     */
    fun sharePdf(context: Context, pdfFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(intent, "Download or Share Monthly Statement"))
    }
}
