package com.example.ui.entry

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.model.InspectionFindings
import com.example.ui.punchlist.DataEntryDraftUiState
import com.example.ui.punchlist.SectionLabel
import com.example.ui.punchlist.punchlistTextFieldColors
import com.example.ui.theme.DarkNavy950
import com.example.ui.theme.DarkPureWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.rememberDecodedBase64Bytes
import java.text.DateFormat
import java.util.Date

private val DEFAULT_CATEGORIES = listOf(
    "PHF Temperature",
    "Hand Washing & Hygiene",
    "Halogen Residual",
    "Cross-Contamination",
    "Housekeeping",
    "IPM / Pest Control",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DataEntryScreen(
    currentUserId: String,
    draftState: DataEntryDraftUiState,
    photoBase64: String?,
    isProcessingPhoto: Boolean,
    isUploading: Boolean,
    savedFindingsCount: Int,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onPointDeductionChange: (String) -> Unit,
    onDiscardDraftClick: () -> Unit,
    onFlushDraft: () -> Unit,
    onTakePhotoClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onRemovePhotoClick: () -> Unit,
    onPhotoPreviewClick: (String) -> Unit,
    onUploadFinding: (InspectionFindings, onSuccess: () -> Unit) -> Unit,
    onViewFindingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var titleError by remember { mutableStateOf<String?>(null) }
    var pointsError by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val titleRequiredMsg = stringResource(R.string.data_entry_title_error)
    val pointsInvalidMsg = stringResource(R.string.data_entry_points_error)
    val photoBytes = rememberDecodedBase64Bytes(photoBase64)

    val currentDescription by rememberUpdatedState(draftState.description)
    val currentOnDescriptionChange by rememberUpdatedState(onDescriptionChange)
    val speechController = rememberSpeechDictationController { spokenText ->
        currentOnDescriptionChange(
            appendDictatedText(
                existing = currentDescription,
                dictated = spokenText,
            ),
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnFlushDraft by rememberUpdatedState(onFlushDraft)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                currentOnFlushDraft()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            currentOnFlushDraft()
        }
    }

    val timeFormat = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    val showDraftBanner = draftState.hasAnyInput(photoBase64) ||
        draftState.isRestored ||
        draftState.isSavingDraft

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "entry_section_label") {
                SectionLabel(text = stringResource(R.string.data_entry_section_title))
            }

            if (showDraftBanner) {
                item(key = "entry_draft_banner") {
                    val savedTimeText = draftState.lastSavedAtMillis?.let {
                        timeFormat.format(Date(it))
                    } ?: ""
                    val bannerText = when {
                        draftState.isSavingDraft -> stringResource(R.string.data_entry_draft_saving)
                        draftState.isRestored -> stringResource(
                            R.string.data_entry_draft_restored,
                            savedTimeText,
                        )
                        else -> stringResource(R.string.data_entry_draft_saved, savedTimeText)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (draftState.isRestored) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (draftState.isRestored) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("data_entry_draft_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                if (draftState.isSavingDraft) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = if (draftState.isRestored) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.tertiary
                                        },
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    text = bannerText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = if (draftState.isRestored) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        fontSize = 10.5.sp,
                                    ),
                                )
                            }
                            TextButton(
                                onClick = { showDiscardDialog = true },
                                enabled = !isUploading,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("data_entry_discard_draft_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.data_entry_draft_discard),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "entry_form_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Photo Evidence capture / gallery picker
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            EntryFieldLabel(stringResource(R.string.label_photo_evidence))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onTakePhotoClick,
                                    enabled = !isProcessingPhoto && !isUploading,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("data_entry_take_photo_button"),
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
                                    enabled = !isProcessingPhoto && !isUploading,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("data_entry_gallery_button"),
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

                            if (isProcessingPhoto) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 6.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "Compressing photo evidence...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (photoBytes != null && photoBase64 != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(10.dp),
                                        )
                                        .clickable { onPhotoPreviewClick(photoBase64) },
                                ) {
                                    AsyncImage(
                                        model = photoBytes,
                                        contentDescription = stringResource(R.string.cd_finding_photo),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 140.dp, max = 210.dp),
                                    )
                                    IconButton(
                                        onClick = onRemovePhotoClick,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .minimumInteractiveComponentSize()
                                            .background(
                                                color = DarkNavy950.copy(alpha = 0.85f),
                                                shape = RoundedCornerShape(8.dp),
                                            )
                                            .testTag("data_entry_remove_photo_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.cd_remove_photo),
                                            tint = DarkPureWhite,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Title field
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            EntryFieldLabel(stringResource(R.string.data_entry_label_title))
                            OutlinedTextField(
                                value = draftState.title,
                                onValueChange = { value ->
                                    titleError = null
                                    onTitleChange(value)
                                },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.data_entry_placeholder_title),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                },
                                isError = titleError != null,
                                supportingText = titleError?.let { err ->
                                    { Text(text = err, color = MaterialTheme.colorScheme.error) }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                ),
                                shape = RoundedCornerShape(9.dp),
                                colors = punchlistTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("data_entry_title_input"),
                            )
                        }

                        // Description field + Speech-to-Text microphone button
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                EntryFieldLabel(stringResource(R.string.data_entry_label_description))

                                OutlinedButton(
                                    onClick = { speechController.toggleDictation() },
                                    enabled = !isUploading,
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (speechController.isListening) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                        },
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (speechController.isListening) {
                                            MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        contentColor = if (speechController.isListening) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("data_entry_mic_button"),
                                ) {
                                    Icon(
                                        imageVector = if (speechController.isListening) {
                                            Icons.Filled.Stop
                                        } else {
                                            Icons.Filled.Mic
                                        },
                                        contentDescription = stringResource(
                                            if (speechController.isListening) {
                                                R.string.data_entry_mic_stop_cd
                                            } else {
                                                R.string.data_entry_mic_cd
                                            },
                                        ),
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(
                                            if (speechController.isListening) {
                                                R.string.data_entry_dictate_stop
                                            } else {
                                                R.string.data_entry_dictate
                                            },
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }

                            AnimatedVisibility(visible = speechController.isListening) {
                                val dotScale by animateFloatAsState(
                                    targetValue = 1f + (speechController.rmsLevel * 0.45f),
                                    label = "mic_pulse_scale",
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("data_entry_listening_banner"),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .scale(dotScale)
                                                        .background(
                                                            MaterialTheme.colorScheme.error,
                                                            CircleShape,
                                                        ),
                                                )
                                                Text(
                                                    text = stringResource(R.string.data_entry_listening),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                )
                                            }
                                            IconButton(
                                                onClick = { speechController.cancelDictation() },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("data_entry_mic_cancel_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = stringResource(R.string.data_entry_mic_cancel_cd),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }

                                        LinearProgressIndicator(
                                            progress = { speechController.rmsLevel.coerceIn(0.08f, 1f) },
                                            color = MaterialTheme.colorScheme.error,
                                            trackColor = MaterialTheme.colorScheme.background,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(2.dp)),
                                        )

                                        if (speechController.partialText.isNotBlank()) {
                                            Text(
                                                text = "“${speechController.partialText}”",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontStyle = FontStyle.Italic,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(visible = speechController.errorMessage != null) {
                                speechController.errorMessage?.let { errMsg ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("data_entry_speech_error_banner"),
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = errMsg,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                IconButton(
                                                    onClick = { speechController.dismissError() },
                                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Close,
                                                        contentDescription = stringResource(R.string.action_cancel),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                            if (speechController.permissionDeniedPermanently) {
                                                TextButton(
                                                    onClick = { speechController.openAppSettings() },
                                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.camera_open_settings),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = draftState.description,
                                onValueChange = onDescriptionChange,
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.data_entry_placeholder_description),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                },
                                supportingText = {
                                    Text(
                                        text = stringResource(
                                            R.string.data_entry_description_char_count,
                                            draftState.description.length,
                                        ),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                    )
                                },
                                minLines = 3,
                                maxLines = 8,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                ),
                                shape = RoundedCornerShape(9.dp),
                                colors = punchlistTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("data_entry_description_input"),
                            )
                        }

                        // Category field + quick USPH category chips
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            EntryFieldLabel(stringResource(R.string.data_entry_label_category))
                            OutlinedTextField(
                                value = draftState.category,
                                onValueChange = onCategoryChange,
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.data_entry_placeholder_category),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(9.dp),
                                colors = punchlistTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("data_entry_category_input"),
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                DEFAULT_CATEGORIES.forEach { cat ->
                                    val selected = draftState.category == cat
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            onCategoryChange(if (selected) "" else cat)
                                        },
                                        label = {
                                            Text(
                                                text = cat,
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = MaterialTheme.colorScheme.outline,
                                            selectedBorderColor = MaterialTheme.colorScheme.primary,
                                        ),
                                    )
                                }
                            }
                        }

                        // Point deduction field
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            EntryFieldLabel(stringResource(R.string.data_entry_label_point_deduction))
                            OutlinedTextField(
                                value = draftState.pointDeductionInput,
                                onValueChange = { raw ->
                                    pointsError = null
                                    onPointDeductionChange(raw)
                                },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.data_entry_placeholder_point_deduction),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                },
                                isError = pointsError != null,
                                supportingText = pointsError?.let { err ->
                                    { Text(text = err, color = MaterialTheme.colorScheme.error) }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(9.dp),
                                colors = punchlistTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("data_entry_point_deduction_input"),
                            )
                        }

                        // Firestore state readiness summary
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "FIRESTORE PAYLOAD READY" +
                                            if (!photoBase64.isNullOrBlank()) " · PHOTO ATTACHED" else "",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        ),
                                    )
                                    Text(
                                        text = draftState.title.ifBlank { "Untitled finding" } +
                                            if (draftState.category.isNotBlank()) " · ${draftState.category}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "-${draftState.parsedPointDeduction} PV",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (draftState.parsedPointDeduction > 0L) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.tertiary
                                        },
                                    ),
                                )
                            }
                        }

                        // Submit to Firestore button
                        Button(
                            onClick = {
                                val trimmedTitle = draftState.title.trim()
                                val parsedPoints = if (draftState.pointDeductionInput.isBlank()) {
                                    0L
                                } else {
                                    draftState.pointDeductionInput.toLongOrNull()
                                }

                                var valid = true
                                if (trimmedTitle.isEmpty()) {
                                    titleError = titleRequiredMsg
                                    valid = false
                                }
                                if (parsedPoints == null || parsedPoints !in 0L..100L) {
                                    pointsError = pointsInvalidMsg
                                    valid = false
                                }
                                if (!valid) return@Button

                                val prepared = InspectionFindings(
                                    userId = currentUserId,
                                    title = trimmedTitle,
                                    description = draftState.description.trim(),
                                    category = draftState.category.trim(),
                                    pointDeduction = parsedPoints ?: 0L,
                                    photoBase64 = photoBase64,
                                )
                                speechController.cancelDictation()
                                onUploadFinding(prepared) {
                                    titleError = null
                                    pointsError = null
                                }
                            },
                            enabled = !isUploading && !isProcessingPhoto,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                disabledContainerColor = MaterialTheme.colorScheme.outline,
                                disabledContentColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .height(50.dp)
                                .testTag("data_entry_submit_button"),
                        ) {
                            if (isUploading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.CloudUpload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.data_entry_submit),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "view_findings_cta") {
                OutlinedButton(
                    onClick = onViewFindingsClick,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("data_entry_view_findings_button"),
                ) {
                    Text(
                        text = stringResource(R.string.data_entry_view_findings, savedFindingsCount),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(stringResource(R.string.data_entry_draft_discard_title)) },
            text = { Text(stringResource(R.string.data_entry_draft_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        titleError = null
                        pointsError = null
                        speechController.cancelDictation()
                        onDiscardDraftClick()
                    },
                    modifier = Modifier.testTag("confirm_discard_draft_button"),
                ) {
                    Text(
                        text = stringResource(R.string.data_entry_draft_discard),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardDialog = false },
                    modifier = Modifier.testTag("cancel_discard_draft_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }
}

@Composable
private fun EntryFieldLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.bodySmall.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}
