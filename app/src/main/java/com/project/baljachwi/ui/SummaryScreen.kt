package com.project.baljachwi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.StatsBackfill
import com.project.baljachwi.data.Summary
import com.project.baljachwi.data.SummaryCalc
import com.project.baljachwi.data.SummaryMode
import java.time.LocalDate
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.OutlinedButton

@Composable
fun SummaryScreen(onOpenYearEnd: (Int) -> Unit = {}) {
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }
    val trips by remember { db.tripDao().observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    LaunchedEffect(Unit) { StatsBackfill.run(db) }

    var mode by rememberSaveable { mutableStateOf(SummaryMode.MONTH) }
    var anchor by rememberSaveable { mutableStateOf(LocalDate.now()) }
    val summary = remember(trips, mode, anchor) { SummaryCalc.compute(trips, mode, anchor) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == SummaryMode.MONTH,
                onClick = { mode = SummaryMode.MONTH },
                label = { Text("월간") }
            )
            FilterChip(
                selected = mode == SummaryMode.YEAR,
                onClick = { mode = SummaryMode.YEAR },
                label = { Text("연간") }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = {
                anchor = if (mode == SummaryMode.MONTH) anchor.minusMonths(1) else anchor.minusYears(1)
            }) { Text("‹") }
            Text(
                if (mode == SummaryMode.MONTH) "${anchor.year}년 ${anchor.monthValue}월" else "${anchor.year}년",
                style = MaterialTheme.typography.titleMedium
            )
            TextButton(onClick = {
                anchor = if (mode == SummaryMode.MONTH) anchor.plusMonths(1) else anchor.plusYears(1)
            }) { Text("›") }
        }

        if (mode == SummaryMode.YEAR) {
            OutlinedButton(
                onClick = { onOpenYearEnd(anchor.year) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("🎁 ${anchor.year}년 결산 카드 보기") }
        }

        if (summary.count == 0) {
            Text(
                "이 기간에는 완료된 기록이 없어요.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            SummaryBody(summary, mode)
        }
    }
}

@Composable
private fun SummaryBody(s: Summary, mode: SummaryMode) {
    val [heroNum, heroUnit] = splitDistance(s.distanceM)
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(heroNum, style = MaterialTheme.typography.displayMedium)
            Text(
                heroUnit,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
            )
        }
        Text("총 이동 거리", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider()
    Row(Modifier.fillMaxWidth()) {
        Metric("기록", "${s.count}회", Modifier.weight(1f))
        Metric("총 시간", formatElapsed(s.elapsedMs), Modifier.weight(1f))
        Metric("이동 시간", formatElapsed(s.movingMs), Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth()) {
        Metric("평균 속도", formatSpeed(s.avgSpeedKmh), Modifier.weight(1f))
        Metric("회당 거리", formatDistance(s.distanceM / s.count), Modifier.weight(1f))
        Spacer(Modifier.weight(1f))
    }
    HorizontalDivider()

    // 거리 막대 그래프
    Text(
        if (mode == SummaryMode.MONTH) "일별 거리" else "월별 거리",
        style = MaterialTheme.typography.titleSmall
    )
    val max = (s.buckets.maxOfOrNull { it.distanceM } ?: 0.0).coerceAtLeast(1.0)
    Row(
        modifier = Modifier.fillMaxWidth().height(120.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        s.buckets.forEach { b ->
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight().padding(horizontal = 1.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                if (b.distanceM > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight((b.distanceM / max).toFloat().coerceIn(0.02f, 1f))
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(
                                if (b.distanceM == max) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)
                            )
                    )
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        s.buckets.forEachIndexed { i, b ->
            val show = mode != SummaryMode.MONTH || (i == 0 || (i + 1) % 5 == 0)
            Text(
                if (show) b.label else "",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontSize = 9.sp,
                maxLines = 1
            )
        }
    }
    Text(
        "가장 많이 간 ${if (mode == SummaryMode.MONTH) "날" else "달"}: ${formatDistance(max)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    // 활동 유형별
    HorizontalDivider()
    Text("활동 유형별", style = MaterialTheme.typography.titleSmall)
    Row(Modifier.fillMaxWidth()) {
        listOf("유형", "횟수", "거리", "이동 시간").forEachIndexed { i, h ->
            Text(
                h,
                modifier = Modifier.weight(if (i == 0) 1f else 1.2f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    s.byType.forEach { t ->
        Row(Modifier.fillMaxWidth()) {
            Text(t.type.label, modifier = Modifier.weight(1f))
            Text("${t.count}회", modifier = Modifier.weight(1.2f))
            Text(formatDistance(t.distanceM), modifier = Modifier.weight(1.2f))
            Text(formatElapsed(t.movingMs), modifier = Modifier.weight(1.2f))
        }
    }

    // 기록
    HorizontalDivider()
    s.longestByDistance?.let {
        Text("가장 멀리 간 기록", style = MaterialTheme.typography.titleSmall)
        Text("${it.name} · ${formatDistance(it.distanceMeters ?: 0.0)}")
    }
    s.longestByTime?.let {
        Text("가장 오래 걸린 기록", style = MaterialTheme.typography.titleSmall)
        Text("${it.name} · ${formatElapsed((it.endedAt ?: it.startedAt) - it.startedAt)}")
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}