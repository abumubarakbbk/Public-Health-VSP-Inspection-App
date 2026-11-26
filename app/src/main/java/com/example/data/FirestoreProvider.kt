package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

object FirestoreProvider {
    private const val TAG = "FirestoreProvider"
    private const val OFFLINE_CACHE_SIZE_BYTES = 200L * 1024L * 1024L // 200 MB persistent disk cache

    @Volatile
    private var configuredDatabaseId: String? = null

    fun getDatabase(context: Context): FirebaseFirestore {
        val appContext = context.applicationContext
        val databaseId = appContext.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)

        if (configuredDatabaseId != databaseId) {
            synchronized(this) {
                if (configuredDatabaseId != databaseId) {
                    try {
                        val persistentCache = PersistentCacheSettings.newBuilder()
                            .setSizeBytes(OFFLINE_CACHE_SIZE_BYTES)
                            .build()
                        val settings = FirebaseFirestoreSettings.Builder()
                            .setLocalCacheSettings(persistentCache)
                            .build()
                        db.firestoreSettings = settings
                    } catch (e: IllegalStateException) {
                        // Settings were already locked after initial Firestore usage; safe to ignore.
                        Log.d(TAG, "Firestore settings already initialized: ${e.message}")
                    }
                    configuredDatabaseId = databaseId
                }
            }
        }
        return db
    }
}
