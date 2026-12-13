package com.project.baljachwi.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "track_points",
    foreignKeys = [ForeignKey(
        entity = Trip::class,
        parentColumns = ["id"],
        childColumns = ["tripId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("tripId")]
)
data class TrackPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: String,
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val recordedAt: Long,
    val isSynced: Boolean = false,
    // 일시정지/재개, 앱 재시작 때마다 1씩 늘어나는 구간 번호
    @ColumnInfo(defaultValue = "0") val segment: Int = 0
)