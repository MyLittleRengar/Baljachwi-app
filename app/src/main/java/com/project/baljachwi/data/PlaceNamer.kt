package com.project.baljachwi.data

import android.content.Context
import android.location.Geocoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

/** 장소 묶음에 사람이 읽을 수 있는 이름을 붙인다 */
object PlaceNamer {
    private val cache = HashMap<String, String>()

    /**
     * 1순위: 내가 붙인 장소 이름(마커 제목)이 [PlaceStats.RADIUS_M] 안에 있으면 그 이름
     * 2순위: 기기의 주소 변환(동네·도로 이름, 인터넷이 필요할 수 있음)
     * 3순위: 좌표 부근
     */
    suspend fun name(context: Context, cluster: PlaceCluster, markers: List<PlaceMarker>): String {
        markers
            .filter { it.title.isNotBlank() }
            .minByOrNull { PlaceStats.distanceM(cluster.lat, cluster.lon, it.latitude, it.longitude) }
            ?.takeIf { PlaceStats.distanceM(cluster.lat, cluster.lon, it.latitude, it.longitude) <= PlaceStats.RADIUS_M }
            ?.let { return it.title.trim() }

        val key = String.format(Locale.US, "%.3f,%.3f", cluster.lat, cluster.lon)
        cache[key]?.let { return it }
        val resolved = reverse(context, cluster.lat, cluster.lon)
            ?: String.format(Locale.US, "위도 %.3f, 경도 %.3f 부근", cluster.lat, cluster.lon)
        cache[key] = resolved
        return resolved
    }

    @Suppress("DEPRECATION")
    private suspend fun reverse(context: Context, lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        withTimeoutOrNull(5000.milliseconds) {
            try {
                val a = Geocoder(context, Locale.KOREA).getFromLocation(lat, lon, 1)?.firstOrNull()
                    ?: return@withTimeoutOrNull null
                listOfNotNull(a.subLocality ?: a.locality, a.thoroughfare)
                    .distinct()
                    .joinToString(" ")
                    .ifBlank { null }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }
}