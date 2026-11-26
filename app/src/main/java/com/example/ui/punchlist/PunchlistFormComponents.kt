package com.example.ui.punchlist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppThemeMode
import com.example.model.UsphReference
import com.example.model.UsphReferences
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ThemeModeToggleButton
import com.example.util.rememberDecodedBase64Bytes

@Composable
fun PunchlistHeader(
    totalScore: Int,
    userEmail: String?,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(colors = listOf(colorScheme.surface, colorScheme.background)),
            )
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = stringResource(R.string.brand_eyebrow).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        letterSpacing = 1.4.sp,
                        color = colorScheme.onPrimaryContainer,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = colorScheme.onSurface)) {
                            append(stringResource(R.string.brand_title_prefix))
                        }
                        withStyle(SpanStyle(color = colorScheme.primary)) {
                            append("_")
                        }
                        withStyle(SpanStyle(color = colorScheme.onSurface)) {
                            append(stringResource(R.string.brand_title_suffix))
                        }
                    },
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.5.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, colorScheme.outline),
                    modifier = Modifier.testTag("total_score_chip"),
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = totalScore.toString(),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.primary,
                                fontSize = 20.sp,
                            ),
                        )
                        Text(
                            text = stringResource(R.string.total_point_deducted).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 8.5.sp,
                                letterSpacing = 0.6.sp,
                                color = colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }

                ThemeModeToggleButton(
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    testTag = "header_theme_toggle_button",
                )

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("account_menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = stringResource(R.string.action_sign_out),
                            tint = colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = colorScheme.surfaceVariant,
                    ) {
                        if (!userEmail.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = userEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                },
                                onClick = {},
                                enabled = false,
                            )
                            HorizontalDivider(color = colorScheme.outline)
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.action_sign_out),
                                    color = colorScheme.error,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = null,
                                    tint = colorScheme.error,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onSignOutClick()
                            },
                            modifier = Modifier.testTag("sign_out_menu_item"),
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 2.dp, color = colorScheme.outline)
    }
}

@Composable
fun OfflineSyncBanner(
    syncStatus: SyncStatusUiState,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val showBanner = !syncStatus.isOnline || syncStatus.totalPendingCount > 0
    AnimatedVisibility(visible = showBanner) {
        val message = when {
            !syncStatus.isOnline && syncStatus.totalPendingCount > 0 ->
                stringResource(R.string.offline_banner_offline, syncStatus.totalPendingCount)
            !syncStatus.isOnline ->
                stringResource(R.string.offline_banner_offline_ready)
            else ->
                stringResource(R.string.offline_banner_syncing, syncStatus.totalPendingCount)
        }
        Surface(
            color = colorScheme.primary.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.4f)),
            modifier = modifier
                .fillMaxWidth()
                .testTag("offline_sync_banner"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!syncStatus.isOnline) {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = colorScheme.onPrimaryContainer,
                        fontSize = 11.sp,
                    ),
                )
            }
        }
    }
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                color = colorScheme.outlineVariant,
                letterSpacing = 1.4.sp,
            ),
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 1.dp,
            color = colorScheme.outline,
        )
    }
}

@Composable
fun FindingFormCard(
    uiState: PunchlistUiState,
    onTakePhotoClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onRemovePhotoClick: () -> Unit,
    onPhotoPreviewClick: (String) -> Unit,
    onOpenRefSheetClick: () -> Unit,
    onDeductedChanged: (Boolean) -> Unit,
    onLocationChanged: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onSaveClick: () -> Unit,
    onCancelEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedRef = remember(uiState.selectedRefNumber) {
        UsphReferences.byNumber(uiState.selectedRefNumber)
    }
    val photoBytes = rememberDecodedBase64Bytes(uiState.photoBase64)

    val colorScheme = MaterialTheme.colorScheme

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (uiState.editingFindingId != null) colorScheme.primary else colorScheme.outline,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Photo Evidence
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldLabel(stringResource(R.string.label_photo_evidence))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onTakePhotoClick,
                        enabled = !uiState.isProcessingPhoto && !uiState.isSaving,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, colorScheme.outlineVariant),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colorScheme.surfaceVariant,
                            contentColor = colorScheme.onSurfaceVariant,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("take_photo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_take_photo),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }

                    OutlinedButton(
                        onClick = onGalleryClick,
                        enabled = !uiState.isProcessingPhoto && !uiState.isSaving,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colorScheme.surface,
                            contentColor = colorScheme.onSurfaceVariant,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("gallery_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_gallery),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }

                if (uiState.isProcessingPhoto) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colorScheme.primary,
                        )
                        Text(
                            text = "Compressing photo evidence...",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (photoBytes != null && uiState.photoBase64 != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, colorScheme.outline, RoundedCornerShape(10.dp))
                            .clickable { onPhotoPreviewClick(uiState.photoBase64) },
                    ) {
                        AsyncImage(
                            model = photoBytes,
                            contentDescription = stringResource(R.string.cd_finding_photo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 160.dp, max = 230.dp),
                        )
                        IconButton(
                            onClick = onRemovePhotoClick,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .minimumInteractiveComponentSize()
                                .background(
                                    color = colorScheme.background.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .testTag("remove_photo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_remove_photo),
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // USPH Ref. Number Selector + Ref Preview Card
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldLabel(stringResource(R.string.label_usph_ref))
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onOpenRefSheetClick() }
                        .testTag("usph_ref_selector"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${selectedRef.number} — ${selectedRef.description} (PV ${selectedRef.pointValue})",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.sheet_usph_title),
                            tint = colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Ref Preview Badge Card
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("usph_ref_preview"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(colorScheme.primary),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = colorScheme.background,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = selectedRef.number.toString(),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = colorScheme.primary,
                                        ),
                                    )
                                }
                            }
                            Text(
                                text = selectedRef.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "PV ${selectedRef.pointValue}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedRef.pointValue == 0) {
                                        colorScheme.tertiary
                                    } else {
                                        colorScheme.error
                                    },
                                ),
                            )
                        }
                    }
                }
            }

            // Point Deducted Yes / No + Live Preview
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldLabel(stringResource(R.string.label_point_deducted))
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("point_deducted_toggle"),
                ) {
                    SegmentedButton(
                        selected = uiState.pointDeducted,
                        onClick = { onDeductedChanged(true) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = colorScheme.primary,
                            activeContentColor = colorScheme.onPrimary,
                            inactiveContainerColor = colorScheme.surfaceVariant,
                            inactiveContentColor = colorScheme.onSurfaceVariant,
                            activeBorderColor = colorScheme.primary,
                            inactiveBorderColor = colorScheme.outline,
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            text = stringResource(R.string.option_yes),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    SegmentedButton(
                        selected = !uiState.pointDeducted,
                        onClick = { onDeductedChanged(false) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = colorScheme.outline,
                            activeContentColor = colorScheme.onSurface,
                            inactiveContainerColor = colorScheme.surfaceVariant,
                            inactiveContentColor = colorScheme.onSurfaceVariant,
                            activeBorderColor = colorScheme.outlineVariant,
                            inactiveBorderColor = colorScheme.outline,
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            text = stringResource(R.string.option_no),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Text(
                    text = if (uiState.pointDeducted) {
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = colorScheme.primary, fontWeight = FontWeight.Bold)) {
                                append("+${selectedRef.pointValue}")
                            }
                            withStyle(SpanStyle(color = colorScheme.onSurfaceVariant)) {
                                append(" will be added to Total Point Deducted")
                            }
                        }
                    } else {
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = colorScheme.outlineVariant)) {
                                append("Not added to Total Point Deducted")
                            }
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                    ),
                )
            }

            // Deck / Location
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldLabel(stringResource(R.string.label_deck_location))
                OutlinedTextField(
                    value = uiState.location,
                    onValueChange = onLocationChanged,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.placeholder_deck_location),
                            color = colorScheme.outlineVariant,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(9.dp),
                    colors = punchlistTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("location_input"),
                )
            }

            // Notes
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldLabel(stringResource(R.string.label_notes))
                OutlinedTextField(
                    value = uiState.notes,
                    onValueChange = onNotesChanged,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.placeholder_notes),
                            color = colorScheme.outlineVariant,
                        )
                    },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(9.dp),
                    colors = punchlistTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notes_input"),
                )
            }

            // Save / Update Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (uiState.editingFindingId != null) {
                    OutlinedButton(
                        onClick = onCancelEditClick,
                        enabled = !uiState.isSaving,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colorScheme.surfaceVariant,
                            contentColor = colorScheme.onSurfaceVariant,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(50.dp)
                            .testTag("cancel_edit_button"),
                    ) {
                        Text(stringResource(R.string.action_cancel_edit))
                    }
                }

                Button(
                    onClick = onSaveClick,
                    enabled = !uiState.isSaving && !uiState.isProcessingPhoto,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary,
                        disabledContainerColor = colorScheme.outline,
                        disabledContentColor = colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .minimumInteractiveComponentSize()
                        .height(50.dp)
                        .testTag("save_finding_button"),
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = colorScheme.onPrimary,
                        )
                    } else {
                        Text(
                            text = if (uiState.editingFindingId == null) {
                                stringResource(R.string.action_save_finding)
                            } else {
                                stringResource(R.string.action_update_finding)
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsphReferenceSheet(
    selectedRefNumber: Int,
    onSelectRef: (UsphReference) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val colorScheme = MaterialTheme.colorScheme

    val filteredRefs = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            UsphReferences.all
        } else {
            UsphReferences.all.filter {
                it.number.toString().contains(q) || it.description.lowercase().contains(q)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surface,
        contentColor = colorScheme.onBackground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.sheet_usph_title),
                style = MaterialTheme.typography.titleMedium,
                color = colorScheme.onSurface,
            )

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_ref_placeholder),
                        color = colorScheme.outlineVariant,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_remove_photo),
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = punchlistTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("usph_search_input"),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filteredRefs, key = { it.number }) { item ->
                    val isSelected = item.number == selectedRefNumber
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) colorScheme.surfaceVariant else colorScheme.background,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) colorScheme.primary else colorScheme.outline,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectRef(item) }
                            .testTag("usph_ref_item_${item.number}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = colorScheme.surface,
                                modifier = Modifier.size(32.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = item.number.toString(),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = colorScheme.primary,
                                        ),
                                    )
                                }
                            }
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onBackground,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "PV ${item.pointValue}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = if (item.pointValue == 0) {
                                        colorScheme.tertiary
                                    } else {
                                        colorScheme.error
                                    },
                                ),
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.bodySmall.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

@Composable
fun punchlistTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    cursorColor = MaterialTheme.colorScheme.primary,
)
