package com.example.data

import android.content.Context
import com.example.model.Finding
import com.example.model.InspectionFindings
import com.example.model.UsphReferences
import com.example.util.NetworkConnectivityMonitor
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

enum class WriteSyncState {
    SYNCED,
    QUEUED_OFFLINE,
}

data class ObservedCollection<T>(
    val items: List<T>,
    val pendingWriteIds: Set<String> = emptySet(),
    val isFromCache: Boolean = false,
    val emittedAtMillis: Long = System.currentTimeMillis(),
)

class FindingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val connectivityMonitor: NetworkConnectivityMonitor? = null,
) {
    constructor(context: Context) : this(
        db = FirestoreProvider.getDatabase(context),
        connectivityMonitor = NetworkConnectivityMonitor(context),
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeFindings(userId: String): Flow<ObservedCollection<Finding>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch while observing findings." }
        val path = "users/$uid/findings"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("findings")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        Finding::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                    val pendingIds = snapshot.documents
                        .filter { it.metadata.hasPendingWrites() }
                        .map { it.id }
                        .toSet()
                    ObservedCollection(
                        items = items,
                        pendingWriteIds = pendingIds,
                        isFromCache = snapshot.metadata.isFromCache,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addFinding(
        userId: String,
        refNumber: Int,
        pointDeducted: Boolean,
        location: String,
        notes: String,
        photoBase64: String?,
    ): Result<WriteSyncState> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/findings"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(refNumber in 0..44) { "USPH reference number must be between 0 and 44." }
            val ref = UsphReferences.byNumber(refNumber)
            val safeLocation = location.trim().take(200)
            val safeNotes = notes.trim().take(2000)
            if (photoBase64 != null) {
                require(photoBase64.length <= MAX_PHOTO_BASE64_CHARS) {
                    "Compressed photo exceeds maximum allowed size."
                }
            }

            val docRef = db.collection("users").document(uid).collection("findings").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "refNumber" to ref.number.toLong(),
                "refDescription" to ref.description.take(300),
                "pointValue" to ref.pointValue.toLong(),
                "pointDeducted" to pointDeducted,
                "location" to safeLocation,
                "notes" to safeNotes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!photoBase64.isNullOrBlank()) {
                payload["photoBase64"] = photoBase64
            }

            val syncState = executeOfflineAwareWrite(
                task = docRef.set(payload),
                operation = OperationType.CREATE,
                docPath = docPath,
            )
            Result.success(syncState)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateFinding(
        userId: String,
        findingId: String,
        refNumber: Int,
        pointDeducted: Boolean,
        location: String,
        notes: String,
        photoBase64: String?,
    ): Result<WriteSyncState> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/findings/$findingId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user update." }
            require(findingId.isNotBlank()) { "Finding ID must not be blank for update." }
            require(refNumber in 0..44) { "USPH reference number must be between 0 and 44." }
            val ref = UsphReferences.byNumber(refNumber)
            val safeLocation = location.trim().take(200)
            val safeNotes = notes.trim().take(2000)
            if (photoBase64 != null) {
                require(photoBase64.length <= MAX_PHOTO_BASE64_CHARS) {
                    "Compressed photo exceeds maximum allowed size."
                }
            }

            val docRef = db.collection("users").document(uid).collection("findings").document(findingId)
            docPath = docRef.path

            val updates = mutableMapOf<String, Any>(
                "refNumber" to ref.number.toLong(),
                "refDescription" to ref.description.take(300),
                "pointValue" to ref.pointValue.toLong(),
                "pointDeducted" to pointDeducted,
                "location" to safeLocation,
                "notes" to safeNotes,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!photoBase64.isNullOrBlank()) {
                updates["photoBase64"] = photoBase64
            } else {
                updates["photoBase64"] = FieldValue.delete()
            }

            val syncState = executeOfflineAwareWrite(
                task = docRef.update(updates),
                operation = OperationType.UPDATE,
                docPath = docPath,
            )
            Result.success(syncState)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteFinding(userId: String, findingId: String): Result<WriteSyncState> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/findings/$findingId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(findingId.isNotBlank()) { "Finding ID must not be blank for delete." }
            val docRef = db.collection("users").document(uid).collection("findings").document(findingId)
            docPath = docRef.path
            val syncState = executeOfflineAwareWrite(
                task = docRef.delete(),
                operation = OperationType.DELETE,
                docPath = docPath,
            )
            Result.success(syncState)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeInspectionFindings(userId: String): Flow<ObservedCollection<InspectionFindings>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch while observing inspection findings." }
        val path = "users/$uid/inspectionFindings"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("inspectionFindings")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        InspectionFindings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                    val pendingIds = snapshot.documents
                        .filter { it.metadata.hasPendingWrites() }
                        .map { it.id }
                        .toSet()
                    ObservedCollection(
                        items = items,
                        pendingWriteIds = pendingIds,
                        isFromCache = snapshot.metadata.isFromCache,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addInspectionFinding(
        userId: String,
        finding: InspectionFindings,
    ): Result<WriteSyncState> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inspectionFindings"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val safeTitle = finding.title.trim().take(200)
            require(safeTitle.isNotEmpty()) { "Finding title cannot be blank." }
            require(finding.pointDeduction in 0L..100L) { "Point deduction must be between 0 and 100." }
            val safePhoto = finding.photoBase64?.takeIf { it.isNotBlank() }
            if (safePhoto != null) {
                require(safePhoto.length <= MAX_PHOTO_BASE64_CHARS) {
                    "Compressed photo exceeds maximum allowed size."
                }
            }

            val sanitized = finding.copy(
                userId = uid,
                title = safeTitle,
                description = finding.description.trim().take(2000),
                category = finding.category.trim().take(200),
                photoBase64 = safePhoto,
                timestamp = null,
            )

            val docRef = db.collection("users")
                .document(uid)
                .collection("inspectionFindings")
                .document()
            docPath = docRef.path
            val syncState = executeOfflineAwareWrite(
                task = docRef.set(sanitized.toFirestoreMap()),
                operation = OperationType.CREATE,
                docPath = docPath,
            )
            Result.success(syncState)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteInspectionFinding(userId: String, findingId: String): Result<WriteSyncState> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inspectionFindings/$findingId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(findingId.isNotBlank()) { "Finding ID must not be blank for delete." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("inspectionFindings")
                .document(findingId)
            docPath = docRef.path
            val syncState = executeOfflineAwareWrite(
                task = docRef.delete(),
                operation = OperationType.DELETE,
                docPath = docPath,
            )
            Result.success(syncState)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteInspectionFindings(
        userId: String,
        findingIds: List<String>,
    ): Result<WriteSyncState> {
        val uniqueIds = findingIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inspectionFindings"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user batch delete." }
            require(uniqueIds.isNotEmpty()) { "At least one finding ID must be provided for batch delete." }

            val collection = db.collection("users")
                .document(uid)
                .collection("inspectionFindings")
            docPath = collection.path

            val chunks = uniqueIds.chunked(MAX_BATCH_SIZE)
            var overallSyncState = WriteSyncState.SYNCED
            for (chunk in chunks) {
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.delete(collection.document(id))
                }
                val chunkSync = executeOfflineAwareWrite(
                    task = batch.commit(),
                    operation = OperationType.DELETE,
                    docPath = docPath,
                )
                if (chunkSync == WriteSyncState.QUEUED_OFFLINE) {
                    overallSyncState = WriteSyncState.QUEUED_OFFLINE
                }
            }
            Result.success(overallSyncState)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Firestore writes persist immediately to the local disk cache and trigger local snapshot
     * listeners right away, even when offline. However, the returned [Task] only resolves after
     * server acknowledgment. When offline or on poor vessel connectivity, return
     * [WriteSyncState.QUEUED_OFFLINE] promptly so the UI stays responsive while Firestore queues
     * the mutation for automatic sync on reconnection.
     */
    private suspend fun executeOfflineAwareWrite(
        task: Task<Void>,
        operation: OperationType,
        docPath: String,
    ): WriteSyncState {
        val online = connectivityMonitor?.isOnline() ?: true
        if (!online) {
            task.addOnFailureListener { error ->
                handleFirestoreError(error, operation, docPath)
            }
            return WriteSyncState.QUEUED_OFFLINE
        }

        val completedWithinGrace = withTimeoutOrNull(ONLINE_WRITE_ACK_TIMEOUT_MS) {
            task.await()
            true
        }

        return if (completedWithinGrace == true) {
            WriteSyncState.SYNCED
        } else {
            task.addOnFailureListener { error ->
                handleFirestoreError(error, operation, docPath)
            }
            WriteSyncState.QUEUED_OFFLINE
        }
    }

    companion object {
        const val MAX_PHOTO_BASE64_CHARS = 350_000
        private const val ONLINE_WRITE_ACK_TIMEOUT_MS = 1_800L
        private const val MAX_BATCH_SIZE = 450
    }
}
