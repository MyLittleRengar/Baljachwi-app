package com.project.baljachwi.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.ActivityType
import com.project.baljachwi.data.AppSettings
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.tracking.TrackingPrefs
import com.project.baljachwi.tracking.TrackingService
import com.project.baljachwi.ui.theme.PausedAmber
import com.project.baljachwi.ui.theme.RecordingRed
import kotlinx.coroutines.flow.flowOf

@Composable
fun TrackingScreen() {
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }

    val activeTrip by remember { db.tripDao().observeActiveTrip() }
        .collectAsStateWithLifecycle(initialValue = null)
    val pointCount by remember(activeTrip?.id) {
        activeTrip?.let { db.trackPointDao().observeCount(it.id) } ?: flowOf(0)
    }.collectAsStateWithLifecycle(initialValue = 0)
    val pausedPref by remember { TrackingPrefs.pausedFlow(context) }
        .collectAsStateWithLifecycle(initialValue = TrackingPrefs.isPaused(context))

    fun hasLocation() = ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    var locationGranted by remember { mutableStateOf(hasLocation()) }
    var showSettingsHint by remember { mutableStateOf(false) }
    var selectedActivity by remember { mutableStateOf(AppSettings.defaultActivity) }

    // 설정 앱에서 돌아왔을 때 권한 상태를 다시 확인
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        locationGranted = hasLocation()
        if (locationGranted) showSettingsHint = false
    }

    // 알림 권한은 거부해도 기록은 시작한다 (알림만 숨겨질 수 있음)
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { TrackingService.start(context, selectedActivity) }

    fun beginTracking() {
        val needsNotification = Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
        if (needsNotification) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            TrackingService.start(context, selectedActivity)
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        locationGranted = hasLocation()
        if (locationGranted) beginTracking() else showSettingsHint = true
    }

    val isRecording = activeTrip != null
    val paused = isRecording && pausedPref
    val cs = MaterialTheme.colorScheme
    val buttonShape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 상태: 점 색으로 한눈에 (대기 = 회색, 기록 중 = 빨강, 일시정지 = 주황)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.size(10.dp).clip(CircleShape).background(
                    when {
                        paused -> PausedAmber
                        isRecording -> RecordingRed
                        else -> cs.outline
                    }
                )
            )
            Text(
                text = when {
                    paused -> "일시정지 중"
                    isRecording -> "기록 중"
                    else -> "대기 중"
                },
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (isRecording) {
            Text(
                "${activeTrip?.name} · ${ActivityType.fromKey(activeTrip?.activityType).label} · 점 ${pointCount}개",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            if (AppSettings.liveUpload) {
                Text(
                    "실시간 업로드 켜짐 · 10초마다 서버로 올려요",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.tertiary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        if (paused) TrackingService.unpause(context) else TrackingService.pause(context)
                    },
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = buttonShape
                ) { Text(if (paused) "재개" else "일시정지") }
                Button(
                    onClick = { TrackingService.stop(context) },
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = buttonShape
                ) { Text("기록 종료") }
            }
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActivityType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedActivity == type,
                        onClick = { selectedActivity = type },
                        label = { Text(type.label) }
                    )
                }
            }
            Button(
                onClick = {
                    if (!locationGranted) {
                        locationLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    } else {
                        beginTracking()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = buttonShape
            ) { Text("기록 시작") }
        }

        if (showSettingsHint) {
            Text(
                "정확한 위치 권한이 필요해요. 설정에서 '정확한 위치'를 허용해 주세요.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.error
            )
            OutlinedButton(
                onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                    )
                }
            ) { Text("설정 열기") }
        }
    }
}