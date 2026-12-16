package com.project.baljachwi.data

import android.content.Context
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.core.content.edit

/** 앱 잠금 설정과 잠금 상태. 지문/얼굴 또는 기기의 PIN·패턴으로 해제 */
object AppLock {
    private const val FILE = "lock"
    private const val AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL

    var enabled by mutableStateOf(false)
        private set
    var timeoutSec by mutableIntStateOf(0) // 0이면 앱을 나갈 때마다 잠금
        private set
    var locked by mutableStateOf(false)
        private set

    private var stoppedAt = 0L

    private fun prefs(c: Context) =
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(context: Context) {
        val p = prefs(context)
        enabled = p.getBoolean("enabled", false)
        timeoutSec = p.getInt("timeout_sec", 0)
        locked = enabled // 앱이 새로 시작되면 잠긴 상태에서 시작
    }

    fun setEnabled(context: Context, value: Boolean) {
        enabled = value
        if (!value) locked = false
        prefs(context).edit { putBoolean("enabled", value) }
    }

    fun setTimeout(context: Context, sec: Int) {
        timeoutSec = sec
        prefs(context).edit { putInt("timeout_sec", sec) }
    }

    fun onStopped() {
        stoppedAt = SystemClock.elapsedRealtime()
    }

    fun onStarted() {
        if (enabled && !locked && stoppedAt > 0 &&
            (SystemClock.elapsedRealtime() - stoppedAt) / 1000 >= timeoutSec
        ) {
            locked = true
        }
    }

    fun unlock() {
        locked = false
    }

    /** 기기에 화면 잠금(PIN, 패턴, 지문 등)이 설정돼 있는지 */
    fun canAuthenticate(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit = {}
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    // 사용자가 직접 닫은 경우는 메시지를 띄우지 않음
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()
        prompt.authenticate(info)
    }
}