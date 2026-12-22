package com.project.baljachwi.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.ActivityType
import com.project.baljachwi.data.AppSettings
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.IntervalMode
import android.widget.Toast
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.fragment.app.FragmentActivity
import com.project.baljachwi.data.AppLock
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.project.baljachwi.data.ReflectReminder
import com.project.baljachwi.tracking.Perms
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha

@Composable
fun SettingsScreen(onOpenTrash: () -> Unit, onOpenStorage: () -> Unit, onOpenAutomation: () -> Unit) {
    val context = LocalContext.current
    val activity = context.findActivity() as? FragmentActivity
    val trashCount by remember { BaljachwiDatabase.get(context).tripDao().observeTrashedCount() }
        .collectAsStateWithLifecycle(initialValue = 0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text("기록", style = MaterialTheme.typography.titleMedium)

        SettingGroup(
            title = "기본 활동 유형",
            description = "기록 시작 화면에서 처음 선택돼 있는 유형이에요."
        ) {
            ChipGroup(
                options = ActivityType.entries,
                selected = AppSettings.defaultActivity,
                label = { it.label },
                onSelect = { AppSettings.setDefaultActivity(context, it) }
            )
        }

        SettingGroup(
            title = "주간 목표",
            description = "홈 화면의 '이번 주' 진행률에 쓰여요. 월요일부터 일요일까지 합산해요."
        ) {
            ChipGroup(
                options = listOf(10, 20, 30, 50, 100),
                selected = AppSettings.weeklyGoalKm,
                label = { "${it}km" },
                onSelect = { AppSettings.setWeeklyGoalKm(context, it) }
            )
        }

        SettingGroup(
            title = "기록 간격",
            description = "촘촘하게는 선이 더 매끄럽지만 배터리를 더 써요. 절약은 반대예요. " +
                    "활동 유형별 기본값은 걷기 5초/10m, 달리기 3초/10m, 자전거 5초/20m, 자동차 10초/50m이고, " +
                    "여기서 고른 배율(0.5배/1배/2배)이 곱해져요. 다음 기록부터 적용돼요."
        ) {
            ChipGroup(
                options = IntervalMode.entries,
                selected = AppSettings.intervalMode,
                label = { it.label },
                onSelect = { AppSettings.setIntervalMode(context, it) }
            )
        }

        SettingGroup(
            title = "위치 정확도 기준",
            description = "오차가 이 값보다 큰 위치는 기록하지 않아요. 기준이 느슨할수록 점은 많아지지만 튀는 점도 늘어요."
        ) {
            ChipGroup(
                options = listOf(30, 50, 100),
                selected = AppSettings.accuracyMeters,
                label = { "${it}m 이하" },
                onSelect = { AppSettings.setAccuracyMeters(context, it) }
            )
        }

        SettingGroup(
            title = "실시간 업로드",
            description = "기록 중에 10초마다 새 위치를 서버로 올려서 웹에서 실시간으로 볼 수 있어요. 공유 링크를 받은 사람도 실시간으로 볼 수 있고요. 끄면 5분 간격으로 올라가요. 데이터와 배터리를 조금 더 써요."
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Switch(
                    checked = AppSettings.liveUpload,
                    onCheckedChange = { AppSettings.setLiveUpload(context, it) }
                )
                Text(if (AppSettings.liveUpload) "켜짐" else "꺼짐")
            }
        }

        Text("알림", style = MaterialTheme.typography.titleMedium)

        SettingGroup(
            title = "저녁 회고 알림",
            description = "정한 시각에 \"오늘 하루는 어땠나요?\" 알림을 보내고, 누르면 회고 화면이 열려요. 기기 상태에 따라 몇 분 정도 늦게 올 수 있어요."
        ) {
            val notifLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { ok ->
                if (ok) {
                    AppSettings.setReflectReminder(context, true)
                    ReflectReminder.schedule(context, replace = true)
                } else {
                    Toast.makeText(context, "알림 권한을 허용해야 알림을 받을 수 있어요", Toast.LENGTH_LONG).show()
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Switch(
                    checked = AppSettings.reflectReminderEnabled,
                    onCheckedChange = { want ->
                        if (!want) {
                            AppSettings.setReflectReminder(context, false)
                            ReflectReminder.cancel(context)
                        } else if (Perms.notifications(context)) {
                            AppSettings.setReflectReminder(context, true)
                            ReflectReminder.schedule(context, replace = true)
                        } else {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
                Text(if (AppSettings.reflectReminderEnabled) "켜짐" else "꺼짐")
            }
            val minutes = AppSettings.reflectReminderMinutes
            val hour = minutes / 60
            val minute = minutes % 60
            val timeLabel = "${if (hour < 12) "오전" else "오후"} ${if (hour % 12 == 0) 12 else hour % 12}:${"%02d".format(minute)}"
            val timeEnabled = AppSettings.reflectReminderEnabled
            var showTimeSheet by remember { mutableStateOf(false) }

            Surface(
                onClick = { showTimeSheet = true },
                enabled = timeEnabled,
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().alpha(if (timeEnabled) 1f else 0.5f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "알림 시각",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(timeLabel, style = MaterialTheme.typography.headlineSmall)
                    }
                    Text(
                        "변경",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (showTimeSheet) {
                ReminderTimeSheet(
                    initialMinutes = minutes,
                    onDismiss = { showTimeSheet = false },
                    onConfirm = {
                        showTimeSheet = false
                        AppSettings.setReflectReminderMinutes(context, it)
                        ReflectReminder.schedule(context, replace = true)
                    }
                )
            }
        }

        Text("데이터", style = MaterialTheme.typography.titleMedium)

        SettingGroup(
            title = "회고 백업",
            description = "회고를 파일로 내보내거나, 내보낸 JSON 백업 파일을 다시 가져와요. 웹에서 만든 백업 파일도 가져올 수 있어요."
        ) {
            ReflectBackupButtons()
        }

        Text("보안", style = MaterialTheme.typography.titleMedium)

        SettingGroup(
            title = "앱 잠금",
            description = "앱을 열 때 지문, 얼굴, 기기의 PIN·패턴으로 확인해요. 켜면 최근 앱 화면에서 내용이 가려지고 스크린샷이 막혀요. 잠겨 있어도 기록은 계속돼요."
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Switch(
                    checked = AppLock.enabled,
                    onCheckedChange = { want ->
                        if (want && !AppLock.canAuthenticate(context)) {
                            Toast.makeText(
                                context, "기기에 화면 잠금(PIN, 패턴, 지문)을 먼저 설정해 주세요", Toast.LENGTH_LONG
                            ).show()
                        } else {
                            activity?.let {
                                AppLock.authenticate(
                                    activity = it,
                                    title = if (want) "앱 잠금 켜기" else "앱 잠금 끄기",
                                    onSuccess = { AppLock.setEnabled(context, want) },
                                    onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                                )
                            }
                        }
                    }
                )
                Text(if (AppLock.enabled) "켜짐" else "꺼짐")
            }
        }

        if (AppLock.enabled) {
            SettingGroup(title = "잠그는 시점") {
                ChipGroup(
                    options = listOf(0, 60, 300),
                    selected = AppLock.timeoutSec,
                    label = {
                        when (it) {
                            0 -> "나갈 때마다"
                            60 -> "1분 뒤"
                            else -> "5분 뒤"
                        }
                    },
                    onSelect = { AppLock.setTimeout(context, it) }
                )
            }
        }

        Text("빠른 실행", style = MaterialTheme.typography.titleMedium)
        Text(
            "빠른 설정 패널의 편집에서 '발자취 기록' 타일을 추가하면 알림창에서 바로 기록을 시작하고 종료할 수 있어요. " +
                    "홈 화면을 길게 눌러 위젯 목록에서 '발자취'를 추가하면 홈 화면에서 시작, 일시정지, 종료할 수 있어요. " +
                    "처음에는 위치 권한을 앱에서 먼저 허용해 주세요.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text("표시", style = MaterialTheme.typography.titleMedium)

        SettingGroup(title = "거리 단위", description = "앱 화면에만 적용돼요. 웹은 km로 표시돼요.") {
            ChipGroup(
                options = listOf(false, true),
                selected = AppSettings.useMiles,
                label = { if (it) "마일(mi)" else "킬로미터(km)" },
                onSelect = { AppSettings.setUseMiles(context, it) }
            )
        }

        OutlinedButton(onClick = onOpenAutomation) { Text("자동 기록 · 장소 알림") }
        OutlinedButton(onClick = onOpenStorage) { Text("저장 공간 · 백업") }
        OutlinedButton(onClick = onOpenTrash) { Text("휴지통 (${trashCount}개)") }
        HorizontalDivider()
        Text("계정", style = MaterialTheme.typography.titleMedium)
        AccountSection()
    }
}

@Composable
private fun SettingGroup(
    title: String,
    description: String? = null,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        content()
        description?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun <T> ChipGroup(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) }
            )
        }
    }
}