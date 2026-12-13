package com.project.baljachwi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.project.baljachwi.data.AppSettings
import com.project.baljachwi.data.TripStats
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StatsRow(stats: TripStats, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Stat("거리", formatDistance(stats.distanceMeters))
        Stat("시간", formatElapsed(stats.elapsedMillis))
        Stat("이동", formatElapsed(stats.movingMillis))
        Stat("평균 속도", formatSpeed(stats.avgSpeedKmh))
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

fun formatDistance(meters: Double): String =
    if (AppSettings.useMiles) {
        if (meters < 160) "${(meters * 3.28084).roundToInt()} ft"
        else String.format(Locale.US, "%.2f mi", meters / 1609.344)
    } else {
        if (meters < 1000) "${meters.roundToInt()} m"
        else String.format(Locale.US, "%.2f km", meters / 1000.0)
    }

fun formatSpeed(kmh: Double): String =
    if (AppSettings.useMiles) String.format(Locale.US, "%.1f mph", kmh * 0.621371)
    else String.format(Locale.US, "%.1f km/h", kmh)

fun formatElapsed(millis: Long): String {
    val min = millis / 60_000
    return when {
        millis <= 0 -> "0분"
        min == 0L -> "1분 미만"
        min >= 60 -> "${min / 60}시간 ${min % 60}분"
        else -> "${min}분"
    }
}