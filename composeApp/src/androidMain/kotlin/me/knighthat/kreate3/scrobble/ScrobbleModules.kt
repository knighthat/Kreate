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
import android.net.ConnectivityManager
import androidx.core.content.getSystemService
import me.knighthat.kreate3.ServiceSignOut
import me.knighthat.kreate3.listenbrainz.ListenBrainzClient
import me.knighthat.kreate3.playback.isOnline
import me.knighthat.kreate3.preferences.AppDirectories
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.provider.jellyfin.JellyfinProvider
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

/** Names what belongs to ListenBrainz where each service has its own, in Koin. */
val LISTENBRAINZ = named("listenbrainz")

/** Like [LISTENBRAINZ], for the plays reported to the OpenSubsonic server. */
val OPEN_SUBSONIC_PLAYS = named("opensubsonic")

/** What the services on the internet share, for an app that includes any. */
val scrobbleModule: Module = module {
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
                jellyfin = Preferences.LISTENBRAINZ_JELLYFIN,
                local = Preferences.LISTENBRAINZ_LOCAL,
                user = Secrets.LISTENBRAINZ_USER,
                token = Secrets.LISTENBRAINZ_TOKEN,
            ),
            retries = ScrobbleRetries(androidContext(), LISTENBRAINZ),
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

/**
 * Reporting plays to the OpenSubsonic server, for an app that has a switch for it. It needs no
 * [scrobbleModule].
 */
val openSubsonicScrobbleModule: Module = module {
    single(OPEN_SUBSONIC_PLAYS) {
        val context = androidContext()
        QueuedScrobbler(
            name = "OpenSubsonic",
            service = OpenSubsonicScrobbleService(get<OpenSubsonicProvider>()::scrobble),
            queue = ListenQueue(get<AppDirectories>().noBackupFiles, "opensubsonic_queue.json"),
            settings = OpenSubsonicScrobblerSettings(get()),
            retries = ScrobbleRetries(context, OPEN_SUBSONIC_PLAYS),
            // A server out of reach is ordinary, only the log says it
            failures = { _, _ -> },
            // A server at home answers without the internet
            network = { context.hasNetwork() },
            scope = get(),
        )
    } bind Scrobbler::class
    // A settings reset forgets what waits to be sent
    single<ServiceSignOut>(OPEN_SUBSONIC_PLAYS) {
        ServiceSignOut { get<QueuedScrobbler>(OPEN_SUBSONIC_PLAYS).signOut() }
    }
}

/** Like [LISTENBRAINZ], for the plays reported to the Jellyfin server. */
val JELLYFIN_PLAYS = named("jellyfin")

/** Reporting plays to the Jellyfin server, like [openSubsonicScrobbleModule]. */
val jellyfinScrobbleModule: Module = module {
    single(JELLYFIN_PLAYS) {
        val context = androidContext()
        QueuedScrobbler(
            name = "Jellyfin",
            service = JellyfinScrobbleService(get<JellyfinProvider>()::scrobble),
            queue = ListenQueue(get<AppDirectories>().noBackupFiles, "jellyfin_queue.json"),
            settings = JellyfinScrobblerSettings(get()),
            retries = ScrobbleRetries(context, JELLYFIN_PLAYS),
            failures = { _, _ -> },
            network = { context.hasNetwork() },
            scope = get(),
        )
    } bind Scrobbler::class
    single<ServiceSignOut>(JELLYFIN_PLAYS) {
        ServiceSignOut { get<QueuedScrobbler>(JELLYFIN_PLAYS).signOut() }
    }
}

/** Whether the device is on any network, with or without the internet. */
private fun Context.hasNetwork(): Boolean {
    val connectivity = getSystemService<ConnectivityManager>() ?: return true
    return connectivity.activeNetwork != null
}
