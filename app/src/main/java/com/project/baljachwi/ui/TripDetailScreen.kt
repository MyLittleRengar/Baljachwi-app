package com.project.baljachwi.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.TripActions
import kotlinx.coroutines.launch
import com.project.baljachwi.data.TripStats
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import com.project.baljachwi.data.ActivityType
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.project.baljachwi.data.ExportFormat
import com.project.baljachwi.data.TripEditor
import com.project.baljachwi.data.TripExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.project.baljachwi.data.remote.ReflectionDto
import com.project.baljachwi.data.remote.ReflectionRepo
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun TripDetailScreen(
    tripId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenReflect: (LocalDate) -> Unit = {}
) {
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }
    val scope = rememberCoroutineScope()

    val trip by remember(tripId) { db.tripDao().observeById(tripId) }.collectAsStateWithLifecycle(
        initialValue = null
    )
    val points by remember(tripId) {
        db.trackPointDao().observeByTrip(tripId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val markers by remember(tripId) {
        db.placeMarkerDao().observeByTrip(tripId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val stats = remember(points, trip?.startedAt, trip?.endedAt) {
        trip?.let { TripStats.from(points, it.startedAt, it.endedAt) }
    }
    var confirmDelete by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showActivity by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showMerge by remember { mutableStateOf(false) }

    // 이 기록이 시작된 날의 회고 (기기에 저장된 회고라 오프라인에서도 보임)
    var dayReflection by remember { mutableStateOf<ReflectionDto?>(null) }
    val tripDay = trip?.let { Instant.ofEpochMilli(it.startedAt).atZone(ZoneId.systemDefault()).toLocalDate() }
    LaunchedEffect(tripDay) {
        dayReflection = tripDay?.let { d -> runCatching { ReflectionRepo.days(listOf(d)).firstOrNull() }.getOrNull() }
    }

    fun saveExport(uri: Uri?, format: ExportFormat) {
        val t = trip ?: return
        if (uri == null) return
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val text = TripExporter.build(format, t, points, markers)
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    true
                } catch (_: Exception) {
                    false
                }
            }
            Toast.makeText(context, if (ok) "저장했어요" else "저장하지 못했어요", Toast.LENGTH_SHORT).show()
        }
    }

    val gpxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ExportFormat.GPX.mime)
    ) { saveExport(it, ExportFormat.GPX) }
    val kmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ExportFormat.KML.mime)
    ) { saveExport(it, ExportFormat.KML) }
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ExportFormat.CSV.mime)
    ) { saveExport(it, ExportFormat.CSV) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(trip?.name ?: "") },
                navigationIcon = { TextButton(onClick = onBack) { Text("← 목록") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                actions = {
                    Box {
                        TextButton(onClick = { menuOpen = true }) { Text("메뉴") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("이름 변경") },
                                enabled = trip != null,
                                onClick = { menuOpen = false; showRename = true }
                            )
                            DropdownMenuItem(
                                text = { Text("유형 변경") },
                                enabled = trip != null,
                                onClick = { menuOpen = false; showActivity = true }
                            )
                            DropdownMenuItem(
                                text = { Text("공유") },
                                enabled = trip != null,
                                onClick = { menuOpen = false; showShare = true }
                            )
                            DropdownMenuItem(
                                text = { Text("내보내기") },
                                enabled = trip != null,
                                onClick = { menuOpen = false; showExport = true }
                            )
                            DropdownMenuItem(
                                text = { Text("기록 편집") },
                                enabled = trip?.endedAt != null,
                                onClick = { menuOpen = false; onEdit() }
                            )
                            DropdownMenuItem(
                                text = { Text("다른 기록과 합치기") },
                                enabled = trip?.endedAt != null,
                                onClick = { menuOpen = false; showMerge = true }
                            )
                            DropdownMenuItem(
                                text = { Text("휴지통으로 이동") },
                                enabled = trip?.endedAt != null,
                                onClick = { menuOpen = false; confirmDelete = true }
                            )
                        }
                    }
                })
        }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            TripMapWithMarkers(
                tripId = tripId,
                points = points,
                markers = markers,
                fitAll = true,
                modifier = Modifier
                    .weight(2f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)),
            )
            stats?.let { StatsRow(it) }
            trip?.let {
                Text(
                    "활동 유형: ${ActivityType.fromKey(it.activityType).label}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            tripDay?.let { day ->
                val r = dayReflection
                val mood = MOODS.firstOrNull { it.value == r?.mood }
                Surface(
                    onClick = { onOpenReflect(day) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(mood?.emoji ?: "📝", fontSize = 20.sp)
                        Column(Modifier.weight(1f)) {
                            Text(
                                "이 날의 회고 · ${day.format(DAY_FORMAT)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                r?.body?.ifBlank { mood?.label ?: "감정만 기록했어요" } ?: "아직 회고가 없어요. 눌러서 남겨보세요",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text("›")
                    }
                }
            }
            if (markers.isEmpty()) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(), contentAlignment = Alignment.Center
                ) {
                    Text("마커가 없어요. 위의 '마커 찍기'로 추가해 보세요")
                }
            } else {
                LazyColumn(Modifier.weight(1f)) {
                    items(markers, key = { it.id }) { m ->
                        ListItem(
                            headlineContent = { Text(m.title) },
                            supportingContent = { if (m.memo.isNotBlank()) Text(m.memo) },
                            trailingContent = {
                                // 마커 삭제 버튼
                                TextButton(onClick = {
                                    scope.launch { TripActions.deleteMarker(context, m) }
                                }) { Text("삭제") }
                            })
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("휴지통으로 이동") },
            text = { Text("이 기록은 휴지통에서 30일 동안 보관된 뒤 영구 삭제돼요. 설정 탭의 휴지통에서 복원할 수 있어요.") },
            confirmButton = {
                // 휴지통으로 옮긴 뒤에 화면을 닫음
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        TripActions.trashTrip(context, tripId)
                        onBack()
                    }
                }) { Text("이동") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } })
    }
    if (showShare) {
        ShareDialog(tripId = tripId, onDismiss = { showShare = false })
    }
    if (showRename) {
        trip?.let { t ->
            RenameDialog(
                initial = t.name,
                onConfirm = { name ->
                    showRename = false
                    scope.launch { TripActions.renameTrip(context, t.id, name) }
                },
                onDismiss = { showRename = false }
            )
        }
    }
    if (showActivity) {
        trip?.let { t ->
            ActivityDialog(
                current = ActivityType.fromKey(t.activityType),
                onSelect = { type ->
                    showActivity = false
                    scope.launch { TripActions.setActivity(context, t.id, type) }
                },
                onDismiss = { showActivity = false }
            )
        }
    }
    if (showExport) {
        trip?.let { t ->
            ExportDialog(
                onPick = { format ->
                    showExport = false
                    val name = TripExporter.fileName(t, format)
                    when (format) {
                        ExportFormat.GPX -> gpxLauncher.launch(name)
                        ExportFormat.KML -> kmlLauncher.launch(name)
                        ExportFormat.CSV -> csvLauncher.launch(name)
                    }
                },
                onDismiss = { showExport = false }
            )
        }
    }

    if (showMerge) {
        MergeDialog(
            currentId = tripId,
            onMerge = { sourceId ->
                showMerge = false
                scope.launch {
                    TripEditor.merge(context, tripId, sourceId)
                    Toast.makeText(context, "합쳤어요. 합친 기록은 휴지통에 있어요", Toast.LENGTH_LONG).show()
                }
            },
            onDismiss = { showMerge = false }
        )
    }
}