package com.example.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class DriveUploadResult(
    val fileId: String,
    val fileName: String,
    val webViewLink: String,
)

class GoogleDriveUploadException(
    val statusCode: Int,
    message: String,
) : Exception(message)

object GoogleDriveUploader {

    private const val DRIVE_MULTIPART_UPLOAD_URL =
        "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,webViewLink"
    private const val PDF_MIME_TYPE = "application/pdf"
    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val READ_TIMEOUT_MS = 45_000

    suspend fun uploadPdfToDrive(
        accessToken: String,
        pdfFile: File,
        description: String = "DR.GARBA_PUNCHLIST USPH vessel sanitation compliance PDF report",
    ): DriveUploadResult = withContext(Dispatchers.IO) {
        require(accessToken.isNotBlank()) { "Missing Google Drive access token" }
        require(pdfFile.exists() && pdfFile.length() > 0L) { "Generated PDF file is empty or missing" }

        val pdfBytes = pdfFile.readBytes()
        val boundary = "garba_punchlist_${UUID.randomUUID().toString().replace("-", "")}"
        val payload = buildMultipartRelatedPayload(
            boundary = boundary,
            fileName = pdfFile.name,
            description = description,
            pdfBytes = pdfBytes,
        )

        val connection = (URL(DRIVE_MULTIPART_UPLOAD_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doInput = true
            doOutput = true
            useCaches = false
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            setFixedLengthStreamingMode(payload.size)
        }

        try {
            connection.outputStream.use { out ->
                out.write(payload)
                out.flush()
            }

            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (statusCode !in 200..299) {
                throw GoogleDriveUploadException(
                    statusCode = statusCode,
                    message = parseDriveErrorMessage(body, statusCode),
                )
            }

            parseDriveFileResponse(body, fallbackName = pdfFile.name)
        } finally {
            connection.disconnect()
        }
    }

    internal fun buildMultipartRelatedPayload(
        boundary: String,
        fileName: String,
        description: String,
        pdfBytes: ByteArray,
    ): ByteArray {
        val metadataJson = buildString {
            append('{')
            append("\"name\":\"").append(escapeJson(fileName)).append("\",")
            append("\"mimeType\":\"").append(PDF_MIME_TYPE).append('"')
            if (description.isNotBlank()) {
                append(",\"description\":\"").append(escapeJson(description)).append('"')
            }
            append('}')
        }

        val output = ByteArrayOutputStream()
        fun writeAscii(text: String) {
            output.write(text.toByteArray(Charsets.UTF_8))
        }

        writeAscii("--$boundary\r\n")
        writeAscii("Content-Type: application/json; charset=UTF-8\r\n\r\n")
        writeAscii(metadataJson)
        writeAscii("\r\n--$boundary\r\n")
        writeAscii("Content-Type: $PDF_MIME_TYPE\r\n\r\n")
        output.write(pdfBytes)
        writeAscii("\r\n--$boundary--\r\n")

        return output.toByteArray()
    }

    internal fun parseDriveFileResponse(
        responseBody: String,
        fallbackName: String,
    ): DriveUploadResult {
        val (fileId, nameRaw, webViewRaw) = try {
            val json = JSONObject(responseBody)
            Triple(
                json.optString("id").trim(),
                json.optString("name").trim(),
                json.optString("webViewLink").trim(),
            )
        } catch (_: Throwable) {
            Triple(
                extractJsonStringField(responseBody, "id").orEmpty().trim(),
                extractJsonStringField(responseBody, "name").orEmpty().trim(),
                extractJsonStringField(responseBody, "webViewLink").orEmpty().trim(),
            )
        }
        if (fileId.isEmpty()) {
            throw GoogleDriveUploadException(
                statusCode = 500,
                message = "Google Drive did not return a file ID",
            )
        }
        val name = nameRaw.ifEmpty { fallbackName }
        val webViewLink = webViewRaw.ifEmpty {
            "https://drive.google.com/file/d/$fileId/view"
        }
        return DriveUploadResult(
            fileId = fileId,
            fileName = name,
            webViewLink = webViewLink,
        )
    }

    internal fun parseDriveErrorMessage(
        errorBody: String?,
        statusCode: Int,
    ): String {
        if (!errorBody.isNullOrBlank()) {
            val apiMessage = try {
                JSONObject(errorBody).optJSONObject("error")?.optString("message")?.trim()
            } catch (_: Throwable) {
                extractJsonStringField(errorBody, "message")?.trim()
            }
            if (!apiMessage.isNullOrEmpty()) {
                return apiMessage
            }
        }
        return when (statusCode) {
            401 -> "Google Drive session expired. Please authorize again."
            403 -> "Google Drive permission denied. Verify Drive access is granted."
            else -> "HTTP $statusCode"
        }
    }

    private fun escapeJson(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    private fun extractJsonStringField(json: String, field: String): String? {
        val pattern = Regex("\"${Regex.escape(field)}\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        val raw = pattern.find(json)?.groupValues?.getOrNull(1) ?: return null
        return raw
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
            .replace("\\/", "/")
    }
}
