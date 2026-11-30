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
import java.util.Properties

// Requests to the project's own API: signing in with Patreon, keeping the user signed in, their
// backups online and the app's updates.
// Knows nothing of the app, which hands it a client and keeps the tokens
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
}

// Where the API is (sign in, refresh: KREATE_API_URL) and where the files are (backups, updates:
// KREATE_FILES_URL): the environment's value (CI), else the same key in local.properties (local
// builds). A build without one has no such API, its requests fail as if offline
fun urlOf(key: String): String {
    val localProperties = rootProject.layout.projectDirectory.file("local.properties")
    val url = providers.environmentVariable(key)
        .orElse(
            providers.fileContents(localProperties)
                .asText
                .map { text ->
                    Properties()
                        .apply { load(text.reader()) }
                        .getProperty(key)
                        .orEmpty()
                }
        )
        .orNull
        .orEmpty()
        .trim()
        .trimEnd('/')
    require(url.isEmpty() || url.matches(Regex("https://[A-Za-z0-9.-]+(:[0-9]+)?(/[A-Za-z0-9._~/-]*)?"))) {
        "$key must be an https:// address"
    }
    return url
}

val apiUrl: String = urlOf("KREATE_API_URL")
val filesUrl: String = urlOf("KREATE_FILES_URL")

// The addresses become constants of the module, a Kotlin Multiplatform library has no BuildConfig
val generatedDir = layout.buildDirectory.dir("generated/apiConfig")
val generateApiConfig = tasks.register("GenerateApiConfig", DefaultTask::class) {
    group = "build"
    description = "Writes the API addresses into a BuildConfig the module's code reads"

    inputs.property("apiUrl", apiUrl)
    inputs.property("filesUrl", filesUrl)
    outputs.dir(generatedDir)
    doLast {
        val dir = generatedDir.get().asFile.resolve("me/knighthat/kreate3/api").apply { mkdirs() }
        dir.resolve("BuildConfig.kt").writeText(
            """
            package me.knighthat.kreate3.api

            internal object BuildConfig {
                const val API_URL = "$apiUrl"
                const val FILES_URL = "$filesUrl"
            }
            """.trimIndent() + "\n"
        )
    }
}

kotlin {
    android {
        namespace = "me.knighthat.kreate3.api"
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
        commonMain {
            kotlin.srcDir(generateApiConfig)
            dependencies {
                implementation(libs.kermit)
                api(libs.kotlinx.coroutines.core)
                // The app hands its client over, so its proxy and timeouts apply
                api(libs.ktor.client.core)
                implementation(libs.okio)
                implementation(libs.kotlinx.serialization.json)
            }
        }
        // Tests run on the JVM through the Android host test, they use JUnit and runBlocking
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.ktor.client.mock)
        }
    }
}
