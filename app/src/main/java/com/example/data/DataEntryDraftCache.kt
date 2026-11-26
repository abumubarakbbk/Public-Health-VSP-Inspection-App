package com.example.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

data class DataEntryDraft(
    val title: String = "",
    val description: String = "",
    val category: String = "",
    val pointDeductionInput: String = "",
    val photoBase64: String? = null,
    val updatedAtMillis: Long = 0L,
) {
    val hasAnyInput: Boolean
        get() = title.isNotBlank() ||
            description.isNotBlank() ||
            category.isNotBlank() ||
            pointDeductionInput.isNotBlank() ||
            !photoBase64.isNullOrBlank()
}

/**
 * Persists in-progress DataEntryScreen inputs into a local temporary cache file
 * under [Context.getCacheDir] so work survives accidental app closure or process death.
 */
class DataEntryDraftCache(context: Context) {

    private val draftsDir = File(context.applicationContext.cacheDir, "drafts")
    private val ioLock = Any()

    suspend fun loadDraft(userId: String): DataEntryDraft? = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext null
        synchronized(ioLock) {
            val file = draftFile(userId)
            if (!file.exists()) return@withContext null
            return@withContext try {
                val raw = file.readText(Charsets.UTF_8)
                val json = JSONObject(raw)
                val draft = DataEntryDraft(
                    title = json.optString(KEY_TITLE, ""),
                    description = json.optString(KEY_DESCRIPTION, ""),
                    category = json.optString(KEY_CATEGORY, ""),
                    pointDeductionInput = json.optString(KEY_POINT_DEDUCTION, ""),
                    photoBase64 = json.optString(KEY_PHOTO_BASE64, "").ifBlank { null },
                    updatedAtMillis = json.optLong(KEY_UPDATED_AT, file.lastModified()),
                )
                if (draft.hasAnyInput) draft else {
                    file.delete()
                    null
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to read DataEntry draft cache", e)
                file.delete()
                null
            }
        }
    }

    suspend fun saveDraft(userId: String, draft: DataEntryDraft) = withContext(Dispatchers.IO) {
        saveDraftSync(userId, draft)
    }

    fun saveDraftSync(userId: String, draft: DataEntryDraft) {
        if (userId.isBlank()) return
        synchronized(ioLock) {
            val file = draftFile(userId)
            if (!draft.hasAnyInput) {
                if (file.exists()) file.delete()
                return
            }
            try {
                if (!draftsDir.exists()) {
                    draftsDir.mkdirs()
                }
                val timestamp = if (draft.updatedAtMillis > 0L) {
                    draft.updatedAtMillis
                } else {
                    System.currentTimeMillis()
                }
                val json = JSONObject().apply {
                    put(KEY_TITLE, draft.title)
                    put(KEY_DESCRIPTION, draft.description)
                    put(KEY_CATEGORY, draft.category)
                    put(KEY_POINT_DEDUCTION, draft.pointDeductionInput)
                    if (!draft.photoBase64.isNullOrBlank()) {
                        put(KEY_PHOTO_BASE64, draft.photoBase64)
                    }
                    put(KEY_UPDATED_AT, timestamp)
                }
                val tempFile = File(draftsDir, "${file.name}.tmp")
                tempFile.writeText(json.toString(), Charsets.UTF_8)
                if (!tempFile.renameTo(file)) {
                    file.writeText(json.toString(), Charsets.UTF_8)
                    tempFile.delete()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to save DataEntry draft cache", e)
            }
        }
    }

    suspend fun clearDraft(userId: String) = withContext(Dispatchers.IO) {
        clearDraftSync(userId)
    }

    fun clearDraftSync(userId: String) {
        if (userId.isBlank()) return
        synchronized(ioLock) {
            val file = draftFile(userId)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    private fun draftFile(userId: String): File {
        val safeId = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64)
        return File(draftsDir, "data_entry_draft_${safeId}.json")
    }

    private companion object {
        const val TAG = "DataEntryDraftCache"
        const val KEY_TITLE = "title"
        const val KEY_DESCRIPTION = "description"
        const val KEY_CATEGORY = "category"
        const val KEY_POINT_DEDUCTION = "pointDeductionInput"
        const val KEY_PHOTO_BASE64 = "photoBase64"
        const val KEY_UPDATED_AT = "updatedAtMillis"
    }
}
