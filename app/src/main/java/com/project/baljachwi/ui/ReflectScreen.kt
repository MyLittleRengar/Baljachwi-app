package com.project.baljachwi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.project.baljachwi.data.remote.ReflectionDto
import com.project.baljachwi.data.remote.ReflectionRepo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.ActivityType
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.Trip
import com.project.baljachwi.ui.theme.activityColor
import java.time.Instant
import java.time.ZoneId

private const val BODY_MAX = 200

private data class Mood(val value: Int, val emoji: String, val label: String)

private val MOODS = listOf(
    Mood(1, "😞", "힘들어요"),
    Mood(2, "😕", "별로예요"),
    Mood(3, "😐", "보통이에요"),
    Mood(4, "🙂", "좋아요"),
    Mood(5, "😄", "최고예요")
)

private val DAY_FORMAT = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREA)

@Composable
fun ReflectScreen() {
    val scope = rememberCoroutineScope()
    val online by rememberIsOnline()

    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    var selected by rememberSaveable { mutableStateOf(LocalDate.now()) }

    var items by remember { mutableStateOf<List<ReflectionDto>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    // 달이 바뀌거나 인터넷이 연결되면 그 달의 회고를 가져온다
    LaunchedEffect(month, online) {
        if (!online) {
            loaded = true
            return@LaunchedEffect
        }
        loaded = false
        try {
            items = ReflectionRepo.month(month)
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "회고를 불러오지 못했어요. 인터넷 연결을 확인해 주세요"
        }
        loaded = true
    }

    val current = items.firstOrNull { it.day == selected.toString() }
    val counts = remember(items) { items.associate { LocalDate.parse(it.day) to 1 } }

    // 선택한 날에 시작한 발자취 기록 (기기에 저장된 데이터라 오프라인에서도 보임)
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }
    val allTrips by remember { db.tripDao().observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val dayTrips = remember(allTrips, selected) {
        val zone = ZoneId.systemDefault()
        val start = selected.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = selected.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        allTrips.filter { it.startedAt in start until end }.sortedBy { it.startedAt }
    }

    // 날짜를 고르거나 저장된 내용이 바뀌면 입력칸을 맞춘다
    var body by remember(selected, current?.id, current?.body, current?.mood) {
        mutableStateOf(current?.body ?: "")
    }
    var mood by remember(selected, current?.id, current?.body, current?.mood) {
        mutableStateOf(current?.mood)
    }
    val dirty = body != (current?.body ?: "") || mood != current?.mood
    val canSave = online && loaded && !busy && dirty && (body.isNotBlank() || mood != null)

    fun write(okMessage: String, block: suspend () -> Unit) {
        scope.launch {
            busy = true
            notice = null
            error = null
            try {
                block()
                items = ReflectionRepo.month(month)
                notice = okMessage
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "처리하지 못했어요. 인터넷 연결을 확인해 주세요"
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        MonthCalendar(
            month = month,
            counts = counts,
            selected = selected,
            onMonthChange = {
                month = it
                selected = if (it == YearMonth.now()) LocalDate.now() else it.atDay(1)
                notice = null
            },
            onSelect = { date ->
                if (date != null) {
                    selected = date
                    notice = null
                }
            }
        )

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(selected.format(DAY_FORMAT), style = MaterialTheme.typography.titleMedium)
                if (selected != LocalDate.now()) {
                    TextButton(onClick = {
                        month = YearMonth.now()
                        selected = LocalDate.now()
                    }) { Text("오늘") }
                }
            }
            Text(
                if (selected == LocalDate.now()) "오늘 하루는 어땠나요?" else "이 날의 한 줄 회고",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!online) {
                Text(
                    "인터넷에 연결되어 있지 않아 회고를 불러오거나 저장할 수 없어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MOODS.forEach { m ->
                    MoodButton(
                        emoji = m.emoji,
                        label = m.label,
                        selected = mood == m.value,
                        enabled = loaded && !busy,
                        onClick = { mood = if (mood == m.value) null else m.value }
                    )
                }
            }

            OutlinedTextField(
                value = body,
                onValueChange = { body = it.take(BODY_MAX) },
                modifier = Modifier.fillMaxWidth(),
                enabled = loaded && !busy,
                minLines = 3,
                maxLines = 5,
                placeholder = { Text("오늘을 한 줄로 남겨보세요") },
                supportingText = { Text("${body.length}/$BODY_MAX") }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                if (current != null) {
                    OutlinedButton(onClick = { confirmDelete = true }, enabled = online && !busy) {
                        Text("삭제")
                    }
                }
                Button(
                    onClick = {
                        write("저장했어요") {
                            ReflectionRepo.save(selected, body.trim(), mood, current != null)
                        }
                    },
                    enabled = canSave
                ) { Text(if (busy) "저장 중..." else "저장") }
            }

            error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            notice?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        DayTripsSection(dayTrips)

        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("${month.year}년 ${month.monthValue}월 회고", style = MaterialTheme.typography.titleMedium)
            when {
                !loaded -> Text(
                    "불러오는 중...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                items.isEmpty() -> Text(
                    "이 달에는 아직 회고가 없어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> items.forEach { r ->
                    val date = LocalDate.parse(r.day)
                    val isSel = date == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(
                                if (isSel) MaterialTheme.colorScheme.tertiaryContainer
                                else androidx.compose.ui.graphics.Color.Transparent
                            )
                            .clickable { selected = date }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(MOODS.firstOrNull { it.value == r.mood }?.emoji ?: "·", fontSize = 18.sp)
                        Text(
                            date.format(DAY_FORMAT),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            r.body.ifBlank { "(기분만 기록)" },
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("회고 삭제") },
            text = { Text("${selected.format(DAY_FORMAT)} 회고를 삭제할까요?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    write("삭제했어요") { ReflectionRepo.delete(selected) }
                }) { Text("삭제") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } }
        )
    }
}

@Composable
private fun MoodButton(
    emoji: String,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (selected) cs.tertiaryContainer else cs.surfaceVariant)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Text(emoji, fontSize = 24.sp)
    }
}


@Composable
private fun DayTripsSection(trips: List<Trip>) {
    val cs = MaterialTheme.colorScheme
    val zone = remember { ZoneId.systemDefault() }
    val timeFormat = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.KOREA) }
    val clock: (Long) -> String = { ms -> Instant.ofEpochMilli(ms).atZone(zone).format(timeFormat) }

    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("이 날의 발자취", style = MaterialTheme.typography.titleMedium)
        if (trips.isEmpty()) {
            Text(
                "이 날은 발자취 기록이 없어요.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        } else {
            val total = trips.filter { it.endedAt != null }.sumOf { it.distanceMeters ?: 0.0 }
            Text(
                "기록 ${trips.size}개 · 총 ${formatDistance(total)}",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            trips.forEach { t ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(10.dp).clip(CircleShape).background(activityColor(t.activityType))
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            t.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        val span = t.endedAt?.let { "${clock(t.startedAt)}–${clock(it)}" }
                            ?: "${clock(t.startedAt)} · 기록 중"
                        Text(
                            "${ActivityType.fromKey(t.activityType).label} · $span",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Text(
                        t.distanceMeters?.let { formatDistance(it) } ?: "—",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}