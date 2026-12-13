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
    @ColumnInfo(defaultValue = "other") val activityType: String = "other"
)