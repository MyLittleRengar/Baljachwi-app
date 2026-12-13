package com.project.baljachwi.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.project.baljachwi.data.ExportFormat

@Composable
fun ExportDialog(onPick: (ExportFormat) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("내보내기") },
        text = {
            Column {
                Text(
                    "파일 형식을 고르면 저장할 위치를 정하는 화면이 나와요.",
                    style = MaterialTheme.typography.bodySmall
                )
                ExportFormat.entries.forEach { f ->
                    TextButton(onClick = { onPick(f) }) { Text("${f.label} (.${f.ext}) · ${f.hint}") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기") } }
    )
}