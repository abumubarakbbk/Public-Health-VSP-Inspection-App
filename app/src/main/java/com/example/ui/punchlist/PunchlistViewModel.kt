package com.example.ui.punchlist

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DataEntryDraft
import com.example.data.DataEntryDraftCache
import com.example.data.FindingRepository
import com.example.data.ObservedCollection
import com.example.data.WriteSyncState
import com.example.model.Finding
import com.example.model.FindingFilter
import com.example.model.InspectionFindings
import com.example.model.UiState
import com.example.util.ImageUtils
import com.example.util.NetworkConnectivityMonitor
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PunchlistUiState(
    val editingFindingId: String? = null,
    val selectedRefNumber: Int = 0,
    val pointDeducted: Boolean = true,
    val location: String = "",
    val notes: String = "",
    val photoBase64: String? = null,
    val isProcessingPhoto: Boolean = false,
    val dataEntryPhotoBase64: String? = null,
    val isProcessingDataEntryPhoto: Boolean = false,
    val isSaving: Boolean = false,
    val isUploadingInspectionFinding: Boolean = false,
    val filter: FindingFilter = FindingFilter.ALL,
    val searchQuery: String = "",
    val snackbarMessage: String? = null,
)

data class SyncStatusUiState(
    val isOnline: Boolean = true,
    val pendingFindingIds: Set<String> = emptySet(),
    val pendingInspectionFindingIds: Set<String> = emptySet(),
    val isFromCache: Boolean = false,
    val isInspectionFromCache: Boolean = false,
    val lastInspectionSyncedAtMillis: Long? = null,
) {
    val totalPendingCount: Int
        get() = pendingFindingIds.size + pendingInspectionFindingIds.size
}

data class DataEntryDraftUiState(
    val title: String = "",
    val description: String = "",
    val category: String = "",
    val pointDeductionInput: String = "",
    val isSavingDraft: Boolean = false,
    val isRestored: Boolean = false,
    val lastSavedAtMillis: Long? = null,
) {
    val parsedPointDeduction: Long
        get() = if (pointDeductionInput.isBlank()) 0L else pointDeductionInput.toLongOrNull() ?: 0L

    fun hasAnyInput(photoBase64: String?): Boolean =
        title.isNotBlank() ||
            description.isNotBlank() ||
            category.isNotBlank() ||
            pointDeductionInput.isNotBlank() ||
            !photoBase64.isNullOrBlank()
}

class PunchlistViewModel(
    private val repository: FindingRepository,
    private val currentUserId: String,
    connectivityMonitor: NetworkConnectivityMonitor? = null,
    private val draftCache: DataEntryDraftCache? = null,
) : ViewModel() {

    private val findingsObservation = repository.observeFindings(currentUserId)
        .map<ObservedCollection<Finding>, UiState<ObservedCollection<Finding>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing findings", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load findings"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    private val lastInspectionSyncMillisFlow = MutableStateFlow<Long?>(null)

    private val inspectionFindingsObservation =
        repository.observeInspectionFindings(currentUserId)
            .map<ObservedCollection<InspectionFindings>, UiState<ObservedCollection<InspectionFindings>>> { obs ->
                if (!obs.isFromCache && obs.pendingWriteIds.isEmpty()) {
                    lastInspectionSyncMillisFlow.value = obs.emittedAtMillis
                } else if (!obs.isFromCache && lastInspectionSyncMillisFlow.value == null) {
                    lastInspectionSyncMillisFlow.value = obs.emittedAtMillis
                }
                UiState.Success(obs)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing inspection findings", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load inspection findings"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val findingsState: StateFlow<UiState<List<Finding>>> = findingsObservation
        .map { state ->
            when (state) {
                UiState.Loading -> UiState.Loading
                is UiState.Error -> UiState.Error(state.message)
                is UiState.Success -> UiState.Success(state.data.items)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val inspectionFindingsState: StateFlow<UiState<List<InspectionFindings>>> =
        inspectionFindingsObservation
            .map { state ->
                when (state) {
                    UiState.Loading -> UiState.Loading
                    is UiState.Error -> UiState.Error(state.message)
                    is UiState.Success -> UiState.Success(state.data.items)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    private val isOnlineFlow: StateFlow<Boolean> = (
        connectivityMonitor?.observeIsOnline()
            ?: kotlinx.coroutines.flow.flowOf(true)
        ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = connectivityMonitor?.isOnline() ?: true,
    )

    val syncStatusState: StateFlow<SyncStatusUiState> = combine(
        isOnlineFlow,
        findingsObservation,
        inspectionFindingsObservation,
        lastInspectionSyncMillisFlow,
    ) { online, fObs, ifObs, lastSyncMillis ->
        val fSuccess = (fObs as? UiState.Success)?.data
        val ifSuccess = (ifObs as? UiState.Success)?.data
        SyncStatusUiState(
            isOnline = online,
            pendingFindingIds = fSuccess?.pendingWriteIds ?: emptySet(),
            pendingInspectionFindingIds = ifSuccess?.pendingWriteIds ?: emptySet(),
            isFromCache = (fSuccess?.isFromCache == true) || (ifSuccess?.isFromCache == true),
            isInspectionFromCache = ifSuccess?.isFromCache ?: false,
            lastInspectionSyncedAtMillis = lastSyncMillis,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = SyncStatusUiState(isOnline = connectivityMonitor?.isOnline() ?: true),
    )

    private val _uiState = MutableStateFlow(PunchlistUiState())
    val uiState: StateFlow<PunchlistUiState> = _uiState.asStateFlow()

    private val _dataEntryDraftState = MutableStateFlow(DataEntryDraftUiState())
    val dataEntryDraftState: StateFlow<DataEntryDraftUiState> = _dataEntryDraftState.asStateFlow()

    private var hasUserEditedDraft = false
    private var draftAutoSaveJob: Job? = null
    private val draftFlushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        if (draftCache != null) {
            viewModelScope.launch {
                val restored = draftCache.loadDraft(currentUserId)
                if (restored != null && !hasUserEditedDraft) {
                    _dataEntryDraftState.value = DataEntryDraftUiState(
                        title = restored.title,
                        description = restored.description,
                        category = restored.category,
                        pointDeductionInput = restored.pointDeductionInput,
                        isSavingDraft = false,
                        isRestored = true,
                        lastSavedAtMillis = restored.updatedAtMillis,
                    )
                    if (!restored.photoBase64.isNullOrBlank()) {
                        _uiState.update { current ->
                            if (current.dataEntryPhotoBase64 == null) {
                                current.copy(dataEntryPhotoBase64 = restored.photoBase64)
                            } else {
                                current
                            }
                        }
                    }
                }
            }
        }
    }

    fun getCurrentUserId(): String = currentUserId

    fun selectRef(refNumber: Int) {
        _uiState.update { it.copy(selectedRefNumber = refNumber.coerceIn(0, 44)) }
    }

    fun setPointDeducted(deducted: Boolean) {
        _uiState.update { it.copy(pointDeducted = deducted) }
    }

    fun setLocation(location: String) {
        _uiState.update { it.copy(location = location.take(200)) }
    }

    fun setNotes(notes: String) {
        _uiState.update { it.copy(notes = notes.take(2000)) }
    }

    fun processPhotoUri(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        _uiState.update { it.copy(isProcessingPhoto = true) }
        viewModelScope.launch {
            val encoded = ImageUtils.compressUriToBase64(appContext, uri)
            if (encoded != null) {
                _uiState.update {
                    it.copy(
                        photoBase64 = encoded,
                        isProcessingPhoto = false,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isProcessingPhoto = false,
                        snackbarMessage = "Could not process selected photo",
                    )
                }
            }
        }
    }

    fun removePhoto() {
        _uiState.update { it.copy(photoBase64 = null) }
    }

    fun processDataEntryPhotoUri(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        _uiState.update { it.copy(isProcessingDataEntryPhoto = true) }
        viewModelScope.launch {
            val encoded = ImageUtils.compressUriToBase64(appContext, uri)
            if (encoded != null) {
                _uiState.update {
                    it.copy(
                        dataEntryPhotoBase64 = encoded,
                        isProcessingDataEntryPhoto = false,
                    )
                }
                scheduleDraftAutoSave()
            } else {
                _uiState.update {
                    it.copy(
                        isProcessingDataEntryPhoto = false,
                        snackbarMessage = "Could not process selected photo",
                    )
                }
            }
        }
    }

    fun removeDataEntryPhoto() {
        _uiState.update { it.copy(dataEntryPhotoBase64 = null) }
        scheduleDraftAutoSave()
    }

    fun updateDataEntryTitle(title: String) {
        val trimmed = title.take(200)
        _dataEntryDraftState.update { it.copy(title = trimmed) }
        scheduleDraftAutoSave()
    }

    fun updateDataEntryDescription(description: String) {
        val trimmed = description.take(2000)
        _dataEntryDraftState.update { it.copy(description = trimmed) }
        scheduleDraftAutoSave()
    }

    fun updateDataEntryCategory(category: String) {
        val trimmed = category.take(200)
        _dataEntryDraftState.update { it.copy(category = trimmed) }
        scheduleDraftAutoSave()
    }

    fun updateDataEntryPointDeduction(rawInput: String) {
        val digitsOnly = rawInput.filter { it.isDigit() }.take(3)
        _dataEntryDraftState.update { it.copy(pointDeductionInput = digitsOnly) }
        scheduleDraftAutoSave()
    }

    fun flushDataEntryDraftNow() {
        val cache = draftCache ?: return
        if (!hasUserEditedDraft) return
        draftAutoSaveJob?.cancel()
        val latest = buildCurrentDraftSnapshot()
        if (latest.hasAnyInput) {
            _dataEntryDraftState.update {
                it.copy(
                    isSavingDraft = false,
                    lastSavedAtMillis = latest.updatedAtMillis,
                )
            }
            draftFlushScope.launch {
                cache.saveDraftSync(currentUserId, latest)
            }
        } else {
            _dataEntryDraftState.update {
                it.copy(
                    isSavingDraft = false,
                    isRestored = false,
                    lastSavedAtMillis = null,
                )
            }
            draftFlushScope.launch {
                cache.clearDraftSync(currentUserId)
            }
        }
    }

    fun discardDataEntryDraft() {
        hasUserEditedDraft = true
        draftAutoSaveJob?.cancel()
        _dataEntryDraftState.value = DataEntryDraftUiState()
        _uiState.update {
            it.copy(
                dataEntryPhotoBase64 = null,
                snackbarMessage = "Draft cleared",
            )
        }
        draftCache?.let { cache ->
            viewModelScope.launch { cache.clearDraft(currentUserId) }
        }
    }

    private fun scheduleDraftAutoSave() {
        hasUserEditedDraft = true
        val cache = draftCache ?: return
        val snapshot = buildCurrentDraftSnapshot()
        if (!snapshot.hasAnyInput) {
            draftAutoSaveJob?.cancel()
            _dataEntryDraftState.update {
                it.copy(
                    isSavingDraft = false,
                    isRestored = false,
                    lastSavedAtMillis = null,
                )
            }
            viewModelScope.launch { cache.clearDraft(currentUserId) }
            return
        }
        _dataEntryDraftState.update { it.copy(isSavingDraft = true, isRestored = false) }
        draftAutoSaveJob?.cancel()
        draftAutoSaveJob = viewModelScope.launch {
            delay(AUTO_SAVE_DEBOUNCE_MS)
            val latest = buildCurrentDraftSnapshot()
            cache.saveDraft(currentUserId, latest)
            _dataEntryDraftState.update {
                it.copy(
                    isSavingDraft = false,
                    lastSavedAtMillis = latest.updatedAtMillis,
                )
            }
        }
    }

    private fun buildCurrentDraftSnapshot(): DataEntryDraft {
        val draft = _dataEntryDraftState.value
        val photo = _uiState.value.dataEntryPhotoBase64
        return DataEntryDraft(
            title = draft.title,
            description = draft.description,
            category = draft.category,
            pointDeductionInput = draft.pointDeductionInput,
            photoBase64 = photo,
            updatedAtMillis = System.currentTimeMillis(),
        )
    }

    fun startEditing(finding: Finding) {
        _uiState.update {
            it.copy(
                editingFindingId = finding.id,
                selectedRefNumber = finding.refNumber.toInt().coerceIn(0, 44),
                pointDeducted = finding.pointDeducted,
                location = finding.location,
                notes = finding.notes,
                photoBase64 = finding.photoBase64,
            )
        }
    }

    fun cancelEditing() {
        _uiState.update {
            it.copy(
                editingFindingId = null,
                selectedRefNumber = 0,
                pointDeducted = true,
                location = "",
                notes = "",
                photoBase64 = null,
            )
        }
    }

    fun saveFinding() {
        val current = _uiState.value
        if (current.isSaving || current.isProcessingPhoto) return

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val editingId = current.editingFindingId
            val result = if (editingId == null) {
                repository.addFinding(
                    userId = currentUserId,
                    refNumber = current.selectedRefNumber,
                    pointDeducted = current.pointDeducted,
                    location = current.location,
                    notes = current.notes,
                    photoBase64 = current.photoBase64,
                )
            } else {
                repository.updateFinding(
                    userId = currentUserId,
                    findingId = editingId,
                    refNumber = current.selectedRefNumber,
                    pointDeducted = current.pointDeducted,
                    location = current.location,
                    notes = current.notes,
                    photoBase64 = current.photoBase64,
                )
            }

            result.fold(
                onSuccess = { syncState ->
                    val successMessage = when {
                        syncState == WriteSyncState.QUEUED_OFFLINE && editingId == null ->
                            "Saved offline — will sync automatically when online"
                        syncState == WriteSyncState.QUEUED_OFFLINE ->
                            "Updated offline — will sync automatically when online"
                        editingId == null -> "Finding saved"
                        else -> "Finding updated"
                    }
                    _uiState.update {
                        it.copy(
                            editingFindingId = null,
                            selectedRefNumber = 0,
                            pointDeducted = true,
                            location = "",
                            notes = "",
                            photoBase64 = null,
                            isSaving = false,
                            snackbarMessage = successMessage,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            snackbarMessage = error.localizedMessage ?: "Could not save finding",
                        )
                    }
                },
            )
        }
    }

    fun deleteFinding(findingId: String) {
        viewModelScope.launch {
            val result = repository.deleteFinding(currentUserId, findingId)
            result.fold(
                onSuccess = { syncState ->
                    val message = if (syncState == WriteSyncState.QUEUED_OFFLINE) {
                        "Deleted offline — will sync automatically when online"
                    } else {
                        "Finding deleted"
                    }
                    _uiState.update { current ->
                        val resetEdit = current.editingFindingId == findingId
                        current.copy(
                            editingFindingId = if (resetEdit) null else current.editingFindingId,
                            selectedRefNumber = if (resetEdit) 0 else current.selectedRefNumber,
                            pointDeducted = if (resetEdit) true else current.pointDeducted,
                            location = if (resetEdit) "" else current.location,
                            notes = if (resetEdit) "" else current.notes,
                            photoBase64 = if (resetEdit) null else current.photoBase64,
                            snackbarMessage = message,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(snackbarMessage = error.localizedMessage ?: "Failed to delete finding")
                    }
                },
            )
        }
    }

    fun uploadInspectionFinding(
        finding: InspectionFindings,
        onSuccess: () -> Unit,
    ) {
        if (_uiState.value.isUploadingInspectionFinding || _uiState.value.isProcessingDataEntryPhoto) return
        _uiState.update { it.copy(isUploadingInspectionFinding = true) }
        viewModelScope.launch {
            val result = repository.addInspectionFinding(currentUserId, finding)
            result.fold(
                onSuccess = { syncState ->
                    val msg = if (syncState == WriteSyncState.QUEUED_OFFLINE) {
                        "Saved offline — will sync automatically when online"
                    } else {
                        "Finding uploaded to Firestore"
                    }
                    hasUserEditedDraft = true
                    draftAutoSaveJob?.cancel()
                    _dataEntryDraftState.value = DataEntryDraftUiState()
                    draftCache?.let { cache ->
                        viewModelScope.launch { cache.clearDraft(currentUserId) }
                    }
                    _uiState.update {
                        it.copy(
                            dataEntryPhotoBase64 = null,
                            isUploadingInspectionFinding = false,
                            snackbarMessage = msg,
                        )
                    }
                    onSuccess()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isUploadingInspectionFinding = false,
                            snackbarMessage = error.localizedMessage ?: "Failed to upload finding",
                        )
                    }
                },
            )
        }
    }

    fun deleteInspectionFinding(findingId: String) {
        viewModelScope.launch {
            val result = repository.deleteInspectionFinding(currentUserId, findingId)
            result.fold(
                onSuccess = { syncState ->
                    val msg = if (syncState == WriteSyncState.QUEUED_OFFLINE) {
                        "Deleted offline — will sync automatically when online"
                    } else {
                        "Finding deleted"
                    }
                    _uiState.update { it.copy(snackbarMessage = msg) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(snackbarMessage = error.localizedMessage ?: "Failed to delete finding")
                    }
                },
            )
        }
    }

    fun deleteInspectionFindings(findingIds: List<String>) {
        if (findingIds.isEmpty()) return
        viewModelScope.launch {
            val count = findingIds.distinct().size
            val result = repository.deleteInspectionFindings(currentUserId, findingIds)
            result.fold(
                onSuccess = { syncState ->
                    val msg = if (syncState == WriteSyncState.QUEUED_OFFLINE) {
                        "Deleted $count finding(s) offline — will sync automatically when online"
                    } else {
                        "Deleted $count finding(s)"
                    }
                    _uiState.update { it.copy(snackbarMessage = msg) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(snackbarMessage = error.localizedMessage ?: "Failed to delete selected findings")
                    }
                },
            )
        }
    }

    fun setFilter(filter: FindingFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        flushDataEntryDraftNow()
        super.onCleared()
    }

    private companion object {
        const val TAG = "PunchlistVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val AUTO_SAVE_DEBOUNCE_MS = 350L
    }
}
