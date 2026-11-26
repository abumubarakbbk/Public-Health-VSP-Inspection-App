package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.InspectionFindings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object InspectionCsvExporter {

    private const val UTF8_BOM = "\uFEFF"
    private const val CRLF = "\r\n"

    val CSV_HEADERS = listOf(
        "Finding ID",
        "Timestamp",
        "Title",
        "Category",
        "Point Deduction (PV)",
        "Severity",
        "Description",
        "Photo Attached",
        "Sync Status",
        "Inspector",
    )

    fun buildDefaultCsvFilename(now: Date = Date()): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(now)
        return "USPH_Inspection_Findings_$stamp.csv"
    }

    /**
     * Builds an RFC 4180 compliant CSV string (prefixed with a UTF-8 BOM for
     * seamless Excel / Google Sheets import) from [inspectionFindings] in the exact
     * order provided.
     */
    fun buildCsvContent(
        inspectionFindings: List<InspectionFindings>,
        pendingFindingIds: Set<String> = emptySet(),
        inspectorEmail: String? = null,
    ): String {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val builder = StringBuilder()
        builder.append(UTF8_BOM)
        builder.append(CSV_HEADERS.joinToString(",") { escapeCsvField(it) })
        builder.append(CRLF)

        val resolvedInspector = inspectorEmail?.trim()?.takeIf { it.isNotEmpty() }

        inspectionFindings.forEach { finding ->
            val timestampStr = finding.timestamp?.toDate()?.let { dateFormat.format(it) } ?: "Pending"
            val categoryStr = finding.category.trim().ifBlank { "General Sanitation" }
            val severityStr = if (finding.pointDeduction > 0L) "Deducted" else "Observation"
            val photoStr = if (!finding.photoBase64.isNullOrBlank()) "Yes" else "No"
            val syncStatusStr = if (finding.id in pendingFindingIds) "Pending Sync" else "Synced"
            val inspectorStr = resolvedInspector ?: finding.userId

            val row = listOf(
                finding.id,
                timestampStr,
                finding.title.ifBlank { "Untitled Finding" },
                categoryStr,
                finding.pointDeduction.toString(),
                severityStr,
                finding.description,
                photoStr,
                syncStatusStr,
                inspectorStr,
            )
            builder.append(row.joinToString(",") { escapeCsvField(it) })
            builder.append(CRLF)
        }

        return builder.toString()
    }

    internal fun escapeCsvField(value: String): String {
        val normalized = value
            .replace("\r\n", "\n")
            .replace("\r", "\n")
        val needsQuoting = normalized.isNotEmpty() && (
            normalized.contains(',') ||
                normalized.contains('"') ||
                normalized.contains('\n') ||
                normalized.first().isWhitespace() ||
                normalized.last().isWhitespace()
            )
        return if (needsQuoting) {
            "\"${normalized.replace("\"", "\"\"")}\""
        } else {
            normalized
        }
    }

    suspend fun generateCsvFile(
        context: Context,
        inspectionFindings: List<InspectionFindings>,
        pendingFindingIds: Set<String> = emptySet(),
        inspectorEmail: String? = null,
    ): File = withContext(Dispatchers.IO) {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val csvFile = File(exportsDir, buildDefaultCsvFilename())
        val content = buildCsvContent(
            inspectionFindings = inspectionFindings,
            pendingFindingIds = pendingFindingIds,
            inspectorEmail = inspectorEmail,
        )
        FileOutputStream(csvFile).use { out ->
            out.write(content.toByteArray(StandardCharsets.UTF_8))
        }
        csvFile
    }

    suspend fun writeCsvToUri(
        context: Context,
        uri: Uri,
        inspectionFindings: List<InspectionFindings>,
        pendingFindingIds: Set<String> = emptySet(),
        inspectorEmail: String? = null,
    ) = withContext(Dispatchers.IO) {
        val content = buildCsvContent(
            inspectionFindings = inspectionFindings,
            pendingFindingIds = pendingFindingIds,
            inspectorEmail = inspectorEmail,
        )
        val outputStream = context.contentResolver.openOutputStream(uri)
            ?: error("Unable to open destination URI for CSV export")
        outputStream.use { out ->
            out.write(content.toByteArray(StandardCharsets.UTF_8))
        }
    }

    fun shareCsvFile(context: Context, csvFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            csvFile,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "DR.GARBA_PUNCHLIST — Inspection Findings CSV")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Inspection Findings CSV").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }
}
