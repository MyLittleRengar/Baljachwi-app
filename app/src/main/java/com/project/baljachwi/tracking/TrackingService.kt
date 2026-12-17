package com.project.baljachwi.tracking

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.project.baljachwi.MainActivity
import com.project.baljachwi.R
import com.project.baljachwi.data.BaljachwiDatabase
import com.project.baljachwi.data.TrackPoint
import com.project.baljachwi.data.Trip
import com.project.baljachwi.data.remote.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.project.baljachwi.data.ActivityType
import com.project.baljachwi.data.AppSettings
import com.project.baljachwi.data.StatsBackfill
import com.project.baljachwi.data.remote.LiveUploader
import com.project.baljachwi.data.TripActions
import com.project.baljachwi.data.TripStats
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.time.Duration.Companion.milliseconds

class TrackingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fused: FusedLocationProviderClient
    private lateinit var db: BaljachwiDatabase
    private lateinit var nm: NotificationManager
    private var idleJob: Job? = null

    @Volatile
    private var tripId: String? = null

    @Volatile
    private var segment = 0
    @Volatile private var lastLiveAt = 0L

    @Volatile
    private var lastSyncRequestAt = 0L
    private var isTracking = false // 이 서비스가 기록 세션을 가지고 있음
    private var paused = false

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val id = tripId ?: return
            val seg = segment
            scope.launch {
                result.locations
                    .filter { it.accuracy <= AppSettings.accuracyMeters.toFloat() }
                    .forEach { loc ->
                        db.trackPointDao().insert(
                            TrackPoint(
                                tripId = id,
                                latitude = loc.latitude,
                                longitude = loc.longitude,
                                accuracy = loc.accuracy,
                                recordedAt = loc.time,
                                segment = seg
                            )
                        )
                    }
                val now = System.currentTimeMillis()
                if (now - lastSyncRequestAt > 5 * 60_000L) {
                    lastSyncRequestAt = now
                    SyncWorker.enqueueNow(applicationContext)
                }
                if (AppSettings.liveUpload && now - lastLiveAt >= LIVE_INTERVAL_MS) {
                    lastLiveAt = now
                    LiveUploader.push(db, id)
                }
            }
        }

        override fun onLocationAvailability(availability: LocationAvailability) {
            if (!isTracking || paused) return
            val text = if (availability.isLocationAvailable) TEXT_RECORDING else TEXT_SEARCHING
            nm.notify(NOTIFICATION_ID, buildNotification(text, paused = false))
        }
    }

    override fun onCreate() {
        super.onCreate()
        fused = LocationServices.getFusedLocationProviderClient(this)
        db = BaljachwiDatabase.get(this)
        nm = getSystemService(NotificationManager::class.java)
        createChannels()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopTracking()
            ACTION_PAUSE -> pauseTracking()
            ACTION_UNPAUSE -> startTracking(resumeOnly = true, unpause = true)
            ACTION_START -> startTracking(
                resumeOnly = false,
                unpause = true,
                activity = intent.getStringExtra(EXTRA_ACTIVITY)?.let { ActivityType.fromKey(it) },
                auto = intent.getBooleanExtra(EXTRA_AUTO, false)
            )
            // ACTION_RESUME, 또는 프로세스가 종료됐다가 시스템이 다시 살린 경우(intent == null)
            else -> startTracking(resumeOnly = true, unpause = false)
        }
        return START_STICKY
    }

    /**
     * resumeOnly = false: 사용자가 시작을 누름. 진행 중인 기록이 있으면 이어서, 없으면 새로 만듦.
     * resumeOnly = true : 진행 중이던 기록이 있고 너무 오래되지 않았을 때만 이어서 기록함.
     * unpause = true    : 일시정지 상태였다면 풀고 기록 재개. false면 일시정지 상태를 그대로 유지.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun startTracking(
        resumeOnly: Boolean,
        unpause: Boolean,
        activity: ActivityType? = null,
        auto: Boolean = false
    ) {
        val initialPaused = if (isTracking) paused else (!unpause && TrackingPrefs.isPaused(this))

        // 시작 후 5초 안에 startForeground를 호출해야 해서 가장 먼저 실행
        try {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID,
                buildNotification(
                    if (initialPaused) TEXT_PAUSED else TEXT_RECORDING,
                    initialPaused
                ),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } catch (_: Exception) {
            // 앱이 백그라운드일 때 시스템이 서비스를 다시 살린 경우 등: 포그라운드 서비스를 못 띄움
            notifyInterrupted()
            stopSelf()
            return
        }
        nm.cancel(INTERRUPTED_NOTIFICATION_ID)

        if (isTracking) {
            if (unpause && paused) scope.launch { continueFromPause() }
            return
        }

        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            stopSelf()
            return
        }
        isTracking = true
        paused = initialPaused

        scope.launch {
            val now = System.currentTimeMillis()
            var trip = db.tripDao().getActiveTrip()

            // 마지막 점이 너무 오래됐으면 이어붙이지 않고, 마지막 점 시각에 종료
            if (trip != null) {
                val last = db.trackPointDao().getLastRecordedAt(trip.id) ?: trip.startedAt
                if (now - last > STALE_MILLIS) {
                    db.tripDao().update(trip.copy(endedAt = last, isSynced = false))
                    SyncWorker.enqueueNow(applicationContext)
                    WidgetUpdater.refresh(applicationContext)
                    TrackingPrefs.setPaused(this@TrackingService, false)
                    paused = false
                    trip = null
                }
            }

            if (trip == null) {
                if (resumeOnly) {
                    // 이어갈 기록이 없음
                    isTracking = false
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@launch
                }
                trip = Trip(
                    name = SimpleDateFormat("M월 d일 기록", Locale.KOREA).format(Date()),
                    startedAt = now,
                    activityType = (activity ?: AppSettings.defaultActivity).key
                ).also { db.tripDao().insert(it) }
                TrackingPrefs.setPaused(this@TrackingService, false)
                paused = false
            }
            tripId = trip.id
            val keepAuto = auto || TrackingPrefs.autoTripId(this@TrackingService) == trip.id
            TrackingPrefs.setAutoTrip(this@TrackingService, if (keepAuto) trip.id else null)
            startIdleWatcher(trip.id, trip.startedAt)
            WidgetUpdater.refresh(applicationContext)

            if (unpause) TrackingPrefs.setPaused(this@TrackingService, false)
            if (paused) {
                // 일시정지 상태 그대로 유지: 위치 요청 없이 알림만 유지
                return@launch
            }
            nm.notify(NOTIFICATION_ID, buildNotification(TEXT_RECORDING, paused = false))
            beginUpdates(trip.id)
        }
    }

    /** 새 구간 번호를 정하고 위치 업데이트를 시작 */
    private suspend fun beginUpdates(id: String) {
        val max = db.trackPointDao().getMaxSegment(id)
        segment = if (max == null) 0 else max + 1

        val type = ActivityType.fromKey(db.tripDao().getById(id)?.activityType)
        val factor = AppSettings.intervalMode.factor
        val interval = (type.intervalMs * factor).toLong()
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, interval)
            .setMinUpdateIntervalMillis((interval * 0.6).toLong())
            .setMinUpdateDistanceMeters((type.minDistanceM * factor).toFloat())
            .build()
        try {
            fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (_: SecurityException) {
            isTracking = false
            stopSelf()
        }
    }

    private fun pauseTracking() {
        if (!isTracking) {
            // 기록 세션이 없는데 일시정지 요청이 온 경우
            stopSelf()
            return
        }
        if (paused) return
        fused.removeLocationUpdates(callback)
        paused = true
        TrackingPrefs.setPaused(this, true)
        nm.notify(NOTIFICATION_ID, buildNotification(TEXT_PAUSED, paused = true))
        WidgetUpdater.refresh(applicationContext)
    }

    private suspend fun continueFromPause() {
        val id = tripId ?: return
        paused = false
        TrackingPrefs.setPaused(this, false)
        nm.notify(NOTIFICATION_ID, buildNotification(TEXT_RECORDING, paused = false))
        WidgetUpdater.refresh(applicationContext)
        beginUpdates(id)
    }

    private fun stopTracking() {
        AutoSettings.markStopped(this)
        TrackingPrefs.setAutoTrip(this, null)
        idleJob?.cancel()
        fused.removeLocationUpdates(callback)
        isTracking = false
        paused = false
        TrackingPrefs.setPaused(this, false)
        nm.cancel(INTERRUPTED_NOTIFICATION_ID)
        scope.launch {
            db.tripDao().getActiveTrip()?.let {
                db.tripDao().update(it.copy(endedAt = System.currentTimeMillis(), isSynced = false))
                StatsBackfill.run(db)
                WidgetUpdater.refresh(applicationContext)
            }
            SyncWorker.enqueueNow(applicationContext)
            tripId = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    /** 자동으로 시작된 기록이 한동안 움직이지 않으면 종료 */
    private fun startIdleWatcher(id: String, startedAt: Long) {
        idleJob?.cancel()
        idleJob = scope.launch {
            while (isActive) {
                delay(60_000L.milliseconds)
                if (!isTracking || paused) continue
                if (TrackingPrefs.autoTripId(this@TrackingService) != id) continue
                val last = db.trackPointDao().getLastRecordedAt(id) ?: startedAt
                val idleMs = System.currentTimeMillis() - maxOf(last, startedAt)
                if (idleMs > AutoSettings.stopMinutes * 60_000L) {
                    finishAuto(id)
                    break
                }
            }
        }
    }

    /** 너무 짧은 자동 기록(오탐)은 지우고, 아니면 정상 종료 */
    private suspend fun finishAuto(id: String) {
        val trip = db.tripDao().getById(id)
        val points = db.trackPointDao().getByTrip(id)
        val stats = TripStats.from(points, trip?.startedAt ?: 0L, null)
        val junk = points.size < 8 || stats.distanceMeters < 100
        if (junk && trip != null) {
            fused.removeLocationUpdates(callback)
            isTracking = false
            paused = false
            TrackingPrefs.setPaused(this, false)
            TrackingPrefs.setAutoTrip(this, null)
            TripActions.deleteTrip(applicationContext, trip)
            tripId = null
            WidgetUpdater.refresh(applicationContext)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            stopTracking()
        }
    }

    private fun serviceIntent(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            this, requestCode,
            Intent(this, TrackingService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE
        )

    private fun buildNotification(text: String, paused: Boolean): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_footprint)
            .setContentTitle("발자취")
            .setContentText(text)
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (paused) {
            builder.addAction(0, "재개", serviceIntent(ACTION_UNPAUSE, 4))
        } else {
            builder.addAction(0, "일시정지", serviceIntent(ACTION_PAUSE, 3))
        }
        builder.addAction(0, "기록 종료", serviceIntent(ACTION_STOP, 1))
        return builder.build()
    }

    private fun notifyInterrupted() {
        val openApp = PendingIntent.getActivity(
            this, 2,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(this, INTERRUPTED_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_footprint)
            .setContentTitle("기록이 중단됐어요")
            .setContentText("눌러서 앱을 열면 기록을 이어서 해요")
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        nm.notify(INTERRUPTED_NOTIFICATION_ID, n)
    }

    private fun createChannels() {
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "위치 기록", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(
                INTERRUPTED_CHANNEL_ID,
                "기록 중단 알림",
                NotificationManager.IMPORTANCE_HIGH
            )
        )
    }

    override fun onDestroy() {
        fused.removeLocationUpdates(callback)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "tracking"
        private const val INTERRUPTED_CHANNEL_ID = "interrupted"
        private const val NOTIFICATION_ID = 1
        private const val INTERRUPTED_NOTIFICATION_ID = 2
        private const val STALE_MILLIS = 6 * 60 * 60 * 1000L // 6시간
        private const val TEXT_RECORDING = "이동 경로를 기록하고 있어요"
        private const val TEXT_SEARCHING = "위치 신호를 찾는 중이에요"
        private const val TEXT_PAUSED = "일시정지 중이에요"

        const val ACTION_START = "com.project.baljachwi.START"
        const val ACTION_RESUME = "com.project.baljachwi.RESUME"
        const val ACTION_PAUSE = "com.project.baljachwi.PAUSE"
        const val ACTION_UNPAUSE = "com.project.baljachwi.UNPAUSE"
        const val ACTION_STOP = "com.project.baljachwi.STOP"

        private const val LIVE_INTERVAL_MS = 10_000L // 실시간 업로드 주기

        const val EXTRA_ACTIVITY = "activity"

        const val EXTRA_AUTO = "auto"

        fun start(context: Context, activity: ActivityType = AppSettings.defaultActivity, auto: Boolean = false) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, TrackingService::class.java)
                    .setAction(ACTION_START)
                    .putExtra(EXTRA_ACTIVITY, activity.key)
                    .putExtra(EXTRA_AUTO, auto)
            )
        }

        /** 앱을 열었을 때 진행 중이던 기록이 있으면 이어서 기록 */
        fun resume(context: Context) = launch(context, ACTION_RESUME)

        /** 일시정지에서 다시 기록 */
        fun unpause(context: Context) = launch(context, ACTION_UNPAUSE)

        fun pause(context: Context) {
            context.startService(
                Intent(context, TrackingService::class.java).setAction(ACTION_PAUSE)
            )
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, TrackingService::class.java).setAction(ACTION_STOP)
            )
        }

        private fun launch(context: Context, action: String) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, TrackingService::class.java).setAction(action)
            )
        }
    }
}