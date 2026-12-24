package com.project.baljachwi.ui

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.Trip
import com.project.baljachwi.data.remote.ReflectionDto
import com.project.baljachwi.data.remote.ReflectionRepo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt
import com.project.baljachwi.data.remote.ChagokRepo
import com.project.baljachwi.data.remote.ChagokTx
import com.project.baljachwi.data.remote.WeeklyDto
import com.project.baljachwi.data.remote.WeeklyRepo

private data class FarthestDay(val date: LocalDate, val name: String, val meters: Double)

private data class SpendSummary(
    val total: Long,
    val income: Long,
    val perDay: Long,
    val maxDay: LocalDate?,
    val maxAmount: Long
)

private data class ReportData(
    val label: String,
    val monthly: Boolean,
    val elapsedDays: Int,
    val written: Int,
    val avgMood: Double?,
    val moodDist: List<Int>,
    val topEmotions: List<Pair<String, Int>>,
    val best: ReflectionDto?,
    val worst: ReflectionDto?,
    val longestRun: Int,
    val series: List<Double?>,
    val tripCount: Int,
    val distance: Double,
    val activeDays: Int,
    val farthest: FarthestDay?,
    val spend: SpendSummary?,
    val weekly: List<WeeklyDto>
)

/** 같은 기분이 여럿이면 글이 있는 날, 그중 가장 최근 날을 고른다 */
private fun pickDay(list: List<ReflectionDto>): ReflectionDto? =
    list.sortedWith(
        compareByDescending<ReflectionDto> { it.body.isNotBlank() }.thenByDescending { it.day }
    ).firstOrNull()

private fun buildReportData(
    from: LocalDate,
    to: LocalDate,
    monthly: Boolean,
    label: String,
    rows: List<ReflectionDto>,
    trips: List<Trip>,
    txs: List<ChagokTx>?,
    weekly: List<WeeklyDto>
): ReportData {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()
    val total = (to.toEpochDay() - from.toEpochDay() + 1).toInt()
    val elapsed = when {
        today.isBefore(from) -> 0
        today.isAfter(to) -> total
        else -> (today.toEpochDay() - from.toEpochDay() + 1).toInt()
    }

    val sorted = rows.sortedBy { it.day }
    val rated = sorted.filter { it.mood != null }
    val moods = rated.mapNotNull { it.mood }
    val avg = if (moods.isEmpty()) null else moods.average()
    val dist = (1..5).map { v -> moods.count { it == v } }

    val topEmotions = sorted.flatMap { it.emotions }
        .groupingBy { it }.eachCount().entries
        .sortedByDescending { it.value }
        .take(3)
        .map { it.key to it.value }

    val hi = moods.maxOrNull()
    val lo = moods.minOrNull()
    val best = hi?.let { h -> pickDay(rated.filter { it.mood == h }) }
    val worst = if (hi != null && lo != null && hi != lo) pickDay(rated.filter { it.mood == lo }) else null

    var longest = 0
    var run = 0
    var prev: LocalDate? = null
    for ((_, day) in sorted) {
        val d = LocalDate.parse(day)
        run = if (prev != null && d.toEpochDay() - prev.toEpochDay() == 1L) run + 1 else 1
        prev = d
        longest = maxOf(longest, run)
    }

    val series: List<Double?> = if (monthly) {
        val byDay = sorted.associate { it.day to it.mood }
        (0 until total).map { i -> byDay[from.plusDays(i.toLong()).toString()]?.toDouble() }
    } else {
        (1..12).map { m ->
            val ms = rated.filter { it.day.substring(5, 7).toInt() == m }.mapNotNull { it.mood }
            if (ms.isEmpty()) null else ms.average()
        }
    }

    val done = trips.filter { it.endedAt != null }
    val distance = done.sumOf { it.distanceMeters ?: 0.0 }
    val activeDays = trips.map { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }.toSet().size
    val far = done.maxByOrNull { it.distanceMeters ?: 0.0 }
    val farthest = far?.let {
        val m = it.distanceMeters ?: 0.0
        if (m > 0) FarthestDay(Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate(), it.name, m) else null
    }

    val spend = txs?.let { list ->
        val byDay = HashMap<LocalDate, Long>()
        var income = 0L
        list.forEach { t ->
            when (t.type) {
                "expense" -> {
                    val d = Instant.ofEpochMilli(t.epochMs).atZone(zone).toLocalDate()
                    byDay[d] = (byDay[d] ?: 0L) + t.amount
                }
                "income" -> income += t.amount
            }
        }
        val total = byDay.values.sum()
        val max = byDay.entries.maxByOrNull { it.value }
        SpendSummary(total, income, if (elapsed > 0) total / elapsed else 0L, max?.key, max?.value ?: 0L)
    }

    return ReportData(
        label = label,
        monthly = monthly,
        elapsedDays = elapsed,
        written = rows.size,
        avgMood = avg,
        moodDist = dist,
        topEmotions = topEmotions,
        best = best,
        worst = worst,
        longestRun = longest,
        series = series,
        tripCount = trips.size,
        distance = distance,
        activeDays = activeDays,
        farthest = farthest,
        spend = spend,
        weekly = weekly.filter { it.body.isNotBlank() }
    )
}

@Composable
fun ReportScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val online by rememberIsOnline()
    val now = remember { LocalDate.now() }

    var monthly by rememberSaveable { mutableStateOf(true) }
    var year by rememberSaveable { mutableIntStateOf(now.year) }
    var month by rememberSaveable { mutableIntStateOf(now.monthValue) }

    val from = if (monthly) LocalDate.of(year, month, 1) else LocalDate.of(year, 1, 1)
    val to = if (monthly) from.withDayOfMonth(from.lengthOfMonth()) else LocalDate.of(year, 12, 31)
    val label = if (monthly) "${year}년 ${month}월" else "${year}년"
    val atLatest = if (monthly) year == now.year && month == now.monthValue else year == now.year

    var rows by remember { mutableStateOf<List<ReflectionDto>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var sharing by remember { mutableStateOf(false) }

    LaunchedEffect(from, to, online) {
        loaded = false
        try {
            rows = ReflectionRepo.range(from, to)
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "회고를 불러오지 못했어요. 인터넷 연결을 확인해 주세요"
        }
        loaded = true
    }

    // 이 기간의 주간 회고 (서버, 인터넷이 있을 때만)
    var weeklyRows by remember { mutableStateOf<List<WeeklyDto>>(emptyList()) }
    LaunchedEffect(from, to, online) {
        weeklyRows = if (online) {
            try {
                WeeklyRepo.between(from.minusDays(6), to)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    // 가계부가 연결되어 있으면 지출도 함께 계산
    val chagokReady = rememberChagokReady()
    var txs by remember { mutableStateOf<List<ChagokTx>>(emptyList()) }
    LaunchedEffect(from, to, chagokReady) {
        txs = if (chagokReady) {
            try {
                ChagokRepo.range(from, to)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    // 발자취는 기기에 저장된 기록에서 계산
    val db = remember { BaljachwiDatabase.get(context) }
    val allTrips by remember { db.tripDao().observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val data = remember(from, to, monthly, rows, allTrips, txs, chagokReady, weeklyRows) {
        val zone = ZoneId.systemDefault()
        val start = from.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = to.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        buildReportData(
            from, to, monthly, label, rows,
            allTrips.filter { it.startedAt in start until end },
            if (chagokReady) txs else null,
            weeklyRows
        )
    }
    val hasAny = data.written > 0 || data.tripCount > 0 || (data.spend?.total ?: 0L) > 0L || data.weekly.isNotEmpty()

    val layer = rememberGraphicsLayer()

    fun move(delta: Int) {
        if (monthly) {
            val d = LocalDate.of(year, month, 1).plusMonths(delta.toLong())
            year = d.year
            month = d.monthValue
        } else {
            year += delta
        }
    }

    fun share() {
        scope.launch {
            sharing = true
            try {
                val bitmap = layer.toImageBitmap().asAndroidBitmap()
                val file = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "share").apply { mkdirs() }
                    File(dir, "report.png").also { f ->
                        f.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
                    }
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(send, "회고록 공유"))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "이미지를 만들지 못했어요. 잠시 후 다시 시도해 주세요"
            } finally {
                sharing = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("회고록 리포트") },
                navigationIcon = { TextButton(onClick = onBack) { Text("← 회고") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = monthly, onClick = { monthly = true }, label = { Text("월간") })
                FilterChip(selected = !monthly, onClick = { monthly = false }, label = { Text("연간") })
                Box(Modifier.weight(1f))
                TextButton(onClick = { move(-1) }) { Text("‹") }
                Text(label, style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = { move(1) }, enabled = !atLatest) { Text("›") }
            }

            error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            // 이 영역이 이미지로 만들어짐 (배경을 포함해서 기록하도록 가장 바깥에 둠)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    }
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(vertical = 4.dp)
            ) {
                ReportCard(data = data, loaded = loaded, hasAny = hasAny)
            }

            Button(
                onClick = { share() },
                enabled = hasAny && !sharing,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (sharing) "이미지 만드는 중..." else "이미지로 공유") }
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, sub: String?, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .heightIn(min = 92.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(cs.surfaceVariant)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge)
        if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    }
}

@Composable
private fun ReportCard(data: ReportData, loaded: Boolean, hasAny: Boolean) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                if (data.monthly) "월간 회고록" else "연간 회고록",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            Text("${data.label}의 기록", style = MaterialTheme.typography.headlineSmall)
            if (data.written > 0) {
                Text(
                    "${data.elapsedDays}일 중 ${data.written}일 기록",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        }

        when {
            !loaded -> Text(
                "불러오는 중...",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            !hasAny -> Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("📖", fontSize = 32.sp)
                Text(
                    "이 기간에는 아직 기록이 없어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
            else -> {
                val avgMood = data.avgMood?.let { MOODS[(it.roundToInt() - 1).coerceIn(0, 4)] }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatBox(
                            "평균 기분",
                            if (avgMood != null && data.avgMood != null) {
                                "${avgMood.emoji} ${String.format(Locale.US, "%.1f", data.avgMood)}"
                            } else "-",
                            null,
                            Modifier.weight(1f)
                        )
                        StatBox("기록한 날", "${data.written}일", null, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatBox(
                            "이동 거리",
                            if (data.tripCount > 0) formatDistance(data.distance) else "-",
                            if (data.tripCount > 0) "기록 ${data.tripCount}개 · ${data.activeDays}일 활동" else null,
                            Modifier.weight(1f)
                        )
                        StatBox(
                            "가장 긴 연속 기록",
                            if (data.longestRun > 0) "${data.longestRun}일" else "-",
                            null,
                            Modifier.weight(1f)
                        )
                    }
                    data.spend?.let { s ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatBox("지출", won(s.total), "하루 평균 ${won(s.perDay)}", Modifier.weight(1f))
                            StatBox("수입", if (s.income > 0) won(s.income) else "-", null, Modifier.weight(1f))
                        }
                    }
                }

                if (data.topEmotions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("가장 많이 느낀 감정", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            data.topEmotions.forEachIndexed { i, [key, n] ->
                                val e = EMOTIONS.firstOrNull { it.key == key }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(MaterialTheme.shapes.medium)
                                        .background(cs.surfaceVariant)
                                        .padding(vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text("${i + 1}", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                                    Text(e?.emoji ?: "·", fontSize = 30.sp)
                                    Text(e?.label ?: key, style = MaterialTheme.typography.labelLarge)
                                    Text("${n}번", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                if (data.series.any { it != null }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (data.monthly) "하루하루의 기분" else "달마다의 평균 기분",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().height(72.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            data.series.forEach { v ->
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                                    if (v != null) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight((v / 5.0).toFloat().coerceIn(0.08f, 1f))
                                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                                .background(cs.primary)
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            MOODS.mapIndexed { i, m -> "${m.emoji} ${data.moodDist[i]}" }.joinToString("   "),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                data.best?.let { r ->
                    QuoteBox("가장 좋았던 하루 · ${LocalDate.parse(r.day).format(DAY_FORMAT)}", r, cs.tertiaryContainer)
                }
                data.worst?.let { r ->
                    QuoteBox("가장 힘들었던 하루 · ${LocalDate.parse(r.day).format(DAY_FORMAT)}", r, cs.surfaceVariant)
                }

                if (data.weekly.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("주간 회고", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                        (if (data.monthly) data.weekly else data.weekly.takeLast(8)).forEach { w ->
                            val start = LocalDate.parse(w.weekStart)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(cs.surfaceVariant)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "${start.format(DAY_FORMAT)} ~ ${start.plusDays(6).format(DAY_FORMAT)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                                Text(w.body, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        if (!data.monthly && data.weekly.size > 8) {
                            Text(
                                "최근 8주만 보여줘요 (전체 ${data.weekly.size}주)",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }

                val spendInfo = data.spend
                if (data.farthest != null || spendInfo?.maxDay != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("눈에 띄는 날", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                        data.farthest?.let { f ->
                            Text(
                                "🚶 가장 멀리 간 날 ${f.date.format(DAY_FORMAT)} · ${formatDistance(f.meters)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (spendInfo?.maxDay != null) {
                            Text(
                                "💸 가장 많이 쓴 날 ${spendInfo.maxDay.format(DAY_FORMAT)} · ${won(spendInfo.maxAmount)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        Text(
            "발자취 · 하루 회고",
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant
        )
    }
}

@Composable
private fun QuoteBox(title: String, r: ReflectionDto, container: androidx.compose.ui.graphics.Color) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(container)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        Text(
            "${MOODS.firstOrNull { it.value == r.mood }?.emoji ?: ""} ${r.body.ifBlank { "(글은 남기지 않았어요)" }}",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}