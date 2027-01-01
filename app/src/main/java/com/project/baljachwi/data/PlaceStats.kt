package com.project.baljachwi.data

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** 기록이 끝난(도착한) 지점 하나 */
data class Visit(val tripId: String, val lat: Double, val lon: Double, val time: Long)

/** 가까운 도착 지점을 하나로 묶은 장소 */
data class PlaceCluster(val lat: Double, val lon: Double, val visits: List<Visit>) {
    val count: Int get() = visits.size
}

/** 장소 묶기. 안드로이드에 의존하지 않는 계산만 모아 둔다 */
object PlaceStats {
    /** 이 거리 안의 도착 지점은 같은 장소로 본다 */
    const val RADIUS_M = 150.0

    /** 두 좌표 사이의 거리(미터) */
    fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }

    private class Acc(var lat: Double, var lon: Double) {
        val list = mutableListOf<Visit>()
        var sumLat = 0.0
        var sumLon = 0.0
    }

    /**
     * 도착 지점을 시간순으로 훑으면서, 가장 가까운 장소의 중심에서 [radiusM] 안이면 그 장소에 넣고
     * 아니면 새 장소로 만든다. 장소의 중심은 넣을 때마다 평균으로 갱신한다.
     * 결과는 방문 횟수가 많은 순(같으면 먼저 간 순)
     */
    fun cluster(visits: List<Visit>, radiusM: Double = RADIUS_M): List<PlaceCluster> {
        val accs = mutableListOf<Acc>()
        for (v in visits.sortedBy { it.time }) {
            val near = accs.minByOrNull { distanceM(it.lat, it.lon, v.lat, v.lon) }
            val acc = if (near != null && distanceM(near.lat, near.lon, v.lat, v.lon) <= radiusM) {
                near
            } else {
                Acc(v.lat, v.lon).also { accs += it }
            }
            acc.list += v
            acc.sumLat += v.lat
            acc.sumLon += v.lon
            acc.lat = acc.sumLat / acc.list.size
            acc.lon = acc.sumLon / acc.list.size
        }
        return accs
            .map { PlaceCluster(it.lat, it.lon, it.list.toList()) }
            .sortedWith(compareByDescending<PlaceCluster> { it.count }.thenBy { it.visits.first().time })
    }
}