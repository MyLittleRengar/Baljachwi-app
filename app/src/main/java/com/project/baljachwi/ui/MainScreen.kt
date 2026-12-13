package com.project.baljachwi.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.PlaceMarker
import com.project.baljachwi.data.TrackPoint
import com.project.baljachwi.data.TripStats
import com.project.baljachwi.tracking.TrackingService
import kotlinx.coroutines.flow.flowOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }

    val trips by remember { db.tripDao().observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val trip = trips.firstOrNull() // 가장 최근 기록을 지도에 표시

    val points by remember(trip?.id) {
        trip?.let { db.trackPointDao().observeByTrip(it.id) }
            ?: flowOf(emptyList<TrackPoint>())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val markers by remember(trip?.id) {
        trip?.let { db.placeMarkerDao().observeByTrip(it.id) }
            ?: flowOf(emptyList<PlaceMarker>())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val stats = remember(points, trip?.startedAt, trip?.endedAt) {
        trip?.let { TripStats.from(points, it.startedAt, it.endedAt) }
    }

    // 앱을 열었을 때 진행 중이던 기록이 있으면 이어서 기록 (너무 오래된 기록은 서비스가 알아서 종료)
    val activeTripId = trip?.takeIf { it.endedAt == null }?.id
    LaunchedEffect(activeTripId) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (activeTripId != null && granted) TrackingService.resume(context)
    }

    val lastRecordedAt = points.lastOrNull()?.recordedAt

    Column(Modifier.fillMaxSize()) {
        TripMapWithMarkers(
            tripId = trip?.id,
            points = points,
            markers = markers,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            showMyLocation = true   // 추가
        )
        stats?.let { StatsRow(it) }
        if (activeTripId != null && lastRecordedAt != null) {
            Text(
                "마지막 위치 기록 ${SimpleDateFormat("HH:mm:ss", Locale.KOREA).format(Date(lastRecordedAt))}",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        BatteryOptimizationCard()
        TrackingScreen()
    }
}