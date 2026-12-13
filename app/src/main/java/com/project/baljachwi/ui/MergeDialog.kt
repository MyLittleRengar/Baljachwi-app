package com.project.baljachwi.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.baljachwi.data.BaljachwiDatabase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MergeDialog(
    currentId: String,
    onMerge: (sourceId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val db = remember { BaljachwiDatabase.get(context) }
    val all by remember { db.tripDao().observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val candidates = all.filter { it.id != currentId && it.endedAt != null }
    var selected by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("다른 기록과 합치기") },
        text = {
            Column {
                Text(
                    "고른 기록의 경로와 마커를 이 기록에 복사해서 붙이고, 고른 기록은 휴지통으로 옮겨요. " +
                            "합친 경로는 선으로 이어지지 않고 별개 구간이 돼요.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (candidates.isEmpty()) {
                    Text("합칠 수 있는 다른 기록이 없어요.", modifier = Modifier.padding(top = 12.dp))
                } else {
                    LazyColumn(Modifier.heightIn(max = 280.dp).padding(top = 8.dp)) {
                        items(candidates, key = { it.id }) { t ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selected = t.id }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = selected == t.id, onClick = { selected = t.id })
                                Column {
                                    Text(t.name)
                                    Text(
                                        SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.KOREA).format(Date(t.startedAt)),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = selected != null, onClick = { selected?.let(onMerge) }) { Text("합치기") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )
}