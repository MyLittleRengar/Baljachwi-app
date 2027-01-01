package com.project.baljachwi.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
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
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.remember
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.project.baljachwi.R
import com.project.baljachwi.tracking.TrackingService
import kotlinx.coroutines.flow.map

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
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

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun SignedInRoot() {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var detailTripId by rememberSaveable { mutableStateOf<String?>(null) }
    var editTripId by rememberSaveable { mutableStateOf<String?>(null) }
    var showTrash by rememberSaveable { mutableStateOf(false) }
    var showStorage by rememberSaveable { mutableStateOf(false) }
    var showAutomation by rememberSaveable { mutableStateOf(false) }
    var showReport by rememberSaveable { mutableStateOf(false) }
    var showInsights by rememberSaveable { mutableStateOf(false) }
    var showYearEnd by rememberSaveable { mutableStateOf<Int?>(null) }

    // 알림에서 들어온 경우 해당 탭으로 이동
    LaunchedEffect(LaunchTarget.tab) {
        LaunchTarget.tab?.let {
            tab = it
            detailTripId = null
            editTripId = null
            showTrash = false
            showStorage = false
            showAutomation = false
            LaunchTarget.tab = null
        }
    }

    LaunchedEffect(Unit) {
        SyncWorker.enqueueNow(context)
        // 통계가 아직 계산되지 않은 이전 기록을 계산
        StatsBackfill.run(BaljachwiDatabase.get(context))
    }

    val activeId by remember {
        BaljachwiDatabase.get(context).tripDao().observeActiveTrip().map { it?.id }
    }.collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(activeId) {
        if (activeId != null && hasLocationPermission(context)) TrackingService.resume(context)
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
                onEdit = { editTripId = id },
                onOpenReflect = { date ->
                    LaunchTarget.reflectDay = date
                    LaunchTarget.tab = LaunchTarget.TAB_REFLECT
                }
            )
        }
        showYearEnd != null -> {
            BackHandler { showYearEnd = null }
            YearEndScreen(
                initialYear = showYearEnd ?: java.time.LocalDate.now().year,
                onBack = { showYearEnd = null }
            )
        }
        showInsights -> {
            BackHandler { showInsights = false }
            InsightsScreen(onBack = { showInsights = false })
        }
        showReport -> {
            BackHandler { showReport = false }
            ReportScreen(onBack = { showReport = false })
        }
        showAutomation -> {
            BackHandler { showAutomation = false }
            AutomationScreen(onBack = { showAutomation = false })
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
                val cs = MaterialTheme.colorScheme
                Column {
                    HorizontalDivider(color = cs.outlineVariant)
                    NavigationBar(containerColor = cs.surface, tonalElevation = 0.dp) {
                        TABS.forEachIndexed { i, t ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = { tab = i },
                                icon = { Icon(painterResource(t.icon), contentDescription = null) },
                                label = { Text(t.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = cs.tertiary,
                                    selectedTextColor = cs.tertiary,
                                    indicatorColor = cs.tertiaryContainer,
                                    unselectedIconColor = cs.onSurfaceVariant,
                                    unselectedTextColor = cs.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding)) {
                when (tab) {
                    0 -> HomeScreen(
                        onGoRecord = { tab = 1 },
                        onOpenList = { tab = 2 },
                        onOpenTrip = { detailTripId = it }
                    )
                    1 -> MainScreen()
                    2 -> TripListScreen(onOpen = { detailTripId = it })
                    3 -> SummaryScreen(onOpenYearEnd = { showYearEnd = it })
                    4 -> ReflectScreen(
                        onOpenReport = { showReport = true },
                        onOpenInsights = { showInsights = true },
                        onOpenTrip = { detailTripId = it }
                    )
                    else -> SettingsScreen(
                        onOpenTrash = { showTrash = true },
                        onOpenStorage = { showStorage = true },
                        onOpenAutomation = { showAutomation = true }
                    )
                }
            }
        }
    }
}

private data class TabItem(val label: String, val icon: Int)

private val TABS = listOf(
    TabItem("홈", R.drawable.ic_tab_home),
    TabItem("기록", R.drawable.ic_tab_record),
    TabItem("목록", R.drawable.ic_tab_list),
    TabItem("요약", R.drawable.ic_tab_summary),
    TabItem("회고", R.drawable.ic_tab_reflect),
    TabItem("설정", R.drawable.ic_tab_settings)
)