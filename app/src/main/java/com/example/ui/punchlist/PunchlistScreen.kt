package com.example.ui.punchlist

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AppThemeMode
import com.example.model.Finding
import com.example.model.FindingFilter
import com.example.model.InspectionFindings
import com.example.model.UiState
import com.example.ui.auth.extractGoogleDriveAccessTokenFromResult
import com.example.ui.auth.requestGoogleDriveAccessToken
import com.example.ui.auth.signOut
import com.example.ui.camera.CameraCaptureScreen
import com.example.ui.entry.DataEntryScreen
import com.example.ui.findings.FindingsListScreen
import com.example.ui.trends.TrendsScreen
import com.example.util.DriveUploadResult
import com.example.util.GoogleDriveUploader
import com.example.util.InspectionCsvExporter
import com.example.util.InspectionSummaryPdfGenerator
import com.example.util.PdfExporter
import kotlinx.coroutines.launch

private enum class PunchlistTab {
    USPH_LOG,
    DATA_ENTRY,
    FINDINGS_LIST,
    TRENDS,
}

private enum class PhotoTarget {
    USPH_LOG,
    DATA_ENTRY,
}

@Composable
fun PunchlistScreen(
    viewModel: PunchlistViewModel,
    userEmail: String?,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val findingsState by viewModel.findingsState.collectAsStateWithLifecycle()
    val inspectionFindingsState by viewModel.inspectionFindingsState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dataEntryDraftState by viewModel.dataEntryDraftState.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatusState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    var activeTab by rememberSaveable { mutableStateOf(PunchlistTab.USPH_LOG) }
    var photoTarget by rememberSaveable { mutableStateOf(PhotoTarget.USPH_LOG) }
    var showCameraScreen by rememberSaveable { mutableStateOf(false) }
    var showRefSheet by remember { mutableStateOf(false) }
    var findingToDelete by remember { mutableStateOf<Finding?>(null) }
    var lightboxPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var isExportingShare by remember { mutableStateOf(false) }
    var isUploadingToDrive by remember { mutableStateOf(false) }
    var lastDriveBackup by remember { mutableStateOf<DriveUploadResult?>(null) }
    var previousPendingCount by remember { mutableStateOf(0) }
    var pendingCsvItems by remember { mutableStateOf<List<InspectionFindings>>(emptyList()) }

    val noFindingsMsg = stringResource(R.string.toast_no_findings_export)
    val pdfErrorMsg = stringResource(R.string.toast_pdf_error)
    val csvErrorMsg = stringResource(R.string.toast_csv_error)
    val noFilteredCsvMsg = stringResource(R.string.toast_no_filtered_csv_export)
    val allSyncedMsg = stringResource(R.string.toast_all_synced)
    val driveOfflineMsg = stringResource(R.string.toast_drive_offline_error)
    val driveCancelledMsg = stringResource(R.string.toast_drive_upload_cancelled)
    val driveBrowserUnavailableMsg = stringResource(R.string.toast_drive_browser_unavailable)
    val galleryUnavailableMsg = stringResource(R.string.toast_gallery_unavailable)

    LaunchedEffect(syncStatus.totalPendingCount, syncStatus.isOnline) {
        val currentCount = syncStatus.totalPendingCount
        if (previousPendingCount > 0 && currentCount == 0 && syncStatus.isOnline) {
            viewModel.showMessage(allSyncedMsg)
        }
        previousPendingCount = currentCount
    }

    val handlePickedImageUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            when (photoTarget) {
                PhotoTarget.USPH_LOG -> viewModel.processPhotoUri(context, uri)
                PhotoTarget.DATA_ENTRY -> viewModel.processDataEntryPhotoUri(context, uri)
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = handlePickedImageUri,
    )
    val openDocumentImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = handlePickedImageUri,
    )
    val getContentImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = handlePickedImageUri,
    )

    val csvSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        val itemsToWrite = pendingCsvItems
        pendingCsvItems = emptyList()
        if (uri != null && itemsToWrite.isNotEmpty()) {
            isExportingShare = true
            scope.launch {
                try {
                    InspectionCsvExporter.writeCsvToUri(
                        context = context,
                        uri = uri,
                        inspectionFindings = itemsToWrite,
                        pendingFindingIds = syncStatus.pendingInspectionFindingIds,
                        inspectorEmail = userEmail,
                    )
                    viewModel.showMessage(
                        context.getString(R.string.toast_csv_saved, itemsToWrite.size),
                    )
                } catch (_: Exception) {
                    viewModel.showMessage(csvErrorMsg)
                } finally {
                    isExportingShare = false
                }
            }
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    BackHandler(
        enabled = activeTab != PunchlistTab.USPH_LOG &&
            !showCameraScreen &&
            lightboxPhotoBase64 == null,
    ) {
        activeTab = PunchlistTab.USPH_LOG
    }

    BackHandler(
        enabled = activeTab == PunchlistTab.USPH_LOG &&
            uiState.editingFindingId != null &&
            lightboxPhotoBase64 == null &&
            !showCameraScreen,
    ) {
        viewModel.cancelEditing()
    }

    val allFindings = remember(findingsState) {
        (findingsState as? UiState.Success)?.data ?: emptyList()
    }

    val allInspectionFindings = remember(inspectionFindingsState) {
        (inspectionFindingsState as? UiState.Success)?.data ?: emptyList()
    }

    val totalScore = remember(activeTab, allFindings, allInspectionFindings) {
        when (activeTab) {
            PunchlistTab.USPH_LOG -> allFindings.sumOf { if (it.pointDeducted) it.pointValue.toInt() else 0 }
            PunchlistTab.DATA_ENTRY,
            PunchlistTab.FINDINGS_LIST,
            -> allInspectionFindings.sumOf { it.pointDeduction.toInt() }
            PunchlistTab.TRENDS -> allFindings.sumOf { if (it.pointDeducted) it.pointValue.toInt() else 0 } +
                allInspectionFindings.sumOf { it.pointDeduction.toInt() }
        }
    }

    val filteredFindings = remember(allFindings, uiState.filter, uiState.searchQuery) {
        val q = uiState.searchQuery.trim().lowercase()
        allFindings.filter { finding ->
            val matchesFilter = when (uiState.filter) {
                FindingFilter.ALL -> true
                FindingFilter.DEDUCTED -> finding.pointDeducted
                FindingFilter.NOT_DEDUCTED -> !finding.pointDeducted
            }
            val matchesQuery = q.isEmpty() ||
                finding.refNumber.toString().contains(q) ||
                finding.refDescription.lowercase().contains(q) ||
                finding.location.lowercase().contains(q) ||
                finding.notes.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val launchCameraFor: (PhotoTarget) -> Unit = { target ->
        photoTarget = target
        showCameraScreen = true
    }

    val launchGalleryFor: (PhotoTarget) -> Unit = { target ->
        photoTarget = target
        val usePhotoPicker = ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(context)
        val launchedPrimary = if (usePhotoPicker) {
            runCatching {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            }.isSuccess
        } else {
            false
        }
        if (!launchedPrimary) {
            val launchedOpenDoc = runCatching {
                openDocumentImageLauncher.launch(arrayOf("image/*"))
            }.isSuccess
            if (!launchedOpenDoc) {
                val launchedGetContent = runCatching {
                    getContentImageLauncher.launch("image/*")
                }.isSuccess
                if (!launchedGetContent) {
                    viewModel.showMessage(galleryUnavailableMsg)
                }
            }
        }
    }

    val launchCamera = { launchCameraFor(PhotoTarget.USPH_LOG) }
    val launchGallery = { launchGalleryFor(PhotoTarget.USPH_LOG) }

    val handleExportPdf = {
        if (allFindings.isEmpty()) {
            viewModel.showMessage(noFindingsMsg)
        } else {
            try {
                PdfExporter.printFindingsPdf(context.findActivity() ?: context, allFindings)
            } catch (_: Exception) {
                viewModel.showMessage(pdfErrorMsg)
            }
        }
    }

    val noInspectionFindingsMsg = stringResource(R.string.toast_no_inspection_findings_export)

    val uploadSummaryPdfWithToken: (String) -> Unit = { accessToken ->
        val findingsSnapshot = allInspectionFindings
        if (findingsSnapshot.isEmpty()) {
            isUploadingToDrive = false
            viewModel.showMessage(noInspectionFindingsMsg)
        } else {
            scope.launch {
                try {
                    val pdfFile = InspectionSummaryPdfGenerator.generateSummaryReportPdf(
                        context = context,
                        inspectionFindings = findingsSnapshot,
                        inspectorEmail = userEmail,
                    )
                    val uploaded = GoogleDriveUploader.uploadPdfToDrive(
                        accessToken = accessToken,
                        pdfFile = pdfFile,
                    )
                    lastDriveBackup = uploaded
                    viewModel.showMessage(
                        context.getString(R.string.toast_drive_upload_success, uploaded.fileName),
                    )
                } catch (e: Exception) {
                    val reason = e.localizedMessage?.ifBlank { null } ?: "Unknown error"
                    viewModel.showMessage(
                        context.getString(R.string.toast_drive_upload_error, reason),
                    )
                } finally {
                    isUploadingToDrive = false
                }
            }
        }
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { activityResult ->
        extractGoogleDriveAccessTokenFromResult(
            context = context,
            activityResult = activityResult,
            onAccessTokenReady = { token ->
                uploadSummaryPdfWithToken(token)
            },
            onCancelled = {
                isUploadingToDrive = false
                viewModel.showMessage(driveCancelledMsg)
            },
            onError = { err ->
                isUploadingToDrive = false
                viewModel.showMessage(context.getString(R.string.toast_drive_auth_error, err))
            },
        )
    }

    val handleBackupSummaryPdfToDrive = {
        if (allInspectionFindings.isEmpty()) {
            viewModel.showMessage(noInspectionFindingsMsg)
        } else if (!syncStatus.isOnline) {
            viewModel.showMessage(driveOfflineMsg)
        } else if (!isUploadingToDrive && !isExportingShare) {
            isUploadingToDrive = true
            requestGoogleDriveAccessToken(
                context = context,
                onAccessTokenReady = { token ->
                    uploadSummaryPdfWithToken(token)
                },
                onResolutionRequired = { intentSenderRequest ->
                    try {
                        driveAuthLauncher.launch(intentSenderRequest)
                    } catch (e: Exception) {
                        isUploadingToDrive = false
                        val reason = e.localizedMessage?.ifBlank { null } ?: "Unable to launch consent"
                        viewModel.showMessage(context.getString(R.string.toast_drive_auth_error, reason))
                    }
                },
                onCancelled = {
                    isUploadingToDrive = false
                    viewModel.showMessage(driveCancelledMsg)
                },
                onError = { err ->
                    isUploadingToDrive = false
                    viewModel.showMessage(context.getString(R.string.toast_drive_auth_error, err))
                },
            )
        }
    }

    val handleOpenDriveBackup: (String) -> Unit = { url ->
        try {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
        } catch (_: Exception) {
            viewModel.showMessage(driveBrowserUnavailableMsg)
        }
    }

    val handleExportSummaryPdf = {
        if (allInspectionFindings.isEmpty()) {
            viewModel.showMessage(noInspectionFindingsMsg)
        } else {
            try {
                InspectionSummaryPdfGenerator.printSummaryReport(
                    context = context.findActivity() ?: context,
                    inspectionFindings = allInspectionFindings,
                    inspectorEmail = userEmail,
                )
            } catch (_: Exception) {
                viewModel.showMessage(pdfErrorMsg)
            }
        }
    }

    val handleShareSummaryPdf = {
        if (allInspectionFindings.isEmpty()) {
            viewModel.showMessage(noInspectionFindingsMsg)
        } else if (!isExportingShare) {
            isExportingShare = true
            scope.launch {
                try {
                    val file = InspectionSummaryPdfGenerator.generateSummaryReportPdf(
                        context = context,
                        inspectionFindings = allInspectionFindings,
                        inspectorEmail = userEmail,
                    )
                    InspectionSummaryPdfGenerator.shareSummaryReportPdf(context, file)
                } catch (_: Exception) {
                    viewModel.showMessage(pdfErrorMsg)
                } finally {
                    isExportingShare = false
                }
            }
        }
    }

    val handleExportCsv: (List<InspectionFindings>) -> Unit = { itemsToExport ->
        if (itemsToExport.isEmpty()) {
            viewModel.showMessage(noFilteredCsvMsg)
        } else {
            try {
                pendingCsvItems = itemsToExport
                csvSaveLauncher.launch(InspectionCsvExporter.buildDefaultCsvFilename())
            } catch (_: Exception) {
                pendingCsvItems = emptyList()
                viewModel.showMessage(csvErrorMsg)
            }
        }
    }

    val handleShareCsv: (List<InspectionFindings>) -> Unit = { itemsToShare ->
        if (itemsToShare.isEmpty()) {
            viewModel.showMessage(noFilteredCsvMsg)
        } else if (!isExportingShare) {
            isExportingShare = true
            scope.launch {
                try {
                    val csvFile = InspectionCsvExporter.generateCsvFile(
                        context = context,
                        inspectionFindings = itemsToShare,
                        pendingFindingIds = syncStatus.pendingInspectionFindingIds,
                        inspectorEmail = userEmail,
                    )
                    InspectionCsvExporter.shareCsvFile(context, csvFile)
                } catch (_: Exception) {
                    viewModel.showMessage(csvErrorMsg)
                } finally {
                    isExportingShare = false
                }
            }
        }
    }

    val handleSharePdf = {
        if (allFindings.isEmpty()) {
            viewModel.showMessage(noFindingsMsg)
        } else if (!isExportingShare) {
            isExportingShare = true
            scope.launch {
                try {
                    val file = PdfExporter.generatePdfFile(context, allFindings)
                    PdfExporter.sharePdfFile(context, file)
                } catch (_: Exception) {
                    viewModel.showMessage(pdfErrorMsg)
                } finally {
                    isExportingShare = false
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                PunchlistHeader(
                    totalScore = totalScore,
                    userEmail = userEmail,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    onSignOutClick = {
                        signOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = onSignedOut,
                        )
                    },
                )
                OfflineSyncBanner(syncStatus = syncStatus)
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                NavigationBarItem(
                    selected = activeTab == PunchlistTab.USPH_LOG,
                    onClick = { activeTab = PunchlistTab.USPH_LOG },
                    icon = {
                        Icon(
                            imageVector = if (activeTab == PunchlistTab.USPH_LOG) {
                                Icons.Filled.FactCheck
                            } else {
                                Icons.Outlined.FactCheck
                            },
                            contentDescription = stringResource(R.string.nav_usph_log),
                        )
                    },
                    label = { Text(stringResource(R.string.nav_usph_log)) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("nav_usph_log"),
                )
                NavigationBarItem(
                    selected = activeTab == PunchlistTab.DATA_ENTRY,
                    onClick = { activeTab = PunchlistTab.DATA_ENTRY },
                    icon = {
                        Icon(
                            imageVector = if (activeTab == PunchlistTab.DATA_ENTRY) {
                                Icons.Filled.NoteAdd
                            } else {
                                Icons.Outlined.NoteAdd
                            },
                            contentDescription = stringResource(R.string.nav_data_entry),
                        )
                    },
                    label = { Text(stringResource(R.string.nav_data_entry)) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("nav_data_entry"),
                )
                NavigationBarItem(
                    selected = activeTab == PunchlistTab.FINDINGS_LIST,
                    onClick = { activeTab = PunchlistTab.FINDINGS_LIST },
                    icon = {
                        Icon(
                            imageVector = if (activeTab == PunchlistTab.FINDINGS_LIST) {
                                Icons.Filled.Assignment
                            } else {
                                Icons.Outlined.Assignment
                            },
                            contentDescription = stringResource(R.string.nav_findings_list),
                        )
                    },
                    label = { Text(stringResource(R.string.nav_findings_list)) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("nav_findings_list"),
                )
                NavigationBarItem(
                    selected = activeTab == PunchlistTab.TRENDS,
                    onClick = { activeTab = PunchlistTab.TRENDS },
                    icon = {
                        Icon(
                            imageVector = if (activeTab == PunchlistTab.TRENDS) {
                                Icons.AutoMirrored.Filled.TrendingUp
                            } else {
                                Icons.AutoMirrored.Outlined.TrendingUp
                            },
                            contentDescription = stringResource(R.string.nav_trends),
                        )
                    },
                    label = { Text(stringResource(R.string.nav_trends)) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("nav_trends"),
                )
            }
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    actionColor = MaterialTheme.colorScheme.primary,
                )
            }
        },
    ) { innerPadding ->
        when (activeTab) {
            PunchlistTab.DATA_ENTRY -> {
                DataEntryScreen(
                    currentUserId = viewModel.getCurrentUserId(),
                    draftState = dataEntryDraftState,
                    photoBase64 = uiState.dataEntryPhotoBase64,
                    isProcessingPhoto = uiState.isProcessingDataEntryPhoto,
                    isUploading = uiState.isUploadingInspectionFinding,
                    savedFindingsCount = allInspectionFindings.size,
                    onTitleChange = viewModel::updateDataEntryTitle,
                    onDescriptionChange = viewModel::updateDataEntryDescription,
                    onCategoryChange = viewModel::updateDataEntryCategory,
                    onPointDeductionChange = viewModel::updateDataEntryPointDeduction,
                    onDiscardDraftClick = viewModel::discardDataEntryDraft,
                    onFlushDraft = viewModel::flushDataEntryDraftNow,
                    onTakePhotoClick = { launchCameraFor(PhotoTarget.DATA_ENTRY) },
                    onGalleryClick = { launchGalleryFor(PhotoTarget.DATA_ENTRY) },
                    onRemovePhotoClick = viewModel::removeDataEntryPhoto,
                    onPhotoPreviewClick = { lightboxPhotoBase64 = it },
                    onUploadFinding = viewModel::uploadInspectionFinding,
                    onViewFindingsClick = { activeTab = PunchlistTab.FINDINGS_LIST },
                    modifier = Modifier.padding(innerPadding),
                )
            }
            PunchlistTab.FINDINGS_LIST -> {
                FindingsListScreen(
                    inspectionFindingsState = inspectionFindingsState,
                    syncStatus = syncStatus,
                    isGeneratingReport = isExportingShare,
                    isUploadingToDrive = isUploadingToDrive,
                    lastDriveBackup = lastDriveBackup,
                    onDeleteFinding = viewModel::deleteInspectionFinding,
                    onDeleteFindings = viewModel::deleteInspectionFindings,
                    onAddFindingClick = { activeTab = PunchlistTab.DATA_ENTRY },
                    onExportSummaryPdfClick = handleExportSummaryPdf,
                    onShareSummaryPdfClick = handleShareSummaryPdf,
                    onBackupSummaryPdfToDriveClick = handleBackupSummaryPdfToDrive,
                    onOpenDriveBackupClick = handleOpenDriveBackup,
                    onExportCsvClick = handleExportCsv,
                    onShareCsvClick = handleShareCsv,
                    modifier = Modifier.padding(innerPadding),
                )
            }
            PunchlistTab.TRENDS -> {
                TrendsScreen(
                    findingsState = findingsState,
                    inspectionFindingsState = inspectionFindingsState,
                    onLogFindingClick = { activeTab = PunchlistTab.DATA_ENTRY },
                    modifier = Modifier.padding(innerPadding),
                )
            }
            PunchlistTab.USPH_LOG -> {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                val isExpanded = maxWidth >= 840.dp

            if (isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .width(420.dp)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SectionLabel(
                            text = if (uiState.editingFindingId == null) {
                                stringResource(R.string.section_new_finding)
                            } else {
                                stringResource(R.string.section_edit_finding)
                            },
                        )
                        FindingFormCard(
                            uiState = uiState,
                            onTakePhotoClick = launchCamera,
                            onGalleryClick = launchGallery,
                            onRemovePhotoClick = viewModel::removePhoto,
                            onPhotoPreviewClick = { lightboxPhotoBase64 = it },
                            onOpenRefSheetClick = { showRefSheet = true },
                            onDeductedChanged = viewModel::setPointDeducted,
                            onLocationChanged = viewModel::setLocation,
                            onNotesChanged = viewModel::setNotes,
                            onSaveClick = viewModel::saveFinding,
                            onCancelEditClick = viewModel::cancelEditing,
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "findings_header") {
                            SectionLabel(
                                text = stringResource(R.string.section_logged_findings, allFindings.size),
                            )
                        }

                        if (allFindings.isNotEmpty()) {
                            item(key = "findings_filter") {
                                FindingsFilterBar(
                                    activeFilter = uiState.filter,
                                    searchQuery = uiState.searchQuery,
                                    onFilterSelected = viewModel::setFilter,
                                    onSearchQueryChange = viewModel::setSearchQuery,
                                )
                            }
                        }

                        when (val state = findingsState) {
                            UiState.Loading -> {
                                item(key = "loading") {
                                    LoadingFindingsIndicator()
                                }
                            }
                            is UiState.Error -> {
                                item(key = "error") {
                                    ErrorFindingsCard(state.message)
                                }
                            }
                            is UiState.Success -> {
                                if (allFindings.isEmpty()) {
                                    item(key = "empty_all") {
                                        EmptyFindingsCard(stringResource(R.string.empty_findings_message))
                                    }
                                } else if (filteredFindings.isEmpty()) {
                                    item(key = "empty_filtered") {
                                        EmptyFindingsCard(stringResource(R.string.empty_filtered_message))
                                    }
                                } else {
                                    items(filteredFindings, key = { it.id }) { finding ->
                                        FindingCard(
                                            finding = finding,
                                            isPendingSync = finding.id in syncStatus.pendingFindingIds,
                                            onEditClick = { viewModel.startEditing(it) },
                                            onDeleteClick = { findingToDelete = it },
                                            onPhotoClick = { lightboxPhotoBase64 = it },
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "export_actions") {
                            ExportPdfBar(
                                isShareLoading = isExportingShare,
                                onExportPdfClick = handleExportPdf,
                                onSharePdfClick = handleSharePdf,
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 580.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 16.dp,
                            bottom = 36.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "form_label") {
                            SectionLabel(
                                text = if (uiState.editingFindingId == null) {
                                    stringResource(R.string.section_new_finding)
                                } else {
                                    stringResource(R.string.section_edit_finding)
                                },
                            )
                        }

                        item(key = "form_card") {
                            FindingFormCard(
                                uiState = uiState,
                                onTakePhotoClick = launchCamera,
                                onGalleryClick = launchGallery,
                                onRemovePhotoClick = viewModel::removePhoto,
                                onPhotoPreviewClick = { lightboxPhotoBase64 = it },
                                onOpenRefSheetClick = { showRefSheet = true },
                                onDeductedChanged = viewModel::setPointDeducted,
                                onLocationChanged = viewModel::setLocation,
                                onNotesChanged = viewModel::setNotes,
                                onSaveClick = viewModel::saveFinding,
                                onCancelEditClick = viewModel::cancelEditing,
                            )
                        }

                        item(key = "findings_label") {
                            Spacer(modifier = Modifier.height(6.dp))
                            SectionLabel(
                                text = stringResource(R.string.section_logged_findings, allFindings.size),
                            )
                        }

                        if (allFindings.isNotEmpty()) {
                            item(key = "findings_filter") {
                                FindingsFilterBar(
                                    activeFilter = uiState.filter,
                                    searchQuery = uiState.searchQuery,
                                    onFilterSelected = viewModel::setFilter,
                                    onSearchQueryChange = viewModel::setSearchQuery,
                                )
                            }
                        }

                        when (val state = findingsState) {
                            UiState.Loading -> {
                                item(key = "loading") {
                                    LoadingFindingsIndicator()
                                }
                            }
                            is UiState.Error -> {
                                item(key = "error") {
                                    ErrorFindingsCard(state.message)
                                }
                            }
                            is UiState.Success -> {
                                if (allFindings.isEmpty()) {
                                    item(key = "empty_all") {
                                        EmptyFindingsCard(stringResource(R.string.empty_findings_message))
                                    }
                                } else if (filteredFindings.isEmpty()) {
                                    item(key = "empty_filtered") {
                                        EmptyFindingsCard(stringResource(R.string.empty_filtered_message))
                                    }
                                } else {
                                    items(filteredFindings, key = { it.id }) { finding ->
                                        FindingCard(
                                            finding = finding,
                                            isPendingSync = finding.id in syncStatus.pendingFindingIds,
                                            onEditClick = {
                                                viewModel.startEditing(it)
                                                scope.launch { listState.animateScrollToItem(0) }
                                            },
                                            onDeleteClick = { findingToDelete = it },
                                            onPhotoClick = { lightboxPhotoBase64 = it },
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "export_actions") {
                            ExportPdfBar(
                                isShareLoading = isExportingShare,
                                onExportPdfClick = handleExportPdf,
                                onSharePdfClick = handleSharePdf,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

    if (showRefSheet) {
        UsphReferenceSheet(
            selectedRefNumber = uiState.selectedRefNumber,
            onSelectRef = { ref ->
                viewModel.selectRef(ref.number)
                showRefSheet = false
            },
            onDismiss = { showRefSheet = false },
        )
    }

    findingToDelete?.let { pendingDelete ->
        DeleteFindingDialog(
            finding = pendingDelete,
            onConfirm = {
                viewModel.deleteFinding(pendingDelete.id)
                findingToDelete = null
            },
            onDismiss = { findingToDelete = null },
        )
    }

    lightboxPhotoBase64?.let { photo ->
        PhotoLightboxDialog(
            photoBase64 = photo,
            onDismiss = { lightboxPhotoBase64 = null },
        )
    }

    if (showCameraScreen) {
        CameraCaptureScreen(
            onPhotoCaptured = { uri ->
                showCameraScreen = false
                when (photoTarget) {
                    PhotoTarget.USPH_LOG -> viewModel.processPhotoUri(context, uri)
                    PhotoTarget.DATA_ENTRY -> viewModel.processDataEntryPhotoUri(context, uri)
                }
            },
            onUseGalleryInstead = {
                showCameraScreen = false
                launchGalleryFor(photoTarget)
            },
            onClose = {
                showCameraScreen = false
            },
        )
    }
}

@Composable
private fun ExportPdfBar(
    isShareLoading: Boolean,
    onExportPdfClick: () -> Unit,
    onSharePdfClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = onExportPdfClick,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            contentPadding = PaddingValues(vertical = 13.dp, horizontal = 12.dp),
            modifier = Modifier
                .weight(1.3f)
                .minimumInteractiveComponentSize()
                .testTag("export_pdf_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.PictureAsPdf,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_export_pdf),
                style = MaterialTheme.typography.titleSmall,
            )
        }

        OutlinedButton(
            onClick = onSharePdfClick,
            enabled = !isShareLoading,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
            ),
            contentPadding = PaddingValues(vertical = 13.dp, horizontal = 12.dp),
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("share_pdf_button"),
        ) {
            if (isShareLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_share_pdf),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

@Composable
private fun LoadingFindingsIndicator() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun ErrorFindingsCard(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(16.dp),
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
