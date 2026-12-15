package com.project.baljachwi.data

import android.content.Context
import androidx.room.withTransaction
import com.project.baljachwi.data.remote.SyncWorker
import java.util.UUID

object TripEditor {

    // ---- 점 목록을 바꾸는 순수 함수 (미리보기와 실제 적용에 같이 씀) ----

    /** from..to(포함) 구간만 남김 */
    fun trim(points: List<TrackPoint>, from: Int, to: Int): List<TrackPoint> =
        points.subList(from, to + 1).toList()

    /** from..to(포함) 구간을 지움. 앞뒤가 이어지지 않도록 뒤쪽 점들은 새 구간 번호를 받음 */
    fun deleteRange(points: List<TrackPoint>, from: Int, to: Int): List<TrackPoint> {
        val head = points.subList(0, from)
        val tail = points.subList(to + 1, points.size)
        if (head.isEmpty() || tail.isEmpty()) return head + tail
        val shift = (points.maxOfOrNull { it.segment } ?: 0) + 1
        return head + tail.map { it.copy(segment = it.segment + shift) }
    }

    fun removeIndices(points: List<TrackPoint>, indices: Set<Int>): List<TrackPoint> =
        points.filterIndexed { i, _ -> i !in indices }

    // ---- 실제 적용 ----

    /** 기록의 점을 kept로 통째로 바꾸고, 서버에서도 점을 지우고 다시 올리도록 예약 */
    suspend fun applyPoints(
        context: Context,
        tripId: String,
        kept: List<TrackPoint>,
        adjustTimes: Boolean = true
    ) {
        require(kept.size >= 2) { "남는 점이 2개 이상이어야 해요" }
        val db = BaljachwiDatabase.get(context)
        db.withTransaction {
            val trip = db.tripDao().getById(tripId) ?: return@withTransaction
            db.trackPointDao().deleteByTrip(tripId)
            db.trackPointDao().insertAll(kept.map { it.copy(id = 0, tripId = tripId, isSynced = false) })
            db.pendingDeletionDao().insert(PendingDeletion(type = PendingDeletion.POINTS, targetId = tripId))
            if (adjustTimes) {
                db.tripDao().updateTimes(
                    id = tripId,
                    startedAt = kept.first().recordedAt,
                    endedAt = kept.last().recordedAt.coerceAtLeast(trip.startedAt)
                )
            } else {
                // 점만 줄이는 경우: 기록의 시작·종료 시각은 그대로 두고 통계만 다시 계산
                db.tripDao().clearStats(tripId)
            }
        }
        SyncWorker.enqueueNow(context)
    }

    /** source의 경로와 마커를 target에 복사해서 붙이고, source는 휴지통으로 보냄 */
    suspend fun merge(context: Context, targetId: String, sourceId: String) {
        val db = BaljachwiDatabase.get(context)
        db.withTransaction {
            val target = db.tripDao().getById(targetId) ?: return@withTransaction
            val source = db.tripDao().getById(sourceId) ?: return@withTransaction

            val targetPoints = db.trackPointDao().getByTrip(targetId)
            val sourcePoints = db.trackPointDao().getByTrip(sourceId)
            val offset = (targetPoints.maxOfOrNull { it.segment } ?: -1) + 1
            val usedTimes = targetPoints.map { it.recordedAt }.toHashSet()
            val added = sourcePoints
                .filter { it.recordedAt !in usedTimes }
                .map { it.copy(id = 0, tripId = targetId, segment = it.segment + offset, isSynced = false) }
            if (added.isNotEmpty()) db.trackPointDao().insertAll(added)

            db.placeMarkerDao().getByTripOnce(sourceId).forEach { m ->
                db.placeMarkerDao().insert(
                    m.copy(id = UUID.randomUUID().toString(), tripId = targetId, isSynced = false)
                )
            }

            db.tripDao().updateTimes(
                id = targetId,
                startedAt = minOf(target.startedAt, source.startedAt),
                endedAt = maxOf(target.endedAt ?: target.startedAt, source.endedAt ?: source.startedAt)
            )
            db.tripDao().setDeletedAt(sourceId, System.currentTimeMillis())
        }
        SyncWorker.enqueueNow(context)
    }
}