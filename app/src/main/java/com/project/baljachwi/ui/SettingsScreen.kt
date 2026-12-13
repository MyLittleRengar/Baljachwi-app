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

@Composable
fun SettingsScreen(onOpenTrash: () -> Unit) {
    val context = LocalContext.current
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

        Text("표시", style = MaterialTheme.typography.titleMedium)

        SettingGroup(title = "거리 단위", description = "앱 화면에만 적용돼요. 웹은 km로 표시돼요.") {
            ChipGroup(
                options = listOf(false, true),
                selected = AppSettings.useMiles,
                label = { if (it) "마일(mi)" else "킬로미터(km)" },
                onSelect = { AppSettings.setUseMiles(context, it) }
            )
        }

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