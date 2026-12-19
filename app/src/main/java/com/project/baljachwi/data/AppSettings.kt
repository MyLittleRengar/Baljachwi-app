package com.project.baljachwi.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** 이 기기에만 저장되는 설정. 값이 바뀌면 화면이 자동으로 다시 그려져요. */
object AppSettings {
    private const val FILE = "settings"

    var useMiles by mutableStateOf(false)
        private set
    var defaultActivity by mutableStateOf(ActivityType.WALK)
        private set
    var accuracyMeters by mutableIntStateOf(50)
        private set
    var intervalMode by mutableStateOf(IntervalMode.NORMAL)
        private set
    var weeklyGoalKm by mutableIntStateOf(20)
        private set
    var liveUpload by mutableStateOf(false)
        private set
    var reflectReminderEnabled by mutableStateOf(false)
        private set
    var reflectReminderMinutes by mutableIntStateOf(21 * 60) // 하루 중 몇 분째인지, 기본 오후 9시
        private set

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(context: Context) {
        val p = prefs(context)
        useMiles = p.getBoolean("use_miles", false)
        defaultActivity = ActivityType.fromKey(p.getString("default_activity", ActivityType.WALK.key))
        accuracyMeters = p.getInt("accuracy_m", 50)
        intervalMode = IntervalMode.fromKey(p.getString("interval_mode", IntervalMode.NORMAL.key))
        weeklyGoalKm = p.getInt("weekly_goal_km", 20)
        liveUpload = p.getBoolean("live_upload", false)
        reflectReminderEnabled = p.getBoolean("reflect_reminder", false)
        reflectReminderMinutes = p.getInt("reflect_reminder_min", 21 * 60)
    }

    fun setUseMiles(context: Context, value: Boolean) {
        useMiles = value
        prefs(context).edit { putBoolean("use_miles", value) }
    }

    fun setDefaultActivity(context: Context, value: ActivityType) {
        defaultActivity = value
        prefs(context).edit { putString("default_activity", value.key) }
    }

    fun setAccuracyMeters(context: Context, value: Int) {
        accuracyMeters = value
        prefs(context).edit { putInt("accuracy_m", value) }
    }

    fun setIntervalMode(context: Context, value: IntervalMode) {
        intervalMode = value
        prefs(context).edit { putString("interval_mode", value.key) }
    }

    fun setWeeklyGoalKm(context: Context, value: Int) {
        weeklyGoalKm = value
        prefs(context).edit { putInt("weekly_goal_km", value) }
    }

    fun setLiveUpload(context: Context, value: Boolean) {
        liveUpload = value
        prefs(context).edit { putBoolean("live_upload", value) }
    }

    fun setReflectReminder(context: Context, value: Boolean) {
        reflectReminderEnabled = value
        prefs(context).edit { putBoolean("reflect_reminder", value) }
    }

    fun setReflectReminderMinutes(context: Context, value: Int) {
        reflectReminderMinutes = value
        prefs(context).edit { putInt("reflect_reminder_min", value) }
    }
}