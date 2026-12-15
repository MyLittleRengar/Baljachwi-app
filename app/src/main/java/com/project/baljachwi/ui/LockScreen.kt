package com.project.baljachwi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.project.baljachwi.data.AppLock

@Composable
fun LockScreen() {
    val activity = LocalContext.current.findActivity() as? FragmentActivity
    var error by remember { mutableStateOf<String?>(null) }

    fun prompt() {
        activity?.let {
            AppLock.authenticate(
                activity = it,
                title = "발자취 잠금 해제",
                onSuccess = { AppLock.unlock() },
                onError = { msg -> error = msg }
            )
        }
    }

    // 잠금 화면이 나타나면 바로 인증창을 띄움
    LaunchedEffect(Unit) { prompt() }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("발자취", style = MaterialTheme.typography.headlineMedium)
        Text(
            "잠겨 있어요",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 16.dp))
        }
        Button(onClick = { prompt() }, modifier = Modifier.padding(top = 24.dp)) { Text("잠금 해제") }
    }
}