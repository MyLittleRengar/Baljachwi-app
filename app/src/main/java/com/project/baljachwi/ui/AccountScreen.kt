package com.project.baljachwi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.remote.ReflectionRepo
import com.project.baljachwi.data.remote.SyncManager
import com.project.baljachwi.data.remote.Supabase
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager

@Composable
fun AccountSection() {
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }
    val syncManager = remember { SyncManager(db) }
    val scope = rememberCoroutineScope()
    val user = Supabase.client.auth.currentUserOrNull()
    val activeTrip by remember { db.tripDao().observeActiveTrip() }
        .collectAsStateWithLifecycle(initialValue = null)

    var unsynced by remember { mutableIntStateOf(0) } // 하루 회고까지 합친 개수
    var unsyncedReflections by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }

    suspend fun refreshUnsynced() {
        unsyncedReflections = ReflectionRepo.pendingCount()
        unsynced = syncManager.unsyncedCount() + unsyncedReflections
    }

    /** 이동 기록과 하루 회고를 모두 동기화. 한쪽이 실패해도 다른 쪽은 시도한다 */
    suspend fun trySync(): Boolean {
        var error: Exception? = null
        try {
            syncManager.sync()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e
        }
        try {
            ReflectionRepo.sync()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (error == null) error = e
        }
        error?.let { message = "동기화 실패: ${it.message}" }
        return error == null
    }

    suspend fun doLogout() {
        // 화면이 닫히기 전에 기기 데이터를 먼저 지우고, 마지막에 로그아웃
        withContext(Dispatchers.IO) { db.clearAllTables() }
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
        }
        if (com.project.baljachwi.data.remote.Chagok.configured) {
            try {
                com.project.baljachwi.data.remote.Chagok.client.auth.signOut()
            } catch (_: Exception) {
            }
        }
        Supabase.client.auth.signOut()
    }

    LaunchedEffect(Unit) { refreshUnsynced() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(user?.email ?: "")
        Text("동기화 대기 ${unsynced}개", modifier = Modifier.padding(top = 8.dp))
        message?.let { Text(it, modifier = Modifier.padding(top = 8.dp)) }

        Button(
            enabled = !busy,
            modifier = Modifier.padding(top = 16.dp),
            onClick = {
                scope.launch {
                    busy = true
                    message = null
                    if (trySync()) message = "동기화 완료"
                    refreshUnsynced()
                    busy = false
                }
            }
        ) { Text(if (busy) "처리 중..." else "지금 동기화") }

        OutlinedButton(
            enabled = !busy,
            modifier = Modifier.padding(top = 8.dp),
            onClick = {
                if (activeTrip != null) {
                    message = "기록 중에는 로그아웃할 수 없어요. 먼저 기록을 종료해 주세요."
                    return@OutlinedButton
                }
                scope.launch {
                    busy = true
                    message = null
                    trySync()
                    refreshUnsynced()
                    busy = false
                    if (unsynced > 0) confirmLogout = true else doLogout()
                }
            }
        ) { Text("로그아웃") }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("로그아웃") },
            text = {
                val reflections = if (unsyncedReflections > 0) "(하루 회고 ${unsyncedReflections}개 포함)" else ""
                Text("서버에 올라가지 않은 항목이 ${unsynced}개${reflections} 있어요. 로그아웃하면 이 기기의 기록과 회고가 삭제되고, 이 항목은 복구할 수 없어요.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    scope.launch { doLogout() }
                }) { Text("로그아웃") }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("취소") } }
        )
    }
}