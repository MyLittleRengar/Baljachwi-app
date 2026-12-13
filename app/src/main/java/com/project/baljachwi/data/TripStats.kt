package com.project.baljachwi.data

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class TripStats(
    val distanceMeters: Double,        // 전체 이동 거리
    val elapsedMillis: Long,           // 시작~종료 전체 시간
    val movingMillis: Long,            // 실제 움직인 시간
    val movingDistanceMeters: Double   // 움직인 구간의 거리 (평균 속도 계산용)
) {
    val avgSpeedKmh: Double
        get() = if (movingMillis > 0) {
            (movingDistanceMeters / 1000.0) / (movingMillis / 3_600_000.0)
        } else 0.0

    companion object {
        private const val MAX_GAP_MILLIS = 120_000L // 이보다 긴 간격은 멈춰 있던 구간으로 봄
        private const val MAX_SPEED_MPS = 100.0     // 이보다 빠르면 GPS 튐으로 보고 제외

        /** points는 recordedAt 오름차순이어야 함 */
        fun from(points: List<TrackPoint>, startedAt: Long, endedAt: Long?): TripStats {
            var distance = 0.0
            var movingDistance = 0.0
            var moving = 0L

            for (i in 1 until points.size) {
                val a = points[i - 1]
                val b = points[i]
                if (a.segment != b.segment) continue // 일시정지/재시작으로 끊긴 구간은 잇지 않음
                val dt = b.recordedAt - a.recordedAt
                if (dt <= 0) continue
                val d = haversine(a.latitude, a.longitude, b.latitude, b.longitude)
                if (d / (dt / 1000.0) > MAX_SPEED_MPS) continue

                distance += d
                if (dt <= MAX_GAP_MILLIS) {
                    movingDistance += d
                    moving += dt
                }
            }

            val end = endedAt ?: points.lastOrNull()?.recordedAt ?: startedAt
            return TripStats(distance, (end - startedAt).coerceAtLeast(0), moving, movingDistance)
        }

        private fun haversine(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6_371_000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val h = sin(dLat / 2).pow(2) +
                    cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            return 2 * r * atan2(sqrt(h), sqrt(1 - h))
        }
    }
}