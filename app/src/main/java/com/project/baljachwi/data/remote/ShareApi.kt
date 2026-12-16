package com.project.baljachwi.data.remote

import com.project.baljachwi.BuildConfig
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ShareRow(
    @SerialName("share_token") val shareToken: String? = null,
    @SerialName("share_expires_at") val expiresAt: Long = 0,
    @SerialName("share_privacy_m") val privacyM: Int = 0,
    @SerialName("share_view_count") val viewCount: Int = 0,
    @SerialName("share_last_viewed_at") val lastViewedAt: Long = 0
)

@Serializable
internal data class ShareParams(
    @SerialName("p_trip_id") val tripId: String,
    @SerialName("p_enable") val enable: Boolean,
    @SerialName("p_regenerate") val regenerate: Boolean = false,
    @SerialName("p_expires_at") val expiresAt: Long? = null,   // null이면 유지, 0이면 만료 없음
    @SerialName("p_privacy_m") val privacyM: Int? = null       // null이면 유지
)

object ShareApi {
    /** exists: 서버에 이 기록이 있는지, token: 공유 중이면 토큰 */
    data class State(
        val exists: Boolean,
        val token: String?,
        val expiresAt: Long,
        val privacyM: Int,
        val viewCount: Int,
        val lastViewedAt: Long
    )

    suspend fun load(tripId: String): State {
        val rows = Supabase.client.from("trips")
            .select(
                Columns.list(
                    "share_token", "share_expires_at", "share_privacy_m",
                    "share_view_count", "share_last_viewed_at"
                )
            ) { filter { eq("id", tripId) } }
            .decodeList<ShareRow>()
        val r = rows.firstOrNull()
        return State(
            exists = r != null,
            token = r?.shareToken,
            expiresAt = r?.expiresAt ?: 0,
            privacyM = r?.privacyM ?: 0,
            viewCount = r?.viewCount ?: 0,
            lastViewedAt = r?.lastViewedAt ?: 0
        )
    }

    /** 새 링크를 만들거나 켬 */
    suspend fun enable(tripId: String, expiresAt: Long, privacyM: Int): String =
        Supabase.client.postgrest
            .rpc("set_share", ShareParams(tripId,
                enable = true,
                regenerate = false,
                expiresAt = expiresAt,
                privacyM = privacyM
            ))
            .decodeAs<String>()

    /** 만료나 프라이버시 구역만 바꿈 (null은 그대로 유지) */
    suspend fun update(tripId: String, expiresAt: Long?, privacyM: Int?) {
        Supabase.client.postgrest.rpc("set_share", ShareParams(tripId,
            enable = true,
            regenerate = false,
            expiresAt = expiresAt,
            privacyM = privacyM
        ))
    }

    /** 새 토큰으로 바꿈 (이전 링크는 무효, 조회수 0) */
    suspend fun regenerate(tripId: String) {
        Supabase.client.postgrest.rpc("set_share", ShareParams(tripId,
            enable = true,
            regenerate = true
        ))
    }

    suspend fun disable(tripId: String) {
        Supabase.client.postgrest.rpc("set_share", ShareParams(tripId, false))
    }

    fun urlFor(token: String): String = "${BuildConfig.WEB_BASE_URL}/s/$token"
}