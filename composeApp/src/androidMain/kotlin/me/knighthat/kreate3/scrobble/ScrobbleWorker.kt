/*
 * Kreate
 * Copyright (C) 2026 KnightHat
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */


package me.knighthat.kreate3.scrobble

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import me.knighthat.kreate3.logging.logged
import org.koin.core.component.KoinComponent
import org.koin.core.qualifier.Qualifier
import org.koin.core.qualifier.named
import java.util.concurrent.TimeUnit

private const val TAG = "ScrobbleWorker"

private const val WORK_PREFIX = "scrobble_listens"

/** Input of [ScrobbleWorker]: the name of the [QueuedScrobbler] it sends for, in Koin. */
private const val SERVICE = "service"

/** The first wait before trying again, doubled by each failed try. */
private const val BACKOFF_MINUTES = 1L

/** Sends the listens one service couldn't be sent, see [QueuedScrobbler.flush]. */
class ScrobbleWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params), KoinComponent {

    override suspend fun doWork(): Result = logged(TAG) {
        // Nothing to do for a service this build no longer has
        val scrobbler = inputData.getString(SERVICE)
            ?.let { getKoin().getOrNull<QueuedScrobbler>(named(it)) }
        if (scrobbler?.flush()?.isRetryable == true)
            Result.retry()
        else
            Result.success()
    }
}

/**
 * Runs [ScrobbleWorker] for [service] once there is a network. A try already planned keeps its
 * wait. Each service has its own tries: one out of reach for long doesn't make the others wait.
 *
 * @param service the name its [QueuedScrobbler] has in Koin
 */
class ScrobbleRetries(
    private val context: Context,
    private val service: Qualifier,
) : ListenRetryScheduler {

    override fun schedule() {
        val request = OneTimeWorkRequestBuilder<ScrobbleWorker>()
            .setInputData(workDataOf(SERVICE to service.value))
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .setInitialDelay(BACKOFF_MINUTES, TimeUnit.MINUTES)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(
                "${WORK_PREFIX}_${service.value}",
                ExistingWorkPolicy.KEEP,
                request,
            )
    }
}
