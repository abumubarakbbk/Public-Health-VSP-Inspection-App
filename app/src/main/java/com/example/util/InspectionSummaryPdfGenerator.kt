package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.model.InspectionFindings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object InspectionSummaryPdfGenerator {

    private const val PAGE_WIDTH = 612
    private const val PAGE_HEIGHT = 792
    private const val MARGIN_X = 40f
    private const val MARGIN_TOP = 38f
    private const val MARGIN_BOTTOM = 46f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2)
    private const val USPH_PASSING_SCORE = 86

    /**
     * Generates a formal PDF summary report file from Firestore [InspectionFindings]
     * using Android's native [PdfDocument] API.
     */
    suspend fun generateSummaryReportPdf(
        context: Context,
        inspectionFindings: List<InspectionFindings>,
        inspectorEmail: String? = null,
    ): File = withContext(Dispatchers.IO) {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val pdfFile = File(exportsDir, "Inspection_Summary_Report_$stamp.pdf")

        val document = buildSummaryPdfDocument(inspectionFindings, inspectorEmail)
        try {
            FileOutputStream(pdfFile).use { out ->
                document.writeTo(out)
            }
        } finally {
            document.close()
        }
        pdfFile
    }

    /**
     * Launches the Android system Print / Save-as-PDF preview for the formal
     * Firestore inspection summary report.
     */
    fun printSummaryReport(
        context: Context,
        inspectionFindings: List<InspectionFindings>,
        inspectorEmail: String? = null,
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: return
        val jobName = "DR.GARBA_PUNCHLIST Summary Report"
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("Inspection_Summary_Report.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback,
            ) {
                val document = buildSummaryPdfDocument(inspectionFindings, inspectorEmail)
                try {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                        return
                    }
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        document.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                } finally {
                    document.close()
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    fun shareSummaryReportPdf(context: Context, pdfFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "DR.GARBA_PUNCHLIST — Formal Inspection Summary Report")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Summary Report PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    fun buildSummaryPdfDocument(
        inspectionFindings: List<InspectionFindings>,
        inspectorEmail: String? = null,
    ): PdfDocument {
        val document = PdfDocument()
        val orderedFindings = inspectionFindings.sortedBy { it.timestamp?.toDate()?.time ?: Long.MAX_VALUE }
        val totalDeducted = orderedFindings.sumOf { it.pointDeduction.toInt() }
        val inspectionScore = (100 - totalDeducted).coerceAtLeast(0)
        val isPassing = inspectionScore >= USPH_PASSING_SCORE
        val photoCount = orderedFindings.count { !it.photoBase64.isNullOrBlank() }

        val dateFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        val generatedAt = dateFormat.format(Date())

        val navyBannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D2237")
        }
        val amberAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
        }
        val surfaceBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F4F7FA")
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCE3EA")
            strokeWidth = 0.9f
        }
        val bannerEyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FBBF24")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val bannerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bannerMetaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val sectionHeadingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D2237")
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val kpiLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val kpiValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 16f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A5F")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val tableCellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val itemTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val itemMetaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9.2f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val itemDescPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 10.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D2237")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val pvTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 10.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val maxY = PAGE_HEIGHT - MARGIN_BOTTOM
        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        fun nextPage() {
            drawPageFooter(canvas, pageNumber, footerPaint)
            document.finishPage(page)
            pageNumber += 1
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
        }

        // Formal Header Banner
        var y = MARGIN_TOP
        val bannerHeight = 76f
        val bannerRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + bannerHeight)
        canvas.drawRoundRect(bannerRect, 6f, 6f, navyBannerPaint)
        canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 4f, amberAccentPaint)

        canvas.drawText("DR.GARBA_PUNCHLIST · USPH SANITATION AUDIT", MARGIN_X + 14f, y + 22f, bannerEyebrowPaint)
        canvas.drawText("FORMAL INSPECTION SUMMARY REPORT", MARGIN_X + 14f, y + 42f, bannerTitlePaint)
        val inspectorSuffix = if (!inspectorEmail.isNullOrBlank()) "  |  Inspector: $inspectorEmail" else ""
        canvas.drawText("Generated: $generatedAt$inspectorSuffix", MARGIN_X + 14f, y + 60f, bannerMetaPaint)
        y += bannerHeight + 16f

        // Executive Summary Grid (4 KPI Cards)
        canvas.drawText("1. EXECUTIVE SUMMARY", MARGIN_X, y, sectionHeadingPaint)
        y += 8f

        val cardGap = 8f
        val cardWidth = (CONTENT_WIDTH - (cardGap * 3)) / 4f
        val cardHeight = 52f
        val kpis = listOf(
            Triple("FINDINGS", orderedFindings.size.toString(), Color.parseColor("#0F172A")),
            Triple("DEDUCTED", "-$totalDeducted PV", if (totalDeducted > 0) Color.parseColor("#C8462F") else Color.parseColor("#2E8B57")),
            Triple("SCORE", "$inspectionScore / 100", if (isPassing) Color.parseColor("#2E8B57") else Color.parseColor("#C8462F")),
            Triple("STATUS", if (isPassing) "PASS" else "FAIL", if (isPassing) Color.parseColor("#2E8B57") else Color.parseColor("#C8462F")),
        )

        kpis.forEachIndexed { index, (label, value, accentColor) ->
            val left = MARGIN_X + index * (cardWidth + cardGap)
            val rect = RectF(left, y, left + cardWidth, y + cardHeight)
            canvas.drawRoundRect(rect, 5f, 5f, surfaceBoxPaint)
            canvas.drawRoundRect(rect, 5f, 5f, borderPaint)
            canvas.drawText(label, left + 10f, y + 17f, kpiLabelPaint)
            kpiValuePaint.color = accentColor
            canvas.drawText(value, left + 10f, y + 39f, kpiValuePaint)
        }
        y += cardHeight + 10f
        canvas.drawText(
            "Photo Evidence Attached: $photoCount of ${orderedFindings.size} findings   ·   USPH Passing Threshold: $USPH_PASSING_SCORE / 100",
            MARGIN_X,
            y + 8f,
            itemMetaPaint,
        )
        y += 24f

        // Category Breakdown Table
        val categoryTotals = orderedFindings
            .groupBy { it.category.ifBlank { "General Sanitation" } }
            .map { (cat, items) -> Triple(cat, items.size, items.sumOf { it.pointDeduction.toInt() }) }
            .sortedByDescending { it.third }

        if (categoryTotals.isNotEmpty()) {
            val tableEstHeight = 36f + (categoryTotals.size * 22f)
            if (y + tableEstHeight > maxY) {
                nextPage()
                y = MARGIN_TOP
            }
            canvas.drawText("2. DEDUCTIONS BY CATEGORY", MARGIN_X, y, sectionHeadingPaint)
            y += 10f

            val headerRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 22f)
            canvas.drawRect(headerRect, surfaceBoxPaint)
            canvas.drawRect(headerRect, borderPaint)
            canvas.drawText("CATEGORY", MARGIN_X + 10f, y + 14.5f, tableHeaderPaint)
            canvas.drawText("ITEMS", PAGE_WIDTH - MARGIN_X - 130f, y + 14.5f, tableHeaderPaint)
            canvas.drawText("DEDUCTION", PAGE_WIDTH - MARGIN_X - 68f, y + 14.5f, tableHeaderPaint)
            y += 22f

            categoryTotals.forEach { (cat, count, pts) ->
                if (y + 22f > maxY) {
                    nextPage()
                    y = MARGIN_TOP
                }
                val rowRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 22f)
                canvas.drawRect(rowRect, borderPaint)
                val catText = if (cat.length > 42) cat.take(39) + "..." else cat
                canvas.drawText(catText, MARGIN_X + 10f, y + 14.5f, tableCellPaint)
                canvas.drawText(count.toString(), PAGE_WIDTH - MARGIN_X - 118f, y + 14.5f, tableCellPaint)
                pvTextPaint.color = if (pts > 0) Color.parseColor("#C8462F") else Color.parseColor("#2E8B57")
                canvas.drawText("-$pts PV", PAGE_WIDTH - MARGIN_X - 10f, y + 14.5f, pvTextPaint)
                y += 22f
            }
            y += 18f
        }

        // Itemized Firestore Inspection Findings
        val sectionNumber = if (categoryTotals.isNotEmpty()) "3" else "2"
        if (y + 36f > maxY) {
            nextPage()
            y = MARGIN_TOP
        }
        canvas.drawText("$sectionNumber. ITEMIZED INSPECTION FINDINGS", MARGIN_X, y, sectionHeadingPaint)
        y += 8f
        canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, dividerPaint)
        y += 12f

        orderedFindings.forEachIndexed { idx, finding ->
            val indexLabel = "#${idx + 1}"
            val badgeW = badgeTextPaint.measureText(indexLabel) + 14f
            val pvLabel = "-${finding.pointDeduction} PV"
            val pvW = pvTextPaint.measureText(pvLabel) + 14f
            val titleMaxW = (CONTENT_WIDTH - badgeW - pvW - 14f).toInt().coerceAtLeast(120)

            val titleLayout = staticLayout(finding.title.ifBlank { "Untitled Finding" }, itemTitlePaint, titleMaxW)

            val timestampText = finding.timestamp?.toDate()?.let { dateFormat.format(it) } ?: generatedAt
            val metaLine = buildList {
                if (finding.category.isNotBlank()) add(finding.category)
                add(timestampText)
            }.joinToString("  ·  ")
            val metaLayout = staticLayout(metaLine, itemMetaPaint, CONTENT_WIDTH.toInt())

            val descLayout = if (finding.description.isNotBlank()) {
                staticLayout(finding.description, itemDescPaint, CONTENT_WIDTH.toInt())
            } else {
                null
            }

            val bitmap: Bitmap? = ImageUtils.decodeBase64ToBitmap(finding.photoBase64)
            var photoDrawW = 0f
            var photoDrawH = 0f
            if (bitmap != null) {
                val maxPhotoW = 240f
                val maxPhotoH = 150f
                val scale = minOf(maxPhotoW / bitmap.width.toFloat(), maxPhotoH / bitmap.height.toFloat(), 1f)
                photoDrawW = bitmap.width * scale
                photoDrawH = bitmap.height * scale
            }

            val headerH = maxOf(19f, titleLayout.height.toFloat())
            val blockHeight = headerH +
                5f + metaLayout.height +
                (if (descLayout != null) 5f + descLayout.height else 0f) +
                (if (bitmap != null) 8f + photoDrawH else 0f) +
                16f

            if (y + blockHeight > maxY && y > MARGIN_TOP + 24f) {
                nextPage()
                y = MARGIN_TOP
            }

            // Index badge
            val badgeRect = RectF(MARGIN_X, y, MARGIN_X + badgeW, y + 18f)
            canvas.drawRoundRect(badgeRect, 4f, 4f, badgeBgPaint)
            canvas.drawText(indexLabel, MARGIN_X + 7f, y + 12.5f, badgeTextPaint)

            // Point deduction pill text
            pvTextPaint.color = if (finding.pointDeduction > 0L) {
                Color.parseColor("#C8462F")
            } else {
                Color.parseColor("#2E8B57")
            }
            canvas.drawText(pvLabel, PAGE_WIDTH - MARGIN_X, y + 12.5f, pvTextPaint)

            // Finding Title
            canvas.save()
            canvas.translate(MARGIN_X + badgeW + 8f, y + 1f)
            titleLayout.draw(canvas)
            canvas.restore()

            y += headerH + 5f

            // Category + Timestamp
            canvas.save()
            canvas.translate(MARGIN_X, y)
            metaLayout.draw(canvas)
            canvas.restore()
            y += metaLayout.height + 5f

            // Description
            if (descLayout != null) {
                canvas.save()
                canvas.translate(MARGIN_X, y)
                descLayout.draw(canvas)
                canvas.restore()
                y += descLayout.height + 6f
            }

            // Photo thumbnail evidence
            if (bitmap != null) {
                val dest = RectF(MARGIN_X, y, MARGIN_X + photoDrawW, y + photoDrawH)
                canvas.drawBitmap(bitmap, null, dest, null)
                canvas.drawRect(dest, borderPaint)
                bitmap.recycle()
                y += photoDrawH + 8f
            }

            y += 4f
            canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, dividerPaint)
            y += 10f
        }

        // Formal Certification Block
        if (y + 68f > maxY) {
            nextPage()
            y = MARGIN_TOP
        }
        val signBoxRect = RectF(MARGIN_X, y + 4f, PAGE_WIDTH - MARGIN_X, y + 60f)
        canvas.drawRoundRect(signBoxRect, 5f, 5f, surfaceBoxPaint)
        canvas.drawRoundRect(signBoxRect, 5f, 5f, borderPaint)
        canvas.drawText("INSPECTOR CERTIFICATION", MARGIN_X + 12f, y + 20f, kpiLabelPaint)
        canvas.drawText(
            "Report compiled from Firestore records (${orderedFindings.size} findings, Score: $inspectionScore/100).",
            MARGIN_X + 12f,
            y + 35f,
            tableCellPaint,
        )
        canvas.drawText(
            "Signature: ______________________________     Date: $generatedAt",
            MARGIN_X + 12f,
            y + 51f,
            itemMetaPaint,
        )

        drawPageFooter(canvas, pageNumber, footerPaint)
        document.finishPage(page)
        return document
    }

    private fun drawPageFooter(canvas: Canvas, pageNumber: Int, paint: Paint) {
        val label = "Page $pageNumber"
        val w = paint.measureText(label)
        canvas.drawText(label, PAGE_WIDTH - MARGIN_X - w, PAGE_HEIGHT - 20f, paint)
        canvas.drawText("DR.GARBA_PUNCHLIST — Formal Inspection Summary Report", MARGIN_X, PAGE_HEIGHT - 20f, paint)
    }

    private fun staticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.05f)
            .setIncludePad(false)
            .build()
    }
}
