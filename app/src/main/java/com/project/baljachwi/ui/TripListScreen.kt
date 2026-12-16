package com.project.baljachwi.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.ActivityType
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.StatsBackfill
import com.project.baljachwi.data.Trip
import com.project.baljachwi.data.TripStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AssistChip
import androidx.compose.runtime.rememberCoroutineScope
import com.project.baljachwi.data.TripImporter
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.project.baljachwi.ui.theme.activityColor

enum class SortMode(val label: String) {
    NEWEST("최신순"), OLDEST("오래된순"), DISTANCE("거리 긴 순"), DURATION("시간 긴 순")
}

enum class PeriodFilter(val label: String) {
    ALL("전체"), WEEK("최근 7일"), MONTH("이번 달"), YEAR("올해")
}

@Composable
fun TripListScreen(onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }
    val trips by remember { db.tripDao().observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    // 통계가 아직 계산되지 않은 이전 기록을 계산
    LaunchedEffect(Unit) { StatsBackfill.run(db) }
    val scope = rememberCoroutineScope()
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val restored = TripImporter.tryImportBackup(context, uri)
                    if (restored != null) {
                        Toast.makeText(
                            context, "백업에서 기록 ${restored}개를 복원했어요 (이미 있는 기록은 건너뛰었어요)", Toast.LENGTH_LONG
                        ).show()
                        return@launch
                    }
                    val r = TripImporter.import(context, uri)
                    Toast.makeText(
                        context, "가져왔어요: 점 ${r.points}개, 마커 ${r.markers}개", Toast.LENGTH_LONG
                    ).show()
                    onOpen(r.tripId)
                } catch (e: Exception) {
                    Toast.makeText(context, e.message ?: "가져오지 못했어요", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(SortMode.NEWEST) }
    var typeFilter by rememberSaveable { mutableStateOf<ActivityType?>(null) }
    var period by rememberSaveable { mutableStateOf(PeriodFilter.ALL) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var calendarMode by rememberSaveable { mutableStateOf(false) }
    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    var selectedDay by rememberSaveable { mutableStateOf<LocalDate?>(null) }

    val zone = remember { ZoneId.systemDefault() }
    fun dateOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    // 검색어, 유형, 기간 조건 (달력 모드에서는 달력이 기간을 정함)
    val tf = typeFilter
    val base = remember(trips, query, tf, period, calendarMode) {
        val q = query.trim().lowercase()
        val today = LocalDate.now()
        val since: LocalDate? = if (calendarMode) null else when (period) {
            PeriodFilter.ALL -> null
            PeriodFilter.WEEK -> today.minusDays(6)
            PeriodFilter.MONTH -> today.withDayOfMonth(1)
            PeriodFilter.YEAR -> today.withDayOfYear(1)
        }
        trips.filter { t ->
            (q.isEmpty() || t.name.lowercase().contains(q)) &&
                    (tf == null || t.activityType == tf.key) &&
                    (since == null || !dateOf(t.startedAt).isBefore(since))
        }
    }

    val counts = remember(base) { base.groupingBy { dateOf(it.startedAt) }.eachCount() }

    val visible = remember(base, calendarMode, month, selectedDay, sort) {
        val list = if (calendarMode) {
            base.filter { t ->
                val d = dateOf(t.startedAt)
                if (selectedDay != null) d == selectedDay else YearMonth.from(d) == month
            }
        } else base
        when (sort) {
            SortMode.NEWEST -> list.sortedByDescending { it.startedAt }
            SortMode.OLDEST -> list.sortedBy { it.startedAt }
            SortMode.DISTANCE -> list.sortedByDescending { it.distanceMeters ?: 0.0 }
            SortMode.DURATION -> list.sortedByDescending { (it.endedAt ?: it.startedAt) - it.startedAt }
        }
    }

    Column(Modifier.fillMaxSize()) {
        TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("기록 이름 검색") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )

        Row(
            modifier = Modifier.padding(horizontal = 12.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !calendarMode,
                onClick = { calendarMode = false },
                label = { Text("목록") }
            )
            FilterChip(
                selected = calendarMode,
                onClick = { calendarMode = true },
                label = { Text("달력") }
            )
            FilterChip(
                selected = showFilters,
                onClick = { showFilters = !showFilters },
                label = { Text("정렬·필터") }
            )
        }

        AssistChip(
            onClick = { importLauncher.launch(arrayOf("*/*")) },
            label = { Text("가져오기") }
        )

        if (showFilters) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("정렬", style = MaterialTheme.typography.labelMedium)
                ChipRow(SortMode.entries, sort, { it.label }) { sort = it }
                Text("활동 유형", style = MaterialTheme.typography.labelMedium)
                ChipRow(
                    options = listOf<ActivityType?>(null) + ActivityType.entries,
                    selected = typeFilter,
                    label = { it?.label ?: "전체" }
                ) { typeFilter = it }
                Text(
                    if (calendarMode) "기간 (달력 보기에서는 달력으로 고르세요)" else "기간",
                    style = MaterialTheme.typography.labelMedium
                )
                ChipRow(
                    options = PeriodFilter.entries,
                    selected = period,
                    label = { it.label },
                    enabled = !calendarMode
                ) { period = it }
            }
        }

        if (calendarMode) {
            MonthCalendar(
                month = month,
                counts = counts,
                selected = selectedDay,
                onMonthChange = { month = it; selectedDay = null },
                onSelect = { selectedDay = it }
            )
        }

        Text(
            "${visible.size}개 · ${formatDistance(visible.sumOf { it.distanceMeters ?: 0.0 })}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        if (visible.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(if (trips.isEmpty()) "아직 기록이 없어요" else "조건에 맞는 기록이 없어요")
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(visible, key = { it.id }) { trip ->
                    TripRow(db, trip, onOpen)
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun <T> ChipRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    enabled: Boolean = true,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
                enabled = enabled
            )
        }
    }
}

@Composable
private fun TripRow(db: BaljachwiDatabase, trip: Trip, onOpen: (String) -> Unit) {
    // 끝난 기록은 저장된 통계를 쓰고, 기록 중이거나 아직 계산 전이면 점으로 바로 계산
    val live = trip.endedAt == null || trip.distanceMeters == null
    val distance: Double? = if (live) liveDistance(db, trip) else trip.distanceMeters
    val distanceText = distance?.let { formatDistance(it) } ?: "계산 중"

    ListItem(
        modifier = Modifier.clickable { onOpen(trip.id) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            Box(
                Modifier.size(10.dp).clip(CircleShape).background(activityColor(trip.activityType))
            )
        },
        headlineContent = { Text(trip.name, fontWeight = FontWeight.SemiBold) },
        supportingContent = {
            Text(
                "${ActivityType.fromKey(trip.activityType).label} · ${formatDate(trip.startedAt)} · " +
                        "${formatDuration(trip)} · $distanceText",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

@Composable
private fun liveDistance(db: BaljachwiDatabase, trip: Trip): Double? {
    val count by remember(trip.id) { db.trackPointDao().observeCount(trip.id) }
        .collectAsStateWithLifecycle(initialValue = 0)
    val stats by produceState<TripStats?>(
        initialValue = null, trip.id, trip.startedAt, trip.endedAt, count
    ) {
        val points = db.trackPointDao().getByTrip(trip.id)
        value = withContext(Dispatchers.Default) {
            TripStats.from(points, trip.startedAt, trip.endedAt)
        }
    }
    return stats?.distanceMeters
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.KOREA).format(Date(millis))

private fun formatDuration(trip: Trip): String {
    val end = trip.endedAt ?: return "기록 중"
    val minutes = (end - trip.startedAt) / 60_000
    return if (minutes >= 60) "${minutes / 60}시간 ${minutes % 60}분" else "${minutes}분"
}