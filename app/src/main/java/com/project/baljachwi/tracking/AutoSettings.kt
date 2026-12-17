package com.project.baljachwi.tracking

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** 자동 기록 설정 (이 기기에만 저장) */
object AutoSettings {
    private const val FILE = "auto"
    private const val COOLDOWN_MS = 10 * 60_000L

    var enabled by mutableStateOf(false)
        private set
    var types by mutableStateOf(setOf("walk", "run", "bike"))
        private set
    var stopMinutes by mutableIntStateOf(10)
        private set

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(c: Context) {
        val p = prefs(c)
        enabled = p.getBoolean("enabled", false)
        types = p.getStringSet("types", null)?.toSet() ?: setOf("walk", "run", "bike")
        stopMinutes = p.getInt("stop_min", 10)
    }

    fun setEnabled(c: Context, v: Boolean) {
        enabled = v
        prefs(c).edit { putBoolean("enabled", v) }
    }

    fun setTypes(c: Context, v: Set<String>) {
        types = v
        prefs(c).edit { putStringSet("types", v) }
    }

    fun setStopMinutes(c: Context, v: Int) {
        stopMinutes = v
        prefs(c).edit {putInt("stop_min", v)}
    }

    /** 기록이 끝난 시각을 남겨서, 직후에 자동으로 다시 시작되지 않게 함 */
    fun markStopped(c: Context) {
        prefs(c).edit { putLong("last_stop", System.currentTimeMillis())}
    }

    fun inCooldown(c: Context): Boolean =
        System.currentTimeMillis() - prefs(c).getLong("last_stop", 0L) < COOLDOWN_MS
}