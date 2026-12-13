package com.project.baljachwi.data

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

enum class SummaryMode { MONTH, YEAR }

data class TypeSummary(val type: ActivityType, val count: Int, val distanceM: Double, val movingMs: Long)

data class Bucket(val label: String, val distanceM: Double)

data class Summary(
    val count: Int,
    val distanceM: Double,
    val elapsedMs: Long,
    val movingMs: Long,
    val movingDistanceM: Double,
    val longestByDistance: Trip?,
    val longestByTime: Trip?,
    val byType: List<TypeSummary>,
    val buckets: List<Bucket>
) {
    val avgSpeedKmh: Double
        get() = if (movingMs > 0) (movingDistanceM / 1000.0) / (movingMs / 3_600_000.0) else 0.0
}

object SummaryCalc {
    fun compute(trips: List<Trip>, mode: SummaryMode, anchor: LocalDate): Summary {
        val zone = ZoneId.systemDefault()
        fun Trip.date(): LocalDate = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDate()
        fun Trip.elapsed(): Long = (endedAt ?: startedAt) - startedAt

        // 끝났고 통계가 계산된 기록만 대상
        val inRange = trips.filter { t ->
            t.endedAt != null && t.distanceMeters != null && when (mode) {
                SummaryMode.MONTH -> YearMonth.from(t.date()) == YearMonth.from(anchor)
                SummaryMode.YEAR -> t.date().year == anchor.year
            }
        }

        val byType = ActivityType.entries.mapNotNull { type ->
            val list = inRange.filter { ActivityType.fromKey(it.activityType) == type }
            if (list.isEmpty()) null
            else TypeSummary(
                type = type,
                count = list.size,
                distanceM = list.sumOf { it.distanceMeters ?: 0.0 },
                movingMs = list.sumOf { it.movingMillis ?: 0L }
            )
        }

        val buckets = when (mode) {
            SummaryMode.MONTH -> (1..YearMonth.from(anchor).lengthOfMonth()).map { day ->
                Bucket("$day", inRange.filter { it.date().dayOfMonth == day }.sumOf { it.distanceMeters ?: 0.0 })
            }
            SummaryMode.YEAR -> (1..12).map { m ->
                Bucket("${m}월", inRange.filter { it.date().monthValue == m }.sumOf { it.distanceMeters ?: 0.0 })
            }
        }

        return Summary(
            count = inRange.size,
            distanceM = inRange.sumOf { it.distanceMeters ?: 0.0 },
            elapsedMs = inRange.sumOf { it.elapsed() },
            movingMs = inRange.sumOf { it.movingMillis ?: 0L },
            movingDistanceM = inRange.sumOf { it.movingDistanceMeters ?: 0.0 },
            longestByDistance = inRange.maxByOrNull { it.distanceMeters ?: 0.0 },
            longestByTime = inRange.maxByOrNull { it.elapsed() },
            byType = byType,
            buckets = buckets
        )
    }
}