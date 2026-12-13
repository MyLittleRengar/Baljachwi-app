package com.project.baljachwi.data

import android.content.Context
import androidx.room.withTransaction
import com.project.baljachwi.data.remote.SyncWorker

object TripActions {

    suspend fun addMarker(context: Context, marker: PlaceMarker) {
        BaljachwiDatabase.get(context).placeMarkerDao().insert(marker)
        SyncWorker.enqueueNow(context)
    }

    suspend fun deleteMarker(context: Context, marker: PlaceMarker) {
        val db = BaljachwiDatabase.get(context)
        db.withTransaction {
            db.pendingDeletionDao().insert(PendingDeletion(type = PendingDeletion.MARKER, targetId = marker.id))
            db.placeMarkerDao().delete(marker)
        }
        SyncWorker.enqueueNow(context)
    }

    suspend fun deleteTrip(context: Context, trip: Trip) {
        val db = BaljachwiDatabase.get(context)
        db.withTransaction {
            db.pendingDeletionDao().insert(PendingDeletion(type = PendingDeletion.TRIP, targetId = trip.id))
            db.tripDao().delete(trip)
        }
        SyncWorker.enqueueNow(context)
    }

    suspend fun renameTrip(context: Context, tripId: String, name: String) {
        BaljachwiDatabase.get(context).tripDao().rename(tripId, name.trim().take(50))
        SyncWorker.enqueueNow(context)
    }

    suspend fun setActivity(context: Context, tripId: String, type: ActivityType) {
        BaljachwiDatabase.get(context).tripDao().setActivityType(tripId, type.key)
        SyncWorker.enqueueNow(context)
    }

    suspend fun updateMarker(context: Context, markerId: String, title: String, memo: String) {
        BaljachwiDatabase.get(context).placeMarkerDao().updateText(markerId, title, memo)
        SyncWorker.enqueueNow(context)
    }

    /** 휴지통으로 이동 (30일 뒤 영구 삭제) */
    suspend fun trashTrip(context: Context, tripId: String) {
        BaljachwiDatabase.get(context).tripDao().setDeletedAt(tripId, System.currentTimeMillis())
        SyncWorker.enqueueNow(context)
    }

    suspend fun restoreTrip(context: Context, tripId: String) {
        BaljachwiDatabase.get(context).tripDao().setDeletedAt(tripId, null)
        SyncWorker.enqueueNow(context)
    }
}