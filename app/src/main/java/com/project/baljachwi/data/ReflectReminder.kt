package com.project.baljachwi.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.project.baljachwi.MainActivity
import com.project.baljachwi.R
import com.project.baljachwi.tracking.Perms
import com.project.baljachwi.ui.LaunchTarget
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** 정한 시각마다 실행되어 회고 알림을 띄움 */
class ReflectReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (AppSettings.reflectReminderEnabled) ReflectReminder.notifyNow(applicationContext)
        return Result.success()
    }
}

object ReflectReminder {
    private const val WORK_NAME = "reflect-reminder"
    private const val CHANNEL = "reflect"
    private const val NOTIFICATION_ID = 7001

    /** 설정한 시각까지 남은 시간 (이미 지났으면 내일 같은 시각까지) */
    private fun delayUntilNext(minutesOfDay: Int): Duration {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(minutesOfDay / 60, minutesOfDay % 60)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next)
    }

    /** 매일 같은 시각에 알림을 보내도록 예약. replace=true면 시각을 새로 맞춰 다시 예약 */
    fun schedule(context: Context, replace: Boolean = false) {
        val request = PeriodicWorkRequestBuilder<ReflectReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayUntilNext(AppSettings.reflectReminderMinutes))
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            if (replace) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    /** 앱이 시작될 때 설정에 맞게 예약 상태를 맞춤 */
    fun sync(context: Context) {
        if (AppSettings.reflectReminderEnabled) schedule(context) else cancel(context)
    }

    fun notifyNow(context: Context) {
        if (!Perms.notifications(context)) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "회고 알림", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(LaunchTarget.EXTRA_TAB, LaunchTarget.TAB_REFLECT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_footprint)
            .setContentTitle("하루 회고")
            .setContentText(
                if (java.time.LocalDate.now().dayOfWeek == java.time.DayOfWeek.SUNDAY) {
                    "오늘 하루와 이번 한 주를 돌아볼 시간이에요. 주간 회고도 남겨보세요."
                } else {
                    "오늘 하루는 어땠나요? 한 줄로 남겨보세요."
                }
            )
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIFICATION_ID, n)
    }
}