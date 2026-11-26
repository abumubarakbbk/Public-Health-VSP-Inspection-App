package com.example.ui.findings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.model.InspectionFindings
import com.example.ui.theme.DarkAmber400
import com.example.ui.theme.DarkAmber500
import com.example.ui.theme.DarkNavy700
import com.example.ui.theme.DarkNavy800
import com.example.ui.theme.DarkNavy900
import com.example.ui.theme.DarkNavy950
import com.example.ui.theme.DarkPaperWhite
import com.example.ui.theme.DarkPureWhite
import com.example.ui.theme.DarkSignalGreen
import com.example.ui.theme.DarkSignalRed
import com.example.ui.theme.DarkSteel300
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.rememberDecodedBase64Bytes
import kotlinx.coroutines.launch
import java.text.DateFormat
import kotlin.math.abs

@Composable
fun InspectionPhotoGalleryDialog(
    findingsWithPhotos: List<InspectionFindings>,
    initialFindingId: String,
    onDismiss: () -> Unit,
) {
    if (findingsWithPhotos.isEmpty()) return

    val initialPage = remember(findingsWithPhotos, initialFindingId) {
        findingsWithPhotos.indexOfFirst { it.id == initialFindingId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { findingsWithPhotos.size },
    )
    val scope = rememberCoroutineScope()

    var currentZoom by remember { mutableFloatStateOf(1f) }
    var currentOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(pagerState.currentPage) {
        currentZoom = 1f
        currentOffset = Offset.Zero
    }

    val activeFinding = findingsWithPhotos.getOrNull(pagerState.currentPage) ?: findingsWithPhotos.first()
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    val timeText = remember(activeFinding.timestamp) {
        activeFinding.timestamp?.toDate()?.let { dateFormat.format(it) } ?: "Just now"
    }

    fun clampOffset(raw: Offset, scale: Float): Offset {
        if (scale <= 1.01f || viewportSize == IntSize.Zero) return Offset.Zero
        val maxX = ((viewportSize.width * (scale - 1f)) / 2f).coerceAtLeast(0f)
        val maxY = ((viewportSize.height * (scale - 1f)) / 2f).coerceAtLeast(0f)
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY),
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkNavy950)
                .testTag("findings_photo_gallery_dialog"),
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = currentZoom <= 1.05f,
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { viewportSize = it }
                    .testTag("findings_photo_gallery_pager"),
            ) { page ->
                val item = findingsWithPhotos[page]
                val photoBytes = rememberDecodedBase64Bytes(item.photoBase64)
                val isActivePage = page == pagerState.currentPage
                val appliedScale = if (isActivePage) currentZoom else 1f
                val appliedOffset = if (isActivePage) currentOffset else Offset.Zero

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(page) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (currentZoom > 1.25f) {
                                        currentZoom = 1f
                                        currentOffset = Offset.Zero
                                    } else {
                                        currentZoom = 2.5f
                                    }
                                },
                            )
                        }
                        .pointerInput(page) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    val activePointers = event.changes.count { it.pressed }
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    if (activePointers > 1 || currentZoom > 1.05f) {
                                        val nextZoom = (currentZoom * zoomChange).coerceIn(1f, 4f)
                                        val nextOffset = if (nextZoom > 1.05f) {
                                            clampOffset(currentOffset + panChange, nextZoom)
                                        } else {
                                            Offset.Zero
                                        }
                                        val changed = abs(nextZoom - currentZoom) > 0.001f || panChange != Offset.Zero
                                        currentZoom = nextZoom
                                        currentOffset = nextOffset
                                        if (changed && (activePointers > 1 || currentZoom > 1.05f)) {
                                            event.changes.forEach { change ->
                                                if (change.positionChanged()) change.consume()
                                            }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (photoBytes != null) {
                        AsyncImage(
                            model = photoBytes,
                            contentDescription = stringResource(R.string.cd_finding_photo),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = appliedScale
                                    scaleY = appliedScale
                                    translationX = appliedOffset.x
                                    translationY = appliedOffset.y
                                },
                        )
                    }
                }
            }

            // Top overlay bar with counter, zoom controls, and close button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(DarkNavy950.copy(alpha = 0.78f))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .background(DarkNavy900.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                        .testTag("gallery_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.gallery_close_cd),
                        tint = DarkPureWhite,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = DarkNavy900.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, DarkNavy700),
                    modifier = Modifier.testTag("gallery_photo_counter"),
                ) {
                    Text(
                        text = stringResource(
                            R.string.gallery_photo_counter,
                            pagerState.currentPage + 1,
                            findingsWithPhotos.size,
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = DarkAmber400,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = {
                            val next = (currentZoom - 0.75f).coerceIn(1f, 4f)
                            currentZoom = next
                            currentOffset = clampOffset(currentOffset, next)
                        },
                        enabled = currentZoom > 1.05f,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("gallery_zoom_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ZoomOut,
                            contentDescription = stringResource(R.string.gallery_zoom_out_cd),
                            tint = if (currentZoom > 1.05f) DarkPureWhite else DarkSteel300.copy(alpha = 0.4f),
                        )
                    }
                    IconButton(
                        onClick = {
                            if (currentZoom >= 3.5f) {
                                currentZoom = 1f
                                currentOffset = Offset.Zero
                            } else {
                                currentZoom = (currentZoom + 0.75f).coerceIn(1f, 4f)
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("gallery_zoom_in_button"),
                    ) {
                        Icon(
                            imageVector = if (currentZoom >= 3.5f) Icons.Filled.ZoomOutMap else Icons.Filled.ZoomIn,
                            contentDescription = stringResource(
                                if (currentZoom >= 3.5f) R.string.gallery_reset_zoom_cd else R.string.gallery_zoom_in_cd,
                            ),
                            tint = DarkPureWhite,
                        )
                    }
                }
            }

            // Bottom details & navigation bar
            Surface(
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                color = DarkNavy900.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, DarkNavy700),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = activeFinding.title.ifBlank { "Untitled Finding" },
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = DarkPureWhite,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gallery_finding_title"),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (activeFinding.pointDeduction > 0L) {
                                DarkSignalRed.copy(alpha = 0.18f)
                            } else {
                                DarkSignalGreen.copy(alpha = 0.18f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (activeFinding.pointDeduction > 0L) {
                                    DarkSignalRed.copy(alpha = 0.5f)
                                } else {
                                    DarkSignalGreen.copy(alpha = 0.5f)
                                },
                            ),
                        ) {
                            Text(
                                text = "-${activeFinding.pointDeduction} PV",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeFinding.pointDeduction > 0L) {
                                        DarkSignalRed
                                    } else {
                                        DarkSignalGreen
                                    },
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (activeFinding.category.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = DarkNavy800,
                                border = BorderStroke(1.dp, DarkNavy700),
                            ) {
                                Text(
                                    text = activeFinding.category,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = DarkAmber400,
                                        fontSize = 10.sp,
                                    ),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = DarkSteel300,
                            ),
                        )
                    }

                    if (activeFinding.description.isNotBlank()) {
                        Text(
                            text = activeFinding.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkPaperWhite.copy(alpha = 0.9f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 88.dp)
                                .verticalScroll(rememberScrollState()),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.gallery_tap_zoom_hint),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = DarkSteel300,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )

                        if (findingsWithPhotos.size > 1) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                IconButton(
                                    onClick = {
                                        val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                        scope.launch { pagerState.animateScrollToPage(prev) }
                                    },
                                    enabled = pagerState.currentPage > 0,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("gallery_prev_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = stringResource(R.string.gallery_prev_photo_cd),
                                        tint = if (pagerState.currentPage > 0) DarkPureWhite else DarkSteel300.copy(alpha = 0.35f),
                                    )
                                }

                                val maxDots = findingsWithPhotos.size.coerceAtMost(6)
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    repeat(maxDots) { idx ->
                                        val activeDot = if (findingsWithPhotos.size <= 6) {
                                            idx == pagerState.currentPage
                                        } else {
                                            idx == (pagerState.currentPage * (maxDots - 1) / (findingsWithPhotos.size - 1))
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(if (activeDot) 8.dp else 6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (activeDot) DarkAmber500 else Color.White.copy(alpha = 0.35f),
                                                ),
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        val next = (pagerState.currentPage + 1)
                                            .coerceAtMost(findingsWithPhotos.lastIndex)
                                        scope.launch { pagerState.animateScrollToPage(next) }
                                    },
                                    enabled = pagerState.currentPage < findingsWithPhotos.lastIndex,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("gallery_next_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = stringResource(R.string.gallery_next_photo_cd),
                                        tint = if (pagerState.currentPage < findingsWithPhotos.lastIndex) {
                                            DarkPureWhite
                                        } else {
                                            DarkSteel300.copy(alpha = 0.35f)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
