package com.project.baljachwi

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import com.project.baljachwi.data.AppLock
import com.project.baljachwi.ui.AppRoot
import com.project.baljachwi.ui.LockScreen
import com.project.baljachwi.ui.findActivity
import com.project.baljachwi.ui.theme.AppTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 잠금이 켜져 있으면 처음부터 화면 캡처와 최근 앱 미리보기를 막음
        if (AppLock.enabled) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            AppTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SecureWindowEffect()
                    if (AppLock.locked) LockScreen() else AppRoot()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppLock.onStarted()
    }

    override fun onStop() {
        // 화면 회전 같은 구성 변경으로 잠기지 않게 함
        if (!isChangingConfigurations) AppLock.onStopped()
        super.onStop()
    }
}

/** 잠금을 켜고 끌 때 캡처 방지 설정을 맞춤 */
@Composable
private fun SecureWindowEffect() {
    val activity = LocalContext.current.findActivity()
    LaunchedEffect(AppLock.enabled) {
        val w = activity?.window ?: return@LaunchedEffect
        if (AppLock.enabled) w.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else w.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}