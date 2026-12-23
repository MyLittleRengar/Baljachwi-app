package com.project.baljachwi.data.remote

import android.content.Context
import com.project.baljachwi.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import androidx.core.content.edit
import io.github.jan.supabase.auth.exception.NoSessionFoundException

/** 가계부 로그인 세션을 발자취 로그인과 섞이지 않도록 별도 파일에 보관한다 */
private class ChagokSessionManager(context: Context) : SessionManager {
    private val prefs = context.getSharedPreferences("chagok_auth", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun saveSession(session: UserSession) {
        prefs.edit { putString("session", json.encodeToString(UserSession.serializer(), session)) }
    }

    override suspend fun loadSession(): UserSession {
        val raw = prefs.getString("session", null) ?: throw NoSessionFoundException()
        return runCatching { json.decodeFromString(UserSession.serializer(), raw) }
            .getOrElse { throw NoSessionFoundException() }
    }

    override suspend fun deleteSession() {
        prefs.edit { remove("session") }
    }
}

/** 가계부(Chagok) 서버 연결. 발자취 서버와는 따로 로그인한다 */
object Chagok {
    private var appContext: Context? = null

    /** 앱이 시작될 때 한 번 호출 */
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /** local.properties에 CHAGOK_URL, CHAGOK_KEY가 있는지 */
    val configured: Boolean
        get() = BuildConfig.CHAGOK_URL.isNotBlank() && BuildConfig.CHAGOK_KEY.isNotBlank()

    /** configured가 true일 때만 접근할 것 */
    val client: SupabaseClient by lazy {
        val ctx = checkNotNull(appContext) { "Chagok.init(context)를 먼저 호출해야 해요" }
        createSupabaseClient(
            supabaseUrl = BuildConfig.CHAGOK_URL,
            supabaseKey = BuildConfig.CHAGOK_KEY
        ) {
            install(Auth) { sessionManager = ChagokSessionManager(ctx) }
            install(Postgrest)
        }
    }
}

@Serializable
data class TxCategory(val name: String = "", val emoji: String? = null)

/** 가계부 거래 한 건 (금액·종류·가맹점·시각·카테고리만 읽는다) */
@Serializable
data class ChagokTx(
    val id: String,
    val amount: Long,
    val type: String, // expense | income | transfer
    val merchant: String? = null,
    @SerialName("occurred_at") val occurredAt: String,
    val categories: TxCategory? = null
) {
    val epochMs: Long get() = OffsetDateTime.parse(occurredAt).toInstant().toEpochMilli()
}

object ChagokRepo {
    /** 하루(기기 시간 기준)의 거래를 시간순으로 */
    suspend fun day(day: LocalDate): List<ChagokTx> = between(day, day)

    /** 기간(시작·끝 날짜 포함)의 거래. 한 번에 1000건 제한이 있어서 달마다 나눠서 가져온다 */
    suspend fun range(from: LocalDate, to: LocalDate): List<ChagokTx> {
        val out = mutableListOf<ChagokTx>()
        var cur = from
        while (!cur.isAfter(to)) {
            val monthEnd = cur.withDayOfMonth(cur.lengthOfMonth())
            val segEnd = if (monthEnd.isAfter(to)) to else monthEnd
            out += between(cur, segEnd)
            cur = segEnd.plusDays(1)
        }
        return out
    }

    private suspend fun between(from: LocalDate, toInclusive: LocalDate): List<ChagokTx> {
        val zone = ZoneId.systemDefault()
        val start = from.atStartOfDay(zone).toInstant()
        val end = toInclusive.plusDays(1).atStartOfDay(zone).toInstant()
        return Chagok.client.from("transactions").select(
            Columns.raw("id,amount,type,merchant,occurred_at,categories(name,emoji)")
        ) {
            filter {
                exact("deleted_at", null)
                gte("occurred_at", start.toString())
                lt("occurred_at", end.toString())
            }
            order("occurred_at", Order.ASCENDING)
        }.decodeList<ChagokTx>()
    }
}