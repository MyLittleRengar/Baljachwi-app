package com.project.baljachwi.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.Trip
import com.project.baljachwi.data.TripStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.project.baljachwi.data.ActivityType

@Composable
fun TripListScreen(onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }
    val trips by remember { db.tripDao().observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    if (trips.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("아직 기록이 없어요")
        }
    } else {
        LazyColumn(Modifier.fillMaxSize()) {
            items(trips, key = { it.id }) { trip ->
                TripRow(db, trip, onOpen)
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun TripRow(db: BaljachwiDatabase, trip: Trip, onOpen: (String) -> Unit) {
    // 기록 중인 여행은 점이 늘 때마다 거리를 다시 계산
    val count by remember(trip.id) { db.trackPointDao().observeCount(trip.id) }
        .collectAsStateWithLifecycle(initialValue = 0)
    val stats by produceState<TripStats?>(
        initialValue = null, trip.id, trip.startedAt, trip.endedAt, count
    ) {
        val points = db.trackPointDao().getByTrip(trip.id)
        value = withContext(Dispatchers.Default) {
            TripStats.from(points, trip.startedAt, trip.endedAt)
        }
    }
    val distance = stats?.let { formatDistance(it.distanceMeters) } ?: "계산 중"

    ListItem(
        modifier = Modifier.clickable { onOpen(trip.id) },
        headlineContent = { Text(trip.name) },
        supportingContent = {
            Text(
                "${ActivityType.fromKey(trip.activityType).label} · ${formatDate(trip.startedAt)} · " +
                        "${formatDuration(trip)} · $distance"
            )
        }
    )
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.KOREA).format(Date(millis))

private fun formatDuration(trip: Trip): String {
    val end = trip.endedAt ?: return "기록 중"
    val minutes = (end - trip.startedAt) / 60_000
    return if (minutes >= 60) "${minutes / 60}시간 ${minutes % 60}분" else "${minutes}분"
}