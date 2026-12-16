package com.project.baljachwi.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class TripPlan(val tripId: String, val name: String, val before: Int, val after: Int)

data class CleanPlan(val trips: List<TripPlan>) {
    val before: Int get() = trips.sumOf { it.before }
    val after: Int get() = trips.sumOf { it.after }
}

object StorageCleaner {
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** 정리 대상과 줄어드는 점 개수를 미리 계산 (아직 아무것도 바꾸지 않음) */
    suspend fun plan(context: Context, olderThanDays: Int, toleranceM: Double): CleanPlan =
        withContext(Dispatchers.Default) {
            val db = BaljachwiDatabase.get(context)
            val cutoff = System.currentTimeMillis() - olderThanDays * DAY_MS
            val plans = ArrayList<TripPlan>()
            for ((id, name) in db.tripDao().getEndedBefore(cutoff)) {
                val points = db.trackPointDao().getByTrip(id)
                if (points.size < 50) continue
                val kept = Simplifier.simplify(points, toleranceM)
                // 점이 10% 넘게 줄어드는 기록만 대상
                if (kept.size <= points.size * 0.9) plans.add(TripPlan(id, name, points.size, kept.size))
            }
            CleanPlan(plans)
        }

    suspend fun apply(
        context: Context,
        plan: CleanPlan,
        toleranceM: Double,
        onProgress: (done: Int, total: Int) -> Unit
    ) = withContext(Dispatchers.Default) {
        val db = BaljachwiDatabase.get(context)
        plan.trips.forEachIndexed { i, p ->
            val points = db.trackPointDao().getByTrip(p.tripId)
            val kept = Simplifier.simplify(points, toleranceM)
            if (kept.size >= 2 && kept.size < points.size) {
                TripEditor.applyPoints(context, p.tripId, kept, adjustTimes = false)
            }
            onProgress(i + 1, plan.trips.size)
        }
        StatsBackfill.run(db)
        // 기기 파일 크기를 실제로 줄임
        try {
            db.openHelper.writableDatabase.execSQL("VACUUM")
        } catch (_: Exception) {
        }
    }
}