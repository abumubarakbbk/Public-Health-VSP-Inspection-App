package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class Finding(
    @DocumentId val id: String = "",
    val userId: String = "",
    val refNumber: Long = 0L,
    val refDescription: String = "",
    val pointValue: Long = 0L,
    val pointDeducted: Boolean = true,
    val location: String = "",
    val notes: String = "",
    val photoBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class FindingFilter {
    ALL,
    DEDUCTED,
    NOT_DEDUCTED,
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
