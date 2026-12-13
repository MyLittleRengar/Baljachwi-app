package com.project.baljachwi.data.remote

import com.project.baljachwi.data.PlaceMarker
import com.project.baljachwi.data.TrackPoint
import com.project.baljachwi.data.Trip
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TripDto(
    val id: String,
    val name: String,
    @SerialName("started_at") val startedAt: Long,
    @SerialName("ended_at") val endedAt: Long?,
    @SerialName("activity_type") val activityType: String
)

@Serializable
data class TrackPointDto(
    @SerialName("trip_id") val tripId: String,
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    @SerialName("recorded_at") val recordedAt: Long,
    val segment: Int = 0
)

@Serializable
data class MarkerDto(
    val id: String,
    @SerialName("trip_id") val tripId: String,
    val latitude: Double,
    val longitude: Double,
    val title: String,
    val memo: String,
    @SerialName("photo_path") val photoPath: String?,
    @SerialName("created_at") val createdAt: Long
)

fun Trip.toDto() = TripDto(id, name, startedAt, endedAt, activityType)
fun TripDto.toEntity() = Trip(
    id = id, name = name, startedAt = startedAt, endedAt = endedAt,
    isSynced = true, activityType = activityType
)

fun TrackPoint.toDto() = TrackPointDto(tripId, latitude, longitude, accuracy, recordedAt, segment)
fun TrackPointDto.toEntity() = TrackPoint(
    tripId = tripId, latitude = latitude, longitude = longitude,
    accuracy = accuracy, recordedAt = recordedAt, isSynced = true, segment = segment
)

fun PlaceMarker.toDto() = MarkerDto(id, tripId, latitude, longitude, title, memo, photoPath, createdAt)
fun MarkerDto.toEntity() = PlaceMarker(
    id = id, tripId = tripId, latitude = latitude, longitude = longitude,
    title = title, memo = memo, photoPath = photoPath, createdAt = createdAt, isSynced = true
)