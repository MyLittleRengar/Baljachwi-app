package com.project.baljachwi.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(trip: Trip)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(trip: Trip)

    @Update
    suspend fun update(trip: Trip)

    @Delete
    suspend fun delete(trip: Trip)

    @Query("SELECT * FROM trips WHERE id = :id")
    suspend fun getById(id: String): Trip?

    @Query("SELECT * FROM trips WHERE deletedAt IS NULL ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<Trip>>

    @Query("SELECT * FROM trips WHERE id = :id")
    fun observeById(id: String): Flow<Trip?>

    @Query("SELECT * FROM trips WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActiveTrip(): Trip?

    @Query("SELECT * FROM trips WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeActiveTrip(): Flow<Trip?>

    @Query("SELECT * FROM trips WHERE isSynced = 0")
    suspend fun getUnsynced(): List<Trip>

    // 올리는 사이에 값이 바뀌었다면 동기화 완료로 표시하지 않음
    @Query(
        "UPDATE trips SET isSynced = 1 WHERE id = :id AND startedAt = :startedAt " +
                "AND endedAt IS :endedAt AND name = :name AND activityType = :activityType " +
                "AND deletedAt IS :deletedAt"
    )
    suspend fun markSynced(
        id: String, startedAt: Long, endedAt: Long?, name: String, activityType: String, deletedAt: Long?
    )

    @Query("SELECT id FROM trips")
    suspend fun getAllIds(): List<String>

    @Query("SELECT COUNT(*) FROM trips WHERE isSynced = 0")
    suspend fun countUnsynced(): Int

    @Query("SELECT * FROM trips")
    suspend fun getAll(): List<Trip>

    @Query("UPDATE trips SET name = :name, isSynced = 0 WHERE id = :id")
    suspend fun rename(id: String, name: String)

    @Query("UPDATE trips SET activityType = :type, isSynced = 0 WHERE id = :id")
    suspend fun setActivityType(id: String, type: String)

    @Query(
        "UPDATE trips SET distanceMeters = :distance, movingDistanceMeters = :movingDistance, " +
                "movingMillis = :movingMillis WHERE id = :id"
    )
    suspend fun setStats(id: String, distance: Double, movingDistance: Double, movingMillis: Long)

    @Query("SELECT * FROM trips WHERE endedAt IS NOT NULL AND distanceMeters IS NULL AND deletedAt IS NULL")
    suspend fun getWithoutStats(): List<Trip>

    // ---- 휴지통 ----
    @Query("UPDATE trips SET deletedAt = :deletedAt, isSynced = 0 WHERE id = :id")
    suspend fun setDeletedAt(id: String, deletedAt: Long?)

    @Query("SELECT * FROM trips WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrashed(): Flow<List<Trip>>

    @Query("SELECT COUNT(*) FROM trips WHERE deletedAt IS NOT NULL")
    fun observeTrashedCount(): Flow<Int>

    @Query("SELECT * FROM trips WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun getExpiredTrashed(before: Long): List<Trip>

    // ---- 점 편집 ----
    // 시작/종료 시각을 바꾸고, 통계 캐시를 비워서 다시 계산하게 함
    @Query(
        "UPDATE trips SET startedAt = :startedAt, endedAt = :endedAt, isSynced = 0, " +
                "distanceMeters = NULL, movingDistanceMeters = NULL, movingMillis = NULL WHERE id = :id"
    )
    suspend fun updateTimes(id: String, startedAt: Long, endedAt: Long)

    @Query("SELECT COUNT(*) FROM trips WHERE deletedAt IS NULL")
    suspend fun countAll(): Int

    @Query("SELECT * FROM trips WHERE endedAt IS NOT NULL AND deletedAt IS NULL AND endedAt < :before")
    suspend fun getEndedBefore(before: Long): List<Trip>

    @Query("UPDATE trips SET distanceMeters = NULL, movingDistanceMeters = NULL, movingMillis = NULL WHERE id = :id")
    suspend fun clearStats(id: String)

    @Query("SELECT * FROM trips WHERE endedAt IS NOT NULL AND deletedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getLatestEnded(): Trip?
}

@Dao
interface TrackPointDao {
    @Insert
    suspend fun insert(point: TrackPoint)

    @Insert
    suspend fun insertAll(points: List<TrackPoint>)

    @Query("SELECT * FROM track_points WHERE tripId = :tripId ORDER BY recordedAt")
    fun observeByTrip(tripId: String): Flow<List<TrackPoint>>

    @Query("SELECT COUNT(*) FROM track_points WHERE tripId = :tripId")
    fun observeCount(tripId: String): Flow<Int>

    @Query("SELECT * FROM track_points WHERE isSynced = 0 ORDER BY id LIMIT :limit")
    suspend fun getUnsynced(limit: Int): List<TrackPoint>

    @Query("SELECT COUNT(*) FROM track_points WHERE isSynced = 0")
    suspend fun countUnsynced(): Int

    @Query("SELECT MAX(recordedAt) FROM track_points WHERE tripId = :tripId")
    suspend fun getLastRecordedAt(tripId: String): Long?

    @Query("SELECT * FROM track_points WHERE tripId = :tripId ORDER BY recordedAt")
    suspend fun getByTrip(tripId: String): List<TrackPoint>

    @Query("SELECT * FROM track_points WHERE tripId = :tripId ORDER BY recordedAt LIMIT 1")
    suspend fun firstOf(tripId: String): TrackPoint?

    /** 기록의 마지막(도착) 지점 */
    @Query("SELECT * FROM track_points WHERE tripId = :tripId ORDER BY recordedAt DESC LIMIT 1")
    suspend fun lastOf(tripId: String): TrackPoint?

    @Query("UPDATE track_points SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<Long>)

    @Query("SELECT MAX(segment) FROM track_points WHERE tripId = :tripId")
    suspend fun getMaxSegment(tripId: String): Int?

    @Query("DELETE FROM track_points WHERE tripId = :tripId")
    suspend fun deleteByTrip(tripId: String)

    @Query("SELECT COUNT(*) FROM track_points")
    suspend fun countAll(): Int

    @Query("SELECT * FROM track_points WHERE tripId = :tripId AND isSynced = 0 ORDER BY id LIMIT :limit")
    suspend fun getUnsyncedByTrip(tripId: String, limit: Int): List<TrackPoint>
}

@Dao
interface PlaceMarkerDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(marker: PlaceMarker)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(marker: PlaceMarker)

    @Update
    suspend fun update(marker: PlaceMarker)

    @Delete
    suspend fun delete(marker: PlaceMarker)

    @Query("SELECT * FROM place_markers WHERE tripId = :tripId ORDER BY createdAt")
    fun observeByTrip(tripId: String): Flow<List<PlaceMarker>>

    @Query("SELECT * FROM place_markers WHERE isSynced = 0")
    suspend fun getUnsynced(): List<PlaceMarker>

    // 올리는 사이에 제목/메모가 바뀌었다면 동기화 완료로 표시하지 않음
    @Query("UPDATE place_markers SET isSynced = 1 WHERE id = :id AND title = :title AND memo = :memo")
    suspend fun markSynced(id: String, title: String, memo: String)

    @Query("SELECT * FROM place_markers WHERE id = :id")
    suspend fun getById(id: String): PlaceMarker?

    @Query("SELECT * FROM place_markers WHERE isSynced = 1")
    suspend fun getAllSynced(): List<PlaceMarker>

    @Query("UPDATE place_markers SET title = :title, memo = :memo, isSynced = 0 WHERE id = :id")
    suspend fun updateText(id: String, title: String, memo: String)

    @Query("SELECT COUNT(*) FROM place_markers WHERE isSynced = 0")
    suspend fun countUnsynced(): Int

    @Query("SELECT * FROM place_markers WHERE tripId = :tripId")
    suspend fun getByTripOnce(tripId: String): List<PlaceMarker>

    /** 이름(제목)을 붙인 장소 마커 모두 */
    @Query("SELECT * FROM place_markers WHERE title != ''")
    suspend fun getTitled(): List<PlaceMarker>
}

@Dao
interface PendingDeletionDao {
    @Insert
    suspend fun insert(item: PendingDeletion)

    @Query("SELECT * FROM pending_deletions ORDER BY id")
    suspend fun getAll(): List<PendingDeletion>

    @Query("DELETE FROM pending_deletions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM pending_deletions")
    suspend fun count(): Int
}