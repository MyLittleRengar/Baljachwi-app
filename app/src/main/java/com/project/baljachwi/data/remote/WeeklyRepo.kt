package com.project.baljachwi.data.remote

import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.math.roundToInt
import io.github.jan.supabase.postgrest.query.Order

@Serializable
data class WeeklyDto(
    val id: String,
    @SerialName("week_start") val weekStart: String, // 일요일 "yyyy-MM-dd"
    val body: String
)

@Serializable
private data class WeeklyWrite(@SerialName("week_start") val weekStart: String, val body: String)

@Serializable
private data class WeeklyPatch(val body: String)

/** 주간 회고(weekly_reflections). 본인 데이터만 보이도록 서버 보안 규칙이 막아 줌 */
object WeeklyRepo {
    private const val TABLE = "weekly_reflections"

    const val MAX = 400

    private val PROMPTS = listOf(
        "이번 주 가장 잘한 일은 무엇인가요?",
        "이번 주 나를 가장 힘들게 한 일과, 어떻게 넘겼는지 적어보세요.",
        "이번 주에 새롭게 알게 된 것이나 배운 점은?",
        "이번 주 가장 고마웠던 사람이나 순간은?",
        "이번 주 가장 많이 웃은 때는 언제였나요?",
        "이번 주 하루를 다시 살 수 있다면 어떤 날을 고를까요?",
        "이번 주 나를 위해 한 일은 무엇인가요?",
        "다음 주에 꼭 해보고 싶은 한 가지는?",
        "이번 주를 한 문장으로 말한다면?",
        "이번 주 놓치고 싶지 않은 장면은?"
    )

    /** 날짜가 속한 주의 시작(일요일) */
    fun weekStartOf(day: LocalDate): LocalDate = day.minusDays((day.dayOfWeek.value % 7).toLong())

    /** 주마다 정해진 질문 (웹과 같은 질문이 나오도록 같은 방식으로 계산) */
    fun promptFor(weekStart: LocalDate): String {
        val n = (weekStart.toEpochDay() / 7.0).roundToInt()
        return PROMPTS[Math.floorMod(n, PROMPTS.size.toLong().toInt())]
    }

    suspend fun get(weekStart: LocalDate): WeeklyDto? =
        Supabase.client.from(TABLE).select {
            filter { eq("week_start", weekStart.toString()) }
        }.decodeList<WeeklyDto>().firstOrNull()

    /** 주당 1건. 이미 있으면 수정, 없으면 새로 추가 */
    suspend fun save(weekStart: LocalDate, body: String) {
        val table = Supabase.client.from(TABLE)
        if (get(weekStart) != null) {
            table.update(WeeklyPatch(body)) {
                filter { eq("week_start", weekStart.toString()) }
            }
        } else {
            table.insert(WeeklyWrite(weekStart.toString(), body))
        }
    }

    /** 내 모든 주간 회고 (오래된 순) */
    suspend fun all(): List<WeeklyDto> =
        Supabase.client.from(TABLE).select {
            order("week_start", Order.ASCENDING)
        }.decodeList<WeeklyDto>()

    /** 기간(주 시작일 기준, 시작·끝 날짜 포함)의 주간 회고 */
    suspend fun between(from: LocalDate, to: LocalDate): List<WeeklyDto> =
        Supabase.client.from(TABLE).select {
            filter {
                gte("week_start", from.toString())
                lte("week_start", to.toString())
            }
            order("week_start", Order.ASCENDING)
        }.decodeList<WeeklyDto>()

    /** 백업 파일의 주간 회고를 저장. 같은 주가 있으면 수정, 없으면 추가 */
    suspend fun importAll(rows: List<BackupWeekly>) {
        val existing = all().map { it.weekStart }.toSet()
        val table = Supabase.client.from(TABLE)
        val [updates, inserts] = rows.partition { it.weekStart in existing }
        inserts.chunked(200).forEach { chunk ->
            table.insert(chunk.map { WeeklyWrite(it.weekStart, it.body) })
        }
        updates.forEach { r ->
            table.update(WeeklyPatch(r.body)) {
                filter { eq("week_start", r.weekStart) }
            }
        }
    }

    suspend fun delete(weekStart: LocalDate) {
        Supabase.client.from(TABLE).delete {
            filter { eq("week_start", weekStart.toString()) }
        }
    }
}