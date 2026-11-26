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
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
}

kotlin {
    android {
        namespace = "me.knighthat.kreate3.database"
        compileSdk {
            version = release(37) { minorApiLevel = 1 }
        }
        minSdk = libs.versions.minSdk.get().toInt()
        compilerOptions.jvmTarget = JvmTarget.JVM_21

        withHostTest { isIncludeAndroidResources = true }
    }
    jvm() {
        compilerOptions.jvmTarget = JvmTarget.JVM_21
    }

    sourceSets {
        commonMain.dependencies {
            // Origin, LyricsSync and the other words models are made of
            api(projects.model)
            api(libs.uri.kmp)
            api(libs.okio)
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
            implementation(libs.kermit)
            implementation(libs.androidx.room.runtime)
            implementation(libs.androidx.room.paging)
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.kotlinx.serialization.json)
            api(libs.kotlinx.coroutines.core)
            // Repositories return PagingData, so callers need the types
            api(libs.androidx.paging.common)
        }
        // Tests run on the JVM through the Android host test, with Robolectric. They use JUnit and
        // runBlocking, and Room runs with the framework driver in place of the bundled one
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.robolectric)
            implementation(libs.androidx.sqlite.framework)
            implementation(libs.androidx.paging.testing)
        }
    }
}

room {
    // Exported schemas are the base for writing and testing migrations, commit them
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspJvm", libs.androidx.room.compiler)
}

tasks.withType<Test>().configureEach {
    // Robolectric sets up Android's file descriptors through JDK internals
    jvmArgs(
        "--add-exports=java.base/jdk.internal.access=ALL-UNNAMED",
        "--add-opens=java.base/java.io=ALL-UNNAMED",
    )
}
