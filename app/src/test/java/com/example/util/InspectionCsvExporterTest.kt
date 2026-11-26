package com.example.util

import com.example.model.InspectionFindings
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class InspectionCsvExporterTest {

    @Test
    fun buildCsvContent_includesUtf8BomAndTenHeaderColumns() {
        val csv = InspectionCsvExporter.buildCsvContent(emptyList())
        assertTrue(csv.startsWith("\uFEFF"))
        val lines = csv.removePrefix("\uFEFF").split("\r\n").filter { it.isNotEmpty() }
        assertEquals(1, lines.size)
        assertEquals(
            "Finding ID,Timestamp,Title,Category,Point Deduction (PV),Severity,Description,Photo Attached,Sync Status,Inspector",
            lines.first(),
        )
    }

    @Test
    fun buildCsvContent_escapesCommasQuotesAndNewlinesPerRfc4180() {
        val ts = Timestamp(Date(1700000000000L))
        val items = listOf(
            InspectionFindings(
                id = "f-1",
                userId = "uid-1",
                title = "Galley \"Walk-In\", Deck 3",
                description = "Line 1, cold air\nLine 2 \"seal\" torn",
                category = "PHF Temperature",
                pointDeduction = 4L,
                photoBase64 = "abc123",
                timestamp = ts,
            ),
            InspectionFindings(
                id = "f-2",
                userId = "uid-1",
                title = "Hand Sink Soap",
                description = "Dispenser empty",
                category = "",
                pointDeduction = 0L,
                photoBase64 = null,
                timestamp = null,
            ),
        )

        val csv = InspectionCsvExporter.buildCsvContent(
            inspectionFindings = items,
            pendingFindingIds = setOf("f-2"),
            inspectorEmail = "inspector@ship.org",
        )

        assertTrue(csv.contains("\"Galley \"\"Walk-In\"\", Deck 3\""))
        assertTrue(csv.contains("\"Line 1, cold air\nLine 2 \"\"seal\"\" torn\""))
        assertTrue(csv.contains("4,Deducted,"))
        assertTrue(csv.contains(",Yes,Synced,inspector@ship.org"))
        assertTrue(csv.contains("f-2,Pending,Hand Sink Soap,General Sanitation,0,Observation,Dispenser empty,No,Pending Sync,inspector@ship.org"))
    }
}
