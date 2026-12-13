package com.project.baljachwi.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 끝난 기록 중 통계가 아직 계산되지 않은 것을 점으로 계산해서 저장 */
object StatsBackfill {
    private val mutex = Mutex()

    suspend fun run(db: BaljachwiDatabase) = mutex.withLock {
        for (trip in db.tripDao().getWithoutStats()) {
            val points = db.trackPointDao().getByTrip(trip.id)
            val s = withContext(Dispatchers.Default) {
                TripStats.from(points, trip.startedAt, trip.endedAt)
            }
            db.tripDao().setStats(trip.id, s.distanceMeters, s.movingDistanceMeters, s.movingMillis)
        }
    }
}