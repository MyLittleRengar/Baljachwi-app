package com.project.baljachwi.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "place_markers",
    foreignKeys = [ForeignKey(
        entity = Trip::class,
        parentColumns = ["id"],
        childColumns = ["tripId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("tripId")]
)
data class PlaceMarker(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val tripId: String,
    val latitude: Double,
    val longitude: Double,
    val title: String = "",
    val memo: String = "",
    val photoPath: String? = null,
    val createdAt: Long,
    val isSynced: Boolean = false
)