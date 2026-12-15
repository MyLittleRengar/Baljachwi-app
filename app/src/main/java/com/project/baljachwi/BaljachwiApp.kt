package com.project.baljachwi

import android.app.Application
import android.content.pm.PackageManager
import android.util.Base64
import android.util.Log
import com.kakao.vectormap.KakaoMapSdk
import com.project.baljachwi.data.AppLock
import com.project.baljachwi.data.AppSettings
import com.project.baljachwi.data.remote.SyncWorker
import java.security.MessageDigest

class BaljachwiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppSettings.load(this)
        AppLock.load(this)
        KakaoMapSdk.init(this, BuildConfig.KAKAO_NATIVE_APP_KEY)
        if (BuildConfig.DEBUG) logKeyHash() // 키 해시 등록 후 삭제해도 됨
        SyncWorker.schedulePeriodic(this)
        SyncWorker.enqueueNow(this)
        if (com.project.baljachwi.data.BackupManager.folderUri(this) != null) {
            com.project.baljachwi.data.BackupWorker.schedule(this)
        }
    }

    @Suppress("DEPRECATION")
    private fun logKeyHash() {
        try {
            val info = packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            val sig = info.signatures?.firstOrNull() ?: return
            val md = MessageDigest.getInstance("SHA").apply { update(sig.toByteArray()) }
            Log.d("KeyHash", Base64.encodeToString(md.digest(), Base64.NO_WRAP))
        } catch (e: Exception) {
            Log.e("KeyHash", "키 해시 계산 실패", e)
        }
    }
}