package com.example.ui.components

import android.view.MotionEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.ScoreCard
import com.example.model.Reading
import com.example.model.Severity
import com.example.model.Status
import com.example.ui.theme.AvailableBlue
import com.example.ui.theme.CritRed
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoodGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RestrictedOrange
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.UnknownSlate
import com.example.ui.theme.WarnAmber

fun severityColor(s: Severity): Color = when (s) {
    Severity.GOOD -> GoodGreen
    Severity.WARNING -> WarnAmber
    Severity.CRITICAL -> CritRed
    Severity.UNKNOWN -> UnknownSlate
}

fun statusColor(s: Status): Color = when (s) {
    Status.AVAILABLE -> AvailableBlue
    Status.MEASURED -> CyberMint
    Status.ESTIMATED -> WarnAmber
    Status.NOT_AVAILABLE -> UnknownSlate
    Status.RESTRICTED -> RestrictedOrange
    Status.NOT_SUPPORTED -> UnknownSlate
}

@Composable
fun HeroHudBanner(
    deviceTitle: String,
    readinessScore: Int?,
    readinessStatus: Status?,
    isBusy: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = SurfaceGraphite),
        border = BorderStroke(1.dp, CyberMint.copy(alpha = 0.25f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_hud_1797402270836),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xEC0A0E14),
                                Color(0xCC0A0E14),
                                Color(0x440A0E14)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isBusy) WarnAmber else CyberMint)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isBusy) "TELEMETRY ACTIVE" else "READY • ZERO-PERMISSION",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isBusy) WarnAmber else CyberMint
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    if (readinessScore != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
                            border = BorderStroke(
                                1.dp,
                                severityColor(
                                    when {
                                        readinessScore >= 70 -> Severity.GOOD
                                        readinessScore >= 45 -> Severity.WARNING
                                        else -> Severity.CRITICAL
                                    }
                                ).copy(alpha = 0.55f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$readinessScore",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = CyberMint
                                )
                                Text(
                                    text = "READINESS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Column {
                    Text(
                        text = deviceTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (readinessStatus != null) {
                        Text(
                            text = "● ${readinessStatus.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor(readinessStatus)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TelemetryCard(
    title: String,
    icon: ImageVector? = null,
    accentColor: Color = CyberMint,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = SurfaceGraphite),
        border = BorderStroke(1.dp, OutlineSubtle)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 10.dp)
            ) {
                if (icon != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.14f),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = accentColor
                )
            }
            content()
        }
    }
}

@Composable
fun TelemetryRow(
    label: String,
    value: String,
    status: Status? = null,
    severity: Severity? = null,
    note: String? = null,
    bigValue: Boolean = false
) {
    val valColor = severity?.let { severityColor(it) } ?: MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = if (bigValue) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Column(
            modifier = Modifier.weight(1.35f),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = value,
                style = if (bigValue) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.bodyMedium,
                fontFamily = if (bigValue) JetBrainsMonoFontFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                fontWeight = FontWeight.SemiBold,
                color = valColor,
                textAlign = TextAlign.End
            )
            if (status != null) {
                Text(
                    text = "● ${status.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor(status),
                    textAlign = TextAlign.End
                )
            }
            if (!note.isNullOrBlank()) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

@Composable
fun <T> ReadingRow(
    label: String,
    reading: Reading<T>,
    severity: Severity? = null,
    format: (T) -> String = { it.toString() }
) {
    val v = reading.value
    if (v != null) {
        TelemetryRow(label, format(v), reading.status, severity, reading.note)
    } else {
        TelemetryRow(label, "Not available", reading.status, Severity.UNKNOWN, reading.note)
    }
}

@Composable
fun ScoreBarRow(card: ScoreCard) {
    val barColor by animateColorAsState(
        targetValue = severityColor(card.severity),
        label = "scoreColor"
    )
    val progress by animateFloatAsState(
        targetValue = ((card.score ?: 0) / 100f).coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "scoreProgress"
    )
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (card.score != null) "${card.score}/100" else "N/A",
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = barColor
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = barColor,
            trackColor = SurfaceElevated
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "● ${card.status.label} — ${card.basis}",
            style = MaterialTheme.typography.labelSmall,
            color = statusColor(card.status)
        )
    }
}

@Composable
fun FrameProbeBanner(
    isActive: Boolean,
    onFinished: (List<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isActive) return
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isActive) {
        val stamps = mutableListOf<Long>()
        val durationNs = 3_000_000_000L
        var startNs = 0L
        while (true) {
            val done = withFrameNanos { frameTime ->
                if (startNs == 0L) startNs = frameTime
                stamps.add(frameTime)
                val elapsed = frameTime - startNs
                progress = (elapsed.toFloat() / durationNs.toFloat()).coerceIn(0f, 1f)
                elapsed >= durationNs
            }
            if (done) break
        }
        onFinished(stamps)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("frame_probe_banner"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ফ্রেম স্থিরতা টেস্ট চলছে (৩ সেকেন্ড)…",
                    style = MaterialTheme.typography.titleSmall,
                    color = ElectricCyan
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF0B1117))
            ) {
                val sweep = (progress * 4f) % 2f
                val norm = if (sweep <= 1f) sweep else 2f - sweep
                val barW = size.width * 0.22f
                val x = (size.width - barW) * norm
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(CyberMint, ElectricCyan)),
                    topLeft = Offset(x, 4f),
                    size = androidx.compose.ui.geometry.Size(barW, size.height - 8f)
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TouchProbePad(
    statusText: String,
    onSamplesCollected: (List<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
    val timestamps = remember { mutableStateListOf<Long>() }
    val trailPoints = remember { mutableStateListOf<Offset>() }
    var isTouching by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF15202B), Color(0xFF0E161F))
                    )
                )
                .border(
                    width = 1.dp,
                    color = if (isTouching) CyberMint else OutlineSubtle,
                    shape = RoundedCornerShape(14.dp)
                )
                .testTag("touch_probe_pad")
                .pointerInteropFilter { event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            isTouching = true
                            timestamps.clear()
                            trailPoints.clear()
                            timestamps.add(event.eventTime)
                            trailPoints.add(Offset(event.x, event.y))
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            for (i in 0 until event.historySize) {
                                timestamps.add(event.getHistoricalEventTime(i))
                                trailPoints.add(Offset(event.getHistoricalX(i), event.getHistoricalY(i)))
                            }
                            timestamps.add(event.eventTime)
                            trailPoints.add(Offset(event.x, event.y))
                            if (trailPoints.size > 120) {
                                trailPoints.removeRange(0, trailPoints.size - 120)
                            }
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            isTouching = false
                            if (timestamps.isNotEmpty()) {
                                onSamplesCollected(timestamps.toList())
                            }
                            true
                        }
                        else -> false
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 28.dp.toPx()
                var x = step
                while (x < size.width) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.04f),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1f
                    )
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.04f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                    y += step
                }

                if (trailPoints.size > 1) {
                    val path = Path().apply {
                        moveTo(trailPoints.first().x, trailPoints.first().y)
                        for (i in 1 until trailPoints.size) {
                            lineTo(trailPoints[i].x, trailPoints[i].y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = CyberMint,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val last = trailPoints.last()
                    drawCircle(
                        color = ElectricCyan.copy(alpha = 0.35f),
                        radius = 16.dp.toPx(),
                        center = last
                    )
                    drawCircle(
                        color = CyberMint,
                        radius = 6.dp.toPx(),
                        center = last
                    )
                }
            }
            if (!isTouching && trailPoints.isEmpty()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = CyberMint.copy(alpha = 0.8f),
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "এখানে আঙুল দ্রুত ও লম্বা করে ঘষো",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodySmall,
            color = CyberMint,
            modifier = Modifier.testTag("touch_probe_result")
        )
    }
}
