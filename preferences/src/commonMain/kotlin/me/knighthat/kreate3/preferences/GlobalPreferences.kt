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

import me.knighthat.kreate3.constant.AutoUpdateMode
import me.knighthat.kreate3.constant.LogLevel
import me.knighthat.kreate3.constant.UpdateChannel
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Settings of the whole app, shared by every profile: what they control is shared too, like the
 * caches and the downloads. Only the default profile changes them, the settings screens show them
 * read-only to the others; nothing here stops a write.
 *
 * They are in `global.preferences_pb` with the profile list, which [ProfileManager] serves.
 * Loaded and saved with [Preferences.awaitLoaded] and [Preferences.flush]. Its failures come
 * through [Preferences.failures] as [PreferenceFailure.Store.GLOBAL].
 *
 * Keys are stored on disk, never rename one without a step in [GLOBAL_STEPS]; the names
 * [ProfileManager] uses are taken.
 */
object GlobalPreferences : KoinComponent {

    private val engine: PreferenceEngine by inject(GLOBAL_ENGINE)

    //<editor-fold defaultstate="collapsed" desc="Playback">
    /**
     * Largest size, in bytes, the cache of streamed songs may grow to. The default is 1 GiB.
     * `0` turns the cache off: songs are streamed every time and what it kept is deleted when the
     * app starts. [Long.MAX_VALUE] has no limit. Downloads don't count, see
     * [MEDIA3_DOWNLOAD_SIZE].
     *
     * The size is fixed when the player starts, so a new value applies from the next launch.
     * A smaller value drops the songs read least recently once the next song is cached.
     */
    val MEDIA3_CACHE_SIZE by lazy { long("song_cache", 1024L * 1024 * 1024) }

    /**
     * Largest size, in bytes, the downloaded songs of every profile may take together. The default
     * is 4 GiB. It is separate from [MEDIA3_CACHE_SIZE], downloads are never dropped to make room:
     * once they take this much, new downloads are refused. `0` refuses every new download,
     * [Long.MAX_VALUE] has no limit. Read when a download starts.
     */
    val MEDIA3_DOWNLOAD_SIZE by lazy { long("song_downloads", 4L * 1024 * 1024 * 1024) }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Coil3">
    /**
     * Largest size, in bytes, the image disk cache may grow to. The default is 128 MiB.
     * `0` turns it off (its files are deleted when the app starts), [Long.MAX_VALUE] has no limit.
     *
     * The size is fixed when the image loader is built, so a new value applies from the next
     * launch. A smaller value does not shrink the files already stored, the cache trims
     * itself as new images are written.
     */
    val IMAGE_DISK_CACHE by lazy { long("image_disk_cache", 128L * 1024 * 1024) }

    /**
     * Share of the app's memory class that decoded images in the memory cache may use,
     * from `0.0` to `1.0`. The default is `0.15` (15%).
     *
     * Applies from the next launch, like [IMAGE_DISK_CACHE].
     */
    val IMAGE_MEMORY_CACHE_PERCENT by lazy { double("image_memory_cache_percent", .15) }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Logging">
    /**
     * The least important message written to the log files and to Logcat. The default is
     * [LogLevel.WARNING]. Applies at once. Crash logs are written whatever this is.
     */
    val LOG_LEVEL by lazy { enum("log_level", LogLevel.WARNING) }

    /**
     * Size, in bytes, the log file grows to before it is rolled over: renamed to an older file
     * and a new one started. The default is 1 MiB. Read when a message is written.
     */
    val LOG_ROLLOVER_SIZE by lazy { long("log_rollover_size", 1024L * 1024) }

    /**
     * How many rolled over log files are kept besides the one being written, the oldest is
     * deleted first. The default is 5. Read when the log rolls over.
     */
    val LOG_KEEP by lazy { int("log_keep", 5) }

    /**
     * Days a crash log is kept, older ones are deleted when the app starts. The default is 30.
     */
    val CRASH_LOG_RETENTION_DAYS by lazy { int("crash_log_retention_days", 30) }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Cloud backup">
    /**
     * Whether the device's backups go to the cloud through the Patreon account signed in
     * (`Secrets.PATREON_TOKEN`), in the patreon build only. The default is `true`, so signing in
     * is enough. The Patreon page shows and changes it; while it's off the weekly cloud backup
     * (`CloudBackups`) skips and the Remote tab of the Backup page is grayed out.
     */
    val CLOUD_BACKUP by lazy { boolean("cloud_backup", true) }
    //</editor-fold>

    //<editor-fold defaultstate="collapsed" desc="Updates">
    /**
     * What the app does about a new release when it comes on screen, once a day at most, in the
     * builds that update themselves (github and patreon, `ApkUpdater` reads it). The default is
     * [AutoUpdateMode.OFF].
     * [AutoUpdateMode.AUTOMATIC] is only set once the app may install apps: picked in the settings,
     * or by the setup wizard when its permission was granted there.
     */
    val AUTO_UPDATE_MODE by lazy { enum("auto_update_mode", AutoUpdateMode.OFF) }

    /**
     * Which releases the patreon build is offered, the only one whose releases have channels
     * (`PatreonUpdater` reads it at each check). `null` until the user picks one, which stands for
     * the installed version's: a beta gets betas until a stable release replaces it.
     */
    val UPDATE_CHANNEL by lazy { optionalEnum<UpdateChannel>("update_channel") }
    //</editor-fold>

    internal val isLoaded: Boolean get() = engine.isLoaded

    internal suspend fun awaitLoaded() = engine.awaitLoaded()

    internal suspend fun flush() = engine.flush()

    private fun boolean(name: String, default: Boolean) =
        Preference(name, default, codec<Boolean, Boolean>({ it }, { it }), engine)

    private fun int(name: String, default: Int) =
        Preference(name, default, codec<Int, Int>({ it }, { it }), engine)

    private inline fun <reified E : Enum<E>> enum(name: String, default: E) =
        Preference(name, default, enumCodec<E>(), engine)

    /** An enum with no value of its own until one is picked, every pick is stored. */
    private inline fun <reified E : Enum<E>> optionalEnum(name: String): Preference<E?> {
        val codec = enumCodec<E>()
        return Preference(
            name,
            null,
            Codec({ codec.encode(checkNotNull(it)) }, codec.decode),
            engine
        )
    }

    private fun long(name: String, default: Long) =
        Preference(name, default, codec<Long, Long>({ it }, { it }), engine)

    private fun double(name: String, default: Double) =
        Preference(name, default, codec<Double, Double>({ it }, { it }), engine)
}
