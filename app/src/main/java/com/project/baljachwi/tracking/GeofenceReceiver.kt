package com.project.baljachwi.tracking

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import com.project.baljachwi.MainActivity
import com.project.baljachwi.R
import com.project.baljachwi.data.BaljachwiDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class GeofenceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return
        val enter = when (event.geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> true
            Geofence.GEOFENCE_TRANSITION_EXIT -> false
            else -> return
        }
        val ids = event.triggeringGeofences?.map { it.requestId } ?: return
        val app = context.applicationContext
        val places = PlaceStore.all(app).filter { it.id in ids }

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                places.forEach { handle(app, it, enter) }
            } catch (_: Exception) {
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun handle(context: Context, place: SavedPlace, enter: Boolean) {
        val recording = BaljachwiDatabase.get(context).tripDao().getActiveTrip() != null
        var action: String? = null

        if (enter && place.stopOnEnter && recording) {
            TrackingService.stop(context)
            action = "기록을 종료했어요"
        }
        if (!enter && place.startOnExit && !recording && Perms.fine(context)) {
            try {
                TrackingService.start(context)
                action = "기록을 시작했어요"
            } catch (_: Exception) {
            }
        }

        val show = if (enter) place.notifyEnter else place.notifyExit
        if (show || action != null) {
            val base = if (enter) "${place.name}에 도착했어요" else "${place.name}에서 출발했어요"
            notify(context, place.id, if (action != null) "$base · $action" else base)
        }
    }

    private fun notify(context: Context, id: String, text: String) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "장소 알림", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            context, 20,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_footprint)
            .setContentTitle("발자취")
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(id.hashCode(), n)
    }

    private companion object {
        const val CHANNEL = "places"
    }
}