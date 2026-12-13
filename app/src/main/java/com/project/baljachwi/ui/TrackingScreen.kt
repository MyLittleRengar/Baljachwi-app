package com.project.baljachwi.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.tracking.TrackingPrefs
import com.project.baljachwi.tracking.TrackingService
import kotlinx.coroutines.flow.flowOf
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import com.project.baljachwi.data.ActivityType
import com.project.baljachwi.data.AppSettings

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

    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = when {
                paused -> "일시정지 중"
                isRecording -> "기록 중"
                else -> "대기 중"
            },
            style = MaterialTheme.typography.headlineMedium
        )
        if (isRecording) {
            Text(
                text = "${activeTrip?.name}\n${ActivityType.fromKey(activeTrip?.activityType).label} · 기록된 점 ${pointCount}개",
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (!isRecording) {
            Row(
                modifier = Modifier.padding(top = 16.dp).horizontalScroll(rememberScrollState()),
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
        }
        Row(
            modifier = Modifier.padding(top = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isRecording) {
                OutlinedButton(onClick = {
                    if (paused) TrackingService.unpause(context) else TrackingService.pause(context)
                }) { Text(if (paused) "재개" else "일시정지") }
                Button(onClick = { TrackingService.stop(context) }) { Text("기록 종료") }
            } else {
                Button(onClick = {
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
                }) { Text("기록 시작") }
            }
        }

        if (showSettingsHint) {
            Text(
                text = "정확한 위치 권한이 필요해요. 설정에서 '정확한 위치'를 허용해 주세요.",
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 24.dp)
            )
            OutlinedButton(
                modifier = Modifier.padding(top = 8.dp),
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