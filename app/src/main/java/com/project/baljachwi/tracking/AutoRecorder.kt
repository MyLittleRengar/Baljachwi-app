package com.project.baljachwi.tracking

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.RequiresPermission
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.DetectedActivity

/** 구글 활동 인식으로 걷기/달리기/자전거/자동차 시작을 감지해서 알림을 받음 */
object AutoRecorder {

    fun hasPermissions(c: Context) = Perms.fine(c) && Perms.background(c) && Perms.activity(c)

    private fun pendingIntent(c: Context): PendingIntent = PendingIntent.getBroadcast(
        c, 10, Intent(c, ActivityTransitionReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
    )

    @SuppressLint("MissingPermission")
    fun register(context: Context) {
        val c = context.applicationContext
        if (!AutoSettings.enabled || !hasPermissions(c)) return

        val transitions = ArrayList<ActivityTransition>()
        fun add(type: Int) {
            transitions += ActivityTransition.Builder()
                .setActivityType(type)
                .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER)
                .build()
        }
        val t = AutoSettings.types
        if ("walk" in t) add(DetectedActivity.WALKING)
        if ("run" in t) add(DetectedActivity.RUNNING)
        if ("bike" in t) add(DetectedActivity.ON_BICYCLE)
        if ("car" in t) add(DetectedActivity.IN_VEHICLE)
        if (transitions.isEmpty()) return

        ActivityRecognition.getClient(c)
            .requestActivityTransitionUpdates(ActivityTransitionRequest(transitions), pendingIntent(c))
    }

    @RequiresPermission(Manifest.permission.ACTIVITY_RECOGNITION)
    fun unregister(context: Context) {
        val c = context.applicationContext
        try {
            ActivityRecognition.getClient(c).removeActivityTransitionUpdates(pendingIntent(c))
        } catch (_: Exception) {
        }
    }
}