package com.project.baljachwi.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class DayValue(val date: LocalDate, val meters: Double)
data class TypeShare(val type: ActivityType, val meters: Double)

data class HomeSummary(
    val weekDays: List<DayValue>,          // 월~일
    val weekMeters: Double,
    val weekCount: Int,
    val heat: Map<LocalDate, Double>,      // 최근 16주의 날짜별 거리
    val shares30: List<TypeShare>,         // 최근 30일 유형별 거리
    val totalCount: Int,
    val totalMeters: Double,
    val totalMovingMs: Long,
    val longestDistance: Trip?,
    val longestTime: Trip?,
    val recent: List<Trip>
)

object HomeCalc {
    const val HEAT_WEEKS = 16

    /** 끝났고 통계가 계산된 기록만 합산 */
    fun compute(trips: List<Trip>, today: LocalDate = LocalDate.now()): HomeSummary {
        val zone = ZoneId.systemDefault()
        fun Trip.date(): LocalDate = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDate()
        fun Trip.elapsed(): Long = (endedAt ?: startedAt) - startedAt

        val done = trips.filter { it.endedAt != null && it.distanceMeters != null }
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val sunday = monday.plusDays(6)
        val byDay = done.groupBy { it.date() }
            .mapValues { [_, list] -> list.sumOf { it.distanceMeters ?: 0.0 } }

        val weekDays = (0L..6L).map { i ->
            val d = monday.plusDays(i)
            DayValue(d, byDay[d] ?: 0.0)
        }
        val weekTrips = done.filter { val d = it.date(); !d.isBefore(monday) && !d.isAfter(sunday) }

        val heatStart = monday.minusWeeks((HEAT_WEEKS - 1).toLong())
        val heat = byDay.filterKeys { !it.isBefore(heatStart) && !it.isAfter(today) }

        val from30 = today.minusDays(29)
        val shares = done.asSequence().filter { !it.date().isBefore(from30) }
            .groupBy { ActivityType.fromKey(it.activityType) }
            .map { [type, list] -> TypeShare(type, list.sumOf { it.distanceMeters ?: 0.0 }) }
            .filter { it.meters > 0 }
            .sortedByDescending { it.meters }.toList()

        return HomeSummary(
            weekDays = weekDays,
            weekMeters = weekTrips.sumOf { it.distanceMeters ?: 0.0 },
            weekCount = weekTrips.size,
            heat = heat,
            shares30 = shares,
            totalCount = done.size,
            totalMeters = done.sumOf { it.distanceMeters ?: 0.0 },
            totalMovingMs = done.sumOf { it.movingMillis ?: 0L },
            longestDistance = done.maxByOrNull { it.distanceMeters ?: 0.0 },
            longestTime = done.maxByOrNull { it.elapsed() },
            recent = trips.filter { it.endedAt != null }.sortedByDescending { it.startedAt }.take(8)
        )
    }
}