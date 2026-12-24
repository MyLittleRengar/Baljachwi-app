package com.project.baljachwi.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.Trip
import com.project.baljachwi.data.remote.WeatherRepo
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/** 선택한 날의 날씨 한 줄. 인터넷이 없으면 아무것도 보이지 않는다 */
@Composable
fun DayWeatherLine(day: LocalDate, trips: List<Trip>) {
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }
    var weather by remember(day) { mutableStateOf<WeatherRepo.DayWeather?>(null) }
    val firstTripId = trips.firstOrNull()?.id

    LaunchedEffect(day, firstTripId) {
        weather = try {
            val p = WeatherRepo.pointFor(db, firstTripId)
            WeatherRepo.range(p, day, day)[day]
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    weather?.let { w ->
        val info = WeatherRepo.info(w.code)
        val tmax = w.tmax
        val tmin = w.tmin
        Text(
            listOfNotNull(
                "${info.emoji} ${info.label}",
                if (tmax != null && tmin != null) "${tmin.roundToInt()}° ~ ${tmax.roundToInt()}°" else null,
                w.rain?.takeIf { it > 0 }?.let { "강수 ${String.format(Locale.US, "%.1f", it)}mm" }
            ).joinToString("  ·  "),
            modifier = Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}