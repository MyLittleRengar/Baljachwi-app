package com.project.baljachwi.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.project.baljachwi.data.remote.BackupRow
import com.project.baljachwi.data.remote.BackupWeekly
import com.project.baljachwi.data.remote.ReflectBackup
import com.project.baljachwi.data.remote.ReflectionRepo
import com.project.baljachwi.data.remote.WeeklyDto
import com.project.baljachwi.data.remote.WeeklyRepo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** 설정 화면에 들어가는 회고 내보내기·가져오기 버튼 */
@Composable
fun ReflectBackupButtons() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val online by rememberIsOnline()

    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    var importRows by remember { mutableStateOf<List<BackupRow>?>(null) }
    var importWeekly by remember { mutableStateOf<List<BackupWeekly>>(emptyList()) }
    var importSkipped by remember { mutableIntStateOf(0) }

    // 만들어 둔 내용을 사용자가 고른 위치의 파일에 쓴다
    fun writeTo(uri: Uri?) {
        val bytes = pending
        pending = null
        if (uri == null || bytes == null) return
        scope.launch {
            message = try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }
                "저장했어요"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                "저장하지 못했어요"
            }
        }
    }

    val saveMd = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { writeTo(it) }
    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { writeTo(it) }
    val saveJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { writeTo(it) }

    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                message = null
                try {
                    val text = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    } ?: error("read")
                    val parsed = ReflectBackup.parse(text)
                    if (parsed.rows.isEmpty() && parsed.weekly.isEmpty()) {
                        message = "가져올 회고가 없어요"
                    } else {
                        importSkipped = parsed.skipped
                        importWeekly = parsed.weekly
                        importRows = parsed.rows
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    message = "백업 파일을 읽지 못했어요. 앱이나 웹에서 내보낸 JSON 파일인지 확인해 주세요"
                }
            }
        }
    }

    fun export(kind: String) {
        scope.launch {
            busy = true
            message = null
            try {
                val rows = ReflectionRepo.all()
                if (rows.isEmpty()) {
                    message = "내보낼 회고가 없어요"
                    return@launch
                }
                // 주간 회고는 서버에 있어서, 인터넷이 없으면 빼고 내보낸다
                var weeklyMissing = false
                val weekly: List<WeeklyDto> = if (kind == "csv") {
                    emptyList()
                } else {
                    try {
                        WeeklyRepo.all()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        weeklyMissing = true
                        emptyList()
                    }
                }
                if (weeklyMissing) message = "인터넷이 없어서 주간 회고는 빼고 내보내요"
                val stamp = LocalDate.now().toString()
                when (kind) {
                    "md" -> {
                        pending = ReflectBackup.toMarkdown(rows, weekly).toByteArray(Charsets.UTF_8)
                        saveMd.launch("회고록-$stamp.md")
                    }
                    "csv" -> {
                        pending = ReflectBackup.toCsv(rows).toByteArray(Charsets.UTF_8)
                        saveCsv.launch("회고록-$stamp.csv")
                    }
                    else -> {
                        pending = ReflectBackup.toJson(rows, weekly).toByteArray(Charsets.UTF_8)
                        saveJson.launch("회고록-백업-$stamp.json")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message = "회고를 내보내지 못했어요"
            } finally {
                busy = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { export("md") }, enabled = !busy, modifier = Modifier.weight(1f)) {
                Text("마크다운")
            }
            OutlinedButton(onClick = { export("csv") }, enabled = !busy, modifier = Modifier.weight(1f)) {
                Text("CSV")
            }
            OutlinedButton(onClick = { export("json") }, enabled = !busy, modifier = Modifier.weight(1f)) {
                Text("JSON 백업")
            }
        }
        OutlinedButton(
            onClick = { openFile.launch(arrayOf("application/json", "text/plain", "*/*")) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("백업 파일 가져오기") }
        if (!online) {
            Text(
                "인터넷이 없어도 하루 회고는 내보내고 가져올 수 있어요. 주간 회고는 인터넷이 필요해요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    importRows?.let { rows ->
        val weekly = importWeekly
        AlertDialog(
            onDismissRequest = { importRows = null },
            title = { Text("백업 가져오기") },
            text = {
                val range = if (rows.isNotEmpty()) "(${rows.first().day} ~ ${rows.last().day})" else ""
                val weeklyText = if (weekly.isNotEmpty()) " 주간 회고 ${weekly.size}주" else ""
                Text(
                    "하루 회고 ${rows.size}일치$range" + (if (weekly.isNotEmpty()) "와$weeklyText" else "") +
                            "를 가져올까요?" +
                            (if (importSkipped > 0) "\n형식이 맞지 않아 ${importSkipped}건은 건너뛰어요." else "") +
                            "\n같은 날짜(주)의 기존 회고는 가져온 내용으로 바뀌고, 다른 회고는 지워지지 않아요."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    importRows = null
                    scope.launch {
                        busy = true
                        message = try {
                            ReflectionRepo.importRows(rows)
                            if (weekly.isEmpty()) {
                                "${rows.size}일치를 가져왔어요"
                            } else {
                                try {
                                    WeeklyRepo.importAll(weekly)
                                    "${rows.size}일치와 주간 회고 ${weekly.size}주를 가져왔어요"
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    "하루 회고 ${rows.size}일치는 가져왔어요. 주간 회고는 인터넷이 필요해서 가져오지 못했어요"
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            "가져오지 못했어요"
                        } finally {
                            busy = false
                        }
                    }
                }) { Text("가져오기") }
            },
            dismissButton = { TextButton(onClick = { importRows = null }) { Text("취소") } }
        )
    }
}