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

        private val JSON = Json { encodeDefaults = true }
    }

    /**
     * Writes the zip file to [output] and closes it.
     */
    suspend fun export( output: OutputStream ) = withContext( Dispatchers.IO ) {
        Logger.i( tag = TAG ) { "Exporting data for migration" }

        // Changes of the database in use may still sit in its log file
        Database.checkpoint()

        val databases = profileDatabases()
        val activeFile = context.getDatabasePath( Database.FILE_NAME )
        val schemas = databases.map { schemaOf( it.file, isInUse = it.file == activeFile ) }

        val manifest = Manifest(
            format = FORMAT,
            source = SOURCE,
            appVersion = runCatching {
                context.packageManager.getPackageInfo( context.packageName, 0 ).versionName
            }.getOrNull(),
            profiles = databases.mapIndexed { index, database ->
                ManifestProfile(
                    name = database.name,
                    database = databasePath( index ),
                    default = database.name == DEFAULT_PROFILE,
                    schema = schemas[index],
                )
            }
        )

        ZipOutputStream( output.buffered() ).use { zip ->
            // First, so it is found without reading the databases
            zip.putText( "manifest.json", JSON.encodeToString( manifest ) )

            databases.forEachIndexed { index, database ->
                zip.putNextEntry( ZipEntry( databasePath( index ) ) )
                database.file.inputStream().use { it.copyTo( zip ) }
                zip.closeEntry()
            }

            zip.putText( "downloaded.json", JSON.encodeToString( downloadedIds() ) )
        }
        Logger.i( tag = TAG ) { "Exported ${databases.size} profile(s)" }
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
     * Schema version of the database. A database that isn't open is brought up to date first,
     * so its file holds everything.
     */
    private fun schemaOf( file: File, isInUse: Boolean ): Int =
        SQLiteDatabase.openDatabase(
            file.path,
            null,
            if( isInUse ) SQLiteDatabase.OPEN_READONLY else SQLiteDatabase.OPEN_READWRITE
        ).use { database ->
            if( !isInUse )
                database.rawQuery( "PRAGMA wal_checkpoint(TRUNCATE)", null ).use { it.moveToFirst() }
            database.version
        }

    private fun ZipOutputStream.putText( path: String, text: String ) {
        putNextEntry( ZipEntry( path ) )
        write( text.toByteArray() )
        closeEntry()
    }
}
