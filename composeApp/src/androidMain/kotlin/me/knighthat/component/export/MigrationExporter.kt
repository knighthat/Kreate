package me.knighthat.component.export

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import app.kreate.android.service.DownloadHelper
import co.touchlab.kermit.Logger
import it.fast4x.rimusic.Database
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * `manifest.json` of the archive. The new Kreate reads it to bring every profile in.
 *
 * @param source always [MigrationExporter.SOURCE], tells it from other zip files
 * @param appVersion version of this app, for people to read
 */
@Serializable
private data class Manifest(
    val format: Int,
    val source: String,
    val appVersion: String?,
    val profiles: List<ManifestProfile>,
)

/**
 * @param name name of the profile, `default` for the one that is always there
 * @param database path of its database in the archive
 * @param default whether this is the `default` profile
 * @param schema schema version of the database
 */
@Serializable
private data class ManifestProfile(
    val name: String,
    val database: String,
    val default: Boolean,
    val schema: Int,
)

private class ProfileDatabase(val name: String, val file: File)

private class Snapshot(val name: String, val file: File, val schema: Int)

/**
 * Writes everything the new Kreate needs to take over from this app into one zip file:
 *
 * ```
 * manifest.json              the profiles, and where their databases are
 * profiles/<number>/data.db  the database of each profile
 * downloaded.json            YouTube Music ids of the songs that are fully downloaded
 * ```
 *
 * Preferences, caches and sign-ins are not included. Songs from the device are, they are
 * ignored by the new app, which finds them again.
 *
 * The databases in the archive are copies with known bad data cleaned out, the ones this app
 * uses are never changed.
 */
@UnstableApi
class MigrationExporter( private val context: Context, private val downloads: DownloadHelper ) {

    companion object {

        const val SOURCE = "kreate-legacy"
        const val MIME_TYPE = "application/zip"

        private const val TAG = "MigrationExporter"
        private const val FORMAT = 1
        private const val DEFAULT_PROFILE = "default"
        private const val PROFILE_FILE_NAME = "Profiles_names.txt"
        private const val WORK_DIRECTORY = "migration"
        /** First schema version with the table and column names the cleanup uses */
        private const val CLEANABLE_SCHEMA = 32

        /**
         * Removes album artists that only repeat the title of the album, unless a song of the
         * album credits an artist of that name, as on a self-titled album.
         */
        private const val CLEAR_TITLE_AS_ARTISTS = """
            UPDATE albums SET artists = NULL
            WHERE artists = title
            AND NOT EXISTS (
                SELECT 1 FROM song_album_map AS m
                JOIN songs AS s ON s.id = m.song_id
                WHERE m.album_id = albums.id
                AND (
                    s.artists = albums.title COLLATE NOCASE
                    OR EXISTS (
                        SELECT 1 FROM song_artist_map AS c
                        JOIN artists AS a ON a.id = c.artist_id
                        WHERE c.song_id = s.id AND a.name = albums.title COLLATE NOCASE
                    )
                )
            )
        """

        /**
         * Matches the later row of a play that was recorded twice: same song and time spent, a
         * few milliseconds apart (rarely a few seconds).
         */
        private const val IS_REPEATED_PLAY = """
            EXISTS (
                SELECT 1 FROM playback_history AS e
                WHERE e.song_id = playback_history.song_id
                AND e.time_spent = playback_history.time_spent
                AND e.created_at BETWEEN playback_history.created_at - 5000 AND playback_history.created_at
                AND (e.created_at < playback_history.created_at OR e.id < playback_history.id)
            )
        """

        /**
         * Takes the time of repeated plays off the total of each song, it was counted twice too.
         * No more than half is taken, which is all that doubling can add, as a total that was
         * reset since then no longer holds the older plays. Needs the repeated rows, so it runs
         * before they are deleted.
         */
        private const val SUBTRACT_REPEATED_PLAY_TIME = """
            UPDATE songs SET total_playtime = MAX(
                total_playtime - IFNULL((
                    SELECT SUM(time_spent) FROM playback_history
                    WHERE playback_history.song_id = songs.id AND $IS_REPEATED_PLAY
                ), 0),
                total_playtime / 2
            )
            WHERE total_playtime > 0
        """

        private const val DELETE_REPEATED_PLAYS =
            "DELETE FROM playback_history WHERE $IS_REPEATED_PLAY"

        private val JSON = Json { encodeDefaults = true }
    }

    /**
     * Writes the zip file to [output] and closes it.
     */
    suspend fun export( output: OutputStream ) = withContext( Dispatchers.IO ) {
        Logger.i( tag = TAG ) { "Exporting data for migration" }

        // Changes of the database in use may still sit in its log file
        Database.checkpoint()

        val workDirectory = context.cacheDir.resolve( WORK_DIRECTORY )
        try {
            workDirectory.deleteRecursively()
            if( !workDirectory.mkdirs() ) throw IOException( "Can't create $workDirectory" )

            val snapshots = profileDatabases().mapIndexed { index, database ->
                snapshotOf( database, workDirectory.resolve( "$index.db" ) )
            }
            write( output, snapshots )
            Logger.i( tag = TAG ) { "Exported ${snapshots.size} profile(s)" }
        } finally {
            workDirectory.deleteRecursively()
        }
    }

    private fun write( output: OutputStream, snapshots: List<Snapshot> ) {
        val manifest = Manifest(
            format = FORMAT,
            source = SOURCE,
            appVersion = runCatching {
                context.packageManager.getPackageInfo( context.packageName, 0 ).versionName
            }.getOrNull(),
            profiles = snapshots.mapIndexed { index, snapshot ->
                ManifestProfile(
                    name = snapshot.name,
                    database = databasePath( index ),
                    default = snapshot.name == DEFAULT_PROFILE,
                    schema = snapshot.schema,
                )
            }
        )

        ZipOutputStream( output.buffered() ).use { zip ->
            // First, so it is found without reading the databases
            zip.putText( "manifest.json", JSON.encodeToString( manifest ) )

            snapshots.forEachIndexed { index, snapshot ->
                zip.putNextEntry( ZipEntry( databasePath( index ) ) )
                snapshot.file.inputStream().use { it.copyTo( zip ) }
                zip.closeEntry()
            }

            zip.putText( "downloaded.json", JSON.encodeToString( downloadedIds() ) )
        }
    }

    private fun databasePath( index: Int ) = "profiles/$index/data.db"

    /**
     * Songs that are fully downloaded. Downloads are shared between profiles here, so the list
     * has no owner. Songs from the device can't be downloaded.
     */
    private fun downloadedIds(): List<String> =
        downloads.downloads.value
                 .filterValues { it.state == Download.STATE_COMPLETED }
                 .keys
                 .sorted()

    /**
     * Every profile that has a database file, `default` first.
     */
    private fun profileDatabases(): List<ProfileDatabase> {
        val names = context.filesDir
                           .resolve( PROFILE_FILE_NAME )
                           .takeIf( File::isFile )
                           ?.readLines()
                           .orEmpty()
                           .map( String::trim )
                           .filter { it.isNotEmpty() && it != DEFAULT_PROFILE }
                           .distinct()

        return (listOf( DEFAULT_PROFILE ) + names).mapNotNull { name ->
            // Same names the app opens its databases with
            val fileName = if( name == DEFAULT_PROFILE ) "data.db" else "data_$name.db"
            context.getDatabasePath( fileName )
                   .takeIf( File::isFile )
                   ?.let { ProfileDatabase( name, it ) }
        }
    }

    /**
     * Copies the database to [target] and cleans the copy. Everything ends up in that one file.
     */
    private fun snapshotOf( source: ProfileDatabase, target: File ): Snapshot {
        source.file.copyTo( target )
        // Changes that are not in the database file yet
        val log = File( "${source.file.path}-wal" )
        if( log.isFile ) log.copyTo( File( "${target.path}-wal" ) )

        val schema = SQLiteDatabase.openDatabase(
            target.path,
            null,
            // Without the flag, Android adds a table of its own
            SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        ).use { database ->
            if( database.version >= CLEANABLE_SCHEMA )
                clean( database )
            else
                Logger.w( tag = TAG ) { "Schema ${database.version} is too old to be cleaned" }

            database.rawQuery( "PRAGMA wal_checkpoint(TRUNCATE)", null ).use { it.moveToFirst() }
            database.version
        }

        return Snapshot( source.name, target, schema )
    }

    private fun clean( database: SQLiteDatabase ) {
        database.beginTransaction()
        try {
            database.execSQL( CLEAR_TITLE_AS_ARTISTS )
            // The order matters
            database.execSQL( SUBTRACT_REPEATED_PLAY_TIME )
            database.execSQL( DELETE_REPEATED_PLAYS )
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }

    private fun ZipOutputStream.putText( path: String, text: String ) {
        putNextEntry( ZipEntry( path ) )
        write( text.toByteArray() )
        closeEntry()
    }
}
