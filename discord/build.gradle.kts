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

// Discord's Rich Presence for a signed in user: OAuth2 with PKCE, the gateway and its presence.
// Knows nothing of the app, which hands it texts, picture addresses and a place for the tokens
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
}

kotlin {
    android {
        namespace = "me.knighthat.kreate3.discord"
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
            implementation(libs.kermit)
            api(libs.kotlinx.coroutines.core)
            // The app hands its client over, the gateway is a WebSocket of it
            api(libs.ktor.client.core)
            implementation(libs.okio)
            implementation(libs.kotlinx.serialization.json)
        }
        // Tests run on the JVM through the Android host test, they use JUnit and runBlocking
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.ktor.client.mock)
        }
    }
}
