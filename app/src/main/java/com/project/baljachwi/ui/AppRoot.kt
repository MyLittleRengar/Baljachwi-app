package com.project.baljachwi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.StatsBackfill
import com.project.baljachwi.data.remote.Supabase
import com.project.baljachwi.data.remote.SyncWorker
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus

@Composable
fun AppRoot() {
    val status by Supabase.client.auth.sessionStatus.collectAsStateWithLifecycle()
    when (status) {
        is SessionStatus.Initializing ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        is SessionStatus.NotAuthenticated -> LoginScreen()
        // 로그인됨, 또는 오프라인이라 토큰 갱신에 실패했어도 저장된 세션으로 계속 사용
        else -> SignedInRoot()
    }
}

@Composable
private fun SignedInRoot() {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var detailTripId by rememberSaveable { mutableStateOf<String?>(null) }
    var editTripId by rememberSaveable { mutableStateOf<String?>(null) }
    var showTrash by rememberSaveable { mutableStateOf(false) }
    var showStorage by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        SyncWorker.enqueueNow(context)
        // 통계가 아직 계산되지 않은 이전 기록을 계산
        StatsBackfill.run(BaljachwiDatabase.get(context))
    }

    val editId = detailTripId?.let { editTripId }
    val id = detailTripId
    when {
        editId != null -> {
            BackHandler { editTripId = null }
            TripEditScreen(tripId = editId, onBack = { editTripId = null })
        }
        id != null -> {
            BackHandler { detailTripId = null }
            TripDetailScreen(
                tripId = id,
                onBack = { detailTripId = null },
                onEdit = { editTripId = id }
            )
        }
        showStorage -> {
            BackHandler { showStorage = false }
            StorageScreen(onBack = { showStorage = false })
        }
        showTrash -> {
            BackHandler { showTrash = false }
            TrashScreen(onBack = { showTrash = false })
        }
        else -> Scaffold(
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = {}, label = { Text("기록") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = {}, label = { Text("목록") })
                    NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = {}, label = { Text("요약") })
                    NavigationBarItem(selected = tab == 3, onClick = { tab = 3 }, icon = {}, label = { Text("설정") })
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding)) {
                when (tab) {
                    0 -> MainScreen()
                    1 -> TripListScreen(onOpen = { detailTripId = it })
                    2 -> SummaryScreen()
                    else -> SettingsScreen(
                        onOpenTrash = { showTrash = true },
                        onOpenStorage = { showStorage = true }
                    )
                }
            }
        }
    }
}