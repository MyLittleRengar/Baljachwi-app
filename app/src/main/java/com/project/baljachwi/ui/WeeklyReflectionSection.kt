package com.project.baljachwi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.project.baljachwi.data.remote.ReflectionDto
import com.project.baljachwi.data.remote.ReflectionRepo
import com.project.baljachwi.data.remote.WeeklyDto
import com.project.baljachwi.data.remote.WeeklyRepo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/** 선택한 날이 속한 주(일~토)를 돌아보는 주간 회고. 서버에 바로 저장하므로 인터넷이 필요하다 */
@Composable
fun WeeklyReflectionSection(day: LocalDate, online: Boolean, refreshKey: Any) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    val weekStart = remember(day) { WeeklyRepo.weekStartOf(day) }
    val weekEnd = weekStart.plusDays(6)
    val thisWeek = remember { WeeklyRepo.weekStartOf(LocalDate.now()) }
    val future = weekStart.isAfter(thisWeek)

    var row by remember { mutableStateOf<WeeklyDto?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var week by remember { mutableStateOf<List<ReflectionDto>>(emptyList()) }

    var body by remember(weekStart, row?.id, row?.body) { mutableStateOf(row?.body ?: "") }

    // 이 주의 주간 회고 (서버)
    LaunchedEffect(weekStart, online) {
        loaded = false
        row = null
        notice = null
        if (online) {
            try {
                row = WeeklyRepo.get(weekStart)
                error = null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "주간 회고를 불러오지 못했어요"
            }
        }
        loaded = true
    }

    // 이 주의 하루 회고 요약 (기기)
    LaunchedEffect(weekStart, refreshKey) {
        week = try {
            ReflectionRepo.range(weekStart, weekEnd)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    val rated = week.mapNotNull { it.mood }
    val avgText = if (rated.isEmpty()) {
        null
    } else {
        val avg = rated.average()
        val m = MOODS[(avg.roundToInt() - 1).coerceIn(0, 4)]
        "평균 ${m.emoji} ${String.format(Locale.US, "%.1f", avg)}"
    }
    val topEmotion = week.flatMap { it.emotions }.groupingBy { it }.eachCount()
        .maxByOrNull { it.value }?.key?.let { k -> EMOTIONS.firstOrNull { it.key == k } }

    val dirty = body.trim() != (row?.body ?: "")
    val canSave = online && loaded && !busy && !future && dirty && body.isNotBlank()

    fun write(okMessage: String, block: suspend () -> Unit) {
        scope.launch {
            busy = true
            notice = null
            error = null
            try {
                block()
                row = WeeklyRepo.get(weekStart)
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

    Card(
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("주간 회고", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${weekStart.format(DAY_FORMAT)} ~ ${weekEnd.format(DAY_FORMAT)}" +
                            (if (weekStart == thisWeek) " · 이번 주" else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }

            Text(
                listOfNotNull(
                    "이 주 ${week.size}일 기록",
                    avgText,
                    topEmotion?.let { "가장 많이 느낀 감정 ${it.emoji} ${it.label}" }
                ).joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )

            when {
                future -> Text(
                    "아직 오지 않은 주예요. 그 주가 되면 돌아봐요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                !online -> Text(
                    "주간 회고는 인터넷에 연결되어 있을 때 쓸 수 있어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                else -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = cs.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "🗓️ ${WeeklyRepo.promptFor(weekStart)}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it.take(WeeklyRepo.MAX) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = loaded && !busy,
                        minLines = 4,
                        maxLines = 8,
                        placeholder = { Text("한 주를 돌아보며 자유롭게 적어보세요") },
                        supportingText = { Text("${body.length}/${WeeklyRepo.MAX}") }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        if (row != null) {
                            OutlinedButton(onClick = { confirmDelete = true }, enabled = !busy) { Text("삭제") }
                        }
                        Button(
                            onClick = { write("저장했어요") { WeeklyRepo.save(weekStart, body.trim()) } },
                            enabled = canSave
                        ) { Text(if (busy) "저장 중..." else "저장") }
                    }
                }
            }
            error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.error) }
            notice?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("주간 회고 삭제") },
            text = { Text("이 주의 주간 회고를 삭제할까요?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    write("삭제했어요") { WeeklyRepo.delete(weekStart) }
                }) { Text("삭제") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } }
        )
    }
}