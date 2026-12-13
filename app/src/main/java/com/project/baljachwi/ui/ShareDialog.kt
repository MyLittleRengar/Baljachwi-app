package com.project.baljachwi.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.project.baljachwi.data.remote.ShareApi
import kotlinx.coroutines.launch

@Composable
fun ShareDialog(tripId: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<ShareApi.State?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    suspend fun refresh() {
        try {
            state = ShareApi.load(tripId)
        } catch (e: Exception) {
            message = e.message ?: "불러오지 못했어요"
        }
    }

    fun change(enable: Boolean) {
        scope.launch {
            busy = true
            message = null
            try {
                if (enable) ShareApi.enable(tripId) else ShareApi.disable(tripId)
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val s = state
                when {
                    s == null -> Text(message ?: "불러오는 중...")
                    !s.exists -> Text("아직 서버에 올라가지 않은 기록이에요. 계정 탭에서 '지금 동기화'를 한 뒤 다시 시도해 주세요.")
                    s.token == null -> {
                        Text("공유가 꺼져 있어요. 링크를 만들면 링크를 아는 누구나 이 기록의 경로와 마커 메모를 볼 수 있어요. 집이나 직장 위치가 포함돼 있지 않은지 확인하세요.")
                        Button(enabled = !busy, onClick = { change(true) }) {
                            Text(if (busy) "처리 중..." else "공유 링크 만들기")
                        }
                    }
                    else -> {
                        val url = ShareApi.urlFor(s.token)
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
                        TextButton(enabled = !busy, onClick = { change(false) }) { Text("공유 중지") }
                    }
                }
                message?.takeIf { state != null }?.let {
                    Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기") } }
    )
}