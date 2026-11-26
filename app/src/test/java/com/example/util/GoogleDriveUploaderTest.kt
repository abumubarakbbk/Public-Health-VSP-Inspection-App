package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleDriveUploaderTest {

    @Test
    fun buildMultipartRelatedPayload_containsMetadataAndBinaryPdfParts() {
        val boundary = "test_boundary_123"
        val pdfBytes = "%PDF-1.4\n%mock\n".toByteArray(Charsets.ISO_8859_1)

        val payloadBytes = GoogleDriveUploader.buildMultipartRelatedPayload(
            boundary = boundary,
            fileName = "Inspection_Summary_Report.pdf",
            description = "USPH compliance backup",
            pdfBytes = pdfBytes,
        )
        val payloadText = payloadBytes.toString(Charsets.UTF_8)

        assertTrue(payloadText.contains("--$boundary\r\nContent-Type: application/json; charset=UTF-8"))
        assertTrue(payloadText.contains("\"name\":\"Inspection_Summary_Report.pdf\""))
        assertTrue(payloadText.contains("\"mimeType\":\"application/pdf\""))
        assertTrue(payloadText.contains("Content-Type: application/pdf\r\n\r\n%PDF-1.4"))
        assertTrue(payloadText.endsWith("\r\n--$boundary--\r\n"))
    }

    @Test
    fun parseDriveFileResponse_usesReturnedFieldsAndConstructsFallbackLinkWhenMissing() {
        val fullJson = """{"id":"abc123","name":"Report.pdf","webViewLink":"https://drive.google.com/file/d/abc123/view"}"""
        val fullResult = GoogleDriveUploader.parseDriveFileResponse(fullJson, fallbackName = "Fallback.pdf")
        assertEquals("abc123", fullResult.fileId)
        assertEquals("Report.pdf", fullResult.fileName)
        assertEquals("https://drive.google.com/file/d/abc123/view", fullResult.webViewLink)

        val minimalJson = """{"id":"xyz789"}"""
        val minimalResult = GoogleDriveUploader.parseDriveFileResponse(minimalJson, fallbackName = "Fallback.pdf")
        assertEquals("xyz789", minimalResult.fileId)
        assertEquals("Fallback.pdf", minimalResult.fileName)
        assertEquals("https://drive.google.com/file/d/xyz789/view", minimalResult.webViewLink)
    }

    @Test
    fun parseDriveErrorMessage_extractsApiErrorOrFallsBackCleanly() {
        val apiErrorJson = """{"error":{"code":403,"message":"Insufficient Permission"}}"""
        assertEquals("Insufficient Permission", GoogleDriveUploader.parseDriveErrorMessage(apiErrorJson, 403))
        assertEquals(
            "Google Drive session expired. Please authorize again.",
            GoogleDriveUploader.parseDriveErrorMessage(null, 401),
        )
    }
}
