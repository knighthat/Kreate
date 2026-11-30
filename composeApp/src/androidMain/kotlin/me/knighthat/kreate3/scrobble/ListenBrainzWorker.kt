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
import me.knighthat.kreate3.logging.logged
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

private const val TAG = "ListenBrainzWorker"

private const val WORK_NAME = "listenbrainz_listens"

/** The first wait before trying again, doubled by each failed try. */
private const val BACKOFF_MINUTES = 1L

/** Sends the listens that couldn't be sent, see [ListenBrainzScrobbler.flush]. */
class ListenBrainzWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params), KoinComponent {

    private val scrobbler: ListenBrainzScrobbler by inject()

    override suspend fun doWork(): Result = logged(TAG) {
        if (scrobbler.flush().isRetryable)
            Result.retry()
        else
            Result.success()
    }
}

/** Runs [ListenBrainzWorker] once there is a network. A try already planned keeps its wait. */
class ListenBrainzRetries(private val context: Context) : ListenRetryScheduler {

    override fun schedule() {
        val request = OneTimeWorkRequestBuilder<ListenBrainzWorker>()
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .setInitialDelay(BACKOFF_MINUTES, TimeUnit.MINUTES)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }
}
