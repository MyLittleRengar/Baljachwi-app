package com.project.baljachwi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.Trip
import com.project.baljachwi.data.remote.ReflectionDto
import com.project.baljachwi.data.remote.ReflectionRepo
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import com.project.baljachwi.data.remote.ChagokRepo
import com.project.baljachwi.data.remote.ChagokTx
import com.project.baljachwi.data.remote.WeatherRepo

// ---------- 자주 나온 말 (웹과 같은 방식) ----------

private val STOP = setOf(
    "오늘", "하루", "너무", "정말", "진짜", "그냥", "많이", "조금", "이제", "아주", "다시", "같이", "계속",
    "그리고", "그래서", "하지만", "때문", "생각", "느낌", "우리", "정도", "하나", "어제", "내일", "나는", "내가",
    "저는", "제가", "그런", "이런", "저런", "있는", "없는", "같은", "하는", "되는", "있었", "없었", "그래도"
)

// 긴 조사부터 먼저 확인한다
private val PARTICLES = listOf(
    "에서는", "에서도", "으로는", "까지는", "이라는", "에게서", "에서", "에게", "으로", "까지", "부터", "처럼",
    "보다", "이랑", "하고", "이나", "이고", "이라", "라는", "한테", "은", "는", "을", "를", "에", "의", "와", "과",
    "도", "만", "로", "랑"
)

// "공부했다", "운동해서"처럼 명사에 붙은 동사 꼬리 (떼어내고 명사만 센다)
private val VERB_TAILS = listOf("했습니다", "했어요", "했는데", "했다", "했고", "해서", "하러", "하는", "한다")

// 그래도 남는 동사·형용사 끝맺음은 명사가 아니라고 보고 거른다
private val ENDINGS = listOf("다", "요", "네", "죠", "고", "며", "서", "니", "까", "지")

private val WORD_SPLIT = Regex("[^가-힣a-zA-Z0-9]+")

private fun stem(token: String): String {
    var w = token
    for (t in VERB_TAILS) {
        if (w.endsWith(t) && w.length - t.length >= 2) {
            w = w.dropLast(t.length)
            break
        }
    }
    if (w.length >= 3) {
        for (p in PARTICLES) {
            if (w.endsWith(p) && w.length - p.length >= 2) return w.dropLast(p.length)
        }
    }
    return w
}

/** 회고 글에서 자주 나온 말을 센다. 간단한 방식이라 완벽하지는 않다 */
private fun topWords(bodies: List<String>, limit: Int = 14): List<Pair<String, Int>> {
    val perBody = bodies.map { body ->
        body.split(WORD_SPLIT).filter { it.length >= 2 }.mapNotNull { raw ->
            val w = stem(raw)
            when {
                w.length < 2 -> null
                ENDINGS.any { w.endsWith(it) } -> null
                w in STOP || w.all { it.isDigit() } -> null
                else -> w
            }
        }
    }
    // "커피가"처럼 가·이가 붙은 말은, 붙지 않은 "커피"가 다른 곳에 나올 때만 합친다
    val known = perBody.flatten().toSet()
    val merged = perBody.map { words ->
        words.map { w ->
            if (w.length >= 3 && (w.endsWith("가") || w.endsWith("이"))) {
                val base = w.dropLast(1)
                if (base.length >= 2 && base in known) base else w
            } else w
        }
    }
    val count = HashMap<String, Int>()
    merged.forEach { words -> words.toSet().forEach { count[it] = (count[it] ?: 0) + 1 } } // 한 글에서 여러 번 나와도 1번
    return count.entries
        .filter { it.value >= 2 }
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .take(limit)
        .map { it.key to it.value }
}

// ---------- 패턴 인사이트 ----------

private val WEEKDAYS = listOf("일", "월", "화", "수", "목", "금", "토")

private data class WeekdayStat(val label: String, val avg: Double?, val n: Int, val best: Boolean)
private data class EmotionMood(val key: String, val avg: Double, val n: Int)

private data class WeatherMood(val group: WeatherRepo.Group, val avg: Double?, val n: Int)

private data class SpendingMood(val highAvg: Double?, val highN: Int, val lowAvg: Double?, val lowN: Int)

private data class Insights(
    val ratedDays: Int,
    val weekday: List<WeekdayStat>,
    val movedAvg: Double?,
    val movedN: Int,
    val stillAvg: Double?,
    val stillN: Int,
    val emotionMoods: List<EmotionMood>,
    val words: List<Pair<String, Int>>,
    val spending: SpendingMood?,
    val weatherMood: List<WeatherMood>?,
    val highlights: List<String>
)

private fun fix(v: Double): String = String.format(Locale.US, "%.1f", v)

private fun buildInsights(
    rows: List<ReflectionDto>,
    trips: List<Trip>,
    days: Int,
    txs: List<ChagokTx>?,
    weather: Map<LocalDate, WeatherRepo.DayWeather>?
): Insights {
    val zone = ZoneId.systemDefault()
    val cutoff = LocalDate.now().minusDays((days - 1).toLong()).toString()
    val refl = rows.filter { it.day >= cutoff }
    val rated = refl.filter { it.mood != null }

    fun avg(xs: List<Int>): Double? = if (xs.isEmpty()) null else xs.average()

    // 요일별 평균 기분
    val byWd = WEEKDAYS.mapIndexed { i, label ->
        val moods = rated.filter { LocalDate.parse(it.day).dayOfWeek.value % 7 == i }.mapNotNull { it.mood }
        Triple(label, avg(moods), moods.size)
    }
    val eligible = byWd.filter { it.third >= 2 && it.second != null }
    val bestAvg = eligible.mapNotNull { it.second }.maxOrNull()
    val weekday = byWd.map { [label, a, n] -> WeekdayStat(label, a, n, bestAvg != null && n >= 2 && a == bestAvg) }

    // 발자취를 남긴 날 vs 남기지 않은 날
    val movedDays = trips
        .filter { it.endedAt != null && (it.distanceMeters ?: 0.0) > 0 }
        .map { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate().toString() }
        .toSet()
    val moved = rated.filter { it.day in movedDays }.mapNotNull { it.mood }
    val still = rated.filter { it.day !in movedDays }.mapNotNull { it.mood }
    val movedAvg = avg(moved)
    val stillAvg = avg(still)

    // 지출이 많은 날 vs 적은 날 (가계부가 연결된 경우, 분석 기간 안의 지출만 사용)
    val spending: SpendingMood? = txs?.let { list ->
        val byDay = HashMap<String, Long>()
        list.filter { it.type == "expense" }.forEach {
            val d = Instant.ofEpochMilli(it.epochMs).atZone(zone).toLocalDate().toString()
            if (d >= cutoff) byDay[d] = (byDay[d] ?: 0L) + it.amount
        }
        val sortedSpend = byDay.values.sorted()
        if (sortedSpend.size < 4) {
            null
        } else {
            val median = sortedSpend[sortedSpend.size / 2]
            val high = rated.filter { (byDay[it.day] ?: 0L) > median }.mapNotNull { it.mood }
            val low = rated.filter { (byDay[it.day] ?: 0L) <= median }.mapNotNull { it.mood }
            SpendingMood(avg(high), high.size, avg(low), low.size)
        }
    }

    // 감정별 평균 기분 (3번 이상 고른 감정만)
    val emoMap = HashMap<String, MutableList<Int>>()
    rated.forEach { r -> r.mood?.let { m -> r.emotions.forEach { k -> emoMap.getOrPut(k) { mutableListOf() }.add(m) } } }
    val emotionMoods = emoMap.entries
        .filter { it.value.size >= 3 }
        .map { EmotionMood(it.key, it.value.average(), it.value.size) }
        .sortedByDescending { it.avg }

    // 날씨별 평균 기분 (기준 위치의 날씨로 비교하는 참고용 값)
    val weatherMood: List<WeatherMood>? = weather?.let { wm ->
        WeatherRepo.Group.entries.map { g ->
            val moods = rated.filter {
                val w = wm[LocalDate.parse(it.day)]
                w != null && WeatherRepo.info(w.code).group == g
            }.mapNotNull { it.mood }
            WeatherMood(g, avg(moods), moods.size)
        }
    }

    val words = topWords(refl.map { it.body })

    // 한눈에 보기 문장 (원인이 아니라 경향만 말한다)
    val highlights = mutableListOf<String>()
    if (rated.size >= 7 && eligible.isNotEmpty()) {
        val hi = eligible.first { it.second == bestAvg }
        val loAvg = eligible.mapNotNull { it.second }.min()
        val lo = eligible.first { it.second == loAvg }
        hi.second?.let { highlights += "${hi.first}요일에 기분이 가장 좋은 편이에요 (평균 ${fix(it)})" }
        if (lo.first != hi.first) lo.second?.let { highlights += "${lo.first}요일은 가장 낮은 편이에요 (평균 ${fix(it)})" }
        if (moved.size >= 3 && still.size >= 3 && movedAvg != null && stillAvg != null &&
            kotlin.math.abs(movedAvg - stillAvg) >= 0.2
        ) {
            highlights += "발자취를 남긴 날의 평균 기분은 ${fix(movedAvg)}, 남기지 않은 날은 ${fix(stillAvg)}이에요"
        }
        if (spending != null && spending.highN >= 3 && spending.lowN >= 3 &&
            spending.highAvg != null && spending.lowAvg != null &&
            kotlin.math.abs(spending.highAvg - spending.lowAvg) >= 0.2
        ) {
            highlights += "지출이 많은 날의 평균 기분은 ${fix(spending.highAvg)}, 적은 날은 ${fix(spending.lowAvg)}이에요"
        }
        val clear = weatherMood?.firstOrNull { it.group == WeatherRepo.Group.CLEAR }
        val wet = weatherMood?.firstOrNull { it.group == WeatherRepo.Group.WET }
        if (clear != null && wet != null && clear.n >= 3 && wet.n >= 3 &&
            clear.avg != null && wet.avg != null && kotlin.math.abs(clear.avg - wet.avg) >= 0.3
        ) {
            highlights += "맑은 날의 평균 기분은 ${fix(clear.avg)}, 비·눈 오는 날은 ${fix(wet.avg)}이에요"
        }
        emotionMoods.firstOrNull()?.let { top ->
            val e = EMOTIONS.firstOrNull { it.key == top.key }
            highlights += "${e?.emoji ?: ""} ${e?.label ?: top.key}을(를) 느낀 날의 평균 기분이 ${fix(top.avg)}로 가장 높아요"
        }
    }

    return Insights(
        ratedDays = rated.size,
        weekday = weekday,
        movedAvg = movedAvg,
        movedN = moved.size,
        stillAvg = stillAvg,
        stillN = still.size,
        emotionMoods = emotionMoods,
        words = words,
        spending = spending,
        weatherMood = weatherMood,
        highlights = highlights
    )
}

@Composable
fun InsightsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val online by rememberIsOnline()
    val cs = MaterialTheme.colorScheme

    var days by rememberSaveable { mutableIntStateOf(90) }
    var rows by remember { mutableStateOf<List<ReflectionDto>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // 최근 1년치 회고를 가져온 뒤 기간별로 거른다
    LaunchedEffect(online) {
        loaded = false
        try {
            val today = LocalDate.now()
            rows = ReflectionRepo.range(today.minusDays(364), today)
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "회고를 불러오지 못했어요. 인터넷 연결을 확인해 주세요"
        }
        loaded = true
    }

    val db = remember { BaljachwiDatabase.get(context) }
    val allTrips by remember { db.tripDao().observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    // 가계부가 연결되어 있으면 최근 1년의 지출도 가져온다
    val chagokReady = rememberChagokReady()
    var txs by remember { mutableStateOf<List<ChagokTx>?>(null) }
    LaunchedEffect(chagokReady) {
        txs = if (chagokReady) {
            try {
                val t = LocalDate.now()
                ChagokRepo.range(t.minusDays(364), t)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
    }
    // 최근 1년의 날씨 (기준 위치 한 곳의 날씨. 불러오지 못하면 null)
    var weather by remember { mutableStateOf<Map<LocalDate, WeatherRepo.DayWeather>?>(null) }
    LaunchedEffect(Unit) {
        weather = try {
            val today = LocalDate.now()
            WeatherRepo.range(WeatherRepo.baseLocation(db), today.minusDays(364), today)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    val ins = remember(rows, allTrips, days, txs, weather) { buildInsights(rows, allTrips, days, txs, weather) }
    val maxWord = ins.words.firstOrNull()?.second ?: 1

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("패턴 인사이트") },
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30 to "최근 30일", 90 to "최근 90일", 365 to "최근 1년").forEach { [d, label] ->
                    FilterChip(selected = days == d, onClick = { days = d }, label = { Text(label) })
                }
            }

            if (!online) {
                Text(
                    "인터넷에 연결되어 있지 않아 회고를 불러올 수 없어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.error
                )
            }
            error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.error) }

            if (!loaded) {
                Text("불러오는 중...", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            } else {
                InsightCard("한눈에 보기") {
                    if (ins.highlights.isNotEmpty()) {
                        ins.highlights.forEach { Text("💡 $it", style = MaterialTheme.typography.bodyMedium) }
                    } else {
                        Text(
                            "기분을 기록한 날이 7일 이상 쌓이면 패턴이 보여요. 지금까지 ${ins.ratedDays}일 기록했어요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                InsightCard("요일별 평균 기분") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ins.weekday.forEach { w ->
                            Column(
                                Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    w.avg?.let { fix(it) } ?: "-",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(88.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(cs.surfaceVariant),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    if (w.avg != null) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight((w.avg / 5.0).toFloat().coerceIn(0.05f, 1f))
                                                .background(if (w.best) cs.primary else cs.primary.copy(alpha = 0.55f))
                                        )
                                    }
                                }
                                Text(w.label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                InsightCard("움직임과 기분") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        InsightStat("발자취를 남긴 날", ins.movedAvg?.let { fix(it) } ?: "-", "${ins.movedN}일", Modifier.weight(1f))
                        InsightStat("남기지 않은 날", ins.stillAvg?.let { fix(it) } ?: "-", "${ins.stillN}일", Modifier.weight(1f))
                    }
                }

                InsightCard("지출과 기분") {
                    val sp = ins.spending
                    if (sp != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            InsightStat("지출이 많은 날", sp.highAvg?.let { fix(it) } ?: "-", "${sp.highN}일", Modifier.weight(1f))
                            InsightStat("지출이 적은 날", sp.lowAvg?.let { fix(it) } ?: "-", "${sp.lowN}일", Modifier.weight(1f))
                        }
                    } else {
                        Text(
                            if (chagokReady) {
                                "지출 기록이 더 쌓이면 비교해서 보여드려요."
                            } else {
                                "가계부를 연결하면 지출이 많은 날과 적은 날의 기분을 비교해요. 회고 탭의 '이 날의 지출'에서 연결할 수 있어요."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                InsightCard("날씨와 기분") {
                    val wm = ins.weatherMood
                    if (wm != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            wm.forEach { g ->
                                InsightStat(
                                    "${g.group.emoji} ${g.group.label}인 날",
                                    g.avg?.let { fix(it) } ?: "-",
                                    "${g.n}일",
                                    Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        Text(
                            "날씨를 불러오지 못했어요. 인터넷에 연결된 뒤 다시 열어 주세요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Text(
                        "최근 발자취의 출발 지점(대략적인 위치)을 기준으로 한 날씨예요. 위치와 날짜만 날씨 서비스(Open-Meteo)에 보내요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }

                InsightCard("감정별 평균 기분") {
                    if (ins.emotionMoods.isNotEmpty()) {
                        ins.emotionMoods.forEachIndexed { i, e ->
                            if (i > 0) HorizontalDivider(color = cs.outlineVariant)
                            val emo = EMOTIONS.firstOrNull { it.key == e.key }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${emo?.emoji ?: ""} ${emo?.label ?: e.key}", Modifier.weight(1f))
                                Text("${e.n}번", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                Text(fix(e.avg), style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    } else {
                        Text(
                            "같은 감정을 3번 이상 고르면 이 감정을 느낀 날의 평균 기분이 나와요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                InsightCard("자주 나온 말") {
                    if (ins.words.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ins.words.forEach { [w, n] ->
                                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        w,
                                        fontSize = (13 + n.toFloat() / maxWord * 9).sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text("$n", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                }
                            }
                        }
                    } else {
                        Text(
                            "회고 글이 더 쌓이면 자주 쓴 말을 모아서 보여드려요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Text(
                        "간단한 방식으로 뽑은 것이라 완벽하지 않을 수 있어요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }

                Text(
                    "위 내용은 기록에서 나타난 경향일 뿐, 원인을 뜻하지는 않아요. 기록이 적을수록 우연일 수 있어요.",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun InsightCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun InsightStat(label: String, value: String, sub: String, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .heightIn(min = 88.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(cs.surfaceVariant)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(sub, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    }
}