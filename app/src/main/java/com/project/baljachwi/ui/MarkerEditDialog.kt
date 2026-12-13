package com.project.baljachwi.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.project.baljachwi.data.PlaceMarker

@Composable
fun MarkerEditDialog(
    marker: PlaceMarker,
    onSave: (title: String, memo: String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(marker.id) { mutableStateOf(marker.title) }
    var memo by remember(marker.id) { mutableStateOf(marker.memo) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (confirmDelete) "마커 삭제" else "마커 수정") },
        text = {
            if (confirmDelete) {
                Text("이 마커를 삭제할까요? 되돌릴 수 없어요.")
            } else {
                Column {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("제목") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = memo,
                        onValueChange = { memo = it },
                        label = { Text("메모") },
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            if (confirmDelete) {
                TextButton(onClick = onDelete) { Text("삭제") }
            } else {
                TextButton(onClick = { onSave(title.trim(), memo.trim()) }) { Text("저장") }
            }
        },
        dismissButton = {
            Row {
                if (!confirmDelete) {
                    TextButton(onClick = { confirmDelete = true }) { Text("삭제") }
                }
                TextButton(onClick = {
                    if (confirmDelete) confirmDelete = false else onDismiss()
                }) { Text("취소") }
            }
        }
    )
}