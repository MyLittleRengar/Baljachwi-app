package com.project.baljachwi.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.ActivityType
import com.project.baljachwi.data.AppSettings
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.DayValue
import com.project.baljachwi.data.HomeCalc
import com.project.baljachwi.data.HomeSummary
import com.project.baljachwi.data.Simplifier
import com.project.baljachwi.data.StatsBackfill
import com.project.baljachwi.data.TrackPoint
import com.project.baljachwi.data.Trip
import com.project.baljachwi.ui.theme.RecordingRed
import com.project.baljachwi.ui.theme.activityColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    onGoRecord: () -> Unit,
    onOpenList: () -> Unit,
    onOpenTrip: (String) -> Unit
) {
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }
    val trips by remember { db.tripDao().observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val active by remember { db.tripDao().observeActiveTrip() }
        .collectAsStateWithLifecycle(initialValue = null)

    // 통계가 아직 계산되지 않은 기록을 계산
    LaunchedEffect(Unit) { StatsBackfill.run(db) }

    val summary = remember(trips) { HomeCalc.compute(trips) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { HomeHeader(active, onGoRecord) }
        if (summary.totalCount == 0) {
            item { EmptyCard(onGoRecord) }
        } else {
            item { WeekCard(summary) }
            if (summary.recent.isNotEmpty()) {
                item { RecentSection(summary.recent, onOpenTrip, onOpenList) }
            }
            item { HeatmapCard(summary) }
            item { DonutCard(summary) }
            item { RecordsCard(summary, onOpenTrip) }
        }
    }
}

// ───────── 공통 ─────────

@Composable
private fun HomeCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

// ───────── 헤더 ─────────

@Composable
private fun HomeHeader(active: Trip?, onGoRecord: () -> Unit) {
    val today = remember { LocalDate.now() }
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                today.format(DateTimeFormatter.ofPattern("EEEE", Locale.KOREA)),
                style = MaterialTheme.typography.labelLarge,
                color = cs.onSurfaceVariant
            )
            Text(
                today.format(DateTimeFormatter.ofPattern("M월 d일", Locale.KOREA)),
                style = MaterialTheme.typography.headlineLarge
            )
        }
        if (active != null) {
            Surface(
                onClick = onGoRecord,
                shape = CircleShape,
                color = RecordingRed.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(RecordingRed))
                    Text("기록 중", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                }
            }
        } else {
            Button(onClick = onGoRecord, shape = CircleShape) { Text("기록 시작") }
        }
    }
}

@Composable
private fun EmptyCard(onGoRecord: () -> Unit) {
    HomeCard {
        Text("아직 완료된 기록이 없어요", style = MaterialTheme.typography.titleMedium)
        Text(
            "첫 기록을 마치면 이번 주 거리, 활동 달력, 유형별 비중이 여기에 모여요.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
        )
        Button(onClick = onGoRecord, shape = RoundedCornerShape(14.dp)) { Text("기록 시작") }
    }
}

// ───────── 이번 주 ─────────

@Composable
private fun WeekCard(s: HomeSummary) {
    val goalM = AppSettings.weeklyGoalKm * 1000.0
    val progress = (s.weekMeters / goalM).coerceIn(0.0, 1.0).toFloat()
    val [num, unit] = splitDistance(s.weekMeters)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    HomeCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("이번 주", style = MaterialTheme.typography.labelMedium, color = muted)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(num, style = MaterialTheme.typography.displayMedium)
                    Text(
                        unit,
                        style = MaterialTheme.typography.titleMedium,
                        color = muted,
                        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
                    )
                }
                Text(
                    "${s.weekCount}회 · 목표 ${AppSettings.weeklyGoalKm}km",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            }
            ProgressRing(progress, Modifier.size(84.dp))
        }
        Spacer(Modifier.height(18.dp))
        WeekBars(s.weekDays)
    }
}

@Composable
private fun ProgressRing(progress: Float, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val animated by animateFloatAsState(progress, tween(700), label = "weekProgress")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 9.dp.toPx()
            val inset = stroke / 2
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = cs.outlineVariant, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                topLeft = Offset(inset, inset), size = arc, style = Stroke(stroke)
            )
            if (animated > 0f) {
                drawArc(
                    color = cs.tertiary, startAngle = -90f, sweepAngle = 360f * animated, useCenter = false,
                    topLeft = Offset(inset, inset), size = arc, style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
        }
        Text("${(progress * 100).roundToInt()}%", style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun WeekBars(days: List<DayValue>) {
    val cs = MaterialTheme.colorScheme
    val today = remember { LocalDate.now() }
    val maxM = (days.maxOfOrNull { it.meters } ?: 0.0).coerceAtLeast(1.0)
    val labels = listOf("월", "화", "수", "목", "금", "토", "일")

    Row(Modifier.fillMaxWidth()) {
        days.forEachIndexed { i, d ->
            val isToday = d.date == today
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.height(64.dp), contentAlignment = Alignment.BottomCenter) {
                    val h = if (d.meters > 0) (64.dp * (d.meters / maxM).toFloat()).coerceAtLeast(6.dp) else 4.dp
                    Box(
                        Modifier
                            .width(18.dp)
                            .height(h)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    d.meters <= 0 -> cs.surfaceVariant
                                    isToday -> cs.tertiary
                                    else -> cs.tertiary.copy(alpha = 0.35f)
                                }
                            )
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    labels[i],
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isToday) cs.tertiary else cs.onSurfaceVariant,
                    fontWeight = if (isToday) FontWeight.Bold else null
                )
            }
        }
    }
}

// ───────── 최근 기록 ─────────

@Composable
private fun RecentSection(trips: List<Trip>, onOpen: (String) -> Unit, onOpenList: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("최근 기록", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onOpenList) { Text("전체 보기") }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(trips, key = { it.id }) { RecentCard(it, onOpen) }
        }
    }
}

@Composable
private fun RecentCard(trip: Trip, onOpen: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val color = activityColor(trip.activityType)
    val date = remember(trip.startedAt) {
        SimpleDateFormat("M월 d일", Locale.KOREA).format(Date(trip.startedAt))
    }
    Surface(
        onClick = { onOpen(trip.id) },
        shape = RoundedCornerShape(20.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier.width(156.dp)
    ) {
        Column(Modifier.padding(10.dp)) {
            RouteThumb(trip.id, color, Modifier.fillMaxWidth().height(100.dp))
            Spacer(Modifier.height(10.dp))
            Text(
                trip.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(6.dp))
                Text(
                    "${ActivityType.fromKey(trip.activityType).label} · $date",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                trip.distanceMeters?.let { formatDistance(it) } ?: "—",
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

/** 경로 모양만 보여주는 작은 그림 */
@Composable
private fun RouteThumb(tripId: String, color: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }
    val points by produceState<List<TrackPoint>?>(initialValue = null, tripId) {
        value = withContext(Dispatchers.Default) {
            val all = db.trackPointDao().getByTrip(tripId)
            val stride = max(1, all.size / 4000)
            Simplifier.simplify(all.filterIndexed { i, _ -> i % stride == 0 }, 12.0)
        }
    }
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        val p = points
        if (p != null && p.size >= 2) {
            Canvas(Modifier.fillMaxSize()) {
                drawRouteFit(p, color, strokePx = 3.dp.toPx(), padPx = 14.dp.toPx())
            }
        }
    }
}

// ───────── 활동 달력 ─────────

@Composable
private fun HeatmapCard(s: HomeSummary) {
    val cs = MaterialTheme.colorScheme
    val today = remember { LocalDate.now() }
    val start = remember {
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .minusWeeks((HomeCalc.HEAT_WEEKS - 1).toLong())
    }
    val maxM = s.heat.values.maxOrNull() ?: 0.0

    fun cellColor(date: LocalDate): Color {
        if (date.isAfter(today)) return Color.Transparent
        val v = s.heat[date] ?: 0.0
        if (v <= 0.0 || maxM <= 0.0) return cs.surfaceVariant
        val r = v / maxM
        val alpha = when {
            r <= 0.25 -> 0.3f
            r <= 0.5 -> 0.5f
            r <= 0.75 -> 0.75f
            else -> 1f
        }
        return cs.tertiary.copy(alpha = alpha)
    }

    HomeCard {
        Text("활동 달력", style = MaterialTheme.typography.titleMedium)
        Text(
            "최근 ${HomeCalc.HEAT_WEEKS}주 · 진할수록 많이 이동한 날",
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(HomeCalc.HEAT_WEEKS) { w ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(7) { d ->
                        val date = start.plusDays((w * 7 + d).toLong())
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(cellColor(date))
                        )
                    }
                }
            }
        }
    }
}

// ───────── 유형별 비중 ─────────

@Composable
private fun DonutCard(s: HomeSummary) {
    val cs = MaterialTheme.colorScheme
    HomeCard {
        Text("유형별 비중", style = MaterialTheme.typography.titleMedium)
        Text("최근 30일", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))

        if (s.shares30.isEmpty()) {
            Text("최근 30일 동안 기록이 없어요.", color = cs.onSurfaceVariant)
            return@HomeCard
        }
        val total = s.shares30.sumOf { it.meters }
        val [num, unit] = splitDistance(total)

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(128.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 18.dp.toPx()
                    val inset = stroke / 2
                    val arc = Size(size.width - stroke, size.height - stroke)
                    val gap = if (s.shares30.size > 1) 3f else 0f
                    var start = -90f
                    s.shares30.forEach { sh ->
                        val sweep = 360f * (sh.meters / total).toFloat()
                        drawArc(
                            color = activityColor(sh.type.key),
                            startAngle = start + gap / 2,
                            sweepAngle = (sweep - gap).coerceAtLeast(0.5f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arc,
                            style = Stroke(stroke)
                        )
                        start += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(num, style = MaterialTheme.typography.titleMedium)
                    Text(unit, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                s.shares30.forEach { sh ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(activityColor(sh.type.key)))
                        Spacer(Modifier.width(8.dp))
                        Text(sh.type.label, modifier = Modifier.weight(1f))
                        Text(
                            "${(sh.meters / total * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

// ───────── 기록 ─────────

@Composable
private fun RecordsCard(s: HomeSummary, onOpen: (String) -> Unit) {
    HomeCard {
        Text("기록", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile("누적 거리", formatDistance(s.totalMeters), Modifier.weight(1f))
            Tile("기록 횟수", "${s.totalCount}회", Modifier.weight(1f))
            Tile("이동 시간", formatElapsed(s.totalMovingMs), Modifier.weight(1f))
        }
        s.longestDistance?.let {
            Spacer(Modifier.height(8.dp))
            RecordRow("가장 멀리 간 기록", it.name, formatDistance(it.distanceMeters ?: 0.0)) { onOpen(it.id) }
        }
        s.longestTime?.let {
            Spacer(Modifier.height(8.dp))
            RecordRow(
                "가장 오래 걸린 기록", it.name,
                formatElapsed((it.endedAt ?: it.startedAt) - it.startedAt)
            ) { onOpen(it.id) }
        }
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(cs.surfaceVariant)
            .padding(12.dp)
    ) {
        Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
    }
}

@Composable
private fun RecordRow(label: String, name: String, value: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(value, style = MaterialTheme.typography.titleSmall)
            Text("  ›", color = cs.onSurfaceVariant)
        }
    }
}