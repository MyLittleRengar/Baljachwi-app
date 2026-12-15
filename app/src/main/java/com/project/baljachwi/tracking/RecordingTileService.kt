package com.project.baljachwi.tracking

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.project.baljachwi.MainActivity
import com.project.baljachwi.R
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.Trip
import com.project.baljachwi.ui.hasLocationPermission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RecordingTileService : TileService() {
    private var scope: CoroutineScope? = null

    // 타일이 보이는 동안만 기록 상태를 지켜봄
    override fun onStartListening() {
        super.onStartListening()
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        scope = s
        val db = BaljachwiDatabase.get(this)
        s.launch {
            combine(
                db.tripDao().observeActiveTrip(),
                TrackingPrefs.pausedFlow(this@RecordingTileService)
            ) { trip: Trip?, paused: Boolean -> (trip != null) to paused }
                .collect { [recording, paused] -> render(recording, paused) }
        }
    }

    override fun onStopListening() {
        scope?.cancel()
        scope = null
        super.onStopListening()
    }

    private fun render(recording: Boolean, paused: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (recording) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = when {
                !recording -> "눌러서 시작"
                paused -> "일시정지 중"
                else -> "기록 중"
            }
        }
        tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_footprint)
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        val app = applicationContext
        CoroutineScope(Dispatchers.Main).launch {
            val recording = withContext(Dispatchers.IO) {
                BaljachwiDatabase.get(app).tripDao().getActiveTrip()
            } != null
            try {
                when {
                    recording -> TrackingService.stop(app)
                    // 위치 권한이 없으면 앱을 열어서 허용하게 함
                    !hasLocationPermission(app) -> openApp()
                    else -> TrackingService.start(app)
                }
            } catch (e: Exception) {
                // 시스템이 백그라운드 시작을 막은 경우: 앱을 열어서 직접 시작하게 함
                openApp()
            }
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            )
        } else {
            startActivityAndCollapse(intent)
        }
    }
}