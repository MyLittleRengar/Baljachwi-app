package com.project.baljachwi.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate

/** 알림이나 다른 화면에서 특정 탭·날짜를 열어 달라고 요청할 때 쓰는 값 */
object LaunchTarget {
    const val EXTRA_TAB = "open_tab"
    const val TAB_REFLECT = 4

    var tab by mutableStateOf<Int?>(null)

    /** 회고 탭을 열 때 선택할 날짜 (기록 상세의 "이 날의 회고"에서 사용) */
    var reflectDay by mutableStateOf<LocalDate?>(null)
}