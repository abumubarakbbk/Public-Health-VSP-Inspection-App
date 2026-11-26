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
import com.example.model.Finding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExporter {

    private const val PAGE_WIDTH = 612
    private const val PAGE_HEIGHT = 792
    private const val MARGIN_X = 40f
    private const val MARGIN_TOP = 42f
    private const val MARGIN_BOTTOM = 44f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2)

    suspend fun generatePdfFile(context: Context, findings: List<Finding>): File =
        withContext(Dispatchers.IO) {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val pdfFile = File(exportsDir, "USPH_Punchlist_$stamp.pdf")

            val document = buildPdfDocument(findings)
            try {
                FileOutputStream(pdfFile).use { out ->
                    document.writeTo(out)
                }
            } finally {
                document.close()
            }
            pdfFile
        }

    fun printFindingsPdf(context: Context, findings: List<Finding>) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: return
        val jobName = "DR.GARBA_PUNCHLIST Report"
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
                val info = PrintDocumentInfo.Builder("USPH_Punchlist_Report.pdf")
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
                val document = buildPdfDocument(findings)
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

    fun sharePdfFile(context: Context, pdfFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "DR.GARBA_PUNCHLIST — USPH Inspection Report")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Inspection PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    private fun buildPdfDocument(findings: List<Finding>): PdfDocument {
        val document = PdfDocument()
        val orderedFindings = findings.sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
        val totalDeducted = orderedFindings.sumOf { if (it.pointDeducted) it.pointValue.toInt() else 0 }
        val dateFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        val generatedAt = dateFormat.format(Date())

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A2733")
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5B7A99")
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val genPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A97A3")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val summaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A2733")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CCCCCC")
            strokeWidth = 1f
        }
        val lightLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E6EA")
            strokeWidth = 0.8f
        }
        val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EEF2F6")
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A2733")
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val descPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A2733")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7A88")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val notesPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#33414C")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val pvPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = MARGIN_TOP

        // Report Header on Page 1
        canvas.drawText("DR.GARBA_PUNCHLIST", MARGIN_X, y + 16f, titlePaint)
        y += 23f
        canvas.drawText("USPH Vessel Sanitation Inspection Log", MARGIN_X, y + 10f, subPaint)
        y += 15f
        canvas.drawText("Generated $generatedAt", MARGIN_X, y + 9f, genPaint)
        y += 18f

        canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, linePaint)
        y += 16f
        canvas.drawText("Total Findings: ${orderedFindings.size}", MARGIN_X, y, summaryPaint)
        val totalText = "Total Point Deducted: $totalDeducted"
        val totalW = summaryPaint.measureText(totalText)
        canvas.drawText(totalText, PAGE_WIDTH - MARGIN_X - totalW, y, summaryPaint)
        y += 8f
        canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, linePaint)
        y += 14f

        val maxY = PAGE_HEIGHT - MARGIN_BOTTOM

        orderedFindings.forEach { finding ->
            val badgeText = "REF ${finding.refNumber}"
            val badgeW = badgeTextPaint.measureText(badgeText) + 14f
            val pvLabel = "PV ${finding.pointValue}"
            val pvW = pvPaint.measureText(pvLabel) + 12f
            val descMaxW = (CONTENT_WIDTH - badgeW - pvW - 14f).toInt().coerceAtLeast(120)

            val descLayout = staticLayout(finding.refDescription, descPaint, descMaxW)

            val timestampText = finding.createdAt?.toDate()?.let { dateFormat.format(it) } ?: generatedAt
            val metaParts = buildList {
                if (finding.location.isNotBlank()) add(finding.location)
                add(timestampText)
                add("Point Deducted: ${if (finding.pointDeducted) "Yes" else "No"}")
            }
            val metaLayout = staticLayout(metaParts.joinToString("  ·  "), metaPaint, CONTENT_WIDTH.toInt())

            val notesLayout = if (finding.notes.isNotBlank()) {
                staticLayout(finding.notes, notesPaint, CONTENT_WIDTH.toInt())
            } else {
                null
            }

            val bitmap: Bitmap? = ImageUtils.decodeBase64ToBitmap(finding.photoBase64)
            var photoDrawW = 0f
            var photoDrawH = 0f
            if (bitmap != null) {
                val maxPhotoW = CONTENT_WIDTH
                val maxPhotoH = 190f
                val scale = minOf(maxPhotoW / bitmap.width.toFloat(), maxPhotoH / bitmap.height.toFloat(), 1f)
                photoDrawW = bitmap.width * scale
                photoDrawH = bitmap.height * scale
            }

            val topHeight = maxOf(20f, descLayout.height.toFloat())
            val blockHeight = topHeight +
                6f + metaLayout.height +
                (if (notesLayout != null) 6f + notesLayout.height else 0f) +
                (if (bitmap != null) 8f + photoDrawH else 0f) +
                16f

            if (y + blockHeight > maxY && y > MARGIN_TOP + 20f) {
                drawPageFooter(canvas, pageNumber, genPaint)
                document.finishPage(page)
                pageNumber += 1
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = MARGIN_TOP
            }

            // Badge
            val badgeRect = RectF(MARGIN_X, y, MARGIN_X + badgeW, y + 18f)
            canvas.drawRoundRect(badgeRect, 4f, 4f, badgeBgPaint)
            canvas.drawText(badgeText, MARGIN_X + 7f, y + 12.5f, badgeTextPaint)

            // PV value
            pvPaint.color = when {
                !finding.pointDeducted -> Color.parseColor("#9AA5AD")
                finding.pointValue == 0L -> Color.parseColor("#3A9E6A")
                else -> Color.parseColor("#C8462F")
            }
            pvPaint.isStrikeThruText = !finding.pointDeducted
            canvas.drawText(pvLabel, PAGE_WIDTH - MARGIN_X, y + 12.5f, pvPaint)
            pvPaint.isStrikeThruText = false

            // Description
            canvas.save()
            canvas.translate(MARGIN_X + badgeW + 8f, y + 1f)
            descLayout.draw(canvas)
            canvas.restore()

            y += topHeight + 5f

            // Metadata
            canvas.save()
            canvas.translate(MARGIN_X, y)
            metaLayout.draw(canvas)
            canvas.restore()
            y += metaLayout.height + 5f

            // Notes
            if (notesLayout != null) {
                canvas.save()
                canvas.translate(MARGIN_X, y)
                notesLayout.draw(canvas)
                canvas.restore()
                y += notesLayout.height + 6f
            }

            // Photo
            if (bitmap != null) {
                val dest = RectF(MARGIN_X, y, MARGIN_X + photoDrawW, y + photoDrawH)
                canvas.drawBitmap(bitmap, null, dest, null)
                bitmap.recycle()
                y += photoDrawH + 8f
            }

            y += 4f
            canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, lightLinePaint)
            y += 10f
        }

        drawPageFooter(canvas, pageNumber, genPaint)
        document.finishPage(page)
        return document
    }

    private fun drawPageFooter(canvas: Canvas, pageNumber: Int, paint: Paint) {
        val label = "Page $pageNumber"
        val w = paint.measureText(label)
        canvas.drawText(label, PAGE_WIDTH - MARGIN_X - w, PAGE_HEIGHT - 20f, paint)
        canvas.drawText("DR.GARBA_PUNCHLIST — USPH Inspection Log", MARGIN_X, PAGE_HEIGHT - 20f, paint)
    }

    private fun staticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.05f)
            .setIncludePad(false)
            .build()
    }
}
