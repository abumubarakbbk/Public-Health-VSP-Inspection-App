package com.example.ui.findings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.InspectionFindings
import com.example.model.UiState
import com.example.ui.punchlist.EmptyFindingsCard
import com.example.ui.punchlist.SectionLabel
import com.example.ui.punchlist.SyncStatusUiState
import com.example.util.DriveUploadResult

@Composable
fun FindingsListScreen(
    inspectionFindingsState: UiState<List<InspectionFindings>>,
    syncStatus: SyncStatusUiState,
    isGeneratingReport: Boolean,
    isUploadingToDrive: Boolean,
    lastDriveBackup: DriveUploadResult?,
    onDeleteFinding: (String) -> Unit,
    onDeleteFindings: (List<String>) -> Unit,
    onAddFindingClick: () -> Unit,
    onExportSummaryPdfClick: () -> Unit,
    onShareSummaryPdfClick: () -> Unit,
    onBackupSummaryPdfToDriveClick: () -> Unit,
    onOpenDriveBackupClick: (String) -> Unit,
    onExportCsvClick: (List<InspectionFindings>) -> Unit,
    onShareCsvClick: (List<InspectionFindings>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sortOption by rememberSaveable { mutableStateOf(FindingsSortOption.DATE_DESC) }
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var isSelectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedIds by rememberSaveable { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchDeleteDialog by remember { mutableStateOf(false) }
    var findingToDelete by remember { mutableStateOf<InspectionFindings?>(null) }
    var galleryInitialFindingId by remember { mutableStateOf<String?>(null) }
    val colorScheme = MaterialTheme.colorScheme

    val allItems = remember(inspectionFindingsState) {
        (inspectionFindingsState as? UiState.Success)?.data ?: emptyList()
    }

    val categoryCounts = remember(allItems) {
        allItems
            .groupingBy { item ->
                item.category.trim().ifBlank { UNCATEGORIZED_FILTER_KEY }
            }
            .eachCount()
            .entries
            .sortedWith(
                compareBy<Map.Entry<String, Int>> { it.key == UNCATEGORIZED_FILTER_KEY }
                    .thenBy { it.key.lowercase() }
            )
            .map { it.key to it.value }
    }

    LaunchedEffect(categoryCounts) {
        val activeCategory = selectedCategory
        if (activeCategory != null && categoryCounts.none { it.first == activeCategory }) {
            selectedCategory = null
        }
    }

    LaunchedEffect(allItems) {
        val existingIds = allItems.map { it.id }.toSet()
        selectedIds = selectedIds.intersect(existingIds)
        if (selectedIds.isEmpty()) {
            showBatchDeleteDialog = false
        }
        if (allItems.isEmpty()) {
            isSelectionMode = false
        }
    }

    BackHandler(enabled = isSelectionMode && galleryInitialFindingId == null) {
        isSelectionMode = false
        selectedIds = emptySet()
    }

    val filteredAndSortedItems = remember(allItems, searchQuery, selectedCategory, sortOption) {
        val q = searchQuery.trim().lowercase()
        val filtered = allItems.filter { item ->
            val categoryKey = item.category.trim().ifBlank { UNCATEGORIZED_FILTER_KEY }
            val matchesCategory = selectedCategory == null || categoryKey == selectedCategory
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.description.lowercase().contains(q)
            matchesCategory && matchesQuery
        }

        when (sortOption) {
            FindingsSortOption.DATE_DESC -> filtered.sortedByDescending {
                it.timestamp?.toDate()?.time ?: Long.MAX_VALUE
            }
            FindingsSortOption.DATE_ASC -> filtered.sortedBy {
                it.timestamp?.toDate()?.time ?: Long.MAX_VALUE
            }
            FindingsSortOption.CATEGORY_ASC -> filtered.sortedWith(
                compareBy<InspectionFindings> { it.category.isBlank() }
                    .thenBy { it.category.lowercase() }
                    .thenByDescending { it.timestamp?.toDate()?.time ?: Long.MAX_VALUE }
            )
            FindingsSortOption.POINTS_DESC -> filtered.sortedWith(
                compareByDescending<InspectionFindings> { it.pointDeduction }
                    .thenByDescending { it.timestamp?.toDate()?.time ?: Long.MAX_VALUE }
            )
        }
    }

    val findingsWithPhotos = remember(filteredAndSortedItems) {
        filteredAndSortedItems.filter { !it.photoBase64.isNullOrBlank() }
    }

    LaunchedEffect(findingsWithPhotos) {
        if (findingsWithPhotos.isEmpty()) {
            galleryInitialFindingId = null
        }
    }

    val visibleIds = remember(filteredAndSortedItems) {
        filteredAndSortedItems.map { it.id }.toSet()
    }
    val allVisibleSelected = visibleIds.isNotEmpty() && visibleIds.all { it in selectedIds }

    val totalDeducted = remember(allItems) {
        allItems.sumOf { it.pointDeduction.toInt() }
    }
    val deductedFindingsCount = remember(allItems) {
        allItems.count { it.pointDeduction > 0L }
    }
    val isFiltered = searchQuery.isNotBlank() || selectedCategory != null
    val filteredDeducted = remember(filteredAndSortedItems) {
        filteredAndSortedItems.sumOf { it.pointDeduction.toInt() }
    }

    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        FindingsConnectivityStatusBar(
            syncStatus = syncStatus,
            modifier = Modifier.fillMaxWidth(),
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .testTag("findings_list_lazy_column"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {

            if (inspectionFindingsState !is UiState.Error) {
                item(key = "findings_session_summary_card") {
                    SessionDeductionsSummaryCard(
                        totalFindingsCount = allItems.size,
                        deductedFindingsCount = deductedFindingsCount,
                        totalPointsDeducted = totalDeducted,
                        isLoading = inspectionFindingsState is UiState.Loading,
                        isFiltered = isFiltered,
                        filteredFindingsCount = filteredAndSortedItems.size,
                        filteredPointsDeducted = filteredDeducted,
                    )
                }
            }

            item(key = "findings_list_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        SectionLabel(
                            text = stringResource(R.string.findings_list_section_title, allItems.size),
                        )
                    }
                    if (filteredAndSortedItems.isNotEmpty() && !isSelectionMode) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = {
                                    isSelectionMode = true
                                    selectedIds = emptySet()
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, colorScheme.outline),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = colorScheme.surface,
                                    contentColor = colorScheme.onSurfaceVariant,
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("enter_selection_mode_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Checklist,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.findings_select_action),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }

                            OutlinedButton(
                                onClick = { onExportCsvClick(filteredAndSortedItems) },
                                enabled = !isGeneratingReport,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, colorScheme.outline),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = colorScheme.surface,
                                    contentColor = colorScheme.tertiary,
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("header_export_csv_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.TableChart,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.action_quick_csv),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            if (isSelectionMode && allItems.isNotEmpty()) {
                item(key = "findings_selection_bar") {
                    FindingsSelectionActionBar(
                        selectedCount = selectedIds.size,
                        allVisibleSelected = allVisibleSelected,
                        onToggleSelectAll = {
                            selectedIds = if (allVisibleSelected) {
                                selectedIds - visibleIds
                            } else {
                                selectedIds + visibleIds
                            }
                        },
                        onDeleteSelected = {
                            if (selectedIds.isNotEmpty()) {
                                showBatchDeleteDialog = true
                            }
                        },
                        onExitSelectionMode = {
                            isSelectionMode = false
                            selectedIds = emptySet()
                        },
                    )
                }
            }

            if (allItems.isNotEmpty()) {
                item(key = "findings_list_controls") {
                    FindingsSortAndFilterBar(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        sortOption = sortOption,
                        onSortOptionChange = { sortOption = it },
                        categories = categoryCounts,
                        selectedCategory = selectedCategory,
                        onSelectCategory = { selectedCategory = it },
                        totalCount = allItems.size,
                        filteredCount = filteredAndSortedItems.size,
                    )
                }
            }

            when (inspectionFindingsState) {
                UiState.Loading -> {
                    item(key = "findings_list_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = colorScheme.primary)
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "findings_list_error") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colorScheme.error.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, colorScheme.error.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = inspectionFindingsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurface,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (allItems.isEmpty()) {
                        item(key = "findings_list_empty") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                EmptyFindingsCard(stringResource(R.string.findings_list_empty))
                                Button(
                                    onClick = onAddFindingClick,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colorScheme.primary,
                                        contentColor = colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("findings_list_add_cta"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.findings_list_cta_add),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    } else if (filteredAndSortedItems.isEmpty()) {
                        item(key = "findings_list_empty_filtered") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                EmptyFindingsCard(stringResource(R.string.findings_list_empty_filtered))
                                OutlinedButton(
                                    onClick = {
                                        searchQuery = ""
                                        selectedCategory = null
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, colorScheme.outline),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = colorScheme.surface,
                                        contentColor = colorScheme.primary,
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("findings_list_clear_filters_button"),
                                ) {
                                    Text(stringResource(R.string.findings_filter_clear))
                                }
                            }
                        }
                    } else {
                        items(filteredAndSortedItems, key = { it.id }) { finding ->
                            val isChecked = finding.id in selectedIds
                            SavedFindingListCard(
                                finding = finding,
                                isPendingSync = finding.id in syncStatus.pendingInspectionFindingIds,
                                isSelectionMode = isSelectionMode,
                                isSelected = isChecked,
                                onToggleSelection = {
                                    selectedIds = if (isChecked) {
                                        selectedIds - finding.id
                                    } else {
                                        selectedIds + finding.id
                                    }
                                },
                                onEnterSelectionMode = {
                                    isSelectionMode = true
                                    selectedIds = selectedIds + finding.id
                                },
                                onPhotoClick = {
                                    if (!finding.photoBase64.isNullOrBlank()) {
                                        galleryInitialFindingId = finding.id
                                    }
                                },
                                onDeleteClick = { findingToDelete = finding },
                            )
                        }
                    }

                    if (allItems.isNotEmpty() && !isSelectionMode) {
                        item(key = "findings_list_pdf_actions") {
                            SummaryReportActionsBar(
                                isGeneratingReport = isGeneratingReport,
                                isUploadingToDrive = isUploadingToDrive,
                                lastDriveBackup = lastDriveBackup,
                                isCsvAvailable = filteredAndSortedItems.isNotEmpty(),
                                csvExportCount = filteredAndSortedItems.size,
                                isFiltered = isFiltered,
                                onExportSummaryPdfClick = onExportSummaryPdfClick,
                                onShareSummaryPdfClick = onShareSummaryPdfClick,
                                onBackupSummaryPdfToDriveClick = onBackupSummaryPdfToDriveClick,
                                onOpenDriveBackupClick = onOpenDriveBackupClick,
                                onExportCsvClick = { onExportCsvClick(filteredAndSortedItems) },
                                onShareCsvClick = { onShareCsvClick(filteredAndSortedItems) },
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
        }
        }
    }

    galleryInitialFindingId?.let { initialId ->
        if (findingsWithPhotos.isNotEmpty()) {
            InspectionPhotoGalleryDialog(
                findingsWithPhotos = findingsWithPhotos,
                initialFindingId = initialId,
                onDismiss = { galleryInitialFindingId = null },
            )
        }
    }

    findingToDelete?.let { pendingDelete ->
        AlertDialog(
            onDismissRequest = { findingToDelete = null },
            containerColor = colorScheme.surface,
            titleContentColor = colorScheme.onSurface,
            textContentColor = colorScheme.onSurfaceVariant,
            title = { Text(stringResource(R.string.findings_list_delete_title)) },
            text = {
                Text(stringResource(R.string.findings_list_delete_body, pendingDelete.title))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteFinding(pendingDelete.id)
                        findingToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_inspection_finding"),
                ) {
                    Text(
                        text = stringResource(R.string.action_confirm_delete),
                        color = colorScheme.error,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { findingToDelete = null },
                    modifier = Modifier.testTag("cancel_delete_inspection_finding"),
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }

    if (showBatchDeleteDialog && selectedIds.isNotEmpty()) {
        val countToDelete = selectedIds.size
        AlertDialog(
            onDismissRequest = { showBatchDeleteDialog = false },
            containerColor = colorScheme.surface,
            titleContentColor = colorScheme.onSurface,
            textContentColor = colorScheme.onSurfaceVariant,
            title = {
                Text(stringResource(R.string.findings_batch_delete_title, countToDelete))
            },
            text = {
                Text(stringResource(R.string.findings_batch_delete_body, countToDelete))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteFindings(selectedIds.toList())
                        showBatchDeleteDialog = false
                        isSelectionMode = false
                        selectedIds = emptySet()
                    },
                    modifier = Modifier.testTag("confirm_batch_delete_findings_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_confirm_delete),
                        color = colorScheme.error,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBatchDeleteDialog = false },
                    modifier = Modifier.testTag("cancel_batch_delete_findings_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }
}
