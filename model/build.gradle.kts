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

/*
 * Words the other modules share without knowing each other, like Origin. A type belongs here only
 * when modules that must stay apart both need it, and it is just vocabulary: enums, ids, small
 * data classes. Common code only (no source set of its own for a platform), so nothing of Android,
 * storage or logic can creep in.
 * Shared behaviour doesn't go here: the module that needs it declares an interface, and the app
 * connects it to the implementation.
 */
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
}

kotlin {
    android {
        namespace = "me.knighthat.kreate3.model"
        compileSdk {
            version = release(37) { minorApiLevel = 1 }
        }
        minSdk = libs.versions.minSdk.get().toInt()
        compilerOptions.jvmTarget = JvmTarget.JVM_21
    }
    jvm() {
        compilerOptions.jvmTarget = JvmTarget.JVM_21
    }
}
