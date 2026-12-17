package com.project.baljachwi.tracking

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices

object GeofenceManager {

    fun hasPermissions(c: Context) = Perms.fine(c) && Perms.background(c)

    private fun pendingIntent(c: Context): PendingIntent = PendingIntent.getBroadcast(
        c, 11, Intent(c, GeofenceReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
    )

    /** 저장된 장소로 감시 구역을 다시 등록 (재부팅, 앱 시작, 장소 변경 때 호출) */
    @SuppressLint("MissingPermission")
    fun register(context: Context) {
        val c = context.applicationContext
        val client = LocationServices.getGeofencingClient(c)
        val pi = pendingIntent(c)
        val places = PlaceStore.all(c).take(100) // 기기당 최대 100개

        client.removeGeofences(pi).addOnCompleteListener {
            if (places.isEmpty() || !hasPermissions(c)) return@addOnCompleteListener
            val list = places.map {
                Geofence.Builder()
                    .setRequestId(it.id)
                    .setCircularRegion(it.latitude, it.longitude, it.radiusM.toFloat())
                    .setExpirationDuration(Geofence.NEVER_EXPIRE)
                    .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT)
                    .build()
            }
            // 이미 구역 안에 있어도 등록하자마자 알림이 오지 않게 함
            val request = GeofencingRequest.Builder().setInitialTrigger(0).addGeofences(list).build()
            try {
                client.addGeofences(request, pi)
            } catch (_: SecurityException) {
            }
        }
    }
}