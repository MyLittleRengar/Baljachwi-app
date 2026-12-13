package com.project.baljachwi.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kakao.vectormap.LatLng
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.TrackCleaner
import com.project.baljachwi.data.TrackPoint
import com.project.baljachwi.data.TripEditor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class EditMode(val label: String) {
    TRIM("앞뒤 자르기"), DELETE_RANGE("구간 삭제")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripEditScreen(tripId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }
    val scope = rememberCoroutineScope()
    val markers by remember(tripId) { db.placeMarkerDao().observeByTrip(tripId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var points by remember { mutableStateOf<List<TrackPoint>>(emptyList()) }
    suspend fun reload() {
        points = db.trackPointDao().getByTrip(tripId)
    }
    LaunchedEffect(tripId) { reload() }

    val last = (points.size - 1).coerceAtLeast(0)
    var range by remember(points.size) { mutableStateOf(0f..last.toFloat()) }
    var committed by remember(points.size) { mutableStateOf(0f..last.toFloat()) }
    // 슬라이더를 움직이는 동안은 지도를 다시 그리지 않고, 멈추면 반영
    LaunchedEffect(range) {
        delay(200)
        committed = range
    }

    var mode by remember { mutableStateOf(EditMode.TRIM) }
    var outliers by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var confirmApply by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val a = committed.start.roundToInt().coerceIn(0, last)
    val b = committed.endInclusive.roundToInt().coerceIn(a, last)

    // 남는 점과 지워지는 점
    val result = remember(points, a, b, mode, outliers) {
        when {
            points.size < 2 -> points to emptyList()
            outliers.isNotEmpty() ->
                TripEditor.removeIndices(points, outliers) to points.filterIndexed { i, _ -> i in outliers }
            mode == EditMode.TRIM ->
                TripEditor.trim(points, a, b) to (points.subList(0, a) + points.subList(b + 1, points.size))
            else ->
                TripEditor.deleteRange(points, a, b) to points.subList(a, b + 1)
        }
    }
    val kept = result.first
    val removed = result.second

    // 지도에는 점을 줄여서 보여줌 (수만 개를 다시 그리면 느려서)
    val shownKept = remember(kept) { sample(kept, 3000) }
    val ghost = remember(removed) {
        sample(removed, 300).map { LatLng.from(it.latitude, it.longitude) }
    }

    fun timeText(i: Int): String =
        if (points.isEmpty()) "-"
        else SimpleDateFormat("HH:mm:ss", Locale.KOREA).format(Date(points[i.coerceIn(0, last)].recordedAt))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("기록 편집") },
                navigationIcon = { TextButton(onClick = onBack) { Text("← 닫기") } }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            TripMap(
                tripId = tripId,
                points = emptyList<TrackPoint>() + shownKept.map { it.copy(tripId = tripId) },
                markers = markers,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                fitAll = true,
                ghostPoints = ghost
            )

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (points.size < 2) {
                    Text("편집할 점이 부족해요.")
                } else if (outliers.isNotEmpty()) {
                    Text(
                        "튄 점 ${outliers.size}개를 찾았어요. 지도의 빨간 점이 지워질 점이에요.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = !busy, onClick = { confirmApply = true }) { Text("적용") }
                        OutlinedButton(onClick = { outliers = emptySet() }) { Text("취소") }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EditMode.entries.forEach { m ->
                            FilterChip(
                                selected = mode == m,
                                onClick = { mode = m },
                                label = { Text(m.label) }
                            )
                        }
                    }
                    Text(
                        "선택 구간 ${timeText(range.start.roundToInt())} ~ ${timeText(range.endInclusive.roundToInt())}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    RangeSlider(
                        value = range,
                        onValueChange = { range = it },
                        valueRange = 0f..last.toFloat()
                    )
                    Text(
                        "남는 점 ${kept.size}개 · 지워지는 점 ${removed.size}개 (전체 ${points.size}개)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !busy && kept.size >= 2 && removed.isNotEmpty(),
                            onClick = { confirmApply = true }
                        ) { Text("적용") }
                        OutlinedButton(onClick = {
                            val found = TrackCleaner.findOutliers(points)
                            if (found.isEmpty()) {
                                Toast.makeText(context, "튄 점이 없어요", Toast.LENGTH_SHORT).show()
                            } else {
                                outliers = found
                            }
                        }) { Text("튄 점 자동 정리") }
                    }
                }
            }
        }
    }

    if (confirmApply) {
        AlertDialog(
            onDismissRequest = { confirmApply = false },
            title = { Text("편집 적용") },
            text = {
                Text(
                    "점 ${removed.size}개를 지우고 ${kept.size}개를 남겨요. 되돌릴 수 없고 서버에도 반영돼요. " +
                            "걱정되면 먼저 상세 화면의 내보내기로 백업해 두세요."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmApply = false
                    scope.launch {
                        busy = true
                        try {
                            TripEditor.applyPoints(context, tripId, kept)
                            outliers = emptySet()
                            reload()
                            Toast.makeText(context, "적용했어요", Toast.LENGTH_SHORT).show()
                        } catch (e: Exception) {
                            Toast.makeText(context, "적용하지 못했어요", Toast.LENGTH_SHORT).show()
                        }
                        busy = false
                    }
                }) { Text("적용") }
            },
            dismissButton = { TextButton(onClick = { confirmApply = false }) { Text("취소") } }
        )
    }
}

private fun <T> sample(list: List<T>, max: Int): List<T> {
    if (list.size <= max) return list
    val step = (list.size + max - 1) / max
    return list.filterIndexed { i, _ -> i % step == 0 || i == list.lastIndex }
}