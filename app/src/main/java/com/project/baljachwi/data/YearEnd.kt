package com.project.baljachwi.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 결산에 쓰는 기록 한 건 (끝난 기록만 넣는다) */
data class TripInfo(val id: String, val name: String, val startedAt: Long, val meters: Double)

/** 결산에 쓰는 하루 회고의 기분 */
data class MoodInfo(val day: String, val mood: Int?) // day: "yyyy-MM-dd"

data class LongestTrip(val name: String, val meters: Double, val date: LocalDate)

/** 1년 결산 숫자 */
data class YearEndStats(
    val year: Int,
    val tripCount: Int,
    val totalMeters: Double,
    val activeDays: Int,
    val monthlyMeters: List<Double>, // 1월~12월
    val busiestMonth: Int?, // 가장 많이 움직인 달(1~12)
    val longest: LongestTrip?, // 가장 멀리 간 기록
    val reflectionDays: Int,
    val avgMood: Double?,
    val moodDist: List<Int>, // 기분 1~5 일수
    val bestMoodMonth: Pair<Int, Double>? // 평균 기분이 가장 높은 달(기분을 3일 이상 쓴 달만)
) {
    val isEmpty: Boolean get() = tripCount == 0 && reflectionDays == 0
}

/** 연말 결산 계산. 안드로이드에 의존하지 않는다 */
object YearEnd {
    fun build(year: Int, trips: List<TripInfo>, moods: List<MoodInfo>, zone: ZoneId): YearEndStats {
        val dated = trips
            .map { it to Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
            .filter { [_, d] -> d.year == year }

        val monthly = DoubleArray(12)
        dated.forEach { [t, d] -> monthly[d.monthValue - 1] += t.meters }
        val busiest = monthly.withIndex().maxByOrNull { it.value }?.takeIf { it.value > 0 }?.index?.plus(1)
        val longest = dated.maxByOrNull { it.first.meters }
            ?.takeIf { it.first.meters > 0 }
            ?.let { [t, d] -> LongestTrip(t.name, t.meters, d) }

        val yearMoods = moods.filter { it.day.startsWith("$year-") }
        val rated = yearMoods.mapNotNull { m -> m.mood?.let { LocalDate.parse(m.day).monthValue to it } }
        val avg = if (rated.isEmpty()) null else rated.map { it.second }.average()
        val dist = (1..5).map { v -> rated.count { it.second == v } }
        val bestMonth = rated.groupBy({ it.first }, { it.second })
            .filter { it.value.size >= 3 }
            .map { it.key to it.value.average() }
            .maxByOrNull { it.second }

        return YearEndStats(
            year = year,
            tripCount = dated.size,
            totalMeters = dated.sumOf { it.first.meters },
            activeDays = dated.map { it.second }.toSet().size,
            monthlyMeters = monthly.toList(),
            busiestMonth = busiest,
            longest = longest,
            reflectionDays = yearMoods.size,
            avgMood = avg,
            moodDist = dist,
            bestMoodMonth = bestMonth
        )
    }
}