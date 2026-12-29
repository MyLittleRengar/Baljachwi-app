package com.project.baljachwi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.ActivityType
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.Trip
import com.project.baljachwi.data.remote.ReflectionDto
import com.project.baljachwi.data.remote.ReflectionRepo
import com.project.baljachwi.ui.theme.activityColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import com.project.baljachwi.data.remote.StreakDto

private const val BODY_MAX = 200
private const val EMOTION_MAX = 3

internal data class Mood(val value: Int, val emoji: String, val label: String)

internal val MOODS = listOf(
    Mood(1, "😞", "힘들어요"),
    Mood(2, "😕", "별로예요"),
    Mood(3, "😐", "보통이에요"),
    Mood(4, "🙂", "좋아요"),
    Mood(5, "😄", "최고예요")
)

/** key는 서버에 저장되는 값이라 바꾸지 않는다 */
internal data class Emotion(val key: String, val emoji: String, val label: String)

internal val EMOTIONS = listOf(
    Emotion("joy", "😊", "기쁨"),
    Emotion("excited", "🥰", "설렘"),
    Emotion("calm", "😌", "평온"),
    Emotion("grateful", "🙏", "감사"),
    Emotion("proud", "😎", "뿌듯"),
    Emotion("thrilled", "🤩", "신남"),
    Emotion("tired", "😴", "피곤"),
    Emotion("bored", "😑", "지루함"),
    Emotion("anxious", "😰", "불안"),
    Emotion("angry", "😤", "짜증"),
    Emotion("sad", "😢", "슬픔"),
    Emotion("lonely", "🥺", "외로움"),
    Emotion("blah", "😒", "별로"),
    Emotion("mixed_emotions", "🤐", "복잡함")
)

private val PROMPTS = listOf(
    "오늘 가장 기억에 남는 순간은?",
    "오늘 나를 웃게 한 것은?",
    "오늘 잘한 일 하나를 꼽는다면?",
    "오늘 새롭게 알게 된 것은?",
    "오늘 고마웠던 사람이나 일은?",
    "내일의 나에게 해주고 싶은 말은?",
    "오늘 가장 힘들었던 순간은?",
    "오늘 먹은 것 중 가장 맛있었던 것은?",
    "오늘 하루를 한 단어로 말한다면?",
    "오늘 나를 위해 한 일은?",
    "오늘 놓치고 싶지 않은 장면은?",
    "오늘 가장 오래 머문 곳은 어디였나요?"
)

/** 날짜마다 정해진 오늘의 질문 (웹과 같은 질문이 나오도록 epochDay 기준) */
private fun promptFor(day: LocalDate): String =
    PROMPTS[Math.floorMod(day.toEpochDay(), PROMPTS.size.toLong()).toInt()]

internal val DAY_FORMAT = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREA)

private data class MonthStats(val days: Int, val avgMood: Double?, val topEmotion: Emotion?)

@Composable
fun ReflectScreen(
    onOpenReport: () -> Unit = {},
    onOpenInsights: () -> Unit = {},
    onOpenTrip: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val online by rememberIsOnline()
    val cs = MaterialTheme.colorScheme

    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    var selected by rememberSaveable { mutableStateOf(LocalDate.now()) }

    var items by remember { mutableStateOf<List<ReflectionDto>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    // 기록 상세 등에서 날짜를 지정해 열었다면 그 날짜를 선택
    LaunchedEffect(LaunchTarget.reflectDay) {
        LaunchTarget.reflectDay?.let { d ->
            month = YearMonth.from(d)
            selected = d
            LaunchTarget.reflectDay = null
        }
    }

    // 오프라인에서도 쓸 수 있도록 기기에 먼저 저장하고, 인터넷이 연결되면 서버와 맞춘다
    var syncTick by remember { mutableIntStateOf(0) }
    var pending by remember { mutableIntStateOf(0) }
    LaunchedEffect(online) {
        if (online) {
            try {
                ReflectionRepo.sync()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 실패하면 다음에 다시 시도
            }
            syncTick++
        }
        pending = ReflectionRepo.pendingCount()
    }

    // 달이 바뀌거나 동기화가 끝나면 그 달의 회고를 기기에서 읽는다
    LaunchedEffect(month, syncTick) {
        loaded = false
        try {
            items = ReflectionRepo.month(month)
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "회고를 불러오지 못했어요"
        }
        loaded = true
    }

    val current = items.firstOrNull { it.day == selected.toString() }
    val counts = remember(items) { items.associate { LocalDate.parse(it.day) to 1 } }

    // 이 달의 기록 요약 (상단 카드)
    val stats = remember(items) {
        val rated = items.mapNotNull { it.mood }
        val topKey = items.flatMap { it.emotions }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        MonthStats(
            days = items.size,
            avgMood = if (rated.isEmpty()) null else rated.average(),
            topEmotion = EMOTIONS.firstOrNull { it.key == topKey }
        )
    }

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

    // 날짜를 눌렀을 때 그 날짜로 이동하고 화면을 맨 위로 올림
    val pageScroll = rememberScrollState()
    val jumpTo: (LocalDate) -> Unit = { date ->
        month = YearMonth.from(date)
        selected = date
        notice = null
        scope.launch { pageScroll.animateScrollTo(0) }
    }

    // 지난 오늘: 1개월 전, 1~5년 전 같은 날짜의 기록
    val pastDates = remember(selected) { pastTargets(selected) }
    var pastRows by remember { mutableStateOf<List<ReflectionDto>>(emptyList()) }
    var pastLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(pastDates, syncTick) {
        pastLoaded = false
        pastRows = try {
            ReflectionRepo.days(pastDates.map { it.date })
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        pastLoaded = true
    }
    val pastEntries = remember(pastDates, pastRows, allTrips) {
        val zone = ZoneId.systemDefault()
        pastDates.map { t ->
            val start = t.date.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = t.date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            PastEntry(
                label = t.label,
                date = t.date,
                reflection = pastRows.firstOrNull { it.day == t.date.toString() },
                trips = allTrips.filter { it.startedAt in start until end }
            )
        }.filter { it.reflection != null || it.trips.isNotEmpty() }
    }

    // 연속 기록 (회고를 저장·삭제할 때마다 다시 계산)
    var streak by remember { mutableStateOf<StreakDto?>(null) }
    LaunchedEffect(items) {
        try {
            streak = ReflectionRepo.streaks(LocalDate.now())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 실패하면 이전 값을 그대로 보여줌
        }
    }

    // 올해의 기분 히트맵
    var heatYear by rememberSaveable { mutableIntStateOf(LocalDate.now().year) }
    var heatRows by remember { mutableStateOf<List<ReflectionDto>>(emptyList()) }
    LaunchedEffect(heatYear, items) {
        try {
            heatRows = ReflectionRepo.range(LocalDate.of(heatYear, 1, 1), LocalDate.of(heatYear, 12, 31))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 실패하면 이전 값을 그대로 보여줌
        }
    }

    // 날짜를 고르거나 저장된 내용이 바뀌면 입력칸을 맞춘다
    var body by remember(selected, current?.id, current?.body, current?.mood, current?.emotions) {
        mutableStateOf(current?.body ?: "")
    }
    var mood by remember(selected, current?.id, current?.body, current?.mood, current?.emotions) {
        mutableStateOf(current?.mood)
    }
    var emotions by remember(selected, current?.id, current?.body, current?.mood, current?.emotions) {
        mutableStateOf(current?.emotions ?: emptyList())
    }
    val dirty = body != (current?.body ?: "") ||
            mood != current?.mood ||
            emotions != (current?.emotions ?: emptyList<String>())
    val canSave = loaded && !busy && dirty &&
            (body.isNotBlank() || mood != null || emotions.isNotEmpty())

    fun write(okMessage: String, block: suspend () -> Unit) {
        scope.launch {
            busy = true
            notice = null
            error = null
            try {
                block()
                items = ReflectionRepo.month(month)
                pending = ReflectionRepo.pendingCount()
                notice = okMessage
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "처리하지 못했어요. 잠시 후 다시 시도해 주세요"
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(pageScroll).padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ---- 상단 요약 카드 ----
        Card(
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = cs.secondaryContainer,
                contentColor = cs.onSecondaryContainer
            )
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${month.year}년 ${month.monthValue}월", style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton(
                            onClick = onOpenInsights,
                            colors = ButtonDefaults.textButtonColors(contentColor = cs.onSecondaryContainer)
                        ) { Text("🔍 인사이트") }
                        TextButton(
                            onClick = onOpenReport,
                            colors = ButtonDefaults.textButtonColors(contentColor = cs.onSecondaryContainer)
                        ) { Text("📖 회고록") }
                    }
                }
                Text(
                    if (stats.days > 0) "${stats.days}일 기록했어요" else "이번 달 첫 회고를 남겨보세요",
                    style = MaterialTheme.typography.titleLarge
                )
                streak?.takeIf { it.total > 0 }?.let { s ->
                    Text("🔥 ${s.current}일 연속 기록", style = MaterialTheme.typography.titleSmall)
                    Text(
                        (when {
                            !s.writtenToday && s.current > 0 -> "오늘 쓰면 ${s.current + 1}일째예요"
                            !s.writtenToday -> "오늘 쓰면 연속 기록이 시작돼요"
                            else -> "오늘 기록 완료"
                        }) + "  ·  최장 ${s.longest}일  ·  총 ${s.total}일",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (stats.days > 0) {
                    val parts = buildList {
                        stats.avgMood?.let { avg ->
                            val m = MOODS[(avg.roundToInt() - 1).coerceIn(0, 4)]
                            add("평균 기분 ${m.emoji} ${String.format(Locale.US, "%.1f", avg)}")
                        }
                        stats.topEmotion?.let { add("가장 많이 느낀 감정 ${it.emoji} ${it.label}") }
                    }
                    if (parts.isNotEmpty()) {
                        Text(parts.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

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

        // ---- 입력 카드 ----
        Card(
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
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

                if (!online || pending > 0) {
                    Text(
                        if (!online) {
                            "인터넷이 없어도 쓸 수 있어요. 연결되면 자동으로 서버에 저장돼요." +
                                    (if (pending > 0) " (대기 ${pending}건)" else "")
                        } else {
                            "서버에 저장하는 중이에요 (대기 ${pending}건)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }

                // 기분
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("오늘의 기분", style = MaterialTheme.typography.labelLarge)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                    Text(
                        MOODS.firstOrNull { it.value == mood }?.label ?: "선택해 주세요",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }

                // 감정
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("느낀 감정", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "최대 ${EMOTION_MAX}개 · ${emotions.size}개 선택",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EMOTIONS.forEach { e ->
                            val on = e.key in emotions
                            FilterChip(
                                selected = on,
                                enabled = loaded && !busy,
                                onClick = {
                                    notice = null
                                    when {
                                        on -> emotions = emotions - e.key
                                        emotions.size >= EMOTION_MAX ->
                                            notice = "감정은 최대 ${EMOTION_MAX}개까지 고를 수 있어요"
                                        else -> emotions = emotions + e.key
                                    }
                                },
                                label = { Text("${e.emoji} ${e.label}") }
                            )
                        }
                    }
                }

                // 한 줄 회고
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("한 줄 회고", style = MaterialTheme.typography.labelLarge)
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = cs.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "💭 ${promptFor(selected)}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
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
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    if (current != null) {
                        OutlinedButton(onClick = { confirmDelete = true }, enabled = !busy) {
                            Text("삭제")
                        }
                    }
                    Button(
                        onClick = {
                            write("저장했어요") {
                                ReflectionRepo.save(selected, body.trim(), mood, emotions, current != null)
                            }
                        },
                        enabled = canSave
                    ) { Text(if (busy) "저장 중..." else "저장") }
                }

                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = cs.error)
                }
                notice?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }

        DayWeatherLine(selected, dayTrips)

        DayTripsSection(dayTrips, onOpenTrip)

        DaySpendingSection(selected)

        WeeklyReflectionSection(selected, online, items)

        PastEntriesSection(pastEntries, pastLoaded, jumpTo)

        YearHeatmapSection(
            year = heatYear,
            rows = heatRows,
            onYearChange = { heatYear = it },
            onPick = jumpTo
        )

        ReflectSearchSection(refreshKey = items, onPick = jumpTo)

        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = cs.outlineVariant)

        // ---- 이번 달 회고 목록 ----
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("${month.year}년 ${month.monthValue}월 회고", style = MaterialTheme.typography.titleMedium)
            when {
                !loaded -> Text(
                    "불러오는 중...",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                items.isEmpty() -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("📝", fontSize = 32.sp)
                    Text(
                        "이 달에는 아직 회고가 없어요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
                else -> items.forEach { r ->
                    val date = LocalDate.parse(r.day)
                    val isSel = date == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(if (isSel) cs.tertiaryContainer else Color.Transparent)
                            .clickable { jumpTo(date) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(MOODS.firstOrNull { it.value == r.mood }?.emoji ?: "·", fontSize = 18.sp)
                        Text(
                            date.format(DAY_FORMAT),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        Text(
                            r.body.ifBlank { "(기분만 기록)" },
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (r.emotions.isNotEmpty()) {
                            Text(
                                r.emotions.mapNotNull { k -> EMOTIONS.firstOrNull { it.key == k }?.emoji }
                                    .joinToString(""),
                                fontSize = 14.sp
                            )
                        }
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
private fun DayTripsSection(trips: List<Trip>, onOpenTrip: (String) -> Unit) {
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
                    modifier = Modifier.fillMaxWidth().clickable { onOpenTrip(t.id) }.padding(vertical = 6.dp),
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


private data class PastTarget(val label: String, val date: LocalDate)

private data class PastEntry(
    val label: String,
    val date: LocalDate,
    val reflection: ReflectionDto?,
    val trips: List<Trip>
)

/** 선택한 날 기준 1개월 전, 1~5년 전 같은 날짜 (없는 날짜는 건너뜀) */
private fun pastTargets(day: LocalDate): List<PastTarget> = buildList {
    val monthAgo = day.minusMonths(1)
    if (monthAgo.dayOfMonth == day.dayOfMonth) add(PastTarget("1개월 전", monthAgo))
    for (k in 1..5) {
        val past = day.minusYears(k.toLong())
        if (past.dayOfMonth == day.dayOfMonth) add(PastTarget("${k}년 전", past))
    }
}

@Composable
private fun PastEntriesSection(
    entries: List<PastEntry>,
    loaded: Boolean,
    onPick: (LocalDate) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("지난 오늘", style = MaterialTheme.typography.titleMedium)
        when {
            !loaded -> Text(
                "불러오는 중...",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            entries.isEmpty() -> Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("🕰️", fontSize = 32.sp)
                Text(
                    "같은 날의 지난 기록이 아직 없어요.\n오늘 남긴 회고는 내년 오늘 여기서 다시 볼 수 있어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
            else -> entries.forEach { e ->
                val r = e.reflection
                val mood = MOODS.firstOrNull { it.value == r?.mood }
                val done = e.trips.filter { it.endedAt != null }
                val total = done.sumOf { it.distanceMeters ?: 0.0 }
                Card(
                    onClick = { onPick(e.date) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow)
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(e.label, style = MaterialTheme.typography.labelLarge)
                            Text(
                                "${e.date.year}년 ${e.date.format(DAY_FORMAT)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        if (r != null && (r.body.isNotBlank() || mood != null || r.emotions.isNotEmpty())) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(mood?.emoji ?: "📝", fontSize = 20.sp)
                                Text(
                                    r.body.ifBlank { mood?.label ?: "감정만 기록" },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (r.emotions.isNotEmpty()) {
                                Text(
                                    r.emotions.mapNotNull { k ->
                                        EMOTIONS.firstOrNull { it.key == k }?.let { "${it.emoji} ${it.label}" }
                                    }.joinToString("   "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                "이 날은 회고를 남기지 않았어요.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        if (e.trips.isNotEmpty()) {
                            Text(
                                "발자취 ${e.trips.size}개 · ${formatDistance(total)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private val HEAT_COLORS = listOf(
    Color(0xFFEF6B6B),
    Color(0xFFF2A65A),
    Color(0xFFF2D46B),
    Color(0xFF8FD18B),
    Color(0xFF3FB97A)
)

@Composable
private fun YearHeatmapSection(
    year: Int,
    rows: List<ReflectionDto>,
    onYearChange: (Int) -> Unit,
    onPick: (LocalDate) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val today = remember { LocalDate.now() }
    val byDay = remember(rows) { rows.associateBy { it.day } }
    val first = LocalDate.of(year, 1, 1)
    val offset = first.dayOfWeek.value % 7 // 일요일 = 0
    val total = first.lengthOfYear()
    val cols = (offset + total + 6) / 7
    val cell = 14.dp
    val gap = 3.dp
    val step = cell + gap
    val scroll = rememberScrollState()

    // 올해는 최근 달이 보이도록 오른쪽 끝에서 시작
    LaunchedEffect(year) {
        val max = withTimeoutOrNull(500.milliseconds) { snapshotFlow { scroll.maxValue }.first { it > 0 } }
        if (max != null) scroll.scrollTo(if (year == today.year) max else 0)
    }

    val rated = rows.mapNotNull { it.mood }
    val avgText = if (rated.isEmpty()) {
        null
    } else {
        val avg = rated.average()
        val m = MOODS[(avg.roundToInt() - 1).coerceIn(0, 4)]
        "평균 ${m.emoji} ${String.format(Locale.US, "%.1f", avg)}"
    }

    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (year == today.year) "올해의 기분" else "${year}년의 기분",
                style = MaterialTheme.typography.titleMedium
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onYearChange(year - 1) }) { Text("‹") }
                Text("$year", style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = { onYearChange(year + 1) }, enabled = year < today.year) { Text("›") }
            }
        }
        Text(
            listOfNotNull("${rows.size}일 기록", avgText).joinToString("  ·  "),
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )

        Column(
            modifier = Modifier.horizontalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 월 표시
            Box(Modifier.width(step * cols).height(14.dp)) {
                (1..12).forEach { m ->
                    val col = (offset + LocalDate.of(year, m, 1).dayOfYear - 1) / 7
                    Text(
                        "${m}월",
                        modifier = Modifier.offset(x = step * col),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            // 주(열) × 요일(행) 칸
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (col in 0 until cols) {
                    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        for (row in 0..6) {
                            val idx = col * 7 + row - offset
                            if (idx !in 0..<total) {
                                Spacer(Modifier.size(cell))
                            } else {
                                val date = first.plusDays(idx.toLong())
                                val r = byDay[date.toString()]
                                val mood = r?.mood
                                val color = when {
                                    r == null -> cs.surfaceVariant.copy(alpha = if (date.isAfter(today)) 0.4f else 1f)
                                    mood == null -> cs.primaryContainer
                                    else -> HEAT_COLORS[(mood - 1).coerceIn(0, 4)]
                                }
                                Box(
                                    Modifier
                                        .size(cell)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(color)
                                        .then(if (r != null) Modifier.clickable { onPick(date) } else Modifier)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 범례
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("기분", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            MOODS.forEachIndexed { i, m ->
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(HEAT_COLORS[i]))
                Text(m.emoji, fontSize = 12.sp)
            }
        }
    }
}