package com.project.baljachwi.data.remote

import com.project.baljachwi.data.BaljachwiDatabase
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import java.util.concurrent.atomic.AtomicBoolean

/** 기록 중인 여행의 새 점만 바로 서버로 올림 (실시간 보기용). 실패해도 일반 동기화가 나중에 올려줌 */
object LiveUploader {
    private val busy = AtomicBoolean(false)

    suspend fun push(db: BaljachwiDatabase, tripId: String) {
        if (!busy.compareAndSet(false, true)) return // 이미 올리는 중이면 건너뜀
        try {
            val auth = Supabase.client.auth
            auth.awaitInitialization()
            if (auth.currentSessionOrNull() == null) return

            // 점을 올리려면 서버에 기록(trip) 행이 먼저 있어야 함
            val trip = db.tripDao().getById(tripId) ?: return
            if (!trip.isSynced) {
                Supabase.client.from("trips").upsert(trip.toDto())
                db.tripDao().markSynced(
                    trip.id, trip.startedAt, trip.endedAt, trip.name, trip.activityType, trip.deletedAt
                )
            }

            while (true) {
                val batch = db.trackPointDao().getUnsyncedByTrip(tripId, 200)
                if (batch.isEmpty()) break
                Supabase.client.from("track_points").upsert(batch.map { it.toDto() }) {
                    onConflict = "trip_id,recorded_at"
                    ignoreDuplicates = true
                }
                db.trackPointDao().markSynced(batch.map { it.id })
            }
        } catch (_: Exception) {
            // 인터넷이 없는 등: 다음 주기나 일반 동기화에서 다시 시도
        } finally {
            busy.set(false)
        }
    }
}