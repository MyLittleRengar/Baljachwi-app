package com.project.baljachwi.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import com.project.baljachwi.data.ActivityType
import com.project.baljachwi.data.BaljachwiDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ActivityTransitionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!ActivityTransitionResult.hasResult(intent)) return
        val result = ActivityTransitionResult.extractResult(intent) ?: return
        val enter = result.transitionEvents
            .lastOrNull { it.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER } ?: return

        val type = when (enter.activityType) {
            DetectedActivity.WALKING -> ActivityType.WALK
            DetectedActivity.RUNNING -> ActivityType.RUN
            DetectedActivity.ON_BICYCLE -> ActivityType.BIKE
            DetectedActivity.IN_VEHICLE -> ActivityType.CAR
            else -> return
        }
        val app = context.applicationContext
        if (!AutoSettings.enabled || type.key !in AutoSettings.types) return
        if (AutoSettings.inCooldown(app) || !AutoRecorder.hasPermissions(app)) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val active = BaljachwiDatabase.get(app).tripDao().getActiveTrip()
                if (active == null) TrackingService.start(app, type, auto = true)
            } catch (_: Exception) {
                // 시스템이 백그라운드 시작을 막은 경우: 다음 감지 때 다시 시도
            } finally {
                pending.finish()
            }
        }
    }
}