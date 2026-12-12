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


package me.knighthat.kreate3.patreon.lastfm

import kotlinx.coroutines.flow.first
import me.knighthat.kreate3.BuildConfig
import me.knighthat.kreate3.R
import me.knighthat.kreate3.ServiceSignOut
import me.knighthat.kreate3.database.repository.SongRepository
import me.knighthat.kreate3.database.repository.UserArtistRepository
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.lastfm.LastFmClient
import me.knighthat.kreate3.notification.ListenFailureMessages
import me.knighthat.kreate3.preferences.AppDirectories
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.scrobble.FirstArtist
import me.knighthat.kreate3.scrobble.ListenQueue
import me.knighthat.kreate3.scrobble.PreferencesScrobblerSettings
import me.knighthat.kreate3.scrobble.QueuedScrobbler
import me.knighthat.kreate3.scrobble.ScrobbleRetries
import me.knighthat.kreate3.scrobble.Scrobbler
import org.koin.android.ext.koin.androidContext
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

private val LASTFM = named("lastfm")

/** Scrobbling to Last.fm, for a build with the API account. Needs `scrobbleModule`. */
val lastFmModule = module {
    single {
        LastFmClient(
            client = get(),
            apiKey = BuildConfig.LASTFM_API_KEY,
            secret = BuildConfig.LASTFM_SECRET,
            appVersion = BuildConfig.VERSION_NAME,
        )
    }
    single {
        val songs = get<SongRepository>()
        val userSongs = get<UserSongRepository>()
        val artists = get<UserArtistRepository>()
        FirstArtist(
            ownArtists = { userSongs.own(it)?.artists },
            credited = { songs.sourceValues(listOf(it)).singleOrNull()?.artists.orEmpty() },
            ownName = { artists.find(it).first()?.name },
        )
    }
    single(LASTFM) {
        QueuedScrobbler(
            name = "Last.fm",
            service = LastFmService(get(), get()),
            queue = ListenQueue(get<AppDirectories>().noBackupFiles, "lastfm_queue.json"),
            settings = PreferencesScrobblerSettings(
                profiles = get(),
                enabled = Preferences.LASTFM_ENABLED,
                youTube = Preferences.LASTFM_YOUTUBE,
                openSubsonic = Preferences.LASTFM_OPEN_SUBSONIC,
                jellyfin = Preferences.LASTFM_JELLYFIN,
                local = Preferences.LASTFM_LOCAL,
                user = Secrets.LASTFM_USER,
                token = Secrets.LASTFM_SESSION_KEY,
            ),
            retries = ScrobbleRetries(androidContext(), LASTFM),
            failures = ListenFailureMessages(
                context = androidContext(),
                notifier = get(),
                service = R.string.lastfm,
                rejectedReason = R.string.error_reason_session_rejected,
            ),
            network = get(),
            scope = get(),
        )
    } bind Scrobbler::class
    single { LastFm(androidContext(), get(), get(LASTFM), get(), get()) }
    // A settings reset forgets the sign in and what waits to be sent
    single<ServiceSignOut>(LASTFM) {
        ServiceSignOut { get<QueuedScrobbler>(LASTFM).signOut() }
    }
}
