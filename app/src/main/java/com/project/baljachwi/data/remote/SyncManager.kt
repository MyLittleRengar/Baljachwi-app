package com.project.baljachwi.data.remote

import androidx.room.withTransaction
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.PendingDeletion
import com.project.baljachwi.data.StatsBackfill
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SyncManager(private val db: BaljachwiDatabase) {

    /** 로그아웃 확인용: 아직 서버에 반영되지 않은 항목 수 */
    suspend fun unsyncedCount(): Int =
        db.tripDao().countUnsynced() +
                db.trackPointDao().countUnsynced() +
                db.placeMarkerDao().countUnsynced() +
                db.pendingDeletionDao().count()

    /** 실패하면 예외를 던짐 (호출한 쪽에서 재시도) */
    suspend fun sync() = mutex.withLock {
        val auth = Supabase.client.auth
        auth.awaitInitialization()
        if (auth.currentSessionOrNull() == null) return@withLock

        purgeExpiredTrash()
        pushDeletions()
        pushTrips()
        pushMarkers()
        pushPoints()
        pull()
        StatsBackfill.run(db)
    }

    private suspend fun pushDeletions() {
        val client = Supabase.client
        for ((id, type, targetId) in db.pendingDeletionDao().getAll()) {
            when (type) {
                PendingDeletion.TRIP -> client.from("trips").delete { filter { eq("id", targetId) } }
                PendingDeletion.MARKER -> client.from("place_markers").delete { filter { eq("id",
                    targetId
                ) } }
                // 점을 편집한 기록: 서버의 점을 전부 지우고, 이어지는 pushPoints에서 새 점으로 다시 올림
                PendingDeletion.POINTS -> client.from("track_points").delete { filter { eq("trip_id",
                    targetId
                ) } }
            }
            db.pendingDeletionDao().delete(id)
        }
    }

    /** 휴지통에 30일 넘게 있던 기록을 영구 삭제 */
    private suspend fun purgeExpiredTrash() {
        val cutoff = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
        for (trip in db.tripDao().getExpiredTrashed(cutoff)) {
            db.withTransaction {
                db.pendingDeletionDao().insert(PendingDeletion(type = PendingDeletion.TRIP, targetId = trip.id))
                db.tripDao().delete(trip)
            }
        }
    }

    private suspend fun pushTrips() {
        val trips = db.tripDao().getUnsynced()
        if (trips.isEmpty()) return
        Supabase.client.from("trips").upsert(trips.map { it.toDto() })
        trips.forEach {
            db.tripDao().markSynced(it.id, it.startedAt, it.endedAt, it.name, it.activityType, it.deletedAt)
        }
    }

    private suspend fun pushMarkers() {
        val markers = db.placeMarkerDao().getUnsynced()
        if (markers.isEmpty()) return
        Supabase.client.from("place_markers").upsert(markers.map { it.toDto() })
        markers.forEach { db.placeMarkerDao().markSynced(it.id, it.title, it.memo) }
    }

    private suspend fun pushPoints() {
        while (true) {
            val batch = db.trackPointDao().getUnsynced(BATCH)
            if (batch.isEmpty()) break
            Supabase.client.from("track_points").upsert(batch.map { it.toDto() }) {
                onConflict = "trip_id,recorded_at"
                ignoreDuplicates = true
            }
            db.trackPointDao().markSynced(batch.map { it.id })
        }
    }

    /** 서버에는 있는데 기기에 없는 (종료된) 기록을 내려받고, 다른 곳에서 바뀐 이름을 반영 */
    /** 서버 상태를 기기에 맞춰 줌: 새 기록 내려받기, 웹에서 바뀐 이름·유형·마커 반영, 웹에서 지운 것 삭제 */
    private suspend fun pull() {
        val client = Supabase.client
        val remoteTrips = fetchAll<TripDto>("trips")
        val remoteMarkers = fetchAll<MarkerDto>("place_markers")
        val remoteTripIds = remoteTrips.map { it.id }.toSet()
        val pendingIds = db.pendingDeletionDao().getAll().map { it.targetId }.toSet()

        // 1) 웹에서 지운 기록을 기기에서도 삭제 (서버와 동기화가 끝났고 기록 중이 아닌 것만)
        val localTrips = db.tripDao().getAll()
        val removed = localTrips.filter { it.id !in remoteTripIds && it.isSynced && it.endedAt != null }
        val syncedCount = localTrips.count { it.isSynced }
        // 한꺼번에 너무 많이 지워지는 건 이상 상황으로 보고 건너뜀
        if (removed.size <= 3 || removed.size * 2 <= syncedCount) {
            removed.forEach { db.tripDao().delete(it) }
        }

        // 2) 이름·유형 반영, 새 기록 내려받기
        val localIds = db.tripDao().getAllIds().toSet()
        for (t in remoteTrips) {
            if (t.id in pendingIds) continue

            if (t.id in localIds) {
                // 내가 아직 올리지 않은 변경이 없을 때만 서버 값을 따라감 (웹에서 바꾼 이름·유형·휴지통 상태)
                db.withTransaction {
                    val local = db.tripDao().getById(t.id)
                    val remoteDeleted = t.deletedAt.takeIf { it > 0 }
                    if (local != null && local.isSynced &&
                        (local.name != t.name || local.activityType != t.activityType || local.deletedAt != remoteDeleted)
                    ) {
                        db.tripDao().update(
                            local.copy(name = t.name, activityType = t.activityType, deletedAt = remoteDeleted)
                        )
                    }
                }
                continue
            }
            // 휴지통에 있는 기록은 새로 내려받지 않음
            if (t.endedAt == null || t.deletedAt > 0) continue

            val points = mutableListOf<TrackPointDto>()
            var from = 0L
            while (true) {
                val page = client.from("track_points").select {
                    filter { eq("trip_id", t.id) }
                    order("recorded_at", Order.ASCENDING)
                    range(from, from + PAGE - 1)
                }.decodeList<TrackPointDto>()
                points += page
                if (page.size < PAGE) break
                from += PAGE
            }
            db.withTransaction {
                db.tripDao().insertIgnore(t.toEntity())
                db.trackPointDao().insertAll(points.map { it.toEntity() })
            }
        }

        // 3) 마커 맞추기: 웹에서 추가/수정/삭제한 것 반영
        val tripIdsNow = db.tripDao().getAllIds().toSet()
        db.withTransaction {
            for (m in remoteMarkers) {
                if (m.tripId !in tripIdsNow || m.id in pendingIds) continue
                val local = db.placeMarkerDao().getById(m.id)
                if (local == null) {
                    db.placeMarkerDao().insertIgnore(m.toEntity())
                } else if (local.isSynced && (
                            local.title != m.title || local.memo != m.memo ||
                                    local.latitude != m.latitude || local.longitude != m.longitude
                            )
                ) {
                    db.placeMarkerDao().update(m.toEntity())
                }
            }
            val remoteMarkerIds = remoteMarkers.map { it.id }.toSet()
            val syncedMarkers = db.placeMarkerDao().getAllSynced()
            val gone = syncedMarkers.filter { it.id !in remoteMarkerIds }
            if (gone.size <= 3 || gone.size * 2 <= syncedMarkers.size) {
                gone.forEach { db.placeMarkerDao().delete(it) }
            }
        }
    }

    /** 표를 1000개씩 끊어서 전부 가져옴 */
    private suspend inline fun <reified T : Any> fetchAll(table: String): List<T> {
        val all = mutableListOf<T>()
        var from = 0L
        while (true) {
            val page = Supabase.client.from(table).select {
                order("id", Order.ASCENDING)
                range(from, from + PAGE - 1)
            }.decodeList<T>()
            all += page
            if (page.size < PAGE) break
            from += PAGE
        }
        return all
    }

    private companion object {
        val mutex = Mutex()
        const val BATCH = 500
        const val PAGE = 1000L
    }
}