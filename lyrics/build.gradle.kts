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

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
}

kotlin {
    android {
        namespace = "me.knighthat.kreate3.lyrics"
        compileSdk {
            version = release(37) { minorApiLevel = 1 }
        }
        minSdk = libs.versions.minSdk.get().toInt()
        compilerOptions.jvmTarget = JvmTarget.JVM_21

        // Log calls in tests do nothing instead of throwing
        withHostTest { isReturnDefaultValues = true }
    }
    jvm() {
        compilerOptions.jvmTarget = JvmTarget.JVM_21
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
            implementation(libs.kermit)
            // Queries name the song by its Origin, answers are timed by LyricsSync and name their LyricsProvider
            api(projects.model)
            api(libs.kotlinx.coroutines.core)
            api(libs.okio)
            implementation(libs.ktor.client.core)
            implementation(libs.kotlinx.serialization.json)
        }
        // Tests run on the JVM through the Android host test, they use JUnit and runBlocking
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.ktor.client.mock)
        }
    }
}
