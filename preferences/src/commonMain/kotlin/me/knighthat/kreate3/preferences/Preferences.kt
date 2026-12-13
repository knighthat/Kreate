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

package me.knighthat.kreate3.preferences

import kotlinx.coroutines.flow.Flow
import me.knighthat.kreate3.constant.AutoTapAction
import me.knighthat.kreate3.constant.ContrastLevel
import me.knighthat.kreate3.constant.DefaultRepeat
import me.knighthat.kreate3.constant.OpenSubsonicAuth
import me.knighthat.kreate3.constant.PlaybackFailureAction
import me.knighthat.kreate3.constant.PlaybackLogin
import me.knighthat.kreate3.constant.PlaylistButton
import me.knighthat.kreate3.constant.PresetBrightness
import me.knighthat.kreate3.constant.QueueAction
import me.knighthat.kreate3.constant.SleepTimerStep
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.constant.SyncMode
import me.knighthat.kreate3.constant.ThemeMode
import me.knighthat.kreate3.constant.ThemePreset
import me.knighthat.kreate3.model.AlbumListSort
import me.knighthat.kreate3.model.ArtistListSort
import me.knighthat.kreate3.model.LyricsProvider
import me.knighthat.kreate3.model.LyricsSync
import me.knighthat.kreate3.model.PlaylistListSort
import me.knighthat.kreate3.model.PlaylistSongSort
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Every setting of the app. Values belong to the active profile, those shared by every profile
 * are in [GlobalPreferences].
 *
 * Settings are created on first use. Wait for [awaitLoaded] (for example behind
 * the splash screen) before showing UI, otherwise defaults are shown first.
 *
 * Keys are stored on disk, never rename one without a step in [PROFILE_STEPS].
 */
object Preferences : KoinComponent {

    /** Stored names of the OpenSubsonic address and sign in way, [PreferencesBackup] reads them. */
    internal const val OPEN_SUBSONIC_URL_NAME = "open_subsonic_url"
    internal const val OPEN_SUBSONIC_AUTH_NAME = "open_subsonic_auth"

    private val engine: PreferenceEngine by inject()

    /**
     * Settings that couldn't be loaded or saved, for the app to tell the user. Each one is
     * delivered once, to one collector.
     */
    val failures: Flow<PreferenceFailure> get() = engine.failures

    /** Whether [awaitLoaded] returns at once: the settings in use are the stored ones. */
    val isLoaded: Boolean get() = engine.isLoaded && GlobalPreferences.isLoaded

    val THEME_MODE by lazy { enum("theme_mode", ThemeMode.THUMBNAIL) }
    val CONTRAST_LEVEL by lazy { enum("contrast_level", ContrastLevel.NORMAL) }

    /** The color scheme [ThemeMode.PRESETS] shows. */
    val THEME_PRESET by lazy { enum("theme_preset", ThemePreset.EMBER) }

    /** Whether [ThemeMode.PRESETS] is light or dark. */
    val THEME_PRESET_BRIGHTNESS by lazy {
        enum("theme_preset_brightness", PresetBrightness.AUTO)
    }

    /**
     * The bottom bar, the origin chips and the quick actions of detail screens show only their
     * icons, no text.
     */
    val ICON_ONLY by lazy { boolean("icon_only", false) }

    /**
     * A playlist with no picture and no song covers to show shows the first letter of its name,
     * on a color picked from the name, instead of a playlist icon. Read by `PlaylistItem` through
     * `LocalPlaylistInitial`.
     */
    val PLAYLIST_INITIAL by lazy { boolean("playlist_initial", false) }

    /**
     * Seconds going back from the first screen waits for a second time before the app closes, it
     * asks again after; `0` closes it at once. Only while [EXIT_ON_BACK] is on.
     */
    val EXIT_CONFIRMATION_TIMEOUT by lazy { int("exit_confirmation_timeout", 2) }

    /** Going back from the first screen closes the app; while off it does nothing there. */
    val EXIT_ON_BACK by lazy { boolean("exit_on_back", true) }

    /**
     * Tapping the media notification opens the full player, read by `KreateApp`; off, it only
     * brings the app back.
     */
    val NOTIFICATION_OPENS_PLAYER by lazy { boolean("notification_opens_player", true) }

    /**
     * Screens showing credentials (the OpenSubsonic, YouTube Music and proxy sign-ins) show in
     * screenshots, screen recordings and the recent apps; off, they are blank there. Read by
     * `SecureScreen`.
     */
    val SCREENSHOT_CREDENTIALS by lazy { boolean("screenshot_credentials", false) }

    /**
     * Whether a search bar that narrows its screen's own list starts as a fuzzy search (typos,
     * accents and word order forgiven) instead of an exact one. The bar's own toggle changes it
     * for that bar only; the next bar to show starts from this again.
     */
    val FUZZY_SEARCH_ALWAYS by lazy { boolean("fuzzy_search_always", false) }

    /**
     * Characters a fuzzy search needs before it looks at the list, from 1 to 10, 3 by default;
     * with fewer, the list stays whole and the keyboard's Search key says so.
     */
    val FUZZY_SEARCH_MIN_CHARS by lazy { int("fuzzy_search_min_chars", 3) }

    /**
     * The lowest score, in percent from 50 to 100 (80 by default), a result needs to count as a
     * match of a fuzzy search: the higher, the fewer and closer results.
     */
    val FUZZY_SEARCH_CUTOFF by lazy { int("fuzzy_search_cutoff", 80) }

    /**
     * What the button beside ⋮ in the bar of an album's page does with its songs, set in the
     * General settings and read by the album screens.
     */
    val ALBUM_PAGE_ACTION by lazy { enum("album_page_action", QueueAction.PLAY) }

    /** Like [ALBUM_PAGE_ACTION], for the songs of an artist's page. */
    val ARTIST_PAGE_ACTION by lazy { enum("artist_page_action", QueueAction.PLAY) }

    /**
     * The left button under the header of a playlist's page, set in the General settings and read
     * by the playlist screens. Never the same as [PLAYLIST_SECOND_BUTTON].
     */
    val PLAYLIST_FIRST_BUTTON by lazy { enum("playlist_first_button", PlaylistButton.PLAY) }

    /** Like [PLAYLIST_FIRST_BUTTON], for the right button. */
    val PLAYLIST_SECOND_BUTTON by lazy { enum("playlist_second_button", PlaylistButton.SHUFFLE) }

    /**
     * Pages of playlists list their songs from the playlist's end, set by the button beside ⋮ in
     * their bars and read by the playlist screens. YouTube's come in parts from the start: its
     * page goes by this once it holds them all, see `YouTubePlaylistDetailViewModel.followsOrder`.
     */
    val PLAYLIST_REVERSED by lazy { boolean("playlist_reversed", false) }

    /**
     * What the songs of the app's playlists are sorted by, the first before the second and so on,
     * set in the sheet a long press on the order button opens and read by
     * `LocalPlaylistDetailViewModel`; empty follows the playlist's own order. [PLAYLIST_REVERSED]
     * says which way. Songs of a source's playlists keep the order of the source.
     */
    val LOCAL_PLAYLIST_SORT by lazy {
        enumList("local_playlist_sort", emptyList<PlaylistSongSort>())
    }

    /**
     * Like [LOCAL_PLAYLIST_SORT], for YouTube Music's playlists, whose songs are sorted on the
     * device once they are all loaded, by what a song of YouTube carries (`LIVE_PLAYLIST_SORTS`
     * in `:composeApp`); read by `YouTubePlaylistDetailScreen`.
     */
    val YOUTUBE_PLAYLIST_SORT by lazy {
        enumList("youtube_playlist_sort", emptyList<PlaylistSongSort>())
    }

    /**
     * Like [YOUTUBE_PLAYLIST_SORT], for OpenSubsonic's playlists, which come whole; read by
     * `OpenSubsonicPlaylistDetailScreen`.
     */
    val OPEN_SUBSONIC_PLAYLIST_SORT by lazy {
        enumList("open_subsonic_playlist_sort", emptyList<PlaylistSongSort>())
    }

    /**
     * What the Songs tab is sorted by, the first before the second and so on; the title when
     * empty. The tab's own, like [HOME_SONGS_REVERSED] for its direction. Read by
     * `HomeSongsViewModel`, set by the sort sheet of its toolbar.
     */
    val HOME_SONGS_SORT by lazy {
        enumList("home_songs_sort", listOf(PlaylistSongSort.NAME))
    }

    /** Whether the Songs tab runs from the end of [HOME_SONGS_SORT]'s order. */
    val HOME_SONGS_REVERSED by lazy { boolean("home_songs_reversed", false) }

    /** Like [HOME_SONGS_SORT], for the Albums tab. */
    val HOME_ALBUMS_SORT by lazy {
        enumList("home_albums_sort", listOf(AlbumListSort.NAME))
    }

    /** Like [HOME_SONGS_REVERSED], for the Albums tab. */
    val HOME_ALBUMS_REVERSED by lazy { boolean("home_albums_reversed", false) }

    /** Like [HOME_SONGS_SORT], for the Artists tab. */
    val HOME_ARTISTS_SORT by lazy {
        enumList("home_artists_sort", listOf(ArtistListSort.NAME))
    }

    /** Like [HOME_SONGS_REVERSED], for the Artists tab. */
    val HOME_ARTISTS_REVERSED by lazy { boolean("home_artists_reversed", false) }

    /** Like [HOME_SONGS_SORT], for the Playlists tab. */
    val HOME_PLAYLISTS_SORT by lazy {
        enumList("home_playlists_sort", listOf(PlaylistListSort.NAME))
    }

    /** Like [HOME_SONGS_REVERSED], for the Playlists tab. */
    val HOME_PLAYLISTS_REVERSED by lazy { boolean("home_playlists_reversed", false) }

    /**
     * Sizes of files and storage show in units of 1024 (1024 MiB make 1 GiB); off, in units of
     * 1000 (1000 MB make 1 GB). Read by `fileSize` and the size dialog of the data settings; set
     * in the UI settings.
     */
    val BINARY_SIZES by lazy { boolean("binary_sizes", true) }

    /**
     * Language tag of the app's texts for this profile (`vi`, `pt-BR`), empty follows the device.
     * Shown and kept in step with the system by `AppLanguage` in `:android`; set in the UI settings.
     */
    val LANGUAGE by lazy { string("language", "") }

    /**
     * The font picked for the app's texts in this profile, as `<id>:<name>` (`SavedFont` in
     * `:android`) with the file it names kept in the profile's `fonts` folder; empty is the bundled
     * Inter. Read by `KreateApp` for the theme, set in the UI settings, the file goes in backups.
     */
    val APP_FONT by lazy { string("app_font", "") }

    /**
     * The font picked for lyrics, in the same form as [APP_FONT]; empty follows [APP_FONT]. Read by
     * `KreateApp` for the lyrics pages, set in the UI settings.
     */
    val LYRICS_FONT by lazy { string("lyrics_font", "") }

    /**
     * Whether the device's music is scanned, at start-up and every [LOCAL_SCAN_INTERVAL]. Off
     * stops the scans; read by the app's scan scheduling and `LocalMusicWorker`, set in the
     * General settings. Needs the permission to read audio, see `hasAudioPermission`.
     */
    val LOCAL_SCAN by lazy { boolean("local_scan", true) }

    /**
     * Whether the loudness of the device's songs is measured after a scan. Read by `LocalMusicWorker`
     * and `LoudnessWorker`; set in the General settings, where it needs [LOCAL_SCAN] on.
     */
    val LOCAL_LOUDNESS by lazy { boolean("local_loudness", true) }

    /**
     * Minutes between two scans of the device's music. The system runs periodic work
     * at most every 15 minutes, so smaller values behave like 15.
     */
    val LOCAL_SCAN_INTERVAL by lazy { int("local_scan_interval", 30) }

    /**
     * SHA-256 checksum of the Terms of Service this profile has accepted,
     * empty until it accepts.
     *
     * It is kept per profile on purpose: when the terms change, every profile
     * has to accept the new version itself, one profile accepting does not
     * cover the others.
     *
     * It is read at every launch, so it is declared eagerly instead of `by lazy`.
     */
    val TOS_CHECKSUM = string("tos_checksum", "")

    //<editor-fold defaultstate="collapsed" desc="Home">
    /**
     * Names of the origins the songs tab shows, every origin while it is empty. The app's
     * `Origin` isn't known here, so the names are kept as they are.
     */
    val HOME_SONGS_ORIGINS by lazy { stringSet("home_songs_origins", emptySet()) }

    /**
     * Names of the origins the songs tab leaves out, none while it is empty. Read by the tab's
     * filter and by Android Auto's Songs tab, on top of [HOME_SONGS_ORIGINS]; an origin is never
     * in both. Each home tab has its own.
     */
    val HOME_SONGS_EXCLUDED_ORIGINS by lazy { stringSet("home_songs_excluded_origins", emptySet()) }

    /**
     * What tapping a song in the songs tab starts, both a new queue. Off by default: the song
     * plays followed by the songs below it in the list. On: the song plays followed by songs
     * like it, a radio. Albums, artists and playlists always play the list from the song.
     */
    val HOME_SONGS_TAP_RADIO by lazy { boolean("home_songs_tap_radio", false) }

    /** Like [HOME_SONGS_ORIGINS], for the albums tab. */
    val HOME_ALBUMS_ORIGINS by lazy { stringSet("home_albums_origins", emptySet()) }

    /** Like [HOME_SONGS_EXCLUDED_ORIGINS], for the albums tab. */
    val HOME_ALBUMS_EXCLUDED_ORIGINS by lazy {
        stringSet("home_albums_excluded_origins", emptySet())
    }

    /** Like [HOME_SONGS_ORIGINS], for the artists tab. */
    val HOME_ARTISTS_ORIGINS by lazy { stringSet("home_artists_origins", emptySet()) }

    /** Like [HOME_SONGS_EXCLUDED_ORIGINS], for the artists tab. */
    val HOME_ARTISTS_EXCLUDED_ORIGINS by lazy {
        stringSet("home_artists_excluded_origins", emptySet())
    }

    /** Like [HOME_SONGS_ORIGINS], for the playlists tab. */
    val HOME_PLAYLISTS_ORIGINS by lazy { stringSet("home_playlists_origins", emptySet()) }

    /** Like [HOME_SONGS_EXCLUDED_ORIGINS], for the playlists tab. */
    val HOME_PLAYLISTS_EXCLUDED_ORIGINS by lazy {
        stringSet("home_playlists_excluded_origins", emptySet())
    }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Search">
    /**
     * Name of the origin the search looks in, kept from one search to the next. The app's
     * `Origin` isn't known here, so the name is kept as it is.
     */
    val SEARCH_ORIGIN by lazy { string("search_origin", "LOCAL") }

    /** Like [HOME_SONGS_TAP_RADIO], for a song tapped in the search results or suggestions. */
    val SEARCH_SONGS_TAP_RADIO by lazy { boolean("search_songs_tap_radio", false) }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Network">
    /**
     * Seconds to wait for a connection before giving up. The default is 15.
     *
     * The client is built once, so a new value applies from the next launch.
     */
    val NETWORK_CONNECT_TIMEOUT by lazy { int("network_connect_timeout", 15) }

    /**
     * Seconds to wait for the next bytes of a response before giving up. The default i/s 30.
     *
     * Applies from the next launch, like [NETWORK_CONNECT_TIMEOUT].
     */
    val NETWORK_READ_TIMEOUT by lazy { int("network_read_timeout", 30) }

    /**
     * How many times a request that got a server error is sent again. The default is 3.
     *
     * Applies from the next launch, like [NETWORK_CONNECT_TIMEOUT].
     */
    val NETWORK_MAX_RETRIES by lazy { int("network_max_retries", 3) }

    /**
     * Whether the app's requests, lyrics and sources alike, go through the proxy set by
     * `Secrets.NETWORK_PROXY_TYPE`, `Secrets.NETWORK_PROXY_HOST` and `Secrets.NETWORK_PROXY_PORT`, signed in with
     * `Secrets.NETWORK_PROXY_USERNAME` when it is set. A source with its own proxy on, like
     * [YOUTUBE_PROXY_ENABLED], goes through that one instead. Off by default. While it is on and
     * the proxy isn't complete, none of the requests it covers is sent. A change applies to the
     * next request.
     */
    val NETWORK_PROXY_ENABLED by lazy { boolean("network_proxy_enabled", false) }

    /**
     * Whether the OpenSubsonic server is in use. Off by default.
     *
     * While it is off nothing may contact the server, however complete the address and
     * credentials are. Check it before every request.
     */
    val OPEN_SUBSONIC_ENABLED by lazy { boolean("open_subsonic_enabled", false) }

    /**
     * Address of the OpenSubsonic server without `/rest`, like `https://music.example.com`.
     * Empty until the user sets one.
     */
    val OPEN_SUBSONIC_URL by lazy { string(OPEN_SUBSONIC_URL_NAME, "") }

    /** Which credentials sign in, see [OpenSubsonicAuth]. */
    val OPEN_SUBSONIC_AUTH by lazy { enum(OPEN_SUBSONIC_AUTH_NAME, OpenSubsonicAuth.PASSWORD) }

    /**
     * Whether a server whose certificate chain ends in a self-signed certificate is trusted.
     * Off by default. The certificate the user accepted is kept in
     * [OPEN_SUBSONIC_CERTIFICATE_SHA256], any other one is refused until they accept it.
     */
    val OPEN_SUBSONIC_ALLOW_SELF_SIGNED by lazy {
        boolean(
            "open_subsonic_allow_self_signed",
            false
        )
    }

    /**
     * Songs of the OpenSubsonic server are streamed as they play, never kept in the cache of
     * streamed songs nor read from it. On by default. Downloaded songs are still played from
     * the device.
     */
    val OPEN_SUBSONIC_DIRECT_PLAY by lazy { boolean("open_subsonic_direct_play", true) }

    /**
     * How good the songs of the Jellyfin server streamed on Wi-Fi and other networks that aren't
     * metered are. [StreamQuality.ORIGINAL] by default, the file as it is. Other qualities are an
     * AAC stream at a bitrate: the server converts the song and sends it in segments (HLS).
     *
     * A song goes on in the quality it started in, the new one applies from the next song.
     */
    val JELLYFIN_QUALITY_WIFI by lazy { enum("jellyfin_quality_wifi", StreamQuality.ORIGINAL) }

    /**
     * Like [JELLYFIN_QUALITY_WIFI], on mobile data and other metered networks.
     * [StreamQuality.HIGH] by default.
     */
    val JELLYFIN_QUALITY_MOBILE by lazy { enum("jellyfin_quality_mobile", StreamQuality.HIGH) }

    /** Like [OPEN_SUBSONIC_DIRECT_PLAY], for the Jellyfin server. */
    val JELLYFIN_DIRECT_PLAY by lazy { boolean("jellyfin_direct_play", true) }

    /**
     * Loudness, in LUFS, the server's files were tagged against, which their ReplayGain brings
     * them to: -18 (ReplayGain 2) by default. `LoudnessNormalizer` follows it while playing.
     */
    val OPEN_SUBSONIC_REPLAY_GAIN_LUFS by lazy { int("open_subsonic_replay_gain_lufs", -18) }

    /**
     * How good the songs of the OpenSubsonic server streamed on Wi-Fi and other networks that
     * aren't metered are. [StreamQuality.ORIGINAL] by default, the file as it is. Other qualities
     * are a highest bitrate: the server converts the songs above it, in the format it picked.
     *
     * A song goes on in the quality it started in, the new one applies from the next song.
     */
    val OPEN_SUBSONIC_QUALITY_WIFI by lazy {
        enum("open_subsonic_quality_wifi", StreamQuality.ORIGINAL)
    }

    /**
     * Like [OPEN_SUBSONIC_QUALITY_WIFI], on mobile data and other metered networks.
     * [StreamQuality.HIGH] by default.
     */
    val OPEN_SUBSONIC_QUALITY_MOBILE by lazy {
        enum("open_subsonic_quality_mobile", StreamQuality.HIGH)
    }

    /** Like [YOUTUBE_SYNC_SONGS], for the songs starred on the OpenSubsonic server. */
    val OPEN_SUBSONIC_SYNC_SONGS by lazy { boolean("open_subsonic_sync_songs", true) }

    /**
     * Which albums of the OpenSubsonic server show in the library: the starred ones
     * ([SyncMode.LIKED]), every one ([SyncMode.ALL], by default) or none.
     */
    val OPEN_SUBSONIC_SYNC_ALBUMS by lazy { enum("open_subsonic_sync_albums", SyncMode.ALL) }

    /** Like [OPEN_SUBSONIC_SYNC_ALBUMS], for the artists on the OpenSubsonic server. */
    val OPEN_SUBSONIC_SYNC_ARTISTS by lazy { enum("open_subsonic_sync_artists", SyncMode.ALL) }

    /** Like [YOUTUBE_SYNC_ALBUMS], for the playlists on the OpenSubsonic server. */
    val OPEN_SUBSONIC_SYNC_PLAYLISTS by lazy { boolean("open_subsonic_sync_playlists", true) }

    /**
     * Whether the OpenSubsonic server is told which of its songs is playing and which were played
     * long enough to count, which raises its play counts. On by default.
     */
    val OPEN_SUBSONIC_REPORT_PLAYS by lazy { boolean("open_subsonic_report_plays", true) }

    /** Host the remembered certificate belongs to, empty when none is remembered. */
    val OPEN_SUBSONIC_CERTIFICATE_HOST by lazy { string("open_subsonic_certificate_host", "") }

    /** SHA-256 fingerprint of the remembered self-signed certificate, empty when none is. */
    val OPEN_SUBSONIC_CERTIFICATE_SHA256 by lazy { string("open_subsonic_certificate_sha256", "") }

    /**
     * Whether every request to the OpenSubsonic server, streams and covers too, goes through the
     * proxy set by `Secrets.OPEN_SUBSONIC_PROXY_TYPE`, `Secrets.OPEN_SUBSONIC_PROXY_HOST` and
     * `Secrets.OPEN_SUBSONIC_PROXY_PORT`, in place of [NETWORK_PROXY_ENABLED]'s. Off by default, the
     * server then goes through the app's proxy. While it is on and the proxy isn't complete,
     * nothing is sent to the server. A change applies to the next request.
     */
    val OPEN_SUBSONIC_PROXY_ENABLED by lazy { boolean("open_subsonic_proxy_enabled", false) }

    /**
     * Whether the Jellyfin server is in use. Off by default. While it is off nothing may contact
     * the server, check it before every request.
     */
    val JELLYFIN_ENABLED by lazy { boolean("jellyfin_enabled", false) }

    /** Address of the Jellyfin server, with the base path it is served under. */
    val JELLYFIN_URL by lazy { string("jellyfin_url", "") }

    /** Like [OPEN_SUBSONIC_ALLOW_SELF_SIGNED], for the Jellyfin server. */
    val JELLYFIN_ALLOW_SELF_SIGNED by lazy { boolean("jellyfin_allow_self_signed", false) }

    /**
     * Whether the songs marked as favorites on the Jellyfin server are kept liked in the library,
     * and the likes given in the app are sent there as favorites. Turning it off only stops the
     * syncing, the likes stay. On by default.
     */
    val JELLYFIN_SYNC_SONGS by lazy { boolean("jellyfin_sync_songs", true) }

    /**
     * Which albums of the Jellyfin server show in the library, like
     * [OPEN_SUBSONIC_SYNC_ALBUMS]: none, the favorites or all. While it isn't off, the stored
     * albums take their bookmark from the server's favorites.
     */
    val JELLYFIN_SYNC_ALBUMS by lazy { enum("jellyfin_sync_albums", SyncMode.ALL) }

    /** Whether plays are reported to the Jellyfin server, like [OPEN_SUBSONIC_REPORT_PLAYS]. */
    val JELLYFIN_REPORT_PLAYS by lazy { boolean("jellyfin_report_plays", true) }

    /** Whether the playlists of the Jellyfin server show in the library, like [OPEN_SUBSONIC_SYNC_PLAYLISTS]. */
    val JELLYFIN_SYNC_PLAYLISTS by lazy { boolean("jellyfin_sync_playlists", true) }

    /** Like [JELLYFIN_SYNC_ALBUMS], for the artists and their follow. */
    val JELLYFIN_SYNC_ARTISTS by lazy { enum("jellyfin_sync_artists", SyncMode.ALL) }

    /** Like [OPEN_SUBSONIC_CERTIFICATE_HOST], for [JELLYFIN_ALLOW_SELF_SIGNED]. */
    val JELLYFIN_CERTIFICATE_HOST by lazy { string("jellyfin_certificate_host", "") }

    /** Like [OPEN_SUBSONIC_CERTIFICATE_SHA256], for [JELLYFIN_ALLOW_SELF_SIGNED]. */
    val JELLYFIN_CERTIFICATE_SHA256 by lazy { string("jellyfin_certificate_sha256", "") }

    /** Like [OPEN_SUBSONIC_PROXY_ENABLED], for the Jellyfin server. */
    val JELLYFIN_PROXY_ENABLED by lazy { boolean("jellyfin_proxy_enabled", false) }

    /**
     * Whether the YouTube account is in use. Off by default.
     *
     * While it is off every request to YouTube is sent signed out, whatever session is saved:
     * nothing of the user's library is fetched or synced. YouTube itself, like searching, still
     * works. Turning it off leaves what was synced as it is.
     */
    val YOUTUBE_ACCOUNT_ENABLED by lazy { boolean("youtube_account_enabled", false) }

    /**
     * Whether the songs the signed in user liked on YouTube are liked in the profile's library,
     * and the ones they no longer like aren't. On by default. While it is off they aren't
     * fetched, turning it off leaves the likes as they are.
     */
    val YOUTUBE_SYNC_SONGS by lazy { boolean("youtube_sync_songs", true) }

    /**
     * Whether the albums saved in the signed in user's YouTube library show in the profile's
     * library. On by default. They are fetched each time they show, never stored, and not at all
     * while it is off.
     */
    val YOUTUBE_SYNC_ALBUMS by lazy { boolean("youtube_sync_albums", true) }

    /** Like [YOUTUBE_SYNC_ALBUMS], for the artists the user subscribed to. */
    val YOUTUBE_SYNC_ARTISTS by lazy { boolean("youtube_sync_artists", true) }

    /** Like [YOUTUBE_SYNC_ALBUMS], for the playlists in the user's library. */
    val YOUTUBE_SYNC_PLAYLISTS by lazy { boolean("youtube_sync_playlists", true) }

    /**
     * Country code of the catalog YouTube answers from (`VN`), sent as `gl` with every request,
     * streams too; empty follows the device's region. Read by `youTubeRegion` in `:provider`;
     * set in the YouTube settings, from `YOUTUBE_REGIONS`.
     */
    val YOUTUBE_REGION by lazy { string("youtube_region", "") }

    /**
     * How many YouTube searches may start in a second when many songs are searched for, one after
     * another (an import's songs YouTube no longer has). 2 by default. Read by `BatchSearches` in
     * `:android` before each search; a single search isn't held back.
     */
    val YOUTUBE_SEARCHES_PER_SECOND by lazy { int("youtube_searches_per_second", 2) }

    /**
     * How good the YouTube songs streamed on Wi-Fi and other networks that aren't metered are,
     * while nobody is signed in or [YOUTUBE_ACCOUNT_ENABLED] is off. [StreamQuality.HIGH] by
     * default. [StreamQuality.ORIGINAL] isn't offered, it plays as [StreamQuality.HIGH].
     *
     * It applies to the songs read next, what the cache has plays as it was cached.
     */
    val YOUTUBE_QUALITY_WIFI by lazy { enum("youtube_quality_wifi", StreamQuality.HIGH) }

    /**
     * Like [YOUTUBE_QUALITY_WIFI], on mobile data and other metered networks.
     * [StreamQuality.MEDIUM] by default.
     */
    val YOUTUBE_QUALITY_MOBILE by lazy { enum("youtube_quality_mobile", StreamQuality.MEDIUM) }

    /**
     * Like [YOUTUBE_QUALITY_WIFI], while someone is signed in. [StreamQuality.HIGH] by default.
     * [StreamQuality.ORIGINAL] asks in the session, which only Premium gains from: an account
     * without it gets [StreamQuality.HIGH], maybe after a refused try.
     */
    val YOUTUBE_QUALITY_WIFI_PREMIUM by lazy {
        enum("youtube_quality_wifi_premium", StreamQuality.HIGH)
    }

    /**
     * Like [YOUTUBE_QUALITY_WIFI_PREMIUM], on mobile data and other metered networks.
     * [StreamQuality.MEDIUM] by default.
     */
    val YOUTUBE_QUALITY_MOBILE_PREMIUM by lazy {
        enum("youtube_quality_mobile_premium", StreamQuality.MEDIUM)
    }

    /**
     * Whether the YouTube songs to play are found in the signed in session, see [PlaybackLogin].
     * [PlaybackLogin.ON_FAILURE] by default. It does nothing while nobody is signed in or
     * [YOUTUBE_ACCOUNT_ENABLED] is off, and applies to the songs read next.
     */
    val YOUTUBE_PLAYBACK_LOGIN by lazy { enum("youtube_playback_login", PlaybackLogin.ON_FAILURE) }

    /**
     * Whether every request to YouTube, streams and pictures too, goes through the proxy set by
     * `Secrets.YOUTUBE_PROXY_TYPE`, `Secrets.YOUTUBE_PROXY_HOST` and `Secrets.YOUTUBE_PROXY_PORT`, signed in with
     * `Secrets.YOUTUBE_PROXY_USERNAME` when it is set, in place of [NETWORK_PROXY_ENABLED]'s. Off
     * by default, YouTube then goes through the app's proxy. While it is on and the proxy isn't
     * complete, nothing is sent to YouTube. A change applies to the next request.
     */
    val YOUTUBE_PROXY_ENABLED by lazy { boolean("youtube_proxy_enabled", false) }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Playback">
    /**
     * Songs downloaded at the same time, the others wait for their turn. `SongDownloads` applies
     * it to the downloader as it changes, a song already downloading isn't stopped.
     */
    val DOWNLOAD_PARALLEL_COUNT by lazy { int("download_parallel_count", 2) }

    /**
     * Times a download that keeps failing is tried again before it counts as failed, 0 for never.
     * A try that gets further counts from zero again. `SongDownloads` applies it to the downloader
     * as it changes.
     */
    val DOWNLOAD_RETRY_COUNT by lazy { int("download_retry_count", 2) }

    /**
     * Whether downloads wait for Wi-Fi, or another network that isn't metered, a cached song
     * moved to the downloads too. `SongDownloads` applies it as it changes.
     */
    val DOWNLOAD_WIFI_ONLY by lazy { boolean("download_wifi_only", false) }

    /**
     * Whether downloads go on while Android says the battery is low; off, they pause until it
     * says the battery is fine again. `SongDownloads` applies it as it changes.
     */
    val DOWNLOAD_ON_LOW_BATTERY by lazy { boolean("download_on_low_battery", true) }

    /**
     * Whether a song's lyrics are stored once it is downloaded whole, from the source of
     * [LYRICS_SOURCE], like the lyrics page stores them. `DownloadedSongStore` reads it.
     */
    val DOWNLOAD_LYRICS by lazy { boolean("download_lyrics", false) }

    /**
     * Least time, in seconds, a song has to play before it is added to the playback history.
     * Only the time actually playing counts, pauses and loading don't.
     */
    val PLAYBACK_HISTORY_MIN_SECONDS by lazy { int("playback_history_min_seconds", 1) }

    /** Stops adding plays to the playback history while on. Plays already there are kept. */
    val PLAYBACK_HISTORY_PAUSED by lazy { boolean("playback_history_paused", false) }

    /**
     * KreateTV only: keeps the music playing after leaving the player screen or the app, off by
     * default. Off, the TV's player screen stops the music and empties the queue as it closes, and
     * its activity does the same as it goes to the background; on, the TV's top bar shows its mini
     * player to get back to the player.
     */
    val TV_BACKGROUND_PLAYBACK by lazy { boolean("tv_background_playback", false) }

    /**
     * Warns, as the app opens, that it runs on the kind of device the other app is for, on by
     * default: the phone app's `DeviceWarning` on a TV, KreateTV's on anything else. Its
     * "Don't show again" turns it off.
     */
    val DEVICE_WARNING by lazy { boolean("device_warning", true) }

    /**
     * Evens out the loudness of songs with their measured gain, on by default. Off, every song
     * plays as it is. `LoudnessNormalizer` follows it while playing.
     */
    val LOUDNESS_NORMALIZATION by lazy { boolean("loudness_normalization", true) }

    /**
     * Loudness songs are evened out to, in LUFS, from -18 to -10 in steps of 0.5, -14 (YouTube's)
     * by default. Louder means more songs get a boost, which stops at 6 dB. `LoudnessNormalizer`
     * follows it while playing. A whole number stored before it took halves reads as the default.
     */
    val LOUDNESS_TARGET_LUFS by lazy { float("loudness_target_lufs", -14f) }

    /**
     * What the player does when a song fails to play, or loads longer than
     * [PLAYBACK_STALL_SECONDS]. [PlaybackFailureAction.RETRY_THEN_SKIP] by default. `PlaybackRecovery` reads
     * it at each failure.
     */
    val PLAYBACK_FAILURE_ACTION by lazy {
        enum("playback_failure_action", PlaybackFailureAction.RETRY_THEN_SKIP)
    }

    /**
     * Seconds a song may load without getting further while it should be playing before it counts
     * as failed, `0` to wait as long as the network does. A slow load that keeps adding to what is
     * loaded never fails. `PlaybackRecovery` reads it each time loading starts.
     */
    val PLAYBACK_STALL_SECONDS by lazy { int("playback_stall_seconds", 15) }

    /**
     * Seconds of the song playing the player loads ahead of where it is, from 30 to 300 (5
     * minutes) in steps of 10. Loading stops once that much is in, and goes on as it plays out.
     * Before schema step 1 → 2 it was 1 to 60 or the whole song (`0`).
     * `SongLoadControl` reads it each time the player decides whether to keep loading.
     */
    val PLAYBACK_BUFFER_AHEAD_SECONDS by lazy { int("playback_buffer_ahead_seconds", 50) }

    /**
     * Seconds that must be loaded before a song starts, or goes on after a seek, from 1 to 60,
     * at most [PLAYBACK_BUFFER_AHEAD_SECONDS]. `SongLoadControl` reads it each time the player is
     * waiting to play.
     */
    val PLAYBACK_BUFFER_TO_START_SECONDS by lazy { int("playback_buffer_to_start_seconds", 1) }

    /**
     * Keeps up to a minute of what was just played loaded, so seeking back doesn't load it again.
     * `PlaybackModule` reads it when the player is made, a change applies to the next player.
     */
    val PLAYBACK_KEEP_PLAYED by lazy { boolean("playback_keep_played", false) }

    /**
     * What a new player repeats, [DefaultRepeat.OFF] by default. [DefaultRepeat.ONE] and
     * [PLAYBACK_DEFAULT_SHUFFLE] exclude each other. `PlayerModes` gives it to each new player.
     */
    val PLAYBACK_DEFAULT_REPEAT by lazy { enum("playback_default_repeat", DefaultRepeat.OFF) }

    /** Whether a new player shuffles, off by default, see [PLAYBACK_DEFAULT_REPEAT]. */
    val PLAYBACK_DEFAULT_SHUFFLE by lazy { boolean("playback_default_shuffle", false) }

    /** The player's own volume in percent a new player starts at, `100` by default. */
    val PLAYBACK_DEFAULT_VOLUME by lazy { int("playback_default_volume", 100) }

    /** The speed in percent a new player plays at, `100` by default. */
    val PLAYBACK_DEFAULT_SPEED by lazy { int("playback_default_speed", 100) }

    /** The pitch in percent a new player plays at, `100` by default. */
    val PLAYBACK_DEFAULT_PITCH by lazy { int("playback_default_pitch", 100) }

    /**
     * Saves repeat, shuffle, volume, speed and pitch changed while playing as
     * [PLAYBACK_DEFAULT_REPEAT], [PLAYBACK_DEFAULT_SHUFFLE], [PLAYBACK_DEFAULT_VOLUME],
     * [PLAYBACK_DEFAULT_SPEED] and [PLAYBACK_DEFAULT_PITCH], off by default: a change then lasts as long as its player. Quick actions turning both
     * repeat and shuffle off are never saved.
     */
    val PLAYBACK_REMEMBER_MODES by lazy { boolean("playback_remember_modes", false) }

    /**
     * Keeps the queue in the database, with where the song playing was, and puts it back in the
     * player when the player is made again. Turning it off stops saving, the saved queue stays.
     */
    val PERSISTENT_QUEUE_ENABLED by lazy { boolean("persistent_queue", true) }

    /**
     * Seconds between two saves of where the song playing is, while it plays. Changes to the
     * queue and moving to another song are saved at once.
     */
    val PERSISTENT_QUEUE_SAVE_INTERVAL by lazy { int("persistent_queue_interval", 10) }

    /**
     * Songs left in the queue, after the one playing, at which the player asks for the next
     * ones, from 1 to 20, 5 by default. It only matters while the queue has more to give, like a
     * radio or a playlist of YouTube Music that is longer than what was queued. `QueueExtender`
     * reads it each time the queue or the song playing changes.
     */
    val QUEUE_FETCH_AHEAD_SONGS by lazy { int("queue_fetch_ahead_songs", 5) }

    /**
     * What the remove button of the sleep timer, in the full player and its notification, takes
     * off the time left. [SleepTimerStep.FIVE_MINUTES] by default.
     */
    val SLEEP_TIMER_REMOVE_STEP by lazy {
        enum("sleep_timer_remove_step", SleepTimerStep.FIVE_MINUTES)
    }

    /**
     * What the add button of the sleep timer, in the full player and its notification, adds to
     * the time left. [SleepTimerStep.FIVE_MINUTES] by default.
     */
    val SLEEP_TIMER_ADD_STEP by lazy { enum("sleep_timer_add_step", SleepTimerStep.FIVE_MINUTES) }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Android Auto">
    /**
     * What tapping an album in Android Auto's Albums tab does, read by the library the playback
     * service shows there. [AutoTapAction.OPEN] by default, like the app.
     */
    val AUTO_ALBUM_TAP by lazy { enum("auto_album_tap", AutoTapAction.OPEN) }

    /** Like [AUTO_ALBUM_TAP], for an artist in the Artists tab. */
    val AUTO_ARTIST_TAP by lazy { enum("auto_artist_tap", AutoTapAction.OPEN) }

    /** Like [AUTO_ALBUM_TAP], for a playlist in the Playlists tab. */
    val AUTO_PLAYLIST_TAP by lazy { enum("auto_playlist_tap", AutoTapAction.OPEN) }

    /**
     * The origins a voice request to play something ("play … on Kreate") searches, by name, one
     * after the other until one finds a match. Origins missing here go last, unknown names are
     * skipped. Read by the playback service's voice search, set on the Voice search page.
     */
    val AUTO_VOICE_SEARCH_ORDER by lazy {
        stringList("auto_voice_search_order", listOf("LOCAL", "OPEN_SUBSONIC", "YOUTUBE"))
    }

    /** Origins of [AUTO_VOICE_SEARCH_ORDER] the voice search skips, by name. */
    val AUTO_VOICE_SEARCH_SKIPPED by lazy { stringSet("auto_voice_search_skipped", emptySet()) }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Lyrics">
    /**
     * The lyrics provider fetched for a song with no stored lyrics, until the user picks another on
     * the lyrics page. Stored lyrics of any provider show before it is asked, its own first.
     * [LyricsProvider.LRCLIB] by default.
     */
    val LYRICS_SOURCE by lazy { enum("lyrics_source", LyricsProvider.LRCLIB) }

    /**
     * How finely the user wants lyrics timed, [LyricsSync.WORD] by default. No lyrics are shown
     * more finely timed than this, and a search of every source stops at the first lyrics timed
     * this way.
     */
    val LYRICS_SYNC by lazy { enum("lyrics_sync", LyricsSync.WORD) }

    /**
     * Lyrics are fetched from the source every time they show, never read from the library. The
     * ones fetched are still saved there, replacing the source's. Off by default.
     */
    val LYRICS_ALWAYS_LIVE by lazy { boolean("lyrics_always_live", false) }

    /**
     * Pads the lyrics before their first line and after their last one by half the page, so the
     * first and the last line can come to the middle of it, and the line being sung stays in the
     * middle instead of a third down. Off by default; read by `LyricsPage`.
     */
    val LYRICS_CENTER_ENDS by lazy { boolean("lyrics_center_ends", false) }

    /**
     * Centers every line of the lyrics across the page instead of starting them at its edge. Off
     * by default; read by `LyricsPage`.
     */
    val LYRICS_CENTERED by lazy { boolean("lyrics_centered", false) }

    /** Size of the lyrics' text in percent of its normal size, `100` by default. */
    val LYRICS_TEXT_SIZE by lazy { int("lyrics_text_size", 100) }

    /**
     * How round songs' thumbnails are, in percent from square (`0`) to a circle (`100`); `33` by
     * default, the corners of a row's cover. Read by `ItemRow`.
     */
    val SONG_THUMBNAIL_ROUNDNESS by lazy { int("song_thumbnail_roundness", 33) }

    /**
     * How round albums' thumbnails are, in percent from square (`0`) to a circle (`100`); `22` by
     * default, the corners of an album's card. Read by `AlbumItem`.
     */
    val ALBUM_THUMBNAIL_ROUNDNESS by lazy { int("album_thumbnail_roundness", 22) }

    /** Whether the texts under an album's card are centered, off (left-aligned) by default. */
    val ALBUM_CENTERED_TEXTS by lazy { boolean("album_centered_texts", false) }

    /**
     * How round artists' thumbnails are, in percent from square (`0`) to a circle (`100`), a circle
     * by default. Read by `ArtistItem`.
     */
    val ARTIST_THUMBNAIL_ROUNDNESS by lazy { int("artist_thumbnail_roundness", 100) }

    /**
     * Whether an album's page gives its cover the roundness of [ALBUM_THUMBNAIL_ROUNDNESS], on by
     * default; off, it uses [ALBUM_DETAILS_ROUNDNESS]. Read by `AlbumDetail`.
     */
    val ALBUM_DETAILS_APPLY_ROUNDNESS by lazy { boolean("album_details_apply_roundness", true) }

    /** How round the cover on an album's page is while [ALBUM_DETAILS_APPLY_ROUNDNESS] is off. */
    val ALBUM_DETAILS_ROUNDNESS by lazy { int("album_details_roundness", 22) }

    /** Whether the texts under an artist's card are centered, on by default. */
    val ARTIST_CENTERED_TEXTS by lazy { boolean("artist_centered_texts", true) }

    /**
     * How round playlists' thumbnails are, in percent from square (`0`) to a circle (`100`); `33`
     * by default, the corners of a row's cover. Read by `PlaylistItem`.
     */
    val PLAYLIST_THUMBNAIL_ROUNDNESS by lazy { int("playlist_thumbnail_roundness", 33) }

    /**
     * Whether a playlist's page gives its cover the roundness of
     * [PLAYLIST_THUMBNAIL_ROUNDNESS], on by default; off, it uses [PLAYLIST_DETAILS_ROUNDNESS].
     * Read by `PlaylistDetail`.
     */
    val PLAYLIST_DETAILS_APPLY_ROUNDNESS by lazy {
        boolean("playlist_details_apply_roundness", true)
    }

    /**
     * How round the cover on a playlist's page is while [PLAYLIST_DETAILS_APPLY_ROUNDNESS] is off.
     */
    val PLAYLIST_DETAILS_ROUNDNESS by lazy { int("playlist_details_roundness", 33) }

    /**
     * Width in dp of the outline around the full player's title, artists, seek bar times and
     * stats for nerds, `0` (no outline) by default. Read by `NowPlayingInfo` and `StatsForNerds`.
     */
    val PLAYER_TEXT_OUTLINE_WIDTH by lazy { int("player_text_outline_width", 0) }

    /**
     * Whether the lyrics' texts get the outline of [PLAYER_TEXT_OUTLINE_WIDTH] too, on by
     * default. Read by `LyricsPage`.
     */
    val PLAYER_TEXT_OUTLINE_LYRICS by lazy { boolean("player_text_outline_lyrics", true) }

    /**
     * Whether the queue's texts get the outline of [PLAYER_TEXT_OUTLINE_WIDTH] too, on by
     * default. Read by `QueuePage`.
     */
    val PLAYER_TEXT_OUTLINE_QUEUE by lazy { boolean("player_text_outline_queue", true) }

    /**
     * How blurred the cover behind the full player is, in percent of its normal blur, `100` by
     * default, `0` (no blur) to `200`. Set from the dialog opened by holding the cover, read by
     * the full player.
     */
    val PLAYER_BLUR_STRENGTH by lazy { int("player_blur_strength", 100) }

    /**
     * How much the blurred cover behind the full player is darkened, in percent, `0` (not at all)
     * by default, up to `80`. Set from the dialog opened by holding the cover, read by the full
     * player.
     */
    val PLAYER_BLUR_BACKDROP by lazy { int("player_blur_backdrop", 20) }

    /**
     * Leaving the app while a song plays opens a small picture-in-picture window: the cover, or the
     * lyrics when the lyrics page is open and they are timed. Off by default; read by
     * `KreateActivity`, Android 11 (API 30) and up only.
     */
    val PICTURE_IN_PICTURE by lazy { boolean("picture_in_picture", false) }

    /**
     * Size of the lyrics' text in the picture-in-picture window in percent of its normal size,
     * `50` by default. Read by `PictureInPictureView`.
     */
    val PICTURE_IN_PICTURE_LYRICS_TEXT_SIZE by lazy {
        int(
            "picture_in_picture_lyrics_text_size",
            50
        )
    }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Song recognition">
    /**
     * Whether holding the Songs tab, or the Recognize song entry of its sheet, sends what the
     * microphone hears to Shazam to name the song. On by default. While it's off, the entry is
     * grayed out and a hold only says so. Read by `HomeSongsScreen` and `rememberListen`. The foss
     * build has no song recognition and turns it off in each profile (`NonFreeNetOff`).
     */
    val SHAZAM_ENABLED by lazy { boolean("shazam_enabled", true) }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Discord">
    /**
     * Whether the app shows on the user's Discord profile what they listen to and browse, once
     * they signed in (`Secrets.DISCORD_ACCESS_TOKEN`). On by default. Read by `DiscordPresence`. The
     * foss build has no Discord presence and turns it off in each profile (`NonFreeNetOff`).
     */
    val DISCORD_ENABLED by lazy { boolean("discord_enabled", true) }

    /**
     * Whether Discord shows the songs of YouTube Music while one plays, and its albums, artists,
     * playlists and searches while they are open. On by default. While it's off and such a song
     * plays, Discord shows nothing at all. Read by `DiscordPresence`.
     */
    val DISCORD_YOUTUBE by lazy { boolean("discord_youtube", true) }

    /**
     * Whether Discord shows the user's private YouTube Music playlists while their page is open,
     * with [DISCORD_YOUTUBE] on. Off by default: such a page shows nothing. Shown, a private
     * playlist never gets the button that opens it on YouTube Music. Read by `DiscordPresence`.
     */
    val DISCORD_PRIVATE_PLAYLISTS by lazy { boolean("discord_private_playlists", false) }

    /**
     * Like [DISCORD_YOUTUBE], for the OpenSubsonic server, whichever server it is: its songs and
     * searches only, its albums, artists and playlists never show (each would be a cover upload).
     */
    val DISCORD_OPEN_SUBSONIC by lazy { boolean("discord_open_subsonic", true) }

    /** Like [DISCORD_OPEN_SUBSONIC], for the Jellyfin server. */
    val DISCORD_JELLYFIN by lazy { boolean("discord_jellyfin", true) }

    /**
     * Like [DISCORD_YOUTUBE], for the music on the device: its songs and searches only, its
     * albums, artists and playlists never show (each would be a cover upload).
     */
    val DISCORD_LOCAL by lazy { boolean("discord_local", true) }

    /**
     * Longest edge, in pixels, of a cover the app uploads for Discord to show (those of the
     * OpenSubsonic server and of the device; YouTube's are shown from YouTube): 256 to 1536 in
     * steps of 256, 1024 by default, Discord's advice. A smaller cover is sent as it is. Read by
     * `CoverUploads`.
     */
    val DISCORD_COVER_SIZE by lazy { int("discord_cover_size", 1024) }

    /**
     * Largest file, in bytes, of a cover uploaded for Discord on Wi-Fi and other networks that
     * aren't metered: a stop of `DiscordCovers.sizes`, which follow [BINARY_SIZES], 512 KiB by
     * default. The cover is a JPEG made smaller until it fits. Read by `CoverUploads`.
     */
    val DISCORD_COVER_BYTES_WIFI by lazy { int("discord_cover_bytes_wifi", 524_288) }

    /** Like [DISCORD_COVER_BYTES_WIFI], on mobile data and other metered networks. */
    val DISCORD_COVER_BYTES_MOBILE by lazy { int("discord_cover_bytes_mobile", 524_288) }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="ListenBrainz">
    /**
     * Whether what the user listens to is sent to ListenBrainz, once they signed in
     * (`Secrets.LISTENBRAINZ_TOKEN`). Off by default. Read by `PreferencesScrobblerSettings`.
     */
    val LISTENBRAINZ_ENABLED by lazy { boolean("listenbrainz_enabled", false) }

    /** Whether songs of YouTube Music are sent to ListenBrainz. On by default. */
    val LISTENBRAINZ_YOUTUBE by lazy { boolean("listenbrainz_youtube", true) }

    /**
     * Whether songs of the OpenSubsonic server are sent to ListenBrainz. Off by default: a server
     * that sends them itself would have each listed twice.
     */
    val LISTENBRAINZ_OPEN_SUBSONIC by lazy { boolean("listenbrainz_open_subsonic", false) }

    /**
     * Whether songs of the Jellyfin server are sent to ListenBrainz. Off by default, like
     * [LISTENBRAINZ_OPEN_SUBSONIC]: a server that sends them itself would have each listed twice.
     */
    val LISTENBRAINZ_JELLYFIN by lazy { boolean("listenbrainz_jellyfin", false) }

    /** Whether the music on the device is sent to ListenBrainz. On by default. */
    val LISTENBRAINZ_LOCAL by lazy { boolean("listenbrainz_local", true) }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Last.fm">
    /**
     * Whether what the user listens to is scrobbled to Last.fm, once they signed in
     * (`Secrets.LASTFM_SESSION_KEY`). Off by default. Only the patreon build has Last.fm, the
     * others turn it off in each profile (`LastFmOff`).
     */
    val LASTFM_ENABLED by lazy { boolean("lastfm_enabled", false) }

    /** Whether songs of YouTube Music are scrobbled to Last.fm. On by default. */
    val LASTFM_YOUTUBE by lazy { boolean("lastfm_youtube", true) }

    /** Like [LISTENBRAINZ_OPEN_SUBSONIC], for Last.fm. Off by default. */
    val LASTFM_OPEN_SUBSONIC by lazy { boolean("lastfm_open_subsonic", false) }

    /** Like [LISTENBRAINZ_JELLYFIN], for Last.fm. Off by default. */
    val LASTFM_JELLYFIN by lazy { boolean("lastfm_jellyfin", false) }

    /** Whether the music on the device is scrobbled to Last.fm. On by default. */
    val LASTFM_LOCAL by lazy { boolean("lastfm_local", true) }
    //</editor-fold>

    /**
     * Suspends until the active profile's settings, and [GlobalPreferences], are loaded for the first
     * time.
     */
    suspend fun awaitLoaded() {
        engine.awaitLoaded()
        GlobalPreferences.awaitLoaded()
    }

    /**
     * Suspends until the settings of [profileId] are loaded, like after switching to it.
     */
    suspend fun awaitProfile(profileId: String) = engine.awaitProfile(profileId)

    /**
     * Takes every setting of the active profile back to its default, except the accepted
     * [TOS_CHECKSUM]. [GlobalPreferences] and [Secrets] stay as they are, see
     * [Secrets.clearAll]. Files a setting points at (fonts) are the caller's to delete.
     *
     * @return `false` when it couldn't be saved, which is reported and changes nothing
     */
    suspend fun reset(): Boolean = engine.reset(setOf(TOS_CHECKSUM.name))

    /**
     * Saves pending changes now, those of [GlobalPreferences] too, call it when the app is about to
     * close.
     */
    suspend fun flush() {
        engine.flush()
        GlobalPreferences.flush()
    }

    private fun int(name: String, default: Int) =
        Preference(name, default, codec<Int, Int>({ it }, { it }), engine)

    private fun string(name: String, default: String) =
        Preference(name, default, codec<String, String>({ it }, { it }), engine)

    private fun boolean(name: String, default: Boolean) =
        Preference(name, default, codec<Boolean, Boolean>({ it }, { it }), engine)

    private fun long(name: String, default: Long) =
        Preference(name, default, codec<Long, Long>({ it }, { it }), engine)

    private fun float(name: String, default: Float) =
        Preference(name, default, codec<Float, Float>({ it }, { it }), engine)

    private fun double(name: String, default: Double) =
        Preference(name, default, codec<Double, Double>({ it }, { it }), engine)

    private fun stringSet(name: String, default: Set<String>) =
        Preference(
            name,
            default,
            codec<Set<String>, Set<*>>({ it }, { it.filterIsInstance<String>().toSet() }),
            engine,
        )

    // Stored as one text, the values mustn't hold a comma
    private fun stringList(name: String, default: List<String>) =
        Preference(
            name,
            default,
            codec<List<String>, String>({ it.joinToString(",") }) { stored ->
                stored.split(',').filter { it.isNotEmpty() }
            },
            engine,
        )

    private inline fun <reified E : Enum<E>> enum(name: String, default: E) =
        Preference(name, default, enumCodec<E>(), engine)

    // Stored by name as one text, in order; names that no longer exist are dropped
    private inline fun <reified E : Enum<E>> enumList(name: String, default: List<E>) =
        Preference(
            name,
            default,
            codec<List<E>, String>({ it.joinToString(",") { value -> value.name } }) { stored ->
                stored.split(',')
                    .mapNotNull { part -> enumValues<E>().firstOrNull { it.name == part } }
            },
            engine,
        )
}
