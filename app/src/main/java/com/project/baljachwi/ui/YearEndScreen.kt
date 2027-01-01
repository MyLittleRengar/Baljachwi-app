package com.project.baljachwi.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.MoodInfo
import com.project.baljachwi.data.PlaceNamer
import com.project.baljachwi.data.PlaceStats
import com.project.baljachwi.data.TripInfo
import com.project.baljachwi.data.Visit
import com.project.baljachwi.data.YearEnd
import com.project.baljachwi.data.YearEndStats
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

private const val PAGES = 5

/** 서울~부산 도로 거리(약 325km). 거리를 비교해서 보여줄 때 쓴다 */
private const val SEOUL_BUSAN_M = 325_000.0

private data class PlaceRow(val name: String, val count: Int)

private data class YearEndData(val stats: YearEndStats, val places: List<PlaceRow>)

/** 기기에 저장된 기록과 회고로 1년 결산을 만든다 */
private suspend fun loadYearEnd(context: Context, year: Int): YearEndData = withContext(Dispatchers.IO) {
    val db = BaljachwiDatabase.get(context)
    val zone = ZoneId.systemDefault()
    val trips = db.tripDao().getAll().filter { it.deletedAt == null && it.endedAt != null }
    val inYear = trips.filter { Instant.ofEpochMilli(it.startedAt).atZone(zone).year == year }
    val moods = ReflectionRepo.range(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))
        .map { MoodInfo(it.day, it.mood) }

    val stats = YearEnd.build(
        year,
        inYear.map { TripInfo(it.id, it.name, it.startedAt, it.distanceMeters ?: 0.0) },
        moods,
        zone
    )

    // 많이 간 곳: 기록이 끝난(도착한) 지점을 150m 안에서 묶어 센다
    val visits = inYear.mapNotNull { t ->
        db.trackPointDao().lastOf(t.id)?.let { Visit(t.id, it.latitude, it.longitude, t.startedAt) }
    }
    val markers = db.placeMarkerDao().getTitled()
    val places = PlaceStats.cluster(visits).take(3).map { PlaceRow(PlaceNamer.name(context, it, markers), it.count) }
    YearEndData(stats, places)
}

@Composable
fun YearEndScreen(initialYear: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val thisYear = remember { LocalDate.now().year }

    var year by rememberSaveable { mutableIntStateOf(initialYear) }
    var data by remember { mutableStateOf<YearEndData?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var sharing by remember { mutableStateOf(false) }

    LaunchedEffect(year) {
        data = null
        error = null
        try {
            data = loadYearEnd(context, year)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "결산을 불러오지 못했어요"
        }
    }

    val pagerState = rememberPagerState(pageCount = { PAGES })
    val layers = List(PAGES) { rememberGraphicsLayer() }

    fun share(page: Int) {
        scope.launch {
            sharing = true
            try {
                val bitmap = layers[page].toImageBitmap().asAndroidBitmap()
                val file = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "share").apply { mkdirs() }
                    File(dir, "yearend-$year-${page + 1}.png").also { f ->
                        f.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
                    }
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(send, "연말 결산 공유"))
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
                title = { Text("연말 결산") },
                navigationIcon = { TextButton(onClick = onBack) { Text("← 뒤로") } },
                actions = {
                    TextButton(onClick = { year -= 1 }) { Text("‹") }
                    Text("$year", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { year += 1 }, enabled = year < thisYear) { Text("›") }
                }
            )
        }
    ) { padding ->
        val d = data
        Column(
            modifier = Modifier.padding(padding).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                error != null && d == null -> Text(
                    error ?: "",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.error
                )
                d == null -> Text(
                    "불러오는 중...",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
                d.stats.isEmpty -> Text(
                    "${year}년에는 아직 기록이 없어요.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
                else -> {
                    val containers = listOf(
                        cs.primaryContainer to cs.onPrimaryContainer,
                        cs.secondaryContainer to cs.onSecondaryContainer,
                        cs.tertiaryContainer to cs.onTertiaryContainer,
                        cs.secondaryContainer to cs.onSecondaryContainer,
                        cs.primaryContainer to cs.onPrimaryContainer
                    )
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        pageSpacing = 12.dp
                    ) { page ->
                        Box(Modifier.fillMaxSize().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            val [bg, fg] = containers[page]
                            CardFrame(layers[page], bg) {
                                when (page) {
                                    0 -> CoverPage(d.stats, fg)
                                    1 -> DistancePage(d.stats, fg)
                                    2 -> RecordPage(d.stats, fg)
                                    3 -> MoodPage(d.stats, fg)
                                    else -> PlacesPage(d.places, fg)
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        repeat(PAGES) { i ->
                            Box(
                                Modifier
                                    .padding(4.dp)
                                    .size(if (i == pagerState.currentPage) 10.dp else 8.dp)
                                    .clip(CircleShape)
                                    .background(if (i == pagerState.currentPage) cs.primary else cs.outlineVariant)
                            )
                        }
                    }
                    Button(
                        onClick = { share(pagerState.currentPage) },
                        enabled = !sharing,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                    ) { Text(if (sharing) "이미지 만드는 중..." else "이 카드를 이미지로 공유") }
                    error?.let {
                        Text(
                            it,
                            modifier = Modifier.padding(horizontal = 24.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.error
                        )
                    }
                    Box(Modifier.height(8.dp))
                }
            }
        }
    }
}

/** 카드 한 장의 틀. 이 영역 전체가 이미지로 만들어진다 */
@Composable
private fun CardFrame(layer: GraphicsLayer, container: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.8f)
            .drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            }
            .clip(RoundedCornerShape(28.dp))
            .background(container)
            .padding(28.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        content = content
    )
}

@Composable
private fun CoverPage(s: YearEndStats, fg: Color) {
    Text("한 해의 발자취", style = MaterialTheme.typography.titleMedium, color = fg.copy(alpha = 0.8f))
    Text("${s.year}", fontSize = 72.sp, fontWeight = FontWeight.Bold, color = fg)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("발자취 ${s.tripCount}번", style = MaterialTheme.typography.titleLarge, color = fg)
        Text("회고 ${s.reflectionDays}일", style = MaterialTheme.typography.titleLarge, color = fg)
    }
}

@Composable
private fun DistancePage(s: YearEndStats, fg: Color) {
    Text("올해 움직인 거리", style = MaterialTheme.typography.titleMedium, color = fg.copy(alpha = 0.8f))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(formatDistance(s.totalMeters), fontSize = 44.sp, fontWeight = FontWeight.Bold, color = fg)
        Text(
            if (s.totalMeters >= 10_000) {
                "서울~부산(약 325km)의 ${String.format(Locale.US, "%.1f", s.totalMeters / SEOUL_BUSAN_M)}배예요"
            } else {
                "한 걸음씩 차곡차곡 쌓았어요"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = fg
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val max = (s.monthlyMeters.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
        Row(
            modifier = Modifier.fillMaxWidth().height(88.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            s.monthlyMeters.forEach { m ->
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(if (m > 0) (m / max).toFloat().coerceIn(0.06f, 1f) else 0.02f)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(fg.copy(alpha = if (m > 0) 0.9f else 0.25f))
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (1..12).forEach { m ->
                Text(
                    "$m",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = fg.copy(alpha = 0.8f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
        s.busiestMonth?.let { m ->
            Text(
                "가장 많이 움직인 달: ${m}월 (${formatDistance(s.monthlyMeters[m - 1])})",
                style = MaterialTheme.typography.bodySmall,
                color = fg
            )
        }
    }
}

@Composable
private fun RecordPage(s: YearEndStats, fg: Color) {
    Text("올해의 기록", style = MaterialTheme.typography.titleMedium, color = fg.copy(alpha = 0.8f))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("${s.tripCount}번", fontSize = 56.sp, fontWeight = FontWeight.Bold, color = fg)
        Text("${s.activeDays}일 동안 움직였어요", style = MaterialTheme.typography.titleMedium, color = fg)
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("가장 멀리 간 기록", style = MaterialTheme.typography.labelLarge, color = fg.copy(alpha = 0.8f))
        val l = s.longest
        if (l != null) {
            Text(
                l.name,
                style = MaterialTheme.typography.titleMedium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${formatDistance(l.meters)} · ${l.date.format(DAY_FORMAT)}",
                style = MaterialTheme.typography.bodyMedium,
                color = fg
            )
        } else {
            Text("-", style = MaterialTheme.typography.titleMedium, color = fg)
        }
    }
}

@Composable
private fun MoodPage(s: YearEndStats, fg: Color) {
    Text("올해의 기분", style = MaterialTheme.typography.titleMedium, color = fg.copy(alpha = 0.8f))
    val avg = s.avgMood
    if (avg != null) {
        val m = MOODS[(avg.roundToInt() - 1).coerceIn(0, 4)]
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(m.emoji, fontSize = 64.sp)
            Text(
                "평균 ${String.format(Locale.US, "%.1f", avg)}",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Text("회고 ${s.reflectionDays}일", style = MaterialTheme.typography.bodyMedium, color = fg)
        }
    } else {
        Text("기분을 기록한 날이 아직 없어요", style = MaterialTheme.typography.titleMedium, color = fg)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            MOODS.mapIndexed { i, m -> "${m.emoji} ${s.moodDist[i]}" }.joinToString("   "),
            style = MaterialTheme.typography.bodyMedium,
            color = fg
        )
        s.bestMoodMonth?.let { [month, a] ->
            Text(
                "가장 기분 좋았던 달: ${month}월 (평균 ${String.format(Locale.US, "%.1f", a)})",
                style = MaterialTheme.typography.bodySmall,
                color = fg
            )
        }
    }
}

@Composable
private fun PlacesPage(places: List<PlaceRow>, fg: Color) {
    Text("가장 많이 도착한 곳", style = MaterialTheme.typography.titleMedium, color = fg.copy(alpha = 0.8f))
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (places.isEmpty()) {
            Text("장소를 꼽기에는 기록이 아직 부족해요", style = MaterialTheme.typography.titleMedium, color = fg)
        } else {
            places.forEachIndexed { i, p ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = fg)
                    Column(Modifier.weight(1f)) {
                        Text(
                            p.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = fg,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("${p.count}번", style = MaterialTheme.typography.bodyMedium, color = fg)
                    }
                }
            }
        }
    }
    Text(
        "기록이 끝난 지점을 기준으로 세었어요",
        style = MaterialTheme.typography.bodySmall,
        color = fg.copy(alpha = 0.8f)
    )
}