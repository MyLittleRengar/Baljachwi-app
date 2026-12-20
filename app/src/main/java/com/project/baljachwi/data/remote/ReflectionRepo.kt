package com.project.baljachwi.data.remote

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.YearMonth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName

/** 서버에서 읽어온 하루 회고 */
@Serializable
data class ReflectionDto(
    val id: String,
    val day: String, // "yyyy-MM-dd"
    val body: String,
    val mood: Int? = null,
    val emotions: List<String> = emptyList()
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

@Serializable
private data class StreakParams(@SerialName("p_today") val today: String)

/** 연속 기록 현황 (서버 함수 get_reflection_streaks의 결과) */
@Serializable
data class StreakDto(
    @SerialName("current_streak") val current: Int = 0,
    @SerialName("longest_streak") val longest: Int = 0,
    @SerialName("total_days") val total: Int = 0,
    @SerialName("written_today") val writtenToday: Boolean = false
)

/** 하루 회고(daily_reflections). 본인 데이터만 보이도록 서버 보안 규칙이 막아 줌 */
object ReflectionRepo {
    private const val TABLE = "daily_reflections"

    /** 한 달치 회고, 최신 날짜순 */
    suspend fun month(month: YearMonth): List<ReflectionDto> =
        Supabase.client.from(TABLE).select {
            filter {
                gte("day", month.atDay(1).toString())
                lte("day", month.atEndOfMonth().toString())
            }
            order("day", Order.DESCENDING)
        }.decodeList<ReflectionDto>()

    /** 연속 기록 현황. 어제까지 이어지고 있으면 오늘 안 썼어도 끊기지 않은 것으로 계산됨 */
    suspend fun streaks(today: LocalDate): StreakDto =
        Supabase.client.postgrest
            .rpc("get_reflection_streaks", StreakParams(today.toString()))
            .decodeList<StreakDto>()
            .firstOrNull() ?: StreakDto()

    /** 기간(시작·끝 날짜 포함) 안의 회고 */
    suspend fun range(from: LocalDate, to: LocalDate): List<ReflectionDto> =
        Supabase.client.from(TABLE).select {
            filter {
                gte("day", from.toString())
                lte("day", to.toString())
            }
            order("day", Order.DESCENDING)
        }.decodeList<ReflectionDto>()

    /** 지정한 날짜들의 회고 */
    suspend fun days(days: List<LocalDate>): List<ReflectionDto> {
        if (days.isEmpty()) return emptyList()
        return Supabase.client.from(TABLE).select {
            filter { isIn("day", days.map { it.toString() }) }
        }.decodeList<ReflectionDto>()
    }

    /** 하루 1건. 이미 있으면 수정, 없으면 새로 추가 */
    suspend fun save(day: LocalDate, body: String, mood: Int?, emotions: List<String>, exists: Boolean) {
        val table = Supabase.client.from(TABLE)
        if (exists) {
            table.update(ReflectionPatch(body, mood, emotions)) {
                filter { eq("day", day.toString()) }
            }
        } else {
            table.insert(ReflectionWrite(day.toString(), body, mood, emotions))
        }
    }

    suspend fun delete(day: LocalDate) {
        Supabase.client.from(TABLE).delete {
            filter { eq("day", day.toString()) }
        }
    }
}