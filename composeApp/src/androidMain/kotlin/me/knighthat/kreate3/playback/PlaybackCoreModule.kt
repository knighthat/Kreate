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

@file:OptIn(UnstableApi::class)

package me.knighthat.kreate3.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.database.repository.SongRepository
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.Providers
import me.knighthat.kreate3.provider.jellyfin.JellyfinProvider
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.ui.component.origin
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * The player and what screens control it with, the same in every Android app: the resolver of
 * song addresses, the formats recorder, the radio, the queue's continuation, the
 * [PlaybackController] and the [PlaybackLifecycle], and the [KreatePlayer] factory.
 *
 * The app binds [SongCaches] (where songs are kept, if anywhere), [Providers] and the repositories,
 * and declares the service.
 *
 * @param serviceClass the app's playback service, the controller connects to its session
 */
fun playbackCoreModule(serviceClass: Class<out MediaSessionService>): Module = module {

    single { StreamMeter() }
    single { SongFormatRecorder(get<SongRepository>(), get<OpenSubsonicProvider>(), get<JellyfinProvider>()) }
    single {
        val context = androidContext()
        val youTube = get<YouTubeProvider>()
        DataSourceResolver(
            get<Providers>(),
            youTube,
            get<OpenSubsonicProvider>(),
            get<JellyfinProvider>(),
            get<SongFormatRecorder>(),
            get<SongCaches>(),
            { origin -> context.streamQuality(origin, youTube) },
        )
    }
    single { CacheCopies(get<SongCaches>(), androidContext(), get<YouTubeProvider>()) }
    single { SongClips(get<UserSongRepository>(), get<CoroutineScope>()) }

    single { QueueContinuationState() }
    single {
        Radio(
            get<UserSongRepository>(),
            get<OpenSubsonicProvider>(),
            get<JellyfinProvider>(),
            get<YouTubeProvider>(),
        )
    }

    single {
        PlaybackControllerImpl(
            context = androidContext(),
            serviceClass = serviceClass,
            radio = get(),
            continuationState = get(),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        )
    } bind PlaybackController::class
    single { PlaybackLifecycle(get(), get()) }

    // Not a singleton: the service owns the player and releases it when the service ends, a
    // released player can't be used again. Screens talk to it through a MediaController.
    factory { (build: PlayerBuild) ->
        val openSubsonic = get<OpenSubsonicProvider>()
        val youTube = get<YouTubeProvider>()
        val jellyfin = get<JellyfinProvider>()
        val caches = get<SongCaches>()
        val gains = LoudnessGains()
        KreatePlayer(
            onQueueReplaced = get<QueueContinuationState>()::replaced,
            gains = gains,
            player = ExoPlayer.Builder(
                androidContext(),
                // Levels each song's loudness in the sound itself, from its first sample
                LoudnessRenderersFactory(androidContext(), LoudnessGainProcessor(gains))
            )
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    // Pauses for calls and other apps, ducks for short sounds
                    true,
                )
                // Pauses when headphones are unplugged
                .setHandleAudioBecomingNoisy(true)
                // Keeps the CPU and Wi-Fi awake while playing with the screen off
                .setWakeMode(C.WAKE_MODE_NETWORK)
                // Buffers by time, as the settings ask
                .setLoadControl(
                    SongLoadControl(
                        keptPlayedMs = if (build.keepPlayed)
                            SongLoadControl.KEPT_PLAYED.inWholeMilliseconds.toInt()
                        else
                            0
                    )
                )
                // Items carry no address, it is found when a song is read
                .setMediaSourceFactory(
                    songMediaSourceFactory(
                        get<StreamMeter>().metered(
                            songDataSourceFactory(
                                context = androidContext(),
                                client = get(),
                                // Asked for each request, they change with what the user trusts and
                                // the proxies. Called on the loader's thread, which waits for the
                                // stream anyway: the proxy's sign in may still be read from disk
                                openSubsonic = {
                                    runBlocking { openSubsonic.streamClient() }.newCall(
                                        it
                                    )
                                },
                                youTube = { runBlocking { youTube.streamClient() }.newCall(it) },
                                jellyfin = { runBlocking { jellyfin.streamClient() }.newCall(it) },
                                resolver = get(),
                                caches = caches,
                                copies = get(),
                            )
                        ),
                        converted = { item ->
                            if (item.origin == Origin.JELLYFIN)
                                convertedJellyfin(androidContext(), item.mediaId, youTube, caches)
                            else
                                null
                        },
                    )
                )
                .build()
        )
    }
}

/**
 * Bytes a song loads between two checks of whether to go on. Media3's 1 MiB is a minute of a
 * 128 kbps stream: this lets loading stop within about 8 seconds of what
 * [Preferences.PLAYBACK_BUFFER_AHEAD_SECONDS] asks.
 */
private const val LOADING_CHECK_INTERVAL_BYTES = 128 * 1024

/** Every song is a single file or stream, none is DASH, HLS or another manifest. */
private fun songMediaSourceFactory(
    songs: DataSource.Factory,
    converted: (MediaItem) -> HlsAddress?,
): MediaSource.Factory = ClippingSourceFactory(
    SongSources(songs, LOADING_CHECK_INTERVAL_BYTES, SongLoadErrorPolicy, converted)
)

/**
 * The playlist a song of the Jellyfin server is read from when the server converts it, `null`
 * when it is read as the file it is: the quality it is set to is the original, or the file is
 * downloaded in it. A song downloaded in segments is read as them, in the quality they have.
 */
private fun convertedJellyfin(
    context: Context,
    id: String,
    youTube: YouTubeProvider,
    caches: SongCaches,
): HlsAddress? {
    val song = QueuedSong(Origin.JELLYFIN, id)
    // A download is read in the quality it was made in, whatever the song is set to now
    caches.downloaded(song)?.let { downloaded ->
        return if (HlsAddress.converts(Origin.JELLYFIN, downloaded))
            HlsAddress.playlist(song, downloaded)
        else
            null
    }
    val quality = runBlocking { context.streamQuality(Origin.JELLYFIN, youTube) }
    if (quality == StreamQuality.ORIGINAL) return null
    return HlsAddress.playlist(song, quality)
}

/**
 * Media3's retries, except for a song its source says is unavailable
 * ([ERROR_CODE_UNAVAILABLE]): loading it again gets the same answer, each try asking every
 * YouTube client, until [PlaybackRecovery]'s stall limit stops it as too slow. It fails at once
 * instead, so [PlaybackRecovery] sees why.
 */
@OptIn(UnstableApi::class)
private object SongLoadErrorPolicy : DefaultLoadErrorHandlingPolicy() {

    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        val unavailable = generateSequence<Throwable>(loadErrorInfo.exception) { it.cause }
            .any { it is DataSourceException && it.reason == ERROR_CODE_UNAVAILABLE }
        return if (unavailable) C.TIME_UNSET else super.getRetryDelayMsFor(loadErrorInfo)
    }
}
