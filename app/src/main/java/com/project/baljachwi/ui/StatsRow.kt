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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.project.baljachwi.data.AppSettings
import com.project.baljachwi.data.TripStats
import java.util.Locale
import kotlin.math.roundToInt

/** "12.34 km" → ("12.34", "km") */
fun splitDistance(meters: Double): Pair<String, String> {
    val text = formatDistance(meters)
    val i = text.lastIndexOf(' ')
    return if (i < 0) text to "" else text.substring(0, i) to text.substring(i + 1)
}

@Composable
fun StatsRow(stats: TripStats, modifier: Modifier = Modifier) {
    val [num, unit] = splitDistance(stats.distanceMeters)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1.25f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(num, style = MaterialTheme.typography.headlineMedium, maxLines = 1)
                Text(
                    unit,
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                    modifier = Modifier.padding(start = 4.dp, bottom = 3.dp)
                )
            }
            Text("거리", style = MaterialTheme.typography.labelMedium, color = muted)
        }
        MiniStat("시간", formatElapsed(stats.elapsedMillis), Modifier.weight(1f))
        MiniStat("이동", formatElapsed(stats.movingMillis), Modifier.weight(1f))
        MiniStat("평균 속도", formatSpeed(stats.avgSpeedKmh), Modifier.weight(1.1f))
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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