package com.project.baljachwi.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.project.baljachwi.data.remote.ReflectionRepo
import com.project.baljachwi.data.remote.Supabase
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** 인터넷이 연결되면 서버에 못 올린 회고를 올린다. 앱이 꺼져 있어도 실행된다 */
class ReflectSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return try {
            Supabase.client.auth.awaitInitialization() // 저장된 로그인 정보를 읽을 때까지 기다림
            ReflectionRepo.sync()
            when {
                ReflectionRepo.pendingCount() == 0 -> Result.success()
                runAttemptCount >= 6 -> Result.failure()
                else -> Result.retry()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (runAttemptCount >= 6) Result.failure() else Result.retry()
        }
    }

    companion object {
        private const val NAME = "reflect-sync"

        /** 인터넷이 연결되면 실행되도록 예약. 이미 예약되어 있으면 그대로 둔다 */
        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<ReflectSyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NAME, ExistingWorkPolicy.KEEP, request)
        }
    }
}