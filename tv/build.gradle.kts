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

import com.android.build.api.variant.impl.VariantOutputImpl

// KreateTV: the Android TV app, its own listing (F-Droid and IzzyOnDroid list one app per
// applicationId). The phone app is :app and keeps me.knighthat.kreate3
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "me.knighthat.kreate3.tv"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "me.knighthat.kreate3.tv"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = libs.versions.versionCode.get().toInt()
        versionName = libs.versions.versionName.get()
        // No flavors: KreateTV is always the foss build
        versionNameSuffix = "+foss"
    }

    // Same key as :android, credentials come from the environment, never from files in the repo
    val productionStorePassword = providers.environmentVariable("PRODUCTION_STORE_PASSWORD")
    val productionKeyPassword = providers.environmentVariable("PRODUCTION_KEY_PASSWORD")

    signingConfigs {
        create("production") {
            storeFile = rootProject.file(".ignore.d/keystores/production.jks")
            keyAlias = "kreate"
            storePassword = productionStorePassword.orNull
            keyPassword = productionKeyPassword.orNull
        }
    }

    buildTypes {
        release {
            // Without the credentials, release builds stay unsigned
            //noinspection WrongGradleMethod
            if (listOf(productionStorePassword, productionKeyPassword).all { it.isPresent })
                signingConfig = signingConfigs.getByName("production")
            isMinifyEnabled = true
            isShrinkResources = true
            // Shrunk and optimized, but names stay readable (proguard-dontobfuscate.pro)
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
                "proguard-dontobfuscate.pro"
            )
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    implementation(projects.composeApp)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(project.dependencies.platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    // Each screen of the back stack keeps its own view models
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.ktor)
    implementation(libs.ktor.client.core)
    implementation(libs.kotlinx.serialization.json)
    // The playback service answers its session's calls with futures
    implementation(libs.kotlinx.coroutines.guava)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// Groups that are closed source or phone home, none may reach KreateTV (root build.gradle.kts)
@Suppress("UNCHECKED_CAST")
val proprietaryGroups = rootProject.extra["proprietaryGroups"] as List<String>

androidComponents {
    onVariants { variant ->
        val runtime = variant.runtimeConfiguration
        val verify =
            tasks.register("verify${variant.name.replaceFirstChar { it.uppercase() }}Dependencies") {
                group = "verification"
                description = "Fails when ${variant.name} pulls in a proprietary library"
                doLast {
                    val found = runtime.incoming.resolutionResult.allComponents
                        .mapNotNull { it.moduleVersion }
                        .filter { m -> proprietaryGroups.any { m.group.startsWith(it) } }
                        .map { "${it.group}:${it.name}:${it.version}" }
                    check(found.isEmpty()) { "KreateTV must not depend on: $found" }
                }
            }
        tasks.matching { it.name == "pre${variant.name.replaceFirstChar { c -> c.uppercase() }}Build" }
            .configureEach { dependsOn(verify) }
        // The public API has no way to rename an APK yet
        variant.outputs.forEach { (it as VariantOutputImpl).outputFileName.set("kreate-androidtv.apk") }
    }
}
