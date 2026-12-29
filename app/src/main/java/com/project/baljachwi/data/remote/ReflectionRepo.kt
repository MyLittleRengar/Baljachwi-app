package com.project.baljachwi.data.remote

import android.content.Context
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.LocalReflection
import com.project.baljachwi.data.ReflectionDao
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import com.project.baljachwi.data.ReflectSyncWorker

/** 화면에서 쓰는 하루 회고 */
@Serializable
data class ReflectionDto(
    val id: String,
    val day: String, // "yyyy-MM-dd"
    val body: String,
    val mood: Int? = null,
    val emotions: List<String> = emptyList(),
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
private data class ReflectionWrite(
    val day: String,
    val body: String,
    val mood: Int?,
    val emotions: List<String>
)

@Serializable
private data class ReflectionPatch(val body: String, val mood: Int?, val emotions: List<String>)

/** 연속 기록 현황 */
@Serializable
data class StreakDto(
    @SerialName("current_streak") val current: Int = 0,
    @SerialName("longest_streak") val longest: Int = 0,
    @SerialName("total_days") val total: Int = 0,
    @SerialName("written_today") val writtenToday: Boolean = false
)

/**
 * 하루 회고. 읽고 쓰기는 항상 기기(Room)에서 하고, 서버(Supabase)와는 [sync]로 맞춘다.
 * 그래서 인터넷이 없어도 쓸 수 있고, 연결되면 올라간다.
 */
object ReflectionRepo {
    private const val TABLE = "daily_reflections"

    private lateinit var dao: ReflectionDao
    private lateinit var appContext: Context
    private val syncLock = Mutex()

    /** 앱이 시작될 때 한 번 호출 */
    fun init(context: Context) {
        appContext = context.applicationContext
        dao = BaljachwiDatabase.get(context).reflectionDao()
    }

    private fun List<String>.pack() = joinToString(",")
    private fun String.unpack(): List<String> = if (isEmpty()) emptyList() else split(",").filter { it.isNotEmpty() }
    private fun LocalReflection.toDto() = ReflectionDto(
        id = day,
        day = day,
        body = body,
        mood = mood,
        emotions = emotions.unpack()
    )

    // ---------------- 읽기 (기기) ----------------

    /** 한 달치 회고, 최신 날짜순 */
    suspend fun month(month: YearMonth): List<ReflectionDto> = range(month.atDay(1), month.atEndOfMonth())

    /** 기간(시작·끝 날짜 포함) 안의 회고, 최신 날짜순 */
    suspend fun range(from: LocalDate, to: LocalDate): List<ReflectionDto> =
        dao.range(from.toString(), to.toString()).map { it.toDto() }

    /** 지정한 날짜들의 회고 */
    suspend fun days(days: List<LocalDate>): List<ReflectionDto> =
        if (days.isEmpty()) emptyList() else dao.days(days.map { it.toString() }).map { it.toDto() }

    /** 내 모든 회고(날짜순) */
    suspend fun all(): List<ReflectionDto> = dao.all().map { it.toDto() }

    /** 검색 결과 최대 개수 */
    const val SEARCH_LIMIT = 50

    /**
     * 회고 검색. 기기에 저장된 회고에서 찾으므로 오프라인에서도 동작한다.
     * term은 글에서 찾을 단어(비워 두면 조건 없음), mood는 기분(null이면 조건 없음). 최신순 최대 [SEARCH_LIMIT]건
     */
    suspend fun search(term: String, mood: Int?): List<ReflectionDto> {
        val escaped = term.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return dao.search(escaped, mood).map { it.toDto() }
    }

    /** 서버에 아직 못 올린 변경 개수 */
    suspend fun pendingCount(): Int = dao.dirtyCount()

    /** 연속 기록 현황. 어제까지 이어지고 있으면 오늘 안 썼어도 끊기지 않은 것으로 계산 */
    suspend fun streaks(today: LocalDate): StreakDto {
        val days = dao.all().map { LocalDate.parse(it.day) }.distinct().sorted()
        if (days.isEmpty()) return StreakDto()
        var longest = 0
        var run = 0
        var current = 0
        var prev: LocalDate? = null
        for (d in days) {
            run = if (prev != null && d.toEpochDay() - prev.toEpochDay() == 1L) run + 1 else 1
            prev = d
            longest = maxOf(longest, run)
            if (d >= today.minusDays(1) && d <= today) current = run
        }
        return StreakDto(current = current, longest = longest, total = days.size, writtenToday = today in days)
    }

    // ---------------- 쓰기 (기기에 먼저, 서버는 가능할 때) ----------------

    /** 하루 1건. 이미 있으면 수정, 없으면 새로 추가 */
    @Suppress("UNUSED_PARAMETER")
    suspend fun save(day: LocalDate, body: String, mood: Int?, emotions: List<String>, exists: Boolean) {
        dao.upsert(
            LocalReflection(
                day = day.toString(),
                body = body,
                mood = mood,
                emotions = emotions.pack(),
                updatedAt = System.currentTimeMillis(),
                dirty = true,
                deleted = false
            )
        )
        pushQuietly()
    }

    suspend fun delete(day: LocalDate) {
        dao.upsert(
            LocalReflection(
                day = day.toString(),
                body = "",
                mood = null,
                emotions = "",
                updatedAt = System.currentTimeMillis(),
                dirty = true,
                deleted = true
            )
        )
        pushQuietly()
    }

    /** 백업 파일의 회고를 저장. 같은 날짜가 있으면 가져온 내용으로 바뀜 */
    suspend fun importRows(rows: List<BackupRow>) {
        val now = System.currentTimeMillis()
        dao.upsertAll(
            rows.map {
                LocalReflection(it.day, it.body, it.mood, it.emotions.pack(), now, dirty = true, deleted = false)
            }
        )
        pushQuietly()
    }

    // ---------------- 서버와 맞추기 ----------------

    /** 서버의 변경을 받아오고, 아직 못 올린 변경을 올린다 */
    suspend fun sync() = syncLock.withLock {
        pull()
        pushDirty()
    }

    private suspend fun pushQuietly() {
        try {
            syncLock.withLock { pushDirty() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 인터넷이 없거나 서버 오류: 기기에 남겨 두었다가 다음 동기화 때 올린다
        }
        // 못 올린 변경이 남아 있으면, 인터넷이 연결될 때 앱이 꺼져 있어도 올리도록 예약
        if (dao.dirtyCount() > 0) ReflectSyncWorker.enqueue(appContext)
    }

    private suspend fun pushDirty() {
        val rows = dao.dirtyRows()
        if (rows.isEmpty()) return
        val table = Supabase.client.from(TABLE)
        val remoteDays = table.select { filter { isIn("day", rows.map { it.day }) } }
            .decodeList<ReflectionDto>().map { it.day }.toSet()
        for ((day, body, mood, emotions, updatedAt, _, deleted) in rows) {
            when {
                deleted -> {
                    if (day in remoteDays) table.delete { filter { eq("day", day) } }
                    dao.removeIfUnchanged(day, updatedAt)
                }
                day in remoteDays -> {
                    table.update(ReflectionPatch(body, mood, emotions.unpack())) {
                        filter { eq("day", day) }
                    }
                    dao.markClean(day, updatedAt)
                }
                else -> {
                    table.insert(ReflectionWrite(day, body, mood, emotions.unpack()))
                    dao.markClean(day, updatedAt)
                }
            }
        }
    }

    private suspend fun pull() {
        // 로그인 상태가 아니면 서버 목록이 비어 보일 수 있으므로 기기 데이터를 건드리지 않는다
        if (Supabase.client.auth.currentUserOrNull() == null) return

        val remote = remoteAll()
        val remoteByDay = remote.associateBy { it.day }
        val local = dao.everything().associateBy { it.day }

        val upserts = mutableListOf<LocalReflection>()
        for ((_, day, body, mood, emotions, updatedAt) in remote) {
            val l = local[day]
            val remoteMs = updatedAt
                ?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }
                ?: 0L
            // 기기에 없거나, 기기에 못 올린 변경이 없거나, 서버가 더 나중에 고쳐졌으면 서버 내용이 이긴다
            val remoteWins = l == null || !l.dirty || remoteMs > l.updatedAt
            if (remoteWins) {
                upserts += LocalReflection(
                    day = day,
                    body = body,
                    mood = mood,
                    emotions = emotions.pack(),
                    updatedAt = if (remoteMs > 0) remoteMs else System.currentTimeMillis(),
                    dirty = false,
                    deleted = false
                )
            }
        }
        if (upserts.isNotEmpty()) dao.upsertAll(upserts)

        // 서버에는 없는데 기기에 깨끗하게 남아 있는 것은 다른 곳에서 삭제된 것.
        // 단, 서버 목록이 통째로 비어 있으면 오류일 수 있으니 지우지 않는다
        if (remote.isNotEmpty()) {
            val removals = local.values.filter { !it.dirty && it.day !in remoteByDay }.map { it.day }
            removals.chunked(500).forEach { dao.removeAll(it) }
        }
    }

    /** 서버의 모든 회고. 한 번에 1000건 제한이 있어서 해마다 나눠서 가져온다 */
    private suspend fun remoteAll(): List<ReflectionDto> {
        val first = Supabase.client.from(TABLE).select {
            order("day", Order.ASCENDING)
            limit(1)
        }.decodeList<ReflectionDto>().firstOrNull() ?: return emptyList()
        val startYear = LocalDate.parse(first.day).year
        val out = mutableListOf<ReflectionDto>()
        for (y in startYear..maxOf(startYear, LocalDate.now().year)) {
            out += Supabase.client.from(TABLE).select {
                filter {
                    gte("day", LocalDate.of(y, 1, 1).toString())
                    lte("day", LocalDate.of(y, 12, 31).toString())
                }
                order("day", Order.ASCENDING)
            }.decodeList<ReflectionDto>()
        }
        return out
    }
}