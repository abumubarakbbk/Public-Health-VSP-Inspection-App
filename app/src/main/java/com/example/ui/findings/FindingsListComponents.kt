package com.example.ui.findings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.InspectionFindings
import com.example.ui.punchlist.punchlistTextFieldColors
import com.example.ui.theme.DarkNavy950
import com.example.ui.theme.DarkPureWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.DriveUploadResult
import com.example.util.rememberDecodedBase64Bytes
import java.text.DateFormat

enum class FindingsSortOption {
    DATE_DESC,
    DATE_ASC,
    CATEGORY_ASC,
    POINTS_DESC,
}

const val UNCATEGORIZED_FILTER_KEY = "__uncategorized__"
private const val USPH_PASSING_SCORE = 86

@Composable
fun FindingsSelectionActionBar(
    selectedCount: Int,
    allVisibleSelected: Boolean,
    onToggleSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    onExitSelectionMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colorScheme.surfaceVariant,
        border = BorderStroke(1.2.dp, colorScheme.primary.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("findings_selection_bar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = onExitSelectionMode,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("exit_selection_mode_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.findings_exit_selection_cd),
                        tint = colorScheme.onSurface,
                    )
                }
                Text(
                    text = stringResource(R.string.findings_selection_count, selectedCount),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                    ),
                    modifier = Modifier.testTag("findings_selection_count_text"),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TextButton(
                    onClick = onToggleSelectAll,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_select_all_findings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.SelectAll,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(
                            if (allVisibleSelected) R.string.findings_deselect_all else R.string.findings_select_all,
                        ),
                        color = colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }

                Button(
                    onClick = onDeleteSelected,
                    enabled = selectedCount > 0,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.error,
                        contentColor = colorScheme.onError,
                        disabledContainerColor = colorScheme.outline,
                        disabledContentColor = colorScheme.outlineVariant,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("batch_delete_findings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteSweep,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.findings_delete_selected, selectedCount),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
fun SessionDeductionsSummaryCard(
    totalFindingsCount: Int,
    deductedFindingsCount: Int,
    totalPointsDeducted: Int,
    isLoading: Boolean,
    isFiltered: Boolean,
    filteredFindingsCount: Int,
    filteredPointsDeducted: Int,
    modifier: Modifier = Modifier,
) {
    val usphScore = (100 - totalPointsDeducted).coerceAtLeast(0)
    val isPassing = usphScore >= USPH_PASSING_SCORE
    val accentColor = when {
        isLoading -> MaterialTheme.colorScheme.primary
        !isPassing -> MaterialTheme.colorScheme.error
        totalPointsDeducted > 0 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.tertiary
    }
    val scoreProgress = (usphScore / 100f).coerceIn(0f, 1f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("findings_session_summary_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (!isPassing && !isLoading) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outline
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.surface,
                        ),
                    ),
                ),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentColor),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.findings_session_summary_eyebrow).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                letterSpacing = 1.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                        Text(
                            text = stringResource(R.string.findings_session_summary_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                        )
                        Text(
                            text = if (isLoading) {
                                stringResource(R.string.findings_session_summary_loading)
                            } else {
                                stringResource(
                                    R.string.findings_session_summary_findings_count,
                                    totalFindingsCount,
                                    deductedFindingsCount,
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("findings_session_status_badge"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        ) {
                            Icon(
                                imageVector = if (isPassing) {
                                    Icons.Filled.CheckCircle
                                } else {
                                    Icons.Filled.WarningAmber
                                },
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (isPassing) {
                                    stringResource(R.string.findings_session_status_pass)
                                } else {
                                    stringResource(R.string.findings_session_status_fail)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                ),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isLoading) "-- PV" else "-$totalPointsDeducted PV",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = when {
                                    isLoading -> MaterialTheme.colorScheme.onSurfaceVariant
                                    totalPointsDeducted > 0 -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.tertiary
                                },
                            ),
                            modifier = Modifier.testTag("findings_session_total_deductions"),
                        )
                        Text(
                            text = stringResource(R.string.findings_list_total_deducted).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                letterSpacing = 0.8.sp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                            ),
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.findings_session_summary_score_label).uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.6.sp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                ),
                            )
                            Text(
                                text = if (isLoading) {
                                    "-- / 100"
                                } else {
                                    stringResource(R.string.findings_session_summary_score_value, usphScore)
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPassing) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                ),
                                modifier = Modifier.testTag("findings_session_usph_score"),
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    LinearProgressIndicator(
                        progress = { if (isLoading) 1f else scoreProgress },
                        color = if (isPassing) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        trackColor = MaterialTheme.colorScheme.background,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                    Text(
                        text = stringResource(R.string.findings_session_summary_threshold),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        ),
                    )
                }

                if (isFiltered && !isLoading) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("findings_session_filtered_subtotal"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FilterList,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(
                                    R.string.findings_session_filtered_subtotal,
                                    filteredFindingsCount,
                                    filteredPointsDeducted,
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FindingsSortAndFilterBar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    sortOption: FindingsSortOption,
    onSortOptionChange: (FindingsSortOption) -> Unit,
    categories: List<Pair<String, Int>>,
    selectedCategory: String?,
    onSelectCategory: (String?) -> Unit,
    totalCount: Int,
    filteredCount: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.findings_list_search_placeholder),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = punchlistTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("findings_list_search_input"),
        )

        // Sort Chips Row (Date & Category & Highest PV)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = stringResource(R.string.findings_sort_label).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
            }

            FindingsChip(
                label = stringResource(R.string.findings_sort_newest),
                selected = sortOption == FindingsSortOption.DATE_DESC,
                onClick = { onSortOptionChange(FindingsSortOption.DATE_DESC) },
                leadingIcon = Icons.Filled.Schedule,
                testTag = "sort_chip_date_desc",
            )
            FindingsChip(
                label = stringResource(R.string.findings_sort_oldest),
                selected = sortOption == FindingsSortOption.DATE_ASC,
                onClick = { onSortOptionChange(FindingsSortOption.DATE_ASC) },
                leadingIcon = Icons.Filled.Schedule,
                testTag = "sort_chip_date_asc",
            )
            FindingsChip(
                label = stringResource(R.string.findings_sort_category),
                selected = sortOption == FindingsSortOption.CATEGORY_ASC,
                onClick = { onSortOptionChange(FindingsSortOption.CATEGORY_ASC) },
                leadingIcon = Icons.Filled.Category,
                testTag = "sort_chip_category",
            )
            FindingsChip(
                label = stringResource(R.string.findings_sort_points),
                selected = sortOption == FindingsSortOption.POINTS_DESC,
                onClick = { onSortOptionChange(FindingsSortOption.POINTS_DESC) },
                testTag = "sort_chip_points",
            )
        }

        // Category Filter Chips Row
        if (categories.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.findings_filter_category_label).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )

                FindingsChip(
                    label = "${stringResource(R.string.findings_filter_all)} ($totalCount)",
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    testTag = "category_chip_all",
                )

                categories.forEach { (categoryKey, count) ->
                    val label = if (categoryKey == UNCATEGORIZED_FILTER_KEY) {
                        stringResource(R.string.findings_filter_uncategorized)
                    } else {
                        categoryKey
                    }
                    FindingsChip(
                        label = "$label ($count)",
                        selected = selectedCategory == categoryKey,
                        onClick = {
                            onSelectCategory(if (selectedCategory == categoryKey) null else categoryKey)
                        },
                        testTag = "category_chip_${categoryKey.lowercase().replace(" ", "_")}",
                    )
                }
            }
        }

        if (searchQuery.isNotBlank() || selectedCategory != null) {
            Text(
                text = stringResource(R.string.findings_filter_showing_count, filteredCount, totalCount),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontSize = 11.sp,
                ),
            )
        }
    }
}

@Composable
private fun FindingsChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    testTag: String,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = leadingIcon?.let { icon ->
            {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
            }
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                maxLines = 1,
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline,
            selectedBorderColor = MaterialTheme.colorScheme.primary,
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    )
}

@Composable
fun SummaryReportActionsBar(
    isGeneratingReport: Boolean,
    isUploadingToDrive: Boolean,
    lastDriveBackup: DriveUploadResult?,
    isCsvAvailable: Boolean,
    csvExportCount: Int,
    isFiltered: Boolean,
    onExportSummaryPdfClick: () -> Unit,
    onShareSummaryPdfClick: () -> Unit,
    onBackupSummaryPdfToDriveClick: () -> Unit,
    onOpenDriveBackupClick: (String) -> Unit,
    onExportCsvClick: () -> Unit,
    onShareCsvClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onExportSummaryPdfClick,
                enabled = !isUploadingToDrive,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colorScheme.surface,
                    contentColor = colorScheme.onSurfaceVariant,
                ),
                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 12.dp),
                modifier = Modifier
                    .weight(1.25f)
                    .minimumInteractiveComponentSize()
                    .testTag("export_summary_pdf_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.PictureAsPdf,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_export_summary_pdf),
                    style = MaterialTheme.typography.titleSmall,
                )
            }

            OutlinedButton(
                onClick = onShareSummaryPdfClick,
                enabled = !isGeneratingReport && !isUploadingToDrive,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colorScheme.surface,
                    contentColor = colorScheme.primary,
                ),
                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("share_summary_pdf_button"),
            ) {
                if (isGeneratingReport) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colorScheme.primary,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_share_summary_pdf),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
        }

        Button(
            onClick = onBackupSummaryPdfToDriveClick,
            enabled = !isGeneratingReport && !isUploadingToDrive,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colorScheme.primaryContainer,
                contentColor = colorScheme.onPrimaryContainer,
                disabledContainerColor = colorScheme.surfaceVariant,
                disabledContentColor = colorScheme.onSurfaceVariant,
            ),
            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("backup_summary_pdf_drive_button"),
        ) {
            if (isUploadingToDrive) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_uploading_drive),
                    style = MaterialTheme.typography.titleSmall,
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.CloudUpload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_backup_drive_pdf),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }

        if (lastDriveBackup != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colorScheme.tertiary.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, colorScheme.tertiary.copy(alpha = 0.42f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("findings_drive_backup_banner"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = colorScheme.tertiary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(
                            R.string.drive_backup_success_banner,
                            lastDriveBackup.fileName,
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colorScheme.onSurface,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { onOpenDriveBackupClick(lastDriveBackup.webViewLink) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("open_summary_drive_backup_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.action_open_drive_file),
                            color = colorScheme.tertiary,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = colorScheme.tertiary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onExportCsvClick,
                enabled = isCsvAvailable && !isGeneratingReport && !isUploadingToDrive,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colorScheme.surface,
                    contentColor = colorScheme.onSurfaceVariant,
                ),
                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 12.dp),
                modifier = Modifier
                    .weight(1.25f)
                    .minimumInteractiveComponentSize()
                    .testTag("export_findings_csv_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.FileDownload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_export_csv),
                    style = MaterialTheme.typography.titleSmall,
                )
            }

            OutlinedButton(
                onClick = onShareCsvClick,
                enabled = isCsvAvailable && !isGeneratingReport && !isUploadingToDrive,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colorScheme.surface,
                    contentColor = colorScheme.tertiary,
                ),
                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("share_findings_csv_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.TableChart,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_share_csv),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }

        if (isCsvAvailable) {
            Text(
                text = if (isFiltered) {
                    stringResource(R.string.findings_export_csv_scope_filtered, csvExportCount)
                } else {
                    stringResource(R.string.findings_export_csv_scope_all, csvExportCount)
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = colorScheme.outlineVariant,
                ),
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SavedFindingListCard(
    finding: InspectionFindings,
    isPendingSync: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelection: () -> Unit = {},
    onEnterSelectionMode: () -> Unit = {},
    onPhotoClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val photoBytes = rememberDecodedBase64Bytes(finding.photoBase64)
    val dateFormat = remember {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    }
    val timeText = remember(finding.timestamp) {
        finding.timestamp?.toDate()?.let { dateFormat.format(it) } ?: "Just now"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = {
                    if (isSelectionMode) {
                        onToggleSelection()
                    }
                },
                onLongClick = {
                    if (!isSelectionMode) {
                        onEnterSelectionMode()
                    } else {
                        onToggleSelection()
                    }
                },
            )
            .testTag("findings_list_card_${finding.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                colorScheme.primary.copy(alpha = 0.12f)
            } else {
                colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = if (isSelected) 1.6.dp else 1.dp,
            color = if (isSelected) colorScheme.primary else colorScheme.outline,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelection() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = colorScheme.primary,
                        checkmarkColor = colorScheme.onPrimary,
                        uncheckedColor = colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("findings_select_checkbox_${finding.id}"),
                )
            }

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colorScheme.surfaceVariant)
                    .border(
                        1.dp,
                        colorScheme.outline,
                        RoundedCornerShape(10.dp),
                    )
                    .then(
                        if (isSelectionMode) {
                            Modifier.clickable { onToggleSelection() }
                        } else if (photoBytes != null && finding.photoBase64 != null) {
                            Modifier.clickable(
                                role = Role.Image,
                                onClick = onPhotoClick,
                            )
                        } else {
                            Modifier
                        }
                    )
                    .testTag("findings_list_photo_preview_${finding.id}"),
                contentAlignment = Alignment.Center,
            ) {
                if (photoBytes != null && finding.photoBase64 != null) {
                    AsyncImage(
                        model = photoBytes,
                        contentDescription = stringResource(R.string.cd_finding_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (!isSelectionMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .background(
                                    color = DarkNavy950.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(4.dp),
                                )
                                .padding(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.OpenInFull,
                                contentDescription = null,
                                tint = DarkPureWhite,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = stringResource(R.string.findings_list_no_photo),
                            tint = colorScheme.outlineVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.findings_list_no_photo),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                color = colorScheme.outlineVariant,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = finding.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("findings_list_title_${finding.id}"),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (finding.pointDeduction > 0L) {
                            colorScheme.error.copy(alpha = 0.16f)
                        } else {
                            colorScheme.tertiary.copy(alpha = 0.16f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (finding.pointDeduction > 0L) {
                                colorScheme.error.copy(alpha = 0.45f)
                            } else {
                                colorScheme.tertiary.copy(alpha = 0.45f)
                            },
                        ),
                        modifier = Modifier.testTag("findings_list_deduction_${finding.id}"),
                    ) {
                        Text(
                            text = "-${finding.pointDeduction} PV",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (finding.pointDeduction > 0L) {
                                    colorScheme.error
                                } else {
                                    colorScheme.tertiary
                                },
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (finding.category.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, colorScheme.outline),
                        ) {
                            Text(
                                text = finding.category,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colorScheme.onPrimaryContainer,
                                    fontSize = 10.sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            color = colorScheme.outlineVariant,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isPendingSync) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = colorScheme.primary.copy(alpha = 0.16f),
                            border = BorderStroke(
                                1.dp,
                                colorScheme.primary.copy(alpha = 0.45f),
                            ),
                            modifier = Modifier.testTag("inspection_pending_sync_badge_${finding.id}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudQueue,
                                    contentDescription = null,
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(10.dp),
                                )
                                Text(
                                    text = stringResource(R.string.badge_pending_sync).uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 9.sp,
                                        color = colorScheme.onPrimaryContainer,
                                    ),
                                )
                            }
                        }
                    }
                }

                if (finding.description.isNotBlank()) {
                    Text(
                        text = finding.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onBackground.copy(alpha = 0.85f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!isSelectionMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        IconButton(
                            onClick = onDeleteClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("findings_list_delete_${finding.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = colorScheme.outlineVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
