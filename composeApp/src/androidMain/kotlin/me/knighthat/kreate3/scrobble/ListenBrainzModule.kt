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

import me.knighthat.kreate3.ServiceSignOut
import me.knighthat.kreate3.listenbrainz.ListenBrainzClient
import me.knighthat.kreate3.playback.isOnline
import me.knighthat.kreate3.preferences.AppDirectories
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * Sending listens to ListenBrainz, for an app that has a page to set it up. The app binds a
 * [ListenFailureReporter].
 *
 * @param appVersion version of the app, sent with every request
 */
fun listenBrainzModule(appVersion: String): Module = module {
    single { ListenBrainzClient(get(), appVersion) }
    single { ListenQueue(get<AppDirectories>().noBackupFiles) }
    single<ListenBrainzSettings> { PreferencesListenBrainzSettings(get()) }
    single<ListenRetryScheduler> { ListenBrainzRetries(androidContext()) }
    single<NetworkStatus> {
        val context = androidContext()
        NetworkStatus { context.isOnline() }
    }
    single {
        ListenBrainzScrobbler(
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get()
        )
    } bind Scrobbler::class
    // A settings reset forgets the sign in and what waits to be sent
    single<ServiceSignOut>(named("listenbrainz")) {
        ServiceSignOut { get<ListenBrainzScrobbler>().signOut() }
    }
}
