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
        namespace = "me.knighthat.kreate3.provider"
        compileSdk {
            version = release(37) { minorApiLevel = 1 }
        }
        minSdk = libs.versions.minSdk.get().toInt()
        compilerOptions.jvmTarget = JvmTarget.JVM_21

        optimization {
            consumerKeepRules.file("consumer-rules.pro")
            consumerKeepRules.publish = true
        }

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
            // Providers hand out the models of the database
            api(projects.database)
            // Origin, which every provider tags its items with
            api(projects.model)
            // The settings of the providers, see Preferences and Secrets
            implementation(projects.preferences)
            api(libs.kotlinx.coroutines.core)
            implementation(libs.ktor.client.core)
            implementation(libs.okio)
            implementation(libs.kotlinx.atomicfu)
            // What to play from YouTube: clients, PO tokens, deciphering
            implementation(libs.innertubex)
            implementation(libs.kotlinx.serialization.json)
        }
        // Android and the JVM target each hold the OkHttp network of the sources (proxies, trust of
        // self-signed servers) and the actuals of Platform.kt: the files are the same on both
        androidMain.dependencies {
            // The clients of the sources are made on top of the app's
            api(libs.okhttp)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.androidx.core.ktx)
            // Dispatchers.Main, the WebView of PO tokens lives on it
            implementation(libs.kotlinx.coroutines.android)
        }
        jvmMain.dependencies {
            api(libs.okhttp)
            implementation(libs.ktor.client.okhttp)
        }
        // Tests run on the JVM through the Android host test, they use JUnit and runBlocking
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.ktor.client.mock)
        }
    }
}
