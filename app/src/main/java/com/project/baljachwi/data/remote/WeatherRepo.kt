package com.project.baljachwi.data.remote

import com.project.baljachwi.data.BaljachwiDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import kotlin.math.roundToInt

@Serializable
private data class DailyBlock(
    val time: List<String> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int?> = emptyList(),
    @SerialName("temperature_2m_max") val tmax: List<Double?> = emptyList(),
    @SerialName("temperature_2m_min") val tmin: List<Double?> = emptyList(),
    @SerialName("precipitation_sum") val rain: List<Double?> = emptyList()
)

@Serializable
private data class DailyResponse(val daily: DailyBlock? = null)

/** 날짜별 날씨(Open-Meteo). 날씨 서비스에는 날짜와 뭉뚱그린 좌표만 보낸다 */
object WeatherRepo {
    data class Point(val lat: Double, val lon: Double)
    data class DayWeather(val code: Int, val tmax: Double?, val tmin: Double?, val rain: Double?)

    enum class Group(val label: String, val emoji: String) {
        CLEAR("맑음", "☀️"),
        CLOUDY("흐림", "☁️"),
        WET("비·눈", "🌧️")
    }

    data class Info(val emoji: String, val label: String, val group: Group)

    /** 위치를 모를 때 쓰는 기본값(서울 부근) */
    private val DEFAULT_POINT = Point(37.6, 127.0)

    private const val DAILY = "weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum"
    private val json = Json { ignoreUnknownKeys = true }
    private var baseCache: Point? = null

    /** WMO 날씨 코드 → 이모지·이름·묶음 */
    fun info(code: Int): Info = when (code) {
        0 -> Info("☀️", "맑음", Group.CLEAR)
        1 -> Info("🌤️", "대체로 맑음", Group.CLEAR)
        2 -> Info("⛅", "구름 조금", Group.CLEAR)
        3 -> Info("☁️", "흐림", Group.CLOUDY)
        45, 48 -> Info("🌫️", "안개", Group.CLOUDY)
        in 51..55 -> Info("🌦️", "이슬비", Group.WET)
        56, 57 -> Info("🌧️", "어는 이슬비", Group.WET)
        in 61..67 -> Info("🌧️", "비", Group.WET)
        in 71..75 -> Info("🌨️", "눈", Group.WET)
        77 -> Info("❄️", "싸락눈", Group.WET)
        in 80..82 -> Info("🌦️", "소나기", Group.WET)
        85, 86 -> Info("🌨️", "눈 소나기", Group.WET)
        in 95..99 -> Info("⛈️", "뇌우", Group.WET)
        else -> Info("🌡️", "알 수 없음", Group.CLOUDY)
    }

    private fun coarse(v: Double) = (v * 10).roundToInt() / 10.0

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        try {
            if (c.responseCode !in 200..299) error("http ${c.responseCode}")
            c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun parse(text: String): Map<LocalDate, DayWeather> {
        val d = json.decodeFromString<DailyResponse>(text).daily ?: return emptyMap()
        val out = LinkedHashMap<LocalDate, DayWeather>()
        d.time.forEachIndexed { i, day ->
            val code = d.weatherCode.getOrNull(i) ?: return@forEachIndexed
            out[LocalDate.parse(day)] = DayWeather(code, d.tmax.getOrNull(i), d.tmin.getOrNull(i), d.rain.getOrNull(i))
        }
        return out
    }

    /**
     * 기간(from~to, 날짜 포함)의 날짜별 날씨. 최근 7일은 예보 서비스의 지난 기록으로,
     * 그보다 이전은 과거 관측 자료로 가져와 합친다.
     */
    suspend fun range(p: Point, from: LocalDate, to: LocalDate): Map<LocalDate, DayWeather> {
        val lat = coarse(p.lat)
        val lon = coarse(p.lon)
        val recentStart = LocalDate.now().minusDays(7)
        val out = HashMap<LocalDate, DayWeather>()
        if (from.isBefore(recentStart)) {
            val end = if (to.isBefore(recentStart)) to else recentStart.minusDays(1)
            out.putAll(
                parse(
                    get(
                        "https://archive-api.open-meteo.com/v1/archive?latitude=$lat&longitude=$lon" +
                                "&start_date=$from&end_date=$end&daily=$DAILY&timezone=auto"
                    )
                )
            )
        }
        if (!to.isBefore(recentStart)) {
            val recent = parse(
                get(
                    "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                            "&daily=$DAILY&timezone=auto&past_days=7&forecast_days=1"
                )
            )
            recent.forEach { [d, w] -> if (!d.isBefore(from) && !d.isAfter(to)) out[d] = w }
        }
        return out
    }

    /** 기준 위치: 가장 최근 발자취 기록의 출발 지점. 기록이 없으면 서울 부근 */
    suspend fun baseLocation(db: BaljachwiDatabase): Point {
        baseCache?.let { return it }
        val p = withContext(Dispatchers.IO) {
            val latest = db.tripDao().observeAll().first().maxByOrNull { it.startedAt }
            latest?.let { db.trackPointDao().firstOf(it.id) }?.let { Point(it.latitude, it.longitude) }
        } ?: DEFAULT_POINT
        baseCache = p
        return p
    }

    /** 그날 발자취가 있으면 그 출발 지점, 없으면 기준 위치 */
    suspend fun pointFor(db: BaljachwiDatabase, tripId: String?): Point {
        if (tripId != null) {
            val pt = withContext(Dispatchers.IO) { db.trackPointDao().firstOf(tripId) }
            if (pt != null) return Point(pt.latitude, pt.longitude)
        }
        return baseLocation(db)
    }
}