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
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

/** Names what belongs to ListenBrainz where each service has its own, in Koin. */
val LISTENBRAINZ = named("listenbrainz")

/** What every scrobbling service shares, for an app that includes any. */
val scrobbleModule: Module = module {
    single<ListenRetryScheduler> { ScrobbleRetries(androidContext()) }
    single<NetworkStatus> {
        val context = androidContext()
        NetworkStatus { context.isOnline() }
    }
}

/**
 * Sending listens to ListenBrainz, for an app that has a page to set it up and includes
 * [scrobbleModule]. The app binds a [ListenFailureReporter] named [LISTENBRAINZ].
 *
 * @param appVersion version of the app, sent with every request
 */
fun listenBrainzModule(appVersion: String): Module = module {
    single { ListenBrainzClient(get(), appVersion) }
    single(LISTENBRAINZ) {
        QueuedScrobbler(
            name = "ListenBrainz",
            service = ListenBrainzService(get()),
            queue = ListenQueue(get<AppDirectories>().noBackupFiles, "listenbrainz_queue.json"),
            settings = PreferencesScrobblerSettings(
                profiles = get(),
                enabled = Preferences.LISTENBRAINZ_ENABLED,
                youTube = Preferences.LISTENBRAINZ_YOUTUBE,
                openSubsonic = Preferences.LISTENBRAINZ_OPEN_SUBSONIC,
                local = Preferences.LISTENBRAINZ_LOCAL,
                user = Secrets.LISTENBRAINZ_USER,
                token = Secrets.LISTENBRAINZ_TOKEN,
            ),
            retries = get(),
            failures = get(LISTENBRAINZ),
            network = get(),
            scope = get(),
        )
    } bind Scrobbler::class
    single { ListenBrainz(get(), get(LISTENBRAINZ)) }
    // A settings reset forgets the sign in and what waits to be sent
    single<ServiceSignOut>(LISTENBRAINZ) {
        ServiceSignOut { get<QueuedScrobbler>(LISTENBRAINZ).signOut() }
    }
}
