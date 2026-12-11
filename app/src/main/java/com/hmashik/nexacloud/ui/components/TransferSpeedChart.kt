package com.hmashik.nexacloud.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hmashik.nexacloud.ui.theme.NexaSuccess
import com.hmashik.nexacloud.utils.FileUtils
import kotlin.math.roundToInt

data class ThroughputSample(
    val timestampMs: Long,
    val uploadBytesPerSec: Long,
    val downloadBytesPerSec: Long
)

class SpeedHistoryTracker(
    private val maxSamples: Int = 30
) {
    private val ring = ArrayDeque<ThroughputSample>(maxSamples)

    @Synchronized
    fun append(sample: ThroughputSample): List<ThroughputSample> {
        if (maxSamples <= 0) return emptyList()
        if (ring.size >= maxSamples) {
            ring.removeFirst()
        }
        ring.addLast(sample)
        return ring.toList()
    }

    @Synchronized
    fun samples(): List<ThroughputSample> = ring.toList()

    @Synchronized
    fun peakUploadBps(): Long = ring.maxOfOrNull { it.uploadBytesPerSec } ?: 0L

    @Synchronized
    fun peakDownloadBps(): Long = ring.maxOfOrNull { it.downloadBytesPerSec } ?: 0L

    @Synchronized
    fun avgUploadBps(): Long {
        if (ring.isEmpty()) return 0L
        return ring.sumOf { it.uploadBytesPerSec } / ring.size
    }

    @Synchronized
    fun avgDownloadBps(): Long {
        if (ring.isEmpty()) return 0L
        return ring.sumOf { it.downloadBytesPerSec } / ring.size
    }

    companion object {
        private val NICE_CEILINGS_BPS = longArrayOf(
            10L * 1024L,
            25L * 1024L,
            50L * 1024L,
            100L * 1024L,
            250L * 1024L,
            500L * 1024L,
            1L * 1024L * 1024L,
            2L * 1024L * 1024L,
            5L * 1024L * 1024L,
            10L * 1024L * 1024L,
            25L * 1024L * 1024L,
            50L * 1024L * 1024L,
            100L * 1024L * 1024L,
            250L * 1024L * 1024L,
            500L * 1024L * 1024L
        )

        fun computeNiceAxisCeiling(maxBps: Long): Long {
            if (maxBps <= 0L) return 100L * 1024L
            for (step in NICE_CEILINGS_BPS) {
                if (maxBps <= step) return step
            }
            val unit = 250L * 1024L * 1024L
            return ((maxBps + unit - 1L) / unit) * unit
        }
    }
}

@Composable
fun TransferSpeedChartCard(
    samples: List<ThroughputSample>,
    currentUploadBps: Long,
    currentDownloadBps: Long,
    modifier: Modifier = Modifier
) {
    val uploadColor = MaterialTheme.colorScheme.primary
    val downloadColor = NexaSuccess
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val crosshairColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)

    // Pad to 30 slots so the timeline always sweeps smoothly from -30s to Now
    val normalizedSamples = remember(samples) {
        val targetCount = 30
        if (samples.size >= targetCount) {
            samples.takeLast(targetCount)
        } else {
            val missing = targetCount - samples.size
            val baseTs = samples.firstOrNull()?.timestampMs ?: System.currentTimeMillis()
            List(missing) { idx ->
                ThroughputSample(
                    timestampMs = baseTs - ((missing - idx) * 1000L),
                    uploadBytesPerSec = 0L,
                    downloadBytesPerSec = 0L
                )
            } + samples
        }
    }

    val peakUpload = remember(normalizedSamples) { normalizedSamples.maxOfOrNull { it.uploadBytesPerSec } ?: 0L }
    val peakDownload = remember(normalizedSamples) { normalizedSamples.maxOfOrNull { it.downloadBytesPerSec } ?: 0L }
    val rawMax = maxOf(peakUpload, peakDownload, currentUploadBps, currentDownloadBps)
    val yCeiling = remember(rawMax) { SpeedHistoryTracker.computeNiceAxisCeiling(rawMax) }
    val hasAnyTraffic = rawMax > 0L

    var inspectedIndex by remember { mutableStateOf<Int?>(null) }
    val inspectedSample = inspectedIndex?.let { idx -> normalizedSamples.getOrNull(idx) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (hasAnyTraffic) uploadColor.copy(alpha = 0.28f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        ),
        shadowElevation = if (hasAnyTraffic) 3.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("transfer_speed_chart_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(uploadColor.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ShowChart,
                            contentDescription = "Throughput speed graph",
                            tint = uploadColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Real-Time Throughput",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (hasAnyTraffic) "Live 30s upload & download speed" else "Idle • Waiting for active transfers",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SpeedLegendPill(
                        prefix = "↑",
                        speedText = FileUtils.formatSpeed(currentUploadBps),
                        color = uploadColor
                    )
                    SpeedLegendPill(
                        prefix = "↓",
                        speedText = FileUtils.formatSpeed(currentDownloadBps),
                        color = downloadColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Interactive tooltip overlay if user drags/taps on the chart
            AnimatedVisibility(
                visible = inspectedSample != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                inspectedSample?.let { sample ->
                    val secondsAgo = (normalizedSamples.lastIndex - (inspectedIndex ?: normalizedSamples.lastIndex))
                        .coerceAtLeast(0)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .testTag("transfer_speed_chart_tooltip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (secondsAgo == 0) "Now" else "-${secondsAgo}s",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Upload ${FileUtils.formatSpeed(sample.uploadBytesPerSec)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = uploadColor
                            )
                            Text(
                                text = "Download ${FileUtils.formatSpeed(sample.downloadBytesPerSec)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = downloadColor
                            )
                        }
                    }
                }
            }

            // Main chart area with Y-axis scale labels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .width(64.dp)
                        .fillMaxHeight()
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = FileUtils.formatSpeed(yCeiling),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = FileUtils.formatSpeed(yCeiling / 2L),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "0 B/s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(normalizedSamples) {
                                detectTapGestures(
                                    onTap = { offset ->
                                        val ratio = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                        val idx = (ratio * (normalizedSamples.size - 1)).roundToInt()
                                            .coerceIn(0, normalizedSamples.lastIndex)
                                        inspectedIndex = if (inspectedIndex == idx) null else idx
                                    }
                                )
                            }
                            .pointerInput(normalizedSamples) {
                                detectHorizontalDragGestures(
                                    onDragEnd = { inspectedIndex = null },
                                    onDragCancel = { inspectedIndex = null },
                                    onHorizontalDrag = { change, _ ->
                                        val ratio = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                        inspectedIndex = (ratio * (normalizedSamples.size - 1)).roundToInt()
                                            .coerceIn(0, normalizedSamples.lastIndex)
                                    }
                                )
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        val topPad = 8.dp.toPx()
                        val bottomPad = 6.dp.toPx()
                        val plotH = (h - topPad - bottomPad).coerceAtLeast(1f)
                        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)

                        // Cartesian horizontal dashed gridlines (top, mid, baseline)
                        for (row in 0..2) {
                            val y = topPad + plotH * (row / 2f)
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = if (row < 2) dash else null
                            )
                        }

                        val count = normalizedSamples.size
                        if (count < 2) return@Canvas
                        val stepX = w / (count - 1).toFloat()
                        val ceilingFloat = yCeiling.toFloat().coerceAtLeast(1f)

                        val uploadPoints = normalizedSamples.mapIndexed { idx, s ->
                            val ratio = (s.uploadBytesPerSec.toFloat() / ceilingFloat).coerceIn(0f, 1f)
                            Offset(idx * stepX, topPad + plotH * (1f - ratio))
                        }
                        val downloadPoints = normalizedSamples.mapIndexed { idx, s ->
                            val ratio = (s.downloadBytesPerSec.toFloat() / ceilingFloat).coerceIn(0f, 1f)
                            Offset(idx * stepX, topPad + plotH * (1f - ratio))
                        }

                        // Download series behind upload series
                        drawAreaAndSpline(
                            points = downloadPoints,
                            baselineY = topPad + plotH,
                            lineColor = downloadColor,
                            hasValues = peakDownload > 0L
                        )

                        // Upload series in foreground
                        drawAreaAndSpline(
                            points = uploadPoints,
                            baselineY = topPad + plotH,
                            lineColor = uploadColor,
                            hasValues = peakUpload > 0L
                        )

                        // Active endpoint indicators
                        if (currentDownloadBps > 0L) {
                            val last = downloadPoints.last()
                            drawCircle(color = downloadColor.copy(alpha = 0.28f), radius = 6.dp.toPx(), center = last)
                            drawCircle(color = downloadColor, radius = 3.2.dp.toPx(), center = last)
                        }
                        if (currentUploadBps > 0L) {
                            val last = uploadPoints.last()
                            drawCircle(color = uploadColor.copy(alpha = 0.28f), radius = 6.dp.toPx(), center = last)
                            drawCircle(color = uploadColor, radius = 3.2.dp.toPx(), center = last)
                        }

                        // Interactive crosshair cursor
                        inspectedIndex?.let { selIdx ->
                            val x = (selIdx * stepX).coerceIn(0f, w)
                            drawLine(
                                color = crosshairColor,
                                start = Offset(x, topPad),
                                end = Offset(x, topPad + plotH),
                                strokeWidth = 1.2.dp.toPx(),
                                pathEffect = dash
                            )
                            downloadPoints.getOrNull(selIdx)?.let { pt ->
                                drawCircle(color = downloadColor, radius = 4.dp.toPx(), center = pt)
                            }
                            uploadPoints.getOrNull(selIdx)?.let { pt ->
                                drawCircle(color = uploadColor, radius = 4.dp.toPx(), center = pt)
                            }
                        }
                    }

                    if (!hasAnyTraffic && inspectedSample == null) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "0 B/s • Graph activates during transfers",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // X-axis timeline labels aligned to chart area
            Row(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.width(64.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("-30s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("-15s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Now", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Legend + Peak footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartLegendDot(label = "Upload", color = uploadColor)
                    ChartLegendDot(label = "Download", color = downloadColor)
                }
                Text(
                    text = "Peak ↑ ${FileUtils.formatSpeed(peakUpload)} • ↓ ${FileUtils.formatSpeed(peakDownload)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAreaAndSpline(
    points: List<Offset>,
    baselineY: Float,
    lineColor: Color,
    hasValues: Boolean
) {
    if (points.size < 2) return
    val strokePath = Path().apply {
        moveTo(points.first().x, points.first().y)
        for (i in 0 until points.lastIndex) {
            val p0 = points[i]
            val p1 = points[i + 1]
            val midX = (p0.x + p1.x) / 2f
            cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
        }
    }
    if (hasValues) {
        val fillPath = Path().apply {
            addPath(strokePath)
            lineTo(points.last().x, baselineY)
            lineTo(points.first().x, baselineY)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    lineColor.copy(alpha = 0.28f),
                    lineColor.copy(alpha = 0.02f)
                ),
                startY = 0f,
                endY = baselineY
            )
        )
    }
    drawPath(
        path = strokePath,
        color = if (hasValues) lineColor else lineColor.copy(alpha = 0.35f),
        style = Stroke(
            width = if (hasValues) 2.2.dp.toPx() else 1.2.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

@Composable
private fun SpeedLegendPill(
    prefix: String,
    speedText: String,
    color: Color
) {
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.12f)
    ) {
        Text(
            text = "$prefix $speedText",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ChartLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
    }
}
