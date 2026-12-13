package com.project.baljachwi.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 오프라인에서 지운 항목을 온라인이 될 때 서버에서도 지우기 위한 대기열 */
@Entity(tableName = "pending_deletions")
data class PendingDeletion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val targetId: String
) {
    companion object {
        const val TRIP = "trip"
        const val MARKER = "marker"
        const val POINTS = "points" // 기록의 점을 서버에서 전부 지우고 다시 올릴 때
    }
}