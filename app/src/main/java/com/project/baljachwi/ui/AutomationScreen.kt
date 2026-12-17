package com.project.baljachwi.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.tracking.AutoRecorder
import com.project.baljachwi.tracking.AutoSettings
import com.project.baljachwi.tracking.GeofenceManager
import com.project.baljachwi.tracking.Perms
import com.project.baljachwi.tracking.PlaceStore
import com.project.baljachwi.tracking.SavedPlace

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
fun AutomationScreen(onBack: () -> Unit) {
    var editing by remember { mutableStateOf<SavedPlace?>(null) }
    var adding by remember { mutableStateOf(false) }

    if (adding || editing != null) {
        BackHandler {
            adding = false
            editing = null
        }
        PlaceEditScreen(initial = editing, onDone = { adding = false; editing = null })
    } else {
        AutomationContent(onBack = onBack, onAdd = { adding = true }, onEdit = { editing = it })
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AutomationContent(onBack: () -> Unit, onAdd: () -> Unit, onEdit: (SavedPlace) -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    // 설정 화면에서 돌아오면 권한 상태를 다시 확인
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }

    val fineOk = remember(tick) { Perms.fine(context) }
    val bgOk = remember(tick) { Perms.background(context) }
    val actOk = remember(tick) { Perms.activity(context) }
    val notifOk = remember(tick) { Perms.notifications(context) }
    val battOk = remember(tick) { Perms.batteryExempt(context) }
    val autoReady = fineOk && bgOk && actOk
    val places by remember { PlaceStore.flow(context) }
        .collectAsStateWithLifecycle(initialValue = PlaceStore.all(context))

    val fineLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val bgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val actLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    // 권한이나 설정이 바뀌면 자동 기록과 장소 감시를 다시 맞춤
    LaunchedEffect(tick, AutoSettings.enabled, AutoSettings.types) {
        if (AutoSettings.enabled && autoReady) AutoRecorder.register(context) else AutoRecorder.unregister(context)
        GeofenceManager.register(context)
    }

    fun openAppSettings() {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("자동 기록 · 장소 알림") },
                navigationIcon = { TextButton(onClick = onBack) { Text("← 설정") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ---- 권한 점검 ----
            Text("권한 점검", style = MaterialTheme.typography.titleMedium)
            PermRow(
                "정확한 위치", "기록과 장소 알림의 기본이에요.", fineOk, "허용"
            ) {
                fineLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            }
            PermRow(
                "위치 항상 허용",
                "앱을 닫아도 자동으로 시작하려면 필요해요. 설정 화면에서 '위치 → 항상 허용'을 골라 주세요.",
                bgOk, "허용"
            ) {
                if (!fineOk) {
                    Toast.makeText(context, "먼저 정확한 위치를 허용해 주세요", Toast.LENGTH_SHORT).show()
                } else {
                    bgLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }
            }
            if (!bgOk) {
                TextButton(onClick = { openAppSettings() }) { Text("앱 설정 직접 열기") }
            }
            PermRow(
                "신체 활동", "걷기, 달리기, 자전거 움직임을 감지하는 데 필요해요.", actOk, "허용"
            ) { actLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) }
            PermRow(
                "알림", "장소 도착·출발 알림을 받는 데 필요해요.", notifOk, "허용"
            ) { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            PermRow(
                "배터리 제한 해제 (권장)", "폰이 앱을 멈추지 않게 해서 더 안정적으로 동작해요.", battOk, "설정"
            ) { requestIgnoreBatteryOptimizations(context) }

            HorizontalDivider()

            // ---- 자동 기록 ----
            Text("자동 기록", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Switch(
                    checked = AutoSettings.enabled,
                    onCheckedChange = { want ->
                        if (want && !autoReady) {
                            Toast.makeText(context, "위의 권한을 먼저 허용해 주세요", Toast.LENGTH_SHORT).show()
                        } else {
                            AutoSettings.setEnabled(context, want)
                        }
                    }
                )
                Text(if (AutoSettings.enabled) "켜짐" else "꺼짐")
            }
            Text(
                "움직임을 감지하면 알아서 기록을 시작하고, 한동안 움직이지 않으면 종료해요. 감지까지 1~3분 걸릴 수 있어요. 100m 미만의 짧은 기록은 자동으로 지우고, 내가 직접 종료한 뒤 10분 동안은 다시 시작하지 않아요.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            Text("자동으로 시작할 활동", style = MaterialTheme.typography.labelMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("walk" to "걷기", "run" to "달리기", "bike" to "자전거", "car" to "자동차").forEach { [key, label] ->
                    FilterChip(
                        selected = key in AutoSettings.types,
                        onClick = {
                            val next = if (key in AutoSettings.types) AutoSettings.types - key else AutoSettings.types + key
                            if (next.isNotEmpty()) AutoSettings.setTypes(context, next)
                        },
                        label = { Text(label) }
                    )
                }
            }
            Text("움직임이 없으면 종료", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 20).forEach { m ->
                    FilterChip(
                        selected = AutoSettings.stopMinutes == m,
                        onClick = { AutoSettings.setStopMinutes(context, m) },
                        label = { Text("${m}분") }
                    )
                }
            }

            HorizontalDivider()

            // ---- 장소 알림 ----
            Text("장소 알림", style = MaterialTheme.typography.titleMedium)
            Text(
                "집이나 회사 같은 장소에 도착하거나 출발할 때 알려줘요. 반경은 100m 이상을 권장하고, 실내에서는 몇 분 늦을 수 있어요. 장소는 이 기기에만 저장돼요.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            if (!fineOk || !bgOk) {
                Text("장소 알림은 '정확한 위치'와 '위치 항상 허용'이 필요해요.", style = MaterialTheme.typography.bodySmall, color = cs.error)
            }
            places.forEach { p ->
                Surface(
                    onClick = { onEdit(p) },
                    shape = RoundedCornerShape(14.dp),
                    color = cs.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(p.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "반경 ${p.radiusM}m · " + buildList {
                                if (p.notifyEnter) add("도착 알림")
                                if (p.notifyExit) add("출발 알림")
                                if (p.startOnExit) add("출발하면 기록 시작")
                                if (p.stopOnEnter) add("도착하면 기록 종료")
                            }.joinToString(" · ").ifEmpty { "알림 없음" },
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
            if (places.size < 100) {
                OutlinedButton(onClick = onAdd) { Text("장소 추가") }
            }
        }
    }
}

@Composable
private fun PermRow(title: String, desc: String, ok: Boolean, action: String, onAction: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            if (ok) "✓" else "○",
            style = MaterialTheme.typography.titleMedium,
            color = if (ok) cs.tertiary else cs.onSurfaceVariant
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        if (!ok) Button(onClick = onAction) { Text(action) }
    }
}