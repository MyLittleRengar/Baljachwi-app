package com.project.baljachwi.tracking

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartService
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.project.baljachwi.MainActivity
import com.project.baljachwi.data.ActivityType
import com.project.baljachwi.data.AppSettings
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.Trip
import com.project.baljachwi.ui.formatDistance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BG = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF17181B))
private val TEXT = ColorProvider(day = Color(0xFF111113), night = Color(0xFFF2F2F4))
private val MUTED = ColorProvider(day = Color(0xFF6B6B73), night = Color(0xFF9A9AA3))
private val ACCENT = ColorProvider(day = Color(0xFF1E88E5), night = Color(0xFF4DA3F5))
private val ON_ACCENT = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF05203A))
private val SOFT = ColorProvider(day = Color(0xFFF3F3F5), night = Color(0xFF1F2024))

class RecordingWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = BaljachwiDatabase.get(context)
        val active = db.tripDao().getActiveTrip()
        val last = db.tripDao().getLatestEnded()
        val paused = TrackingPrefs.isPaused(context)
        provideContent { Content(context, active, paused, last) }
    }

    private fun service(context: Context, action: String): Intent =
        Intent(context, TrackingService::class.java).setAction(action)

    @Composable
    private fun Content(context: Context, active: Trip?, paused: Boolean, last: Trip?) {
        val status = when {
            active == null -> "대기 중"
            paused -> "일시정지 중"
            else -> "기록 중"
        }
        val sub = if (active != null) {
            val time = SimpleDateFormat("HH:mm", Locale.KOREA).format(Date(active.startedAt))
            "$time 시작 · ${ActivityType.fromKey(active.activityType).label}"
        } else {
            last?.distanceMeters?.let { "지난 기록 ${formatDistance(it)}" } ?: "눌러서 앱 열기"
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(BG)
                .cornerRadius(20.dp)
                .padding(14.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("발자취", style = TextStyle(color = MUTED, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            Text(status, style = TextStyle(color = TEXT, fontSize = 18.sp, fontWeight = FontWeight.Bold))
            Text(sub, style = TextStyle(color = MUTED, fontSize = 12.sp))
            Spacer(GlanceModifier.height(10.dp))

            if (active == null) {
                val start = service(context, TrackingService.ACTION_START)
                    .putExtra(TrackingService.EXTRA_ACTIVITY, AppSettings.defaultActivity.key)
                Button(
                    text = "기록 시작",
                    onClick = actionStartService(start, isForegroundService = true),
                    modifier = GlanceModifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(backgroundColor = ACCENT, contentColor = ON_ACCENT)
                )
            } else {
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    if (paused) {
                        Button(
                            text = "재개",
                            onClick = actionStartService(
                                service(context, TrackingService.ACTION_UNPAUSE), isForegroundService = true
                            ),
                            modifier = GlanceModifier.defaultWeight(),
                            colors = ButtonDefaults.buttonColors(backgroundColor = ACCENT, contentColor = ON_ACCENT)
                        )
                    } else {
                        Button(
                            text = "일시정지",
                            onClick = actionStartService(service(context, TrackingService.ACTION_PAUSE)),
                            modifier = GlanceModifier.defaultWeight(),
                            colors = ButtonDefaults.buttonColors(backgroundColor = SOFT, contentColor = TEXT)
                        )
                    }
                    Spacer(GlanceModifier.width(8.dp))
                    Button(
                        text = "종료",
                        onClick = actionStartService(service(context, TrackingService.ACTION_STOP)),
                        modifier = GlanceModifier.defaultWeight(),
                        colors = ButtonDefaults.buttonColors(backgroundColor = ACCENT, contentColor = ON_ACCENT)
                    )
                }
            }
        }
    }
}

class RecordingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RecordingWidget()
}

/** 기록 상태가 바뀔 때 위젯을 새로 그림 */
object WidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun refresh(context: Context) {
        val app = context.applicationContext
        scope.launch {
            try {
                RecordingWidget().updateAll(app)
            } catch (_: Exception) {
            }
        }
    }
}