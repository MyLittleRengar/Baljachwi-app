package com.project.baljachwi.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 알림처럼 앱 밖에서 특정 탭을 열어 달라고 요청할 때 쓰는 값 */
object LaunchTarget {
    const val EXTRA_TAB = "open_tab"
    const val TAB_REFLECT = 4

    var tab by mutableStateOf<Int?>(null)
}