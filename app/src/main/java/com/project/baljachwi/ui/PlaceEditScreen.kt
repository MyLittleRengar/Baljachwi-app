package com.project.baljachwi.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kakao.vectormap.LatLng
import com.project.baljachwi.data.PlaceMarker
import com.project.baljachwi.tracking.GeofenceManager
import com.project.baljachwi.tracking.PlaceStore
import com.project.baljachwi.tracking.SavedPlace
import java.util.UUID

@Composable
fun PlaceEditScreen(initial: SavedPlace?, onDone: () -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var pos by remember { mutableStateOf(initial?.let { LatLng.from(it.latitude, it.longitude) }) }
    var radius by remember { mutableIntStateOf(initial?.radiusM ?: 150) }
    var notifyEnter by remember { mutableStateOf(initial?.notifyEnter ?: true) }
    var notifyExit by remember { mutableStateOf(initial?.notifyExit ?: false) }
    var startOnExit by remember { mutableStateOf(initial?.startOnExit ?: false) }
    var stopOnEnter by remember { mutableStateOf(initial?.stopOnEnter ?: false) }

    val myLocation by rememberMyLocation(enabled = true)
    val marker = pos?.let {
        PlaceMarker(id = "place", tripId = "", latitude = it.latitude, longitude = it.longitude, createdAt = 0L)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (initial == null) "장소 추가" else "장소 수정") },
                navigationIcon = { TextButton(onClick = onDone) { Text("취소") } },
                actions = {
                    if (initial != null) {
                        TextButton(onClick = {
                            PlaceStore.delete(context, initial.id)
                            GeofenceManager.register(context)
                            onDone()
                        }) { Text("삭제", color = cs.error) }
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Box(
                Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
            ) {
                TripMap(
                    tripId = null,
                    points = emptyList(),
                    markers = listOfNotNull(marker),
                    modifier = Modifier.fillMaxSize(),
                    myLocation = myLocation,
                    initialCenter = pos,
                    onMapClick = { pos = it }
                )
                FilledTonalButton(
                    onClick = { pos = myLocation },
                    enabled = myLocation != null,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                ) { Text("현재 위치로 지정") }
                if (pos == null) {
                    Text(
                        "지도를 눌러 장소를 지정하세요",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(20) },
                    label = { Text("장소 이름 (예: 집, 회사)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("반경", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(100, 150, 200, 300, 500).forEach { r ->
                        FilterChip(selected = radius == r, onClick = { radius = r }, label = { Text("${r}m") })
                    }
                }
                SwitchRow("도착하면 알림", notifyEnter) { notifyEnter = it }
                SwitchRow("출발하면 알림", notifyExit) { notifyExit = it }
                SwitchRow("출발하면 기록 자동 시작", startOnExit) { startOnExit = it }
                SwitchRow("도착하면 기록 자동 종료", stopOnEnter) { stopOnEnter = it }
                Button(
                    enabled = name.isNotBlank() && pos != null,
                    onClick = {
                        val p = pos ?: return@Button
                        PlaceStore.save(
                            context,
                            SavedPlace(
                                id = initial?.id ?: UUID.randomUUID().toString(),
                                name = name.trim(),
                                latitude = p.latitude,
                                longitude = p.longitude,
                                radiusM = radius,
                                notifyEnter = notifyEnter,
                                notifyExit = notifyExit,
                                startOnExit = startOnExit,
                                stopOnEnter = stopOnEnter
                            )
                        )
                        GeofenceManager.register(context)
                        onDone()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("저장") }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}