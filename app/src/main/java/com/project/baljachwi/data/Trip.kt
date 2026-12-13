package com.project.baljachwi.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "trips")
data class Trip(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val startedAt: Long,
    val endedAt: Long? = null,      // null이면 기록 진행 중
    val shareToken: String? = null, // 공개 링크용 (서버에서 관리)
    val isSynced: Boolean = false,
    @ColumnInfo(defaultValue = "other") val activityType: String = "other",
    // 통계 캐시: 서버에는 올리지 않고, 기록이 끝나면 기기에서 점으로 계산해 저장 (null이면 아직 계산 전)
    val distanceMeters: Double? = null,
    val movingDistanceMeters: Double? = null,
    val movingMillis: Long? = null,
    // 휴지통에 들어간 시각 (null이면 정상). 서버에는 0이 정상으로 저장돼요.
    val deletedAt: Long? = null

)