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

package me.knighthat.kreate3.tv

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.preferences.AppDirectories
import me.knighthat.kreate3.preferences.preferencesModule
import okio.Path.Companion.toOkioPath
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

class KreateApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidContext(this@KreateApplication)

            modules(
                module {
                    // Lives as long as the process; use for work that must outlive any screen
                    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }

                    // The TV app never runs in the background, so no system notifications: a
                    // message goes to the screen or is dropped
                    single { Notifier(scope = get()) }

                    // Where the preferences keep their files
                    single {
                        AppDirectories(
                            files = filesDir.toOkioPath(),
                            noBackupFiles = noBackupFilesDir.toOkioPath(),
                        )
                    }
                },
                preferencesModule,
            )
        }
    }
}
