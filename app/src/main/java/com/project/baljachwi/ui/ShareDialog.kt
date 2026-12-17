package com.project.baljachwi.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.project.baljachwi.data.remote.ShareApi
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment

private enum class Expiry(val label: String, val days: Int) {
    NONE("무제한", 0), DAY1("1일 뒤", 1), DAY7("7일 뒤", 7), DAY30("30일 뒤", 30)
}

private val PRIVACY_OPTIONS = listOf(0, 100, 200, 500, 1000)

private fun privacyLabel(m: Int) = when {
    m == 0 -> "끔"
    m >= 1000 -> "${m / 1000}km"
    else -> "${m}m"
}

private fun expiresAtFor(e: Expiry): Long =
    if (e.days == 0) 0L else System.currentTimeMillis() + e.days * 86_400_000L

private fun fmt(ms: Long): String =
    SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.KOREA).format(Date(ms))

@Composable
fun ShareDialog(tripId: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<ShareApi.State?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var newPrivacy by remember { mutableIntStateOf(0) }   // 새 링크를 만들 때 쓸 값
    var newExpiry by remember { mutableStateOf(Expiry.NONE) }
    var newStop by remember { mutableStateOf(false) }

    suspend fun refresh() {
        try {
            val s = ShareApi.load(tripId)
            state = s
            newPrivacy = s.privacyM
        } catch (e: Exception) {
            message = e.message ?: "불러오지 못했어요"
        }
    }

    fun run(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            message = null
            try {
                block()
                refresh()
            } catch (e: Exception) {
                message = e.message ?: "처리하지 못했어요"
            }
            busy = false
        }
    }

    LaunchedEffect(tripId) { refresh() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("공유 링크") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val s = state
                when {
                    s == null -> Text(message ?: "불러오는 중...")

                    !s.exists -> Text("아직 서버에 올라가지 않은 기록이에요. 설정 탭에서 '지금 동기화'를 한 뒤 다시 시도해 주세요.")

                    s.token == null -> {
                        Text(
                            "공유가 꺼져 있어요. 링크를 만들면 링크를 아는 누구나 이 기록의 경로와 마커 메모를 볼 수 있어요. " +
                                    "집이나 직장이 시작·끝점이라면 프라이버시 구역을 켜세요.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text("만료", style = MaterialTheme.typography.labelMedium)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Expiry.entries.forEach { e ->
                                FilterChip(selected = newExpiry == e, onClick = { newExpiry = e }, label = { Text(e.label) })
                            }
                        }
                        Text("프라이버시 구역 (시작·끝 주변 숨김)", style = MaterialTheme.typography.labelMedium)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PRIVACY_OPTIONS.forEach { m ->
                                FilterChip(selected = newPrivacy == m, onClick = { newPrivacy = m }, label = { Text(privacyLabel(m)) })
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Switch(checked = newStop, onCheckedChange = { newStop = it })
                            Text("기록이 끝나면 공유 중지", style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            "기록 중인 기록의 링크는 상대가 내 현재 위치를 실시간으로 볼 수 있어요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            enabled = !busy,
                            onClick = { run { ShareApi.enable(tripId, expiresAtFor(newExpiry), newPrivacy) } }
                        ) { Text(if (busy) "처리 중..." else "공유 링크 만들기") }
                    }

                    else -> {
                        val url = ShareApi.urlFor(s.token)
                        val expired = s.expiresAt > 0 && s.expiresAt <= System.currentTimeMillis()
                        SelectionContainer { Text(url) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("발자취 공유 링크", url))
                                message = "링크를 복사했어요"
                            }) { Text("복사") }
                            OutlinedButton(onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, url)
                                }
                                context.startActivity(Intent.createChooser(send, "공유"))
                            }) { Text("공유") }
                        }

                        Text(
                            "조회 ${s.viewCount}회" + if (s.lastViewedAt > 0) " · 마지막 ${fmt(s.lastViewedAt)}" else "",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            when {
                                s.expiresAt == 0L -> "만료: 없음"
                                expired -> "만료됨 (${fmt(s.expiresAt)})"
                                else -> "만료: ${fmt(s.expiresAt)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (expired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Expiry.entries.forEach { e ->
                                AssistChip(
                                    enabled = !busy,
                                    onClick = { run { ShareApi.update(tripId, expiresAtFor(e), null) } },
                                    label = { Text(e.label) }
                                )
                            }
                        }

                        Text("프라이버시 구역 (시작·끝 주변 숨김)", style = MaterialTheme.typography.labelMedium)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PRIVACY_OPTIONS.forEach { m ->
                                FilterChip(
                                    selected = s.privacyM == m,
                                    enabled = !busy,
                                    onClick = { run { ShareApi.update(tripId, null, m) } },
                                    label = { Text(privacyLabel(m)) }
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Switch(
                                checked = s.stopOnEnd,
                                enabled = !busy,
                                onCheckedChange = { v -> run { ShareApi.update(tripId, null, null, v) } }
                            )
                            Text("기록이 끝나면 공유 중지", style = MaterialTheme.typography.bodyMedium)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(enabled = !busy, onClick = { run { ShareApi.regenerate(tripId) } }) { Text("새 링크") }
                            TextButton(enabled = !busy, onClick = { run { ShareApi.disable(tripId) } }) { Text("공유 중지") }
                        }
                    }
                }
                message?.takeIf { state != null }?.let {
                    Text(it, color = MaterialTheme.colorScheme.tertiary)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기") } }
    )
}