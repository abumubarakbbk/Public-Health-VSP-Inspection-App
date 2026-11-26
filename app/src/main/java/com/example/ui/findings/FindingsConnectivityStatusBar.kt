package com.example.ui.findings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.punchlist.SyncStatusUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.DateFormat
import java.util.Date

@Composable
fun FindingsConnectivityStatusBar(
    syncStatus: SyncStatusUiState,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isOnline = syncStatus.isOnline
    val pendingCount = syncStatus.pendingInspectionFindingIds.size
    val isSyncingPending = isOnline && pendingCount > 0

    val targetIndicatorColor = if (isOnline) colorScheme.tertiary else colorScheme.error
    val targetBackgroundColor = if (isOnline) {
        colorScheme.tertiary.copy(alpha = 0.08f)
    } else {
        colorScheme.error.copy(alpha = 0.10f)
    }

    val indicatorColor by animateColorAsState(
        targetValue = targetIndicatorColor,
        animationSpec = tween(durationMillis = 250),
        label = "connectivity_indicator_color",
    )
    val backgroundColor by animateColorAsState(
        targetValue = targetBackgroundColor,
        animationSpec = tween(durationMillis = 250),
        label = "connectivity_background_color",
    )

    val syncTimeFormat = remember {
        DateFormat.getTimeInstance(DateFormat.SHORT)
    }
    val lastSyncedLabel = remember(syncStatus.lastInspectionSyncedAtMillis) {
        syncStatus.lastInspectionSyncedAtMillis?.let { syncTimeFormat.format(Date(it)) }
    }

    val connectivityText = stringResource(
        if (isOnline) R.string.findings_status_online else R.string.findings_status_offline,
    )
    val subStatusText = when {
        isSyncingPending -> stringResource(R.string.findings_status_syncing_short, pendingCount)
        !isOnline && pendingCount > 0 -> stringResource(R.string.findings_status_pending_short, pendingCount)
        else -> null
    }
    val syncDetailText = when {
        lastSyncedLabel != null -> stringResource(R.string.findings_status_synced_short, lastSyncedLabel)
        isOnline -> stringResource(R.string.findings_status_live_sync)
        else -> stringResource(R.string.findings_status_cached)
    }
    val barAccessibilityDesc = stringResource(
        R.string.findings_status_bar_cd,
        connectivityText,
        syncDetailText,
    )

    Surface(
        color = backgroundColor,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = barAccessibilityDesc
            }
            .testTag("findings_connectivity_status_bar"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(indicatorColor.copy(alpha = 0.22f))
                                .testTag("findings_connectivity_status_indicator"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(indicatorColor),
                            )
                        }

                        Icon(
                            imageVector = if (isOnline) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                            contentDescription = null,
                            tint = indicatorColor,
                            modifier = Modifier.size(15.dp),
                        )

                        Text(
                            text = connectivityText,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = indicatorColor,
                            ),
                            maxLines = 1,
                            modifier = Modifier.testTag("findings_connectivity_status_text"),
                        )

                        if (subStatusText != null) {
                            Text(
                                text = "· $subStatusText",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = colorScheme.onSurfaceVariant,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (isSyncingPending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.8.dp,
                                color = colorScheme.primary,
                            )
                        } else {
                            Icon(
                                imageVector = if (isOnline) {
                                    Icons.Filled.CloudDone
                                } else {
                                    Icons.Filled.CloudOff
                                },
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }

                        Text(
                            text = syncDetailText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = colorScheme.onSurfaceVariant,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("findings_realtime_sync_timestamp"),
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = indicatorColor.copy(alpha = 0.24f),
            )
        }
    }
}
