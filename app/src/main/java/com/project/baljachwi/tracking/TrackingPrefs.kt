package com.project.baljachwi.tracking

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

object TrackingPrefs {
    private const val FILE = "tracking"
    private const val KEY_PAUSED = "paused"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun isPaused(context: Context): Boolean = prefs(context).getBoolean(KEY_PAUSED, false)

    fun setPaused(context: Context, paused: Boolean) {
        prefs(context).edit().putBoolean(KEY_PAUSED, paused).apply()
    }

    fun pausedFlow(context: Context): Flow<Boolean> = callbackFlow {
        val p = prefs(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            if (key == KEY_PAUSED) trySend(sp.getBoolean(KEY_PAUSED, false))
        }
        p.registerOnSharedPreferenceChangeListener(listener)
        trySend(p.getBoolean(KEY_PAUSED, false))
        awaitClose { p.unregisterOnSharedPreferenceChangeListener(listener) }
    }
}