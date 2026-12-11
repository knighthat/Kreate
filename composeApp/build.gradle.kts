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

// The shared part of the apps: view models, UI state, shared components and the theme in commonMain,
// the Android code that phone and TV both use in androidMain, the desktop code in jvmMain
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.jetbrains.compose)
}

kotlin {
    android {
        namespace = "me.knighthat.kreate3.composeapp"
        compileSdk {
            version = release(37) { minorApiLevel = 1 }
        }
        minSdk = libs.versions.minSdk.get().toInt()
        compilerOptions.jvmTarget = JvmTarget.JVM_21

        // The texts of the shared code, in src/androidMain/res
        androidResources.enable = true

        // Log calls in tests do nothing instead of throwing
        withHostTest {
            isReturnDefaultValues = true
            isIncludeAndroidResources = true
        }
    }
    jvm {
        compilerOptions.jvmTarget = JvmTarget.JVM_21
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
            api(libs.kotlinx.coroutines.core)
            // The app's HTTP client, see NetworkModule: OkHttp engine on Android, CIO on the desktop
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.client.logging)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.kotlinx.serialization.json)
            // Paths and Uris are in the public API of the shared code
            api(libs.okio)
            api(libs.uri.kmp)
            // The profile a font belongs to, and the file checks of the database module
            api(projects.model)
            api(projects.database)
            api(projects.preferences)
            api(projects.provider)
            api(projects.lyrics)
            // Listening histories the apps send to
            api(projects.listenbrainz)
            // The theme, shared by every frontend that is Compose
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            api(libs.compose.material3)
            // Texts are compose resources (composeResources/values), the apps read them through Res
            api(libs.compose.components.resources)
            // Messages show only while the app is on screen
            implementation(libs.androidx.lifecycle.runtime.compose)
            // View models and their saved state
            api(libs.androidx.lifecycle.viewmodel)
            api(libs.androidx.lifecycle.viewmodel.savedstate)
            implementation(libs.material.kolor)
            // Images: Coil loads them through the Ktor client of their source
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor)
            // Locks for what threads share, and the playlist CSV reader
            implementation(libs.kotlinx.atomicfu)
            implementation(libs.kotlin.csv)
            // The fuzzy search of the search bars
            implementation(libs.kmatch)
            // Logging
            api(libs.kermit)
        }
        androidMain.dependencies {
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.compose.ui.tooling.preview)
            implementation(libs.androidx.work.runtime)
            implementation(libs.okhttp)
            implementation(libs.ktor.client.okhttp)
            api(libs.androidx.media3.exoplayer)
            api(libs.androidx.media3.exoplayer.hls)
            api(libs.androidx.media3.session)
            implementation(libs.androidx.media3.datasource.okhttp)
            api(libs.androidx.navigation3.runtime)
            implementation(libs.androidx.webkit)
            implementation(libs.aboutlibraries.core)
            implementation(libs.koin.android)
            // routeViewModel: a screen's view model with its route's values
            implementation(libs.koin.androidx.compose)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.kotlinx.coroutines.guava)
        }
        jvmMain.dependencies {
            implementation(libs.ktor.client.cio)
        }
        // Tests run on the JVM through the Android host test
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.robolectric)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
            implementation(libs.ktor.client.mock)
        }
    }
}

dependencies {
    // Android Studio renders this module's previews with it. The module has no debug variant, so
    // the apps leave it out of their release builds
    "androidRuntimeClasspath"(libs.androidx.compose.ui.tooling)
}

// Robolectric sets up Android's file descriptors through JDK internals
tasks.withType<Test>().configureEach {
    jvmArgs(
        "--add-exports=java.base/jdk.internal.access=ALL-UNNAMED",
        "--add-opens=java.base/java.io=ALL-UNNAMED",
    )
}

// The bundled font is a Compose resource (composeResources/font), read by commonMain
compose.resources {
    packageOfResClass = "me.knighthat.kreate3.composeapp.resources"
    generateResClass = always
    // The apps read the texts too
    publicResClass = true
}
