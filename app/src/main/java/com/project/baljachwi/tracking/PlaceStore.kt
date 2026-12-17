package com.project.baljachwi.tracking

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import androidx.core.content.edit

data class SavedPlace(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusM: Int = 150,
    val notifyEnter: Boolean = true,
    val notifyExit: Boolean = false,
    val startOnExit: Boolean = false,
    val stopOnEnter: Boolean = false
)

/** 장소 목록 (이 기기에만 저장, 로그아웃해도 유지) */
object PlaceStore {
    private const val FILE = "places"
    private const val KEY = "list"

    private fun prefs(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun all(c: Context): List<SavedPlace> {
        val raw = prefs(c).getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SavedPlace(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    latitude = o.getDouble("lat"),
                    longitude = o.getDouble("lon"),
                    radiusM = o.optInt("radius", 150),
                    notifyEnter = o.optBoolean("notifyEnter", true),
                    notifyExit = o.optBoolean("notifyExit", false),
                    startOnExit = o.optBoolean("startOnExit", false),
                    stopOnEnter = o.optBoolean("stopOnEnter", false)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(c: Context, place: SavedPlace) {
        write(c, all(c).filter { it.id != place.id } + place)
    }

    fun delete(c: Context, id: String) {
        write(c, all(c).filter { it.id != id })
    }

    private fun write(c: Context, list: List<SavedPlace>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id).put("name", it.name)
                    .put("lat", it.latitude).put("lon", it.longitude)
                    .put("radius", it.radiusM)
                    .put("notifyEnter", it.notifyEnter).put("notifyExit", it.notifyExit)
                    .put("startOnExit", it.startOnExit).put("stopOnEnter", it.stopOnEnter)
            )
        }
        prefs(c).edit { putString(KEY, arr.toString()) }
    }

    fun flow(c: Context): Flow<List<SavedPlace>> = callbackFlow {
        val p = prefs(c)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY) trySend(all(c))
        }
        p.registerOnSharedPreferenceChangeListener(listener)
        trySend(all(c))
        awaitClose { p.unregisterOnSharedPreferenceChangeListener(listener) }
    }
}