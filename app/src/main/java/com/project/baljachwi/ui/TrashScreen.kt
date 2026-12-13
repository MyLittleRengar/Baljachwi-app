package com.project.baljachwi.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.Trip
import com.project.baljachwi.data.TripActions
import kotlinx.coroutines.launch

private const val DAY_MS = 24L * 60 * 60 * 1000
private const val KEEP_DAYS = 30

private fun daysLeft(t: Trip): Long {
    val left = (t.deletedAt ?: 0L) + KEEP_DAYS * DAY_MS - System.currentTimeMillis()
    return ((left + DAY_MS - 1) / DAY_MS).coerceAtLeast(0)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }
    val scope = rememberCoroutineScope()
    val trips by remember { db.tripDao().observeTrashed() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var confirmDelete by remember { mutableStateOf<Trip?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("휴지통") },
                navigationIcon = { TextButton(onClick = onBack) { Text("← 설정") } },
                actions = {
                    TextButton(enabled = trips.isNotEmpty(), onClick = { confirmEmpty = true }) { Text("비우기") }
                }
            )
        }
    ) { padding ->
        if (trips.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("휴지통이 비어 있어요")
            }
        } else {
            LazyColumn(Modifier.padding(padding).fillMaxSize()) {
                items(trips, key = { it.id }) { t ->
                    ListItem(
                        headlineContent = { Text(t.name) },
                        supportingContent = { Text("${daysLeft(t)}일 뒤에 영구 삭제돼요") },
                        trailingContent = {
                            Row {
                                TextButton(onClick = {
                                    scope.launch { TripActions.restoreTrip(context, t.id) }
                                }) { Text("복원") }
                                TextButton(onClick = { confirmDelete = t }) { Text("영구 삭제") }
                            }
                        }
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    confirmDelete?.let { t ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("영구 삭제") },
            text = { Text("'${t.name}'의 경로와 마커가 완전히 지워져요. 되돌릴 수 없어요.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    scope.launch { TripActions.deleteTrip(context, t) }
                }) { Text("삭제") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("취소") } }
        )
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("휴지통 비우기") },
            text = { Text("휴지통의 기록 ${trips.size}개가 모두 영구 삭제돼요. 되돌릴 수 없어요.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmEmpty = false
                    scope.launch { trips.forEach { TripActions.deleteTrip(context, it) } }
                }) { Text("비우기") }
            },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text("취소") } }
        )
    }
}