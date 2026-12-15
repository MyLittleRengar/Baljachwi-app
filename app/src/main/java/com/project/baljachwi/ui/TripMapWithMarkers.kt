package com.project.baljachwi.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kakao.vectormap.LatLng
import com.project.baljachwi.data.PlaceMarker
import com.project.baljachwi.data.TrackPoint
import com.project.baljachwi.data.TripActions
import kotlinx.coroutines.launch

@Composable
fun TripMapWithMarkers(
    tripId: String?,
    points: List<TrackPoint>,
    markers: List<PlaceMarker>,
    modifier: Modifier = Modifier,
    fitAll: Boolean = false,
    showMyLocation: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var markerMode by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<LatLng?>(null) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var recenterTick by remember { mutableIntStateOf(0) }

    val myLocation by rememberMyLocation(enabled = showMyLocation)
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* 권한을 받으면 rememberMyLocation이 알아서 위치를 받기 시작함 */ }
    val online by rememberIsOnline()

    Box(modifier) {
        if (online) {
            TripMap(
                tripId = tripId,
                points = points,
                markers = markers,
                modifier = Modifier.fillMaxSize(),
                fitAll = fitAll,
                myLocation = if (showMyLocation) myLocation else null,
                recenterTick = recenterTick,
                onMapClick = { pos -> if (markerMode && tripId != null) pending = pos },
                onMapLongClick = { pos -> if (tripId != null) pending = pos },
                onMarkerClick = { id -> if (markers.any { it.id == id }) editingId = id }
            )
        } else {
            OfflinePreview(
                points = points,
                markers = markers,
                myLocation = if (showMyLocation) myLocation else null,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 마커를 찍거나 지도를 옮기는 버튼은 지도가 있을 때만
        if (online && tripId != null) {
            Button(
                onClick = { markerMode = !markerMode },
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
            ) { Text(if (markerMode) "지도를 탭하세요 (취소)" else "마커 찍기") }
        }

        if (online && showMyLocation) {
            FilledTonalButton(
                onClick = {
                    if (hasLocationPermission(context)) {
                        recenterTick++
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
            ) { Text("내 위치") }
        }
    }

    // 새 마커 추가 (탭 모드 또는 길게 누르기)
    pending?.let { pos ->
        MarkerDialog(
            onConfirm = { title, memo ->
                scope.launch {
                    TripActions.addMarker(
                        context,
                        PlaceMarker(
                            tripId = tripId!!,
                            latitude = pos.latitude,
                            longitude = pos.longitude,
                            title = title.ifBlank { "마커 ${markers.size + 1}" },
                            memo = memo,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                }
                pending = null
                markerMode = false
            },
            onDismiss = { pending = null }
        )
    }

    // 기존 마커 수정/삭제
    editingId?.let { id ->
        markers.firstOrNull { it.id == id }?.let { m ->
            MarkerEditDialog(
                marker = m,
                onSave = { title, memo ->
                    scope.launch {
                        TripActions.updateMarker(context, m.id, title.ifBlank { m.title }, memo)
                    }
                    editingId = null
                },
                onDelete = {
                    scope.launch { TripActions.deleteMarker(context, m) }
                    editingId = null
                },
                onDismiss = { editingId = null }
            )
        }
    }
}