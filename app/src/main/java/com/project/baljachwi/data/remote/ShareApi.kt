package com.project.baljachwi.data.remote

import com.project.baljachwi.BuildConfig
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ShareRow(@SerialName("share_token") val shareToken: String? = null)

@Serializable
internal data class ShareParams(
    @SerialName("p_trip_id") val tripId: String,
    @SerialName("p_enable") val enable: Boolean
)

object ShareApi {
    /** exists: 서버에 이 기록이 있는지, token: 공유 중이면 토큰 */
    data class State(val exists: Boolean, val token: String?)

    suspend fun load(tripId: String): State {
        val rows = Supabase.client.from("trips")
            .select(Columns.list("share_token")) { filter { eq("id", tripId) } }
            .decodeList<ShareRow>()
        return State(exists = rows.isNotEmpty(), token = rows.firstOrNull()?.shareToken)
    }

    suspend fun enable(tripId: String): String =
        Supabase.client.postgrest.rpc("set_share_token", ShareParams(tripId, true))
            .decodeAs<String>()

    suspend fun disable(tripId: String) {
        Supabase.client.postgrest.rpc("set_share_token", ShareParams(tripId, false))
    }

    fun urlFor(token: String): String = "${BuildConfig.WEB_BASE_URL}/s/$token"
}