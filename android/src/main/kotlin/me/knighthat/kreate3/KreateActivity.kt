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

package me.knighthat.kreate3

import android.app.PictureInPictureParams
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import me.knighthat.kreate3.constant.AutoUpdateMode
import me.knighthat.kreate3.constant.OpenSubsonicAuth
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.playback.OpenedFiles
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.playback.PlaybackService
import me.knighthat.kreate3.preferences.GlobalPreferences
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.Providers
import me.knighthat.kreate3.provider.youtube.YouTubeLink
import me.knighthat.kreate3.provider.youtube.YouTubeLinks
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.source.local.LocalMusicScheduler
import me.knighthat.kreate3.ui.component.hasMiniPlayer
import me.knighthat.kreate3.ui.component.toLiveMediaItem
import me.knighthat.kreate3.ui.navigation.AppGate
import me.knighthat.kreate3.ui.navigation.Route
import me.knighthat.kreate3.ui.navigation.YouTubeAlbum
import me.knighthat.kreate3.ui.navigation.YouTubeArtist
import me.knighthat.kreate3.ui.navigation.YouTubePlaylist
import me.knighthat.kreate3.ui.screen.KreateApp
import me.knighthat.kreate3.ui.screen.SetupWizardScreen
import me.knighthat.kreate3.ui.screen.player.PictureInPicture
import me.knighthat.kreate3.ui.screen.setupCompletedFile
import me.knighthat.kreate3.utils.IS_ANDROID_11_AND_UP
import me.knighthat.kreate3.utils.IS_ANDROID_12_AND_UP
import me.knighthat.kreate3.utils.hasAudioPermission
import okio.FileSystem
import org.koin.android.ext.android.get
import org.koin.android.ext.android.getKoin
import org.koin.android.ext.android.inject

class KreateActivity : ComponentActivity() {

    companion object {
        /** Opens the full player, the media notification's tap sends it. */
        const val OPEN_PLAYER_ACTION = "me.knighthat.kreate3.OPEN_PLAYER_ACTION"

        private const val TAG = "KreateActivity"

        /** Addresses of an audio file other apps open with the app, see [OpenedFiles]. */
        private val FILE_SCHEMES =
            setOf(ContentResolver.SCHEME_CONTENT, ContentResolver.SCHEME_FILE)

        /** Addresses of a web link, see [YouTubeLinks]. */
        private val LINK_SCHEMES = setOf("http", "https")

        const val SETUP_WIZARD_DONE_ACTION = "me.knighthat.kreate3.SETUP_WIZARD_DONE_ACTION"

        // Add this to launch option '-a me.knighthat.kreate3.SETUP_WIZARD_SKIP_ACTION'
        const val SETUP_WIZARD_SKIP_ACTION = "me.knighthat.kreate3.SETUP_WIZARD_SKIP_ACTION"

        //<editor-fold defaultstate="collapsed" desc="Setup Wizard extra fields">
        // The app was allowed to install its updates during setup
        const val SETUP_WIZARD_AUTO_UPDATE = "me.knighthat.kreate3.SETUP_WIZARD_AUTO_UPDATE"
        const val SETUP_WIZARD_TOS_CHECKSUM = "me.knighthat.kreate3.SETUP_WIZARD_TOS_CHECKSUM"

        // Signed in during setup: the session is already kept, what is left is turning the source on
        const val SETUP_WIZARD_YOUTUBE_SIGNED_IN =
            "me.knighthat.kreate3.SETUP_WIZARD_YOUTUBE_SIGNED_IN"
        const val SETUP_WIZARD_OPEN_SUBSONIC_URL =
            "me.knighthat.kreate3.SETUP_WIZARD_OPEN_SUBSONIC_URL"
        const val SETUP_WIZARD_OPEN_SUBSONIC_AUTH =
            "me.knighthat.kreate3.SETUP_WIZARD_OPEN_SUBSONIC_AUTH"
        const val SETUP_WIZARD_JELLYFIN_URL = "me.knighthat.kreate3.SETUP_WIZARD_JELLYFIN_URL"

        // The self-signed certificate accepted for the OpenSubsonic server
        const val SETUP_WIZARD_OPEN_SUBSONIC_CERTIFICATE_HOST =
            "me.knighthat.kreate3.SETUP_WIZARD_OPEN_SUBSONIC_CERTIFICATE_HOST"
        const val SETUP_WIZARD_OPEN_SUBSONIC_CERTIFICATE_SHA256 =
            "me.knighthat.kreate3.SETUP_WIZARD_OPEN_SUBSONIC_CERTIFICATE_SHA256"

        // Stream quality, the YouTube pair belongs to the signed in settings when signed in
        const val SETUP_WIZARD_YOUTUBE_QUALITY_WIFI =
            "me.knighthat.kreate3.SETUP_WIZARD_YOUTUBE_QUALITY_WIFI"
        const val SETUP_WIZARD_YOUTUBE_QUALITY_MOBILE =
            "me.knighthat.kreate3.SETUP_WIZARD_YOUTUBE_QUALITY_MOBILE"
        const val SETUP_WIZARD_OPEN_SUBSONIC_QUALITY_WIFI =
            "me.knighthat.kreate3.SETUP_WIZARD_OPEN_SUBSONIC_QUALITY_WIFI"
        const val SETUP_WIZARD_OPEN_SUBSONIC_QUALITY_MOBILE =
            "me.knighthat.kreate3.SETUP_WIZARD_OPEN_SUBSONIC_QUALITY_MOBILE"
        //</editor-fold>
    }

    private var isSetup = false
    private var isReady = false

    // The window opens when the app is left: set by watchPictureInPicture, Android 11 and up
    private var pictureInPictureParams: PictureInPictureParams? = null
    private var pictureInPictureReceiver: PictureInPictureReceiver? = null

    private val scope: CoroutineScope by inject()

    // Pending until the player is open: a request taken while stopped can be cut off when
    // onStart sets the content again, so it stays to be taken by the new content
    private val openPlayer = MutableStateFlow(false)

    // A screen a link asks for, kept like openPlayer until the content opened it
    private val openRoute = MutableStateFlow<Route?>(null)

    // Read again on every resume: a grant from a prompt or the system settings lands there
    private val audioGranted = MutableStateFlow(false)

    // In the language picked in the app, see AppLanguage
    override fun attachBaseContext(newBase: Context) =
        super.attachBaseContext(AppLanguage.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        // Must be called before super.onCreate, it swaps the splash theme for the app theme
        installSplashScreen().setKeepOnScreenCondition { !isReady }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Requires context, must run after `super.onCreate(savedInstanceState)`
        isSetup = FileSystem.SYSTEM.exists(setupCompletedFile())
        audioGranted.value = hasAudioPermission()
        // Don't run subsequent tasks if not yet setup
        if (!isSetup) {
            //<editor-fold defaultstate="collapsed" desc="Skip wizard">
            if (savedInstanceState == null && intent.action == SETUP_WIZARD_SKIP_ACTION) {
                FileSystem.SYSTEM.write(setupCompletedFile()) {}
                (applicationContext as KreateApplication).restart()
            }
            //</editor-fold>

            isReady = true
            return
        }

        // A recreated activity (rotation) keeps the player where it was instead
        if (savedInstanceState == null && intent.action == OPEN_PLAYER_ACTION)
            openPlayer.value = true
        // Played once, not again when the activity is recreated
        if (savedInstanceState == null) {
            playVoiceRequest(intent)
            playOpenedFile(intent)
            openYouTubeLink(intent)
        }

        // Made before a screen asks for them, off the main thread: their HTTP clients take long
        // to set up. A screen asking meanwhile waits for these instead of making its own.
        lifecycleScope.launch(Dispatchers.Default) { get<Providers>() }

        if (IS_ANDROID_11_AND_UP) watchPictureInPicture()

        lifecycleScope.launch {
            Preferences.awaitLoaded()
            //<editor-fold defaultstate="collapsed" desc="Load values from wizard if available">
            if (savedInstanceState == null && intent.action == SETUP_WIZARD_DONE_ACTION) {
                val tosChecksum = intent.getStringExtra(SETUP_WIZARD_TOS_CHECKSUM)
                // Each one alone, a restored backup brings its own settings
                if (!tosChecksum.isNullOrBlank())
                    Preferences.TOS_CHECKSUM.update(tosChecksum)
                if (intent.getBooleanExtra(SETUP_WIZARD_AUTO_UPDATE, false))
                    GlobalPreferences.AUTO_UPDATE_MODE.update(AutoUpdateMode.AUTOMATIC)

                // The credentials were kept while the wizard was open, a restore leaves them, but
                // it replaced every preference: the address and the switches are set here
                val youTubeSignedIn = intent.getBooleanExtra(SETUP_WIZARD_YOUTUBE_SIGNED_IN, false)
                if (youTubeSignedIn) Preferences.YOUTUBE_ACCOUNT_ENABLED.update(true)
                val openSubsonicUrl = intent.getStringExtra(SETUP_WIZARD_OPEN_SUBSONIC_URL)
                if (!openSubsonicUrl.isNullOrBlank()) {
                    Preferences.OPEN_SUBSONIC_URL.update(openSubsonicUrl)
                    OpenSubsonicAuth.entries.firstOrNull {
                        it.name == intent.getStringExtra(SETUP_WIZARD_OPEN_SUBSONIC_AUTH)
                    }?.let { Preferences.OPEN_SUBSONIC_AUTH.update(it) }
                    // A self-signed certificate accepted in the wizard
                    val host =
                        intent.getStringExtra(SETUP_WIZARD_OPEN_SUBSONIC_CERTIFICATE_HOST)
                    val fingerprint =
                        intent.getStringExtra(SETUP_WIZARD_OPEN_SUBSONIC_CERTIFICATE_SHA256)
                    if (!host.isNullOrBlank() && !fingerprint.isNullOrBlank()) {
                        Preferences.OPEN_SUBSONIC_CERTIFICATE_HOST.update(host)
                        Preferences.OPEN_SUBSONIC_CERTIFICATE_SHA256.update(fingerprint)
                        Preferences.OPEN_SUBSONIC_ALLOW_SELF_SIGNED.update(true)
                    }
                    Preferences.OPEN_SUBSONIC_ENABLED.update(true)
                }

                val jellyfinUrl = intent.getStringExtra(SETUP_WIZARD_JELLYFIN_URL)
                if (!jellyfinUrl.isNullOrBlank()) {
                    Preferences.JELLYFIN_URL.update(jellyfinUrl)
                    Preferences.JELLYFIN_ENABLED.update(true)
                }

                fun quality(key: String) = StreamQuality.entries.firstOrNull {
                    it.name == intent.getStringExtra(key)
                }
                quality(SETUP_WIZARD_YOUTUBE_QUALITY_WIFI)?.let {
                    val preference =
                        if (youTubeSignedIn)
                            Preferences.YOUTUBE_QUALITY_WIFI_PREMIUM
                        else
                            Preferences.YOUTUBE_QUALITY_WIFI
                    preference.update(it)
                }
                quality(SETUP_WIZARD_YOUTUBE_QUALITY_MOBILE)?.let {
                    val preference =
                        if (youTubeSignedIn)
                            Preferences.YOUTUBE_QUALITY_MOBILE_PREMIUM
                        else
                            Preferences.YOUTUBE_QUALITY_MOBILE
                    preference.update(it)
                }
                quality(SETUP_WIZARD_OPEN_SUBSONIC_QUALITY_WIFI)
                    ?.let { Preferences.OPEN_SUBSONIC_QUALITY_WIFI.update(it) }
                quality(SETUP_WIZARD_OPEN_SUBSONIC_QUALITY_MOBILE)
                    ?.let { Preferences.OPEN_SUBSONIC_QUALITY_MOBILE.update(it) }
            }
            //</editor-fold>
            isReady = true

            //<editor-fold defaultstate="collapsed" desc="Scan local media">
            // A recreated activity (rotation) must not scan again, only the schedule needs to follow it
            var scanFirst = savedInstanceState == null
            // Keep the scan schedule in step with the permission, the switch and the interval,
            // `null` while any is off: without the permission there is nothing to scan
            combine(
                audioGranted,
                Preferences.LOCAL_SCAN.state,
                Preferences.LOCAL_SCAN_INTERVAL.state
            ) { granted, on, interval ->
                interval.takeIf { granted && on }
            }.distinctUntilChanged().collect { interval ->
                if (interval == null) {
                    // Turned on or granted later, it scans at once like at start-up
                    scanFirst = true
                    LocalMusicScheduler.cancelScans(this@KreateActivity)
                } else {
                    if (scanFirst) LocalMusicScheduler.scanNow(this@KreateActivity)
                    scanFirst = false
                    LocalMusicScheduler.schedule(this@KreateActivity, interval)
                }
            }
            //</editor-fold>
        }
    }

    override fun onStart() {
        super.onStart()

        if (isSetup && IS_ANDROID_11_AND_UP) {
            // The window may have been closed while the app was stopped
            get<PictureInPicture>().isActive = isInPictureInPictureMode
            val receiver = PictureInPictureReceiver(get())
            ContextCompat.registerReceiver(
                this,
                receiver,
                pictureInPictureFilter(),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            pictureInPictureReceiver = receiver
        }

        setContent {
            // The patreon build's sign in, see AppGate; other builds have none
            val gate = remember { getKoin().getOrNull<AppGate>() }
            val content: @Composable () -> Unit = {
                if (isSetup) {
                    val playerRequested by openPlayer.collectAsStateWithLifecycle()
                    val routeRequested by openRoute.collectAsStateWithLifecycle()
                    KreateApp(
                        openPlayer = playerRequested,
                        onPlayerOpened = { openPlayer.value = false },
                        openRoute = routeRequested,
                        onRouteOpened = { openRoute.value = null },
                    )
                } else {
                    SetupWizardScreen()
                }
            }
            if (gate == null)
                content()
            else
                gate.Gate(content)
        }
    }

    override fun onResume() {
        super.onResume()
        audioGranted.value = hasAudioPermission()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == OPEN_PLAYER_ACTION) openPlayer.value = true
        if (isSetup) {
            playVoiceRequest(intent)
            playOpenedFile(intent)
            openYouTubeLink(intent)
        }
    }

    /**
     * Hands a voice request of the Assistant ("play … on Kreate") to [PlaybackService], which
     * finds what to play.
     */
    private fun playVoiceRequest(intent: Intent) {
        if (intent.action != MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) return
        startService(
            Intent(this, PlaybackService::class.java)
                .setAction(PlaybackService.VOICE_SEARCH_ACTION)
                .putExtras(intent.extras ?: Bundle.EMPTY)
        )
    }

    /**
     * Plays an audio file another app opened with this one ("Open with"), see [OpenedFiles], and
     * opens the player on it. It replaces the queue, like any file manager's player would.
     */
    private fun playOpenedFile(intent: Intent) {
        if (intent.action != Intent.ACTION_VIEW) return
        val uri = intent.data?.takeIf { it.scheme in FILE_SCHEMES } ?: return
        lifecycleScope.launch {
            val item = get<OpenedFiles>().item(uri)
            if (item == null) {
                postMessage(R.string.error_open_file)
                return@launch
            }
            get<PlaybackController>().play(listOf(item))
            openPlayer.value = true
        }
    }

    /**
     * Opens a YouTube Music link another app opened or shared with this one, see
     * [YouTubeLinks.parse]: a song plays at once, like a song tapped in the app, an album, an
     * artist or a playlist opens its screen. Shared text without such a link says so.
     */
    private fun openYouTubeLink(intent: Intent) {
        val link = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data?.takeIf { it.scheme in LINK_SCHEMES } ?: return
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
            else -> return
        }.toString().let(YouTubeLinks::find)

        when (link) {
            null -> postMessage(R.string.error_open_link)
            is YouTubeLink.Album -> openRoute.value = YouTubeAlbum(link.albumId)
            is YouTubeLink.Artist -> openRoute.value = YouTubeArtist(link.artistId)
            is YouTubeLink.Playlist -> openRoute.value = YouTubePlaylist(link.playlistId)
            is YouTubeLink.AlbumPlaylist -> lifecycleScope.launch {
                val albumId = try {
                    get<YouTubeProvider>().albumOfPlaylist(link.playlistId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w(e, TAG) { "Couldn't find the album of $link" }
                    null
                }
                if (albumId == null) {
                    postMessage(R.string.error_open_link)
                    return@launch
                }
                openRoute.value = YouTubeAlbum(albumId)
            }
            is YouTubeLink.Song -> lifecycleScope.launch {
                val song = try {
                    get<YouTubeProvider>().songDetails(link.songId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w(e, TAG) { "Couldn't find the song of $link" }
                    null
                }
                if (song == null) {
                    postMessage(R.string.error_open_link)
                    return@launch
                }
                get<PlaybackController>().play(listOf(song.toLiveMediaItem()))
                openPlayer.value = true
            }
        }
    }

    /** Shows [text] once a screen shows messages, for what an intent asked at startup. */
    private fun postMessage(@StringRes text: Int) = lifecycleScope.launch {
        val notifier = get<Notifier>()
        notifier.awaitScreen()
        notifier.post(getString(text))
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Android 12 and up opens it by itself, see pictureInPictureParams
        if (IS_ANDROID_11_AND_UP && !IS_ANDROID_12_AND_UP)
            pictureInPictureParams?.let { enterPictureInPictureMode(it) }
    }

    /**
     * Keeps the picture-in-picture window ready while the app is shown: it opens on leaving only
     * with the setting on and a song playing, shaped for what the player shows.
     */
    @RequiresApi(Build.VERSION_CODES.R)
    private fun watchPictureInPicture() {
        val pip = get<PictureInPicture>()
        val controller = get<PlaybackController>()
        addOnPictureInPictureModeChangedListener { pip.isActive = it.isInPictureInPictureMode }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                val playing = controller.state
                    .map { it.isPlaying to it.hasMiniPlayer }
                    .distinctUntilChanged()
                val lyricsPage = snapshotFlow { pip.onLyricsPage }
                combine(
                    Preferences.PICTURE_IN_PICTURE.state,
                    playing,
                    lyricsPage
                ) { on, state, lyrics ->
                    val [isPlaying, hasMiniPlayer] = state
                    val ready = on && isPlaying && hasMiniPlayer
                    pictureInPictureParams(isPlaying, lyrics, autoEnter = ready)
                        .also { pictureInPictureParams = it.takeIf { ready } }
                }.collect { setPictureInPictureParams(it) }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        pictureInPictureReceiver?.let(::unregisterReceiver)
        pictureInPictureReceiver = null
        // The process may be killed after this point, and the activity scope is already
        // cancelled by onDestroy, so save on the global scope.
        scope.launch { Preferences.flush() }
    }
}
