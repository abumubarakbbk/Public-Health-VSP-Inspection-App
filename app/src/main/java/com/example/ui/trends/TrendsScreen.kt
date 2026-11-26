package com.example.ui.trends

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTapGestures
import com.example.R
import com.example.model.Finding
import com.example.model.InspectionFindings
import com.example.model.UiState
import com.example.ui.punchlist.EmptyFindingsCard
import com.example.ui.punchlist.SectionLabel
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

private enum class TrendDataSource {
    ALL,
    USPH_LOG,
    FINDINGS,
}

private enum class TrendSeriesMode {
    DAILY,
    CUMULATIVE,
}

private data class TrendObservation(
    val timestampMillis: Long,
    val category: String,
    val points: Int,
)

private data class DailyPointSummary(
    val dayMillis: Long,
    val label: String,
    val dailyPoints: Int,
    val cumulativePoints: Int,
    val count: Int,
)

private data class CategoryTrendSummary(
    val category: String,
    val count: Int,
    val totalPoints: Int,
)

@Composable
fun TrendsScreen(
    findingsState: UiState<List<Finding>>,
    inspectionFindingsState: UiState<List<InspectionFindings>>,
    onLogFindingClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var source by rememberSaveable { mutableStateOf(TrendDataSource.ALL) }
    var seriesMode by rememberSaveable { mutableStateOf(TrendSeriesMode.DAILY) }

    val usphFindings = remember(findingsState) {
        (findingsState as? UiState.Success)?.data ?: emptyList()
    }
    val inspectionFindings = remember(inspectionFindingsState) {
        (inspectionFindingsState as? UiState.Success)?.data ?: emptyList()
    }

    val isLoading = findingsState is UiState.Loading && inspectionFindingsState is UiState.Loading
    val errorMessage = (findingsState as? UiState.Error)?.message
        ?: (inspectionFindingsState as? UiState.Error)?.message

    val observations = remember(source, usphFindings, inspectionFindings) {
        buildList {
            if (source == TrendDataSource.ALL || source == TrendDataSource.USPH_LOG) {
                usphFindings.forEach { finding ->
                    val pts = if (finding.pointDeducted) finding.pointValue.toInt() else 0
                    val ts = finding.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    add(
                        TrendObservation(
                            timestampMillis = ts,
                            category = finding.refDescription.ifBlank { "REF ${finding.refNumber}" },
                            points = pts,
                        )
                    )
                }
            }
            if (source == TrendDataSource.ALL || source == TrendDataSource.FINDINGS) {
                inspectionFindings.forEach { item ->
                    val ts = item.timestamp?.toDate()?.time ?: System.currentTimeMillis()
                    add(
                        TrendObservation(
                            timestampMillis = ts,
                            category = item.category.ifBlank { "General Sanitation" },
                            points = item.pointDeduction.toInt(),
                        )
                    )
                }
            }
        }
    }

    val dailySeries = remember(observations) {
        if (observations.isEmpty()) {
            emptyList()
        } else {
            val dateFormatter = SimpleDateFormat("MMM d", Locale.US)
            val grouped = observations.groupBy { truncateToDayMillis(it.timestampMillis) }
            var runningTotal = 0
            grouped.keys.sorted().map { dayMillis ->
                val dayItems = grouped[dayMillis].orEmpty()
                val dailySum = dayItems.sumOf { it.points }
                runningTotal += dailySum
                DailyPointSummary(
                    dayMillis = dayMillis,
                    label = dateFormatter.format(Date(dayMillis)),
                    dailyPoints = dailySum,
                    cumulativePoints = runningTotal,
                    count = dayItems.size,
                )
            }
        }
    }

    val recurringCategories = remember(observations) {
        observations
            .groupBy { it.category }
            .map { (category, list) ->
                CategoryTrendSummary(
                    category = category,
                    count = list.size,
                    totalPoints = list.sumOf { it.points },
                )
            }
            .sortedWith(
                compareByDescending<CategoryTrendSummary> { it.totalPoints }
                    .thenByDescending { it.count }
            )
    }

    val totalDeducted = remember(observations) { observations.sumOf { it.points } }
    val avgPerDay = remember(dailySeries, totalDeducted) {
        if (dailySeries.isEmpty()) 0.0 else totalDeducted.toDouble() / dailySeries.size.toDouble()
    }
    val peakDay = remember(dailySeries) { dailySeries.maxByOrNull { it.dailyPoints } }
    val topCategory = remember(recurringCategories) { recurringCategories.firstOrNull() }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("trends_lazy_column"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "trends_header") {
                SectionLabel(text = stringResource(R.string.trends_section_overview))
            }

            item(key = "trends_source_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TrendFilterChip(
                        label = stringResource(R.string.trends_source_all),
                        selected = source == TrendDataSource.ALL,
                        onClick = { source = TrendDataSource.ALL },
                        testTag = "trends_source_all_chip",
                    )
                    TrendFilterChip(
                        label = stringResource(R.string.trends_source_usph),
                        selected = source == TrendDataSource.USPH_LOG,
                        onClick = { source = TrendDataSource.USPH_LOG },
                        testTag = "trends_source_usph_chip",
                    )
                    TrendFilterChip(
                        label = stringResource(R.string.trends_source_findings),
                        selected = source == TrendDataSource.FINDINGS,
                        onClick = { source = TrendDataSource.FINDINGS },
                        testTag = "trends_source_findings_chip",
                    )
                }
            }

            when {
                isLoading -> {
                    item(key = "trends_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                errorMessage != null && observations.isEmpty() -> {
                    item(key = "trends_error") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
                observations.isEmpty() -> {
                    item(key = "trends_empty") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            EmptyFindingsCard(stringResource(R.string.trends_empty))
                            Button(
                                onClick = onLogFindingClick,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("trends_empty_cta"),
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
                }
                else -> {
                    item(key = "trends_kpi_row_1") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TrendKpiCard(
                                label = stringResource(R.string.trends_kpi_total),
                                value = "-$totalDeducted PV",
                                subtitle = "${observations.size} logged entries",
                                valueColor = if (totalDeducted > 0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.tertiary
                                },
                                modifier = Modifier.weight(1f),
                            )
                            TrendKpiCard(
                                label = stringResource(R.string.trends_kpi_avg),
                                value = String.format(Locale.US, "%.1f PV", avgPerDay),
                                subtitle = "across ${dailySeries.size} day(s)",
                                valueColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    item(key = "trends_kpi_row_2") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TrendKpiCard(
                                label = stringResource(R.string.trends_kpi_peak),
                                value = peakDay?.let { "-${it.dailyPoints} PV" } ?: "0 PV",
                                subtitle = peakDay?.label ?: "—",
                                valueColor = if ((peakDay?.dailyPoints ?: 0) > 0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f),
                            )
                            TrendKpiCard(
                                label = stringResource(R.string.trends_kpi_hotspot),
                                value = topCategory?.let { "${it.count}x" } ?: "—",
                                subtitle = topCategory?.category ?: "None",
                                valueColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    item(key = "trends_chart_card") {
                        DeductionTrendChartCard(
                            dailySeries = dailySeries,
                            seriesMode = seriesMode,
                            onSeriesModeChange = { seriesMode = it },
                        )
                    }

                    item(key = "trends_recurring_header") {
                        Spacer(modifier = Modifier.height(4.dp))
                        SectionLabel(text = stringResource(R.string.trends_recurring_section))
                    }

                    val maxCategoryPoints = recurringCategories.maxOfOrNull { it.totalPoints }?.coerceAtLeast(1) ?: 1
                    items(recurringCategories, key = { it.category }) { categorySummary ->
                        RecurringCategoryCard(
                            summary = categorySummary,
                            maxPoints = maxCategoryPoints,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeductionTrendChartCard(
    dailySeries: List<DailyPointSummary>,
    seriesMode: TrendSeriesMode,
    onSeriesModeChange: (TrendSeriesMode) -> Unit,
) {
    var selectedIndex by remember(dailySeries) {
        mutableIntStateOf((dailySeries.size - 1).coerceAtLeast(0))
    }
    val clampedIndex = selectedIndex.coerceIn(0, (dailySeries.size - 1).coerceAtLeast(0))
    val selectedDay = dailySeries.getOrNull(clampedIndex)

    val colorScheme = MaterialTheme.colorScheme
    val lineColor = if (seriesMode == TrendSeriesMode.DAILY) colorScheme.primary else colorScheme.error
    val axisLabelColor = colorScheme.outlineVariant
    val textMeasurer = rememberTextMeasurer()
    val axisLabelStyle = remember(axisLabelColor) {
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = axisLabelColor,
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trends_chart_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.trends_chart_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TrendFilterChip(
                    label = stringResource(R.string.trends_mode_daily),
                    selected = seriesMode == TrendSeriesMode.DAILY,
                    onClick = { onSeriesModeChange(TrendSeriesMode.DAILY) },
                    testTag = "trends_mode_daily_chip",
                )
                TrendFilterChip(
                    label = stringResource(R.string.trends_mode_cumulative),
                    selected = seriesMode == TrendSeriesMode.CUMULATIVE,
                    onClick = { onSeriesModeChange(TrendSeriesMode.CUMULATIVE) },
                    testTag = "trends_mode_cumulative_chip",
                )
            }

            if (selectedDay != null) {
                val activeValue = when (seriesMode) {
                    TrendSeriesMode.DAILY -> selectedDay.dailyPoints
                    TrendSeriesMode.CUMULATIVE -> selectedDay.cumulativePoints
                }
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${selectedDay.label}  ·  ${selectedDay.count} finding(s)",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                color = colorScheme.onSurfaceVariant,
                            ),
                        )
                        Text(
                            text = "-$activeValue PV",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = lineColor,
                            ),
                        )
                    }
                }
            }

            val values = remember(dailySeries, seriesMode) {
                dailySeries.map {
                    when (seriesMode) {
                        TrendSeriesMode.DAILY -> it.dailyPoints
                        TrendSeriesMode.CUMULATIVE -> it.cumulativePoints
                    }
                }
            }

            val maxY = remember(values) {
                val rawMax = values.maxOrNull() ?: 0
                if (rawMax <= 4) 5 else ceil(rawMax * 1.15f).toInt()
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(dailySeries) {
                            detectTapGestures { tapOffset ->
                                if (dailySeries.isNotEmpty()) {
                                    val padStart = 34.dp.toPx()
                                    val padEnd = 12.dp.toPx()
                                    val chartW = (size.width - padStart - padEnd).coerceAtLeast(1f)
                                    val points = dailySeries.indices.map { i ->
                                        if (dailySeries.size == 1) {
                                            padStart + chartW / 2f
                                        } else {
                                            padStart + (i.toFloat() / (dailySeries.size - 1)) * chartW
                                        }
                                    }
                                    val nearestIdx = points.indices.minByOrNull { idx ->
                                        abs(points[idx] - tapOffset.x)
                                    } ?: 0
                                    selectedIndex = nearestIdx
                                }
                            }
                        }
                        .testTag("trends_deduction_canvas"),
                ) {
                    val padStart = 34.dp.toPx()
                    val padEnd = 14.dp.toPx()
                    val padTop = 14.dp.toPx()
                    val padBottom = 26.dp.toPx()

                    val chartWidth = (size.width - padStart - padEnd).coerceAtLeast(1f)
                    val chartHeight = (size.height - padTop - padBottom).coerceAtLeast(1f)
                    val baselineY = padTop + chartHeight

                    // Horizontal grid lines + Y-axis labels
                    val gridSteps = 4
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    for (step in 0..gridSteps) {
                        val fraction = step.toFloat() / gridSteps.toFloat()
                        val y = baselineY - fraction * chartHeight
                        drawLine(
                            color = colorScheme.outline,
                            start = Offset(padStart, y),
                            end = Offset(padStart + chartWidth, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (step == 0) null else dashEffect,
                        )
                        val tickValue = ((maxY.toFloat() * fraction) + 0.5f).toInt()
                        val measured = textMeasurer.measure(tickValue.toString(), axisLabelStyle)
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(
                                x = (padStart - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                                y = y - measured.size.height / 2f,
                            ),
                        )
                    }

                    if (values.isNotEmpty()) {
                        val coordinates = values.mapIndexed { idx, value ->
                            val x = if (values.size == 1) {
                                padStart + chartWidth / 2f
                            } else {
                                padStart + (idx.toFloat() / (values.size - 1)) * chartWidth
                            }
                            val y = baselineY - (value.toFloat() / maxY.toFloat()) * chartHeight
                            Offset(x, y)
                        }

                        if (coordinates.size > 1) {
                            val linePath = Path().apply {
                                moveTo(coordinates.first().x, coordinates.first().y)
                                for (i in 1 until coordinates.size) {
                                    lineTo(coordinates[i].x, coordinates[i].y)
                                }
                            }
                            val areaPath = Path().apply {
                                addPath(linePath)
                                lineTo(coordinates.last().x, baselineY)
                                lineTo(coordinates.first().x, baselineY)
                                close()
                            }

                            drawPath(
                                path = areaPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        lineColor.copy(alpha = 0.30f),
                                        lineColor.copy(alpha = 0.02f),
                                    ),
                                    startY = padTop,
                                    endY = baselineY,
                                ),
                            )

                            drawPath(
                                path = linePath,
                                color = lineColor,
                                style = Stroke(
                                    width = 2.8.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }

                        // Highlight selected day guide line + data points
                        coordinates.getOrNull(clampedIndex)?.let { activePoint ->
                            drawLine(
                                color = lineColor.copy(alpha = 0.4f),
                                start = Offset(activePoint.x, padTop),
                                end = Offset(activePoint.x, baselineY),
                                strokeWidth = 1.2.dp.toPx(),
                                pathEffect = dashEffect,
                            )
                        }

                        coordinates.forEachIndexed { idx, point ->
                            val isSelected = idx == clampedIndex
                            if (isSelected) {
                                drawCircle(
                                    color = lineColor.copy(alpha = 0.25f),
                                    radius = 9.dp.toPx(),
                                    center = point,
                                )
                            }
                            drawCircle(
                                color = colorScheme.surface,
                                radius = if (isSelected) 5.5.dp.toPx() else 4.dp.toPx(),
                                center = point,
                            )
                            drawCircle(
                                color = lineColor,
                                radius = if (isSelected) 4.dp.toPx() else 2.8.dp.toPx(),
                                center = point,
                            )
                        }

                        // Bottom X-axis date labels (sampled cleanly to avoid overlap)
                        val maxLabels = 5
                        val step = ((dailySeries.size - 1).coerceAtLeast(1) / maxLabels) + 1
                        dailySeries.forEachIndexed { idx, summary ->
                            if (idx == 0 || idx == dailySeries.lastIndex || idx % step == 0) {
                                val measured = textMeasurer.measure(summary.label, axisLabelStyle)
                                val rawX = coordinates[idx].x - measured.size.width / 2f
                                val clampedX = rawX.coerceIn(
                                    padStart,
                                    (size.width - measured.size.width).coerceAtLeast(padStart),
                                )
                                drawText(
                                    textLayoutResult = measured,
                                    topLeft = Offset(clampedX, baselineY + 6.dp.toPx()),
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
private fun TrendKpiCard(
    label: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    letterSpacing = 0.7.sp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = valueColor,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RecurringCategoryCard(
    summary: CategoryTrendSummary,
    maxPoints: Int,
) {
    val progress = (summary.totalPoints.toFloat() / maxPoints.toFloat()).coerceIn(0.05f, 1f)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = summary.category,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${summary.count}x  ·  -${summary.totalPoints} PV",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (summary.totalPoints > 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        },
                    ),
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                color = if (summary.totalPoints > 0) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.tertiary
                },
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
        }
    }
}

@Composable
private fun TrendFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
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
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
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

private fun truncateToDayMillis(millis: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}
