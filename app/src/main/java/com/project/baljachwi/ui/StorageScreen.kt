package com.project.baljachwi.ui

import android.content.Intent
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.project.baljachwi.data.BackupManager
import com.project.baljachwi.data.BackupWorker
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.CleanPlan
import com.project.baljachwi.data.StorageCleaner
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }
    val scope = rememberCoroutineScope()

    // ---- 사용 현황 ----
    var tripCount by remember { mutableIntStateOf(0) }
    var pointCount by remember { mutableIntStateOf(0) }
    var dbBytes by remember { mutableLongStateOf(0L) }

    suspend fun refreshUsage() {
        tripCount = db.tripDao().countAll()
        pointCount = db.trackPointDao().countAll()
        val f = context.getDatabasePath("baljachwi.db")
        dbBytes = listOf(f, File(f.path + "-wal"), File(f.path + "-shm"))
            .sumOf { if (it.exists()) it.length() else 0L }
    }
    LaunchedEffect(Unit) { refreshUsage() }

    // ---- 점 줄이기 ----
    var ageDays by remember { mutableIntStateOf(90) }
    var tolerance by remember { mutableIntStateOf(10) }
    var plan by remember { mutableStateOf<CleanPlan?>(null) }
    var working by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<String?>(null) }
    var confirmClean by remember { mutableStateOf(false) }

    // ---- 백업 ----
    var folder by remember { mutableStateOf(BackupManager.folderUri(context)) }
    var folderName by remember { mutableStateOf(BackupManager.folderName(context)) }
    var lastBackup by remember { mutableLongStateOf(BackupManager.lastBackupAt(context)) }
    var backupBusy by remember { mutableStateOf(false) }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            BackupManager.setFolder(context, uri)
            BackupWorker.schedule(context)
            folder = uri
            folderName = BackupManager.folderName(context)
        }
    }

    val zipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupBusy = true
                try {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("파일을 열 수 없어요")
                    val n = BackupManager.writeZip(context, out)
                    Toast.makeText(context, "기록 ${n}개를 저장했어요", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, e.message ?: "저장하지 못했어요", Toast.LENGTH_LONG).show()
                }
                backupBusy = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("저장 공간·백업") },
                navigationIcon = { TextButton(onClick = onBack) { Text("← 설정") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 사용 현황
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("사용 현황", style = MaterialTheme.typography.titleMedium)
                Text("기록 ${tripCount}개 · 점 ${pointCount}개")
                Text(
                    "기기 데이터베이스 ${Formatter.formatShortFileSize(context, dbBytes)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            // 점 줄이기
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("저장 공간 정리 (점 줄이기)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "오래된 기록의 점을 줄여서 모양은 거의 그대로 두고 용량을 줄여요. 줄인 점은 되돌릴 수 없으니 먼저 아래에서 백업을 해 두세요. 거리가 1% 안팎으로 달라질 수 있어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("대상", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30 to "30일 이전", 90 to "90일 이전", 180 to "180일 이전", 365 to "1년 이전").forEach { (d, label) ->
                        FilterChip(
                            selected = ageDays == d,
                            onClick = { ageDays = d; plan = null },
                            label = { Text(label) }
                        )
                    }
                }
                Text("허용 오차", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 20).forEach { t ->
                        FilterChip(
                            selected = tolerance == t,
                            onClick = { tolerance = t; plan = null },
                            label = { Text("${t}m") }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = !working,
                        onClick = {
                            scope.launch {
                                working = true
                                progress = "계산 중..."
                                plan = StorageCleaner.plan(context, ageDays, tolerance.toDouble())
                                progress = null
                                working = false
                            }
                        }
                    ) { Text("미리 계산") }
                    plan?.let { p ->
                        if (p.trips.isNotEmpty()) {
                            Button(enabled = !working, onClick = { confirmClean = true }) { Text("정리 실행") }
                        }
                    }
                }
                val p = plan
                when {
                    progress != null -> Text(progress!!)
                    p == null -> {}
                    p.trips.isEmpty() -> Text("정리할 기록이 없어요.")
                    else -> {
                        val pct = ((p.before - p.after) * 100.0 / p.before).toInt()
                        Text("기록 ${p.trips.size}개의 점 ${p.before}개 → ${p.after}개 (${pct}% 감소)")
                    }
                }
            }

            HorizontalDivider()

            // 백업
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("백업", style = MaterialTheme.typography.titleMedium)
                Text(
                    "기록마다 GPX 파일 하나씩 ZIP으로 묶어요. 다른 지도 앱에서도 열 수 있어요. 발자취로 다시 불러오려면 ZIP을 풀어 GPX 파일을 하나씩 '가져오기'로 열어 주세요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("자동 백업 (7일마다, 최근 4개 보관)", style = MaterialTheme.typography.labelMedium)
                Text(
                    if (folder == null) "꺼져 있어요" else "저장 폴더: ${folderName ?: "선택됨"}"
                )
                if (folder != null) {
                    Text(
                        "마지막 백업: " + if (lastBackup > 0)
                            SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.KOREA).format(Date(lastBackup))
                        else "아직 없어요",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { folderLauncher.launch(null) }) {
                        Text(if (folder == null) "백업 폴더 고르기" else "폴더 바꾸기")
                    }
                    if (folder != null) {
                        Button(
                            enabled = !backupBusy,
                            onClick = {
                                scope.launch {
                                    backupBusy = true
                                    try {
                                        val n = BackupManager.runToFolder(context)
                                        lastBackup = BackupManager.lastBackupAt(context)
                                        Toast.makeText(context, "기록 ${n}개를 백업했어요", Toast.LENGTH_SHORT).show()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, e.message ?: "백업하지 못했어요", Toast.LENGTH_LONG).show()
                                    }
                                    backupBusy = false
                                }
                            }
                        ) { Text(if (backupBusy) "백업 중..." else "지금 백업") }
                    }
                }
                if (folder != null) {
                    TextButton(onClick = {
                        BackupWorker.cancel(context)
                        BackupManager.clearFolder(context)
                        folder = null
                        folderName = null
                    }) { Text("자동 백업 끄기") }
                }

                Text("전체 내보내기", style = MaterialTheme.typography.labelMedium)
                OutlinedButton(
                    enabled = !backupBusy,
                    onClick = {
                        zipLauncher.launch(
                            "baljachwi-backup-${SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())}.zip"
                        )
                    }
                ) { Text("ZIP으로 저장") }
            }
        }
    }

    if (confirmClean) {
        val p = plan
        AlertDialog(
            onDismissRequest = { confirmClean = false },
            title = { Text("점 줄이기") },
            text = {
                Text(
                    "기록 ${p?.trips?.size ?: 0}개의 점을 ${p?.before ?: 0}개에서 ${p?.after ?: 0}개로 줄여요. 되돌릴 수 없고 서버에도 반영돼요. 계속할까요?"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClean = false
                    val target = p ?: return@TextButton
                    scope.launch {
                        working = true
                        StorageCleaner.apply(context, target, tolerance.toDouble()) { done, total ->
                            progress = "정리 중... $done / $total"
                        }
                        progress = null
                        plan = null
                        refreshUsage()
                        working = false
                        Toast.makeText(context, "정리했어요", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("정리") }
            },
            dismissButton = { TextButton(onClick = { confirmClean = false }) { Text("취소") } }
        )
    }
}