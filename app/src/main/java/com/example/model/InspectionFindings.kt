package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class InspectionFindings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "",
    val pointDeduction: Long = 0L,
    val photoBase64: String? = null,
    @ServerTimestamp val timestamp: Timestamp? = null,
) {
    fun toFirestoreMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("title", title)
        put("description", description)
        put("category", category)
        put("pointDeduction", pointDeduction)
        put("timestamp", timestamp ?: FieldValue.serverTimestamp())
        if (!photoBase64.isNullOrBlank()) {
            put("photoBase64", photoBase64)
        }
    }

    companion object {
        fun fromFinding(finding: Finding): InspectionFindings {
            val locationLabel = finding.location.ifBlank { "Vessel Inspection" }
            return InspectionFindings(
                id = finding.id,
                userId = finding.userId,
                title = "REF ${finding.refNumber} — $locationLabel",
                description = finding.notes.ifBlank { finding.refDescription },
                category = finding.refDescription,
                pointDeduction = if (finding.pointDeducted) finding.pointValue else 0L,
                photoBase64 = finding.photoBase64,
                timestamp = finding.createdAt,
            )
        }
    }
}
