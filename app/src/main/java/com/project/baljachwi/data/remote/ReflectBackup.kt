package com.project.baljachwi.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/** 가져올 하루 회고 한 줄 */
data class BackupRow(val day: String, val body: String, val mood: Int?, val emotions: List<String>)

/** 가져올 주간 회고 한 줄 (weekStart는 일요일) */
data class BackupWeekly(val weekStart: String, val body: String)

data class ParsedBackup(val rows: List<BackupRow>, val weekly: List<BackupWeekly>, val skipped: Int)

/** 회고 내보내기 형식(마크다운·CSV·JSON)과 백업 파일 읽기. 웹과 같은 JSON 형식을 쓴다 */
object ReflectBackup {
    private val MOOD_LABELS = mapOf(
        1 to "😞 힘들어요",
        2 to "😕 별로예요",
        3 to "😐 보통이에요",
        4 to "🙂 좋아요",
        5 to "😄 최고예요"
    )

    private val EMOTION_LABELS = mapOf(
        "joy" to "😊 기쁨", "excited" to "🥰 설렘", "calm" to "😌 평온", "grateful" to "🙏 감사",
        "proud" to "😎 뿌듯", "thrilled" to "🤩 신남", "tired" to "😴 피곤", "bored" to "😑 지루함",
        "anxious" to "😰 불안", "angry" to "😤 짜증", "sad" to "😢 슬픔", "lonely" to "🥺 외로움",
        "blah" to "😒 별로", "mixed_emotions" to "🤐 복잡함"
    )

    private val WEEKDAYS = listOf("월", "화", "수", "목", "금", "토", "일")

    private fun emotionText(keys: List<String>) = keys.joinToString(", ") { EMOTION_LABELS[it] ?: it }

    private fun dayLabel(d: LocalDate) = "${d.monthValue}월 ${d.dayOfMonth}일 (${WEEKDAYS[d.dayOfWeek.value - 1]})"

    fun toMarkdown(rows: List<ReflectionDto>, weekly: List<WeeklyDto> = emptyList()): String {
        val lines = mutableListOf("# 회고록", "", "내보낸 날짜: ${LocalDate.now()} · 총 ${rows.size}일", "")
        var currentMonth = ""
        rows.sortedBy { it.day }.forEach { r ->
            val date = LocalDate.parse(r.day)
            val month = r.day.substring(0, 7)
            if (month != currentMonth) {
                currentMonth = month
                lines += "## ${date.year}년 ${date.monthValue}월"
                lines += ""
            }
            val mood = r.mood?.let { MOOD_LABELS[it] }.orEmpty()
            lines += "### ${dayLabel(date)}${if (mood.isNotEmpty()) "  $mood" else ""}"
            if (r.emotions.isNotEmpty()) {
                lines += "감정: ${emotionText(r.emotions)}"
            }
            lines += ""
            if (r.body.isNotBlank()) {
                lines += r.body.trim()
                lines += ""
            }
        }
        if (weekly.isNotEmpty()) {
            lines += "## 주간 회고"
            lines += ""
            weekly.sortedBy { it.weekStart }.forEach { w ->
                val start = LocalDate.parse(w.weekStart)
                lines += "### ${dayLabel(start)} ~ ${dayLabel(start.plusDays(6))}"
                lines += ""
                if (w.body.isNotBlank()) {
                    lines += w.body.trim()
                    lines += ""
                }
            }
        }
        return lines.joinToString("\n")
    }

    private fun csvCell(v: String) = "\"" + v.replace("\"", "\"\"") + "\""

    fun toCsv(rows: List<ReflectionDto>): String {
        val head = listOf("날짜", "기분(1~5)", "감정", "한 줄 회고").joinToString(",") { csvCell(it) }
        val body = rows.sortedBy { it.day }.map { r ->
            listOf(
                r.day,
                r.mood?.toString().orEmpty(),
                emotionText(r.emotions).replace(", ", "/"),
                r.body.replace(Regex("\\r?\\n"), " ")
            ).joinToString(",") { csvCell(it) }
        }
        // 엑셀에서 한글이 깨지지 않도록 맨 앞에 BOM을 붙인다
        return "\uFEFF" + (listOf(head) + body).joinToString("\r\n")
    }

    fun toJson(rows: List<ReflectionDto>, weekly: List<WeeklyDto> = emptyList()): String {
        val root = buildJsonObject {
            put("app", "baljachwi-reflect")
            put("version", 1)
            put("exportedAt", Instant.now().toString())
            putJsonArray("reflections") {
                rows.sortedBy { it.day }.forEach { r ->
                    add(
                        buildJsonObject {
                            put("day", r.day)
                            put("mood", r.mood)
                            putJsonArray("emotions") { r.emotions.forEach { add(JsonPrimitive(it)) } }
                            put("body", r.body)
                        }
                    )
                }
            }
            putJsonArray("weekly") {
                weekly.sortedBy { it.weekStart }.forEach { w ->
                    add(
                        buildJsonObject {
                            put("week_start", w.weekStart)
                            put("body", w.body)
                        }
                    )
                }
            }
        }
        return Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), root)
    }

    /** 내보낸 JSON 백업 파일에서 올바른 항목만 골라낸다. 같은 날짜(주)가 여러 번이면 마지막 것을 쓴다 */
    fun parse(text: String): ParsedBackup {
        val root = Json.parseToJsonElement(text).jsonObject
        val arr: JsonArray = root["reflections"]?.jsonArray ?: error("회고 목록이 없는 파일이에요")
        require(arr.size <= 20000) { "한 번에 가져올 수 있는 개수(20,000일)를 넘었어요" }

        val byDay = LinkedHashMap<String, BackupRow>()
        var skipped = 0
        for (el in arr) {
            val row = runCatching {
                val o = el.jsonObject
                val day = o["day"]?.jsonPrimitive?.contentOrNull ?: error("no day")
                LocalDate.parse(day) // 달력에 없는 날짜면 예외
                val moodEl = o["mood"]
                val mood = if (moodEl == null || moodEl is JsonNull) null else moodEl.jsonPrimitive.int
                require(mood == null || mood in 1..5)
                val emotions = (o["emotions"] as? JsonArray)
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                    ?.filter { it.isNotEmpty() && it.length <= 30 }
                    ?.distinct()?.take(3)
                    ?: emptyList()
                val body = (o["body"]?.jsonPrimitive?.contentOrNull ?: "").take(200)
                BackupRow(day, body, mood, emotions)
            }.getOrNull()
            if (row == null) skipped++ else byDay[row.day] = row
        }

        // 주간 회고 (예전 백업 파일에는 없을 수 있다). 주 시작일은 일요일이어야 한다
        val weeklyByStart = LinkedHashMap<String, BackupWeekly>()
        for (el in (root["weekly"] as? JsonArray) ?: JsonArray(emptyList())) {
            val w = runCatching {
                val o = el.jsonObject
                val start = o["week_start"]?.jsonPrimitive?.contentOrNull ?: error("no start")
                require(LocalDate.parse(start).dayOfWeek == DayOfWeek.SUNDAY)
                val body = (o["body"]?.jsonPrimitive?.contentOrNull ?: "").trim().take(400)
                require(body.isNotEmpty())
                BackupWeekly(start, body)
            }.getOrNull()
            if (w == null) skipped++ else weeklyByStart[w.weekStart] = w
        }

        return ParsedBackup(
            rows = byDay.values.sortedBy { it.day },
            weekly = weeklyByStart.values.sortedBy { it.weekStart },
            skipped = skipped
        )
    }
}