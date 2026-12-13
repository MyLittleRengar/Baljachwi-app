package com.project.baljachwi.data

enum class ActivityType(
    val key: String,
    val label: String,
    val intervalMs: Long,
    val minDistanceM: Float
) {
    WALK("walk", "걷기", 5_000L, 10f),
    RUN("run", "달리기", 3_000L, 10f),
    BIKE("bike", "자전거", 5_000L, 20f),
    CAR("car", "자동차", 10_000L, 50f),
    OTHER("other", "기타", 5_000L, 10f);

    companion object {
        fun fromKey(key: String?): ActivityType = entries.firstOrNull { it.key == key } ?: OTHER
    }
}

/** 기록 간격 배율: 촘촘하게는 간격과 최소 이동 거리를 절반으로, 절약은 두 배로 */
enum class IntervalMode(val key: String, val label: String, val factor: Double) {
    DENSE("dense", "촘촘하게", 0.5),
    NORMAL("normal", "보통", 1.0),
    SAVER("saver", "절약", 2.0);

    companion object {
        fun fromKey(key: String?): IntervalMode = entries.firstOrNull { it.key == key } ?: NORMAL
    }
}