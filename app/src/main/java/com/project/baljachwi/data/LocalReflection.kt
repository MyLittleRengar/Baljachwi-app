package com.project.baljachwi.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/** 기기에 저장되는 하루 회고. day가 곧 키라서 하루에 1건 */
@Entity(tableName = "reflections")
data class LocalReflection(
    @PrimaryKey val day: String, // "yyyy-MM-dd"
    val body: String,
    val mood: Int?,
    val emotions: String, // 감정 key를 쉼표로 이어 붙인 값 ("joy,calm")
    val updatedAt: Long, // 기기에서 마지막으로 고친 시각(ms)
    val dirty: Boolean, // 서버에 아직 못 올린 변경이 있음
    val deleted: Boolean // 삭제했지만 서버에 아직 반영 안 됨
)

@Dao
interface ReflectionDao {
    @Query("SELECT * FROM reflections WHERE deleted = 0 AND day BETWEEN :from AND :to ORDER BY day DESC")
    suspend fun range(from: String, to: String): List<LocalReflection>

    @Query("SELECT * FROM reflections WHERE deleted = 0 AND day IN (:days)")
    suspend fun days(days: List<String>): List<LocalReflection>

    @Query("SELECT * FROM reflections WHERE deleted = 0 ORDER BY day ASC")
    suspend fun all(): List<LocalReflection>

    /**
     * 회고 검색: 글에 단어가 들어 있고(비어 있으면 조건 없음) 기분이 같은 것(null이면 조건 없음).
     * term은 LIKE 특수문자(\, %, _)를 \로 이스케이프해서 넘긴다. 최신순 최대 50건
     */
    @Query(
        "SELECT * FROM reflections WHERE deleted = 0 " +
                "AND (:mood IS NULL OR mood = :mood) " +
                "AND (:term = '' OR body LIKE '%' || :term || '%' ESCAPE '\\') " +
                "ORDER BY day DESC LIMIT 50"
    )
    suspend fun search(term: String, mood: Int?): List<LocalReflection>

    /** 삭제 대기 중인 것까지 모두 (동기화용) */
    @Query("SELECT * FROM reflections")
    suspend fun everything(): List<LocalReflection>

    @Query("SELECT * FROM reflections WHERE dirty = 1")
    suspend fun dirtyRows(): List<LocalReflection>

    @Query("SELECT COUNT(*) FROM reflections WHERE dirty = 1")
    suspend fun dirtyCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: LocalReflection)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<LocalReflection>)

    @Query("DELETE FROM reflections WHERE day IN (:days)")
    suspend fun removeAll(days: List<String>)

    /** 올리는 사이에 또 고치지 않았을 때만 '올림 완료'로 표시 */
    @Query("UPDATE reflections SET dirty = 0 WHERE day = :day AND updatedAt = :updatedAt")
    suspend fun markClean(day: String, updatedAt: Long)

    @Query("DELETE FROM reflections WHERE day = :day AND deleted = 1 AND updatedAt = :updatedAt")
    suspend fun removeIfUnchanged(day: String, updatedAt: Long)
}