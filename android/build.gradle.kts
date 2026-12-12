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

@file:Suppress("UnstableApiUsage")

import com.android.build.api.variant.DeviceTestBuilder
import com.android.build.api.variant.FilterConfiguration
import com.android.build.api.variant.HostTestBuilder
import com.android.build.api.variant.impl.VariantOutputImpl
import java.util.Properties

// The APKs of each CPU architecture a release build makes, by the name in the APK's file name, and
// the digit their version code ends with: catalog versionCode × 10 + digit. Stores like F-Droid
// need a different version code per APK; universal (every architecture, no filter) is 0 so an APK
// made for the device always wins over it
val abis = listOf(
    "armv7" to "armeabi-v7a",
    "arm64" to "arm64-v8a",
    "x86" to "x86",
    "x86_64" to "x86_64",
)
val baseVersionCode = libs.versions.versionCode.get().toInt() * 10

// A value that never sits in the repo: the environment's (CI), else the same key in
// local.properties (local builds), else empty
fun secretOf(key: String): String {
    val localProperties = rootProject.layout.projectDirectory.file("local.properties")
    return providers.environmentVariable(key)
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
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.aboutlibraries.android)
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "me.knighthat.kreate3"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = android.namespace
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        // The universal APK's, the others add their digit (onVariants)
        versionCode = baseVersionCode
        versionName = libs.versions.versionName.get()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Translations are merged into :composeApp's composeResources before each release
        // (crowdin.yml). This only counts the supported languages: English and every folder with
        // texts, "values-pt-rBR" as "pt-BR", "values-b+sr+Latn" as "sr-Latn"
        val languages = file("../composeApp/src/commonMain/composeResources")
            .listFiles { dir ->
                dir.name.startsWith("values-")
                        && dir.listFiles { f -> f.name.endsWith(".strings.xml") }.orEmpty()
                    .isNotEmpty()
            }
            .orEmpty()
            //noinspection WrongGradleMethod
            .map { dir ->
                val qualifier = dir.name.removePrefix("values-")
                if (qualifier.startsWith("b+"))
                    qualifier.removePrefix("b+").replace('+', '-')
                else
                    qualifier.replace("-r", "-")
            }
        buildConfigField(
            "String",
            "LANGUAGES",
            "\"${(listOf("en") + languages.sorted()).joinToString(",")}\""
        )

        // Kreate's app on Discord's developer portal, a public client: the id isn't a secret.
        // The redirect is set on the portal too, and in the manifest's DiscordCallbackActivity
        buildConfigField("String", "DISCORD_APP_ID", "\"1370148610158759966\"")
        buildConfigField("String", "DISCORD_REDIRECT_URI", "\"kreate3://discord/callback\"")
        // Whether the build can scrobble to Last.fm, see the patreon platform
        buildConfigField("boolean", "HAS_LASTFM", "false")
        // Where Discord's "Get Kreate" button leads, the Patreon build has its own
        buildConfigField("String", "HOMEPAGE_URL", "\"https://github.com/knighthat/Kreate\"")
        // The APK names' architectures by the digit the installed version code ends with, the
        // updater picks the matching APK with it
        buildConfigField(
            "String",
            "ABIS",
            //noinspection WrongGradleMethod
            "\"${(listOf("universal") + abis.map { it.first }).joinToString(",")}\""
        )
    }

    // Credentials come from the environment, never from files in the repo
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
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    flavorDimensions += "platform"
    productFlavors {
        create("github") {
            dimension = "platform"
            isDefault = true
            proguardFiles("proguard-dontobfuscate.pro")
            versionNameSuffix = "+$name"
            buildConfigField("boolean", "NON_FREE_NET", "true")
        }
        // F-Droid standards: no telemetry, no proprietary libraries (see verifyFossDependencies),
        // no non-free network services (Discord, Shazam: src/nonfree stays out)
        create("foss") {
            dimension = "platform"
            proguardFiles("proguard-dontobfuscate.pro")
            versionNameSuffix = "+$name"
            buildConfigField("boolean", "NON_FREE_NET", "false")
        }
        // Obfuscated, the release pipeline ships R8's mapping with the APKs to read stack traces
        create("patreon") {
            dimension = "platform"
            versionNameSuffix = "+$name"
            buildConfigField("String", "HOMEPAGE_URL", "\"https://patreon.com/knighthat\"")
            buildConfigField("boolean", "NON_FREE_NET", "true")
            // The Last.fm API account (last.fm/api), which only this platform uses. A build
            // without both has no Last.fm
            val lastFm = listOf("LASTFM_API_KEY", "LASTFM_SECRET").map { key ->
                val value = secretOf(key)
                // The value stays out of the message, build logs are read by others
                require(value.matches(Regex("[0-9a-f]*"))) { "$key must be hexadecimal" }
                buildConfigField("String", key, "\"$value\"")
                value
            }
            buildConfigField("boolean", "HAS_LASTFM", "${lastFm.all { it.isNotEmpty() }}")
        }
    }

    // One APK per architecture plus the universal one, cut from a single variant: the code is
    // compiled and shrunk by R8 once and only packaged per APK. Every platform, release builds only
    // (a build running a *Release task), so a debug build stays one universal APK. Applies to all
    // variants, a flavor or build type can't turn it off for itself
    splits {
        //noinspection WrongGradleMethod
        abi {
            isEnable = gradle.startParameter.taskNames.any { "Release" in it }
            reset()
            //noinspection ChromeOsAbiSupport
            include(*abis.map { it.second }.toTypedArray())
            isUniversalApk = true
        }
    }

    // What talks to non-free network services (Discord's presence, Shazam's recognition), in every
    // platform but foss, which has its own src/foss in their place. Stays after
    // productFlavors:
    // a flavor's source set exists only once the flavor does ("AndroidSourceSet with name … not
    // found" otherwise)
    sourceSets {
        listOf("github", "patreon").forEach {
            getByName(it).kotlin.directories.add("src/nonfree/kotlin")
            // The platforms that update themselves, each from its own releases
            getByName(it).kotlin.directories.add("src/updater/kotlin")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    // F-Droid rejects the signed dependency blob AGP adds to APKs by default
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Translations come from Crowdin partly done, Android shows the English text in place of a
    // missing one
    lint.warning += "MissingTranslation"
    // The system's per-app language settings list the same translations (needs res/resources.properties)
    androidResources.generateLocaleConfig = true
    packaging.resources.excludes += listOf(
        "/META-INF/*.version",
        "/META-INF/*.kotlin_module",
        "/META-INF/**/*.kotlin_builtins",
        "/META-INF/{AL2.0,LGPL2.1}",
        "/META-INF/LICENSE*",
        "/META-INF/NOTICE*",
        "/kotlin/**",
        "/DebugProbesKt.bin",
    )

    testOptions.unitTests.isIncludeAndroidResources = true
    testOptions.unitTests.all {
        // Robolectric sets up Android's file descriptors through JDK internals
        it.jvmArgs(
            "--add-exports=java.base/jdk.internal.access=ALL-UNNAMED",
            "--add-opens=java.base/java.io=ALL-UNNAMED",
        )
    }
}

// Groups that are closed source or phone home, none may reach the foss flavor (root build.gradle.kts)
@Suppress("UNCHECKED_CAST")
val proprietaryGroups = rootProject.extra["proprietaryGroups"] as List<String>

androidComponents {
    // Flavors only change packaging, so tests run on one of them
    beforeVariants { variant ->
        if (variant.productFlavors.toMap() != mapOf("platform" to "github")) {
            variant.hostTests[HostTestBuilder.UNIT_TEST_TYPE]?.enable = false
            variant.deviceTests[DeviceTestBuilder.ANDROID_TEST_TYPE]?.enable = false
        }
    }

    onVariants { variant ->
        if (variant.productFlavors.toMap()["platform"] == "foss") {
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
                        check(found.isEmpty()) { "foss must not depend on: $found" }
                    }
                }
            tasks.matching { it.name == "pre${variant.name.replaceFirstChar { c -> c.uppercase() }}Build" }
                .configureEach { dependsOn(verify) }
        }
        val platform = variant.productFlavors.toMap()["platform"]
        variant.outputs.forEach { output ->
            val filter = output.filters
                .firstOrNull { it.filterType == FilterConfiguration.FilterType.ABI }
                ?.identifier
            val index = abis.indexOfFirst { it.second == filter }
            val abi = if (index < 0) "universal" else abis[index].first
            if (index >= 0)
                output.versionCode.set(baseVersionCode + index + 1)
            // github's and foss's carry their name, so a release page lists them by platform and they
            // never pass for another's. Patreon's stay plain: Kreate's API serves them by that name
            val apkName = when (platform) {
                "github" -> "kreate-github-$abi.apk"
                "foss" -> "kreate-foss-$abi.apk"
                else -> "kreate-$abi.apk"
            }
            // The public API has no way to rename an APK yet
            (output as VariantOutputImpl).outputFileName.set(apkName)
        }
    }
}

// The profile is made by :android:baselineProfile on a device and kept in src/main/generated/baselineProfiles
// (one for every platform). A release build never makes it, that would need a device
baselineProfile {
    automaticGenerationDuringBuild = false
    mergeIntoMain = true
}

aboutLibraries {
    // Fixes for libraries whose POM lacks details, InnerTubeX's (JitPack) names no SPDX license,
    // and entries for code no POM names, like the TagLib built into its Android wrapper
    collect.configPath = file("aboutlibraries")
    // Only what the open source licenses page shows goes in the APK
    export.excludeFields.addAll("description", "funding", "scm")
}

// composeApp brings it for Studio's previews, no release build may ship it
configurations.configureEach {
    if (name.endsWith("ReleaseRuntimeClasspath"))
        exclude(group = "androidx.compose.ui", module = "ui-tooling")
}

dependencies {
    implementation(projects.model)
    // The code phone and TV share
    implementation(projects.composeApp)
    implementation(libs.uri.kmp)
    implementation(libs.okio)
    implementation(projects.database)
    implementation(projects.preferences)
    implementation(projects.provider)
    implementation(projects.lyrics)
    // Non-free network services, see src/nonfree
    "githubImplementation"(projects.discord)
    "githubImplementation"(projects.shazam)
    "patreonImplementation"(projects.discord)
    "patreonImplementation"(projects.shazam)
    // Last.fm scrobbling, see src/patreon
    "patreonImplementation"(projects.lastfm)
    // The project's own API: the Patreon sign in, see src/patreon
    "patreonImplementation"(projects.api)

    // Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.work.runtime)
    // Installs the baseline profile at the first launch, and on Android before 9 too
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Compose
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3.navigation.suite)
    implementation(libs.androidx.paging.compose)
    implementation(libs.reorderable)

    // Navigation
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)

    // Images, remote ones go through the Ktor client of their source
    implementation(libs.coil.compose)
    implementation(libs.coil.network.ktor)
    implementation(libs.vico.compose)
    // The tags of exported songs, only the phone downloads
    implementation(libs.taglib)

    // Networking
    implementation(libs.ktor.client.core)
    implementation(libs.kotlinx.serialization.json)

    // Playback, remote audio goes through the OkHttp client of its source
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)

    // Theming
    implementation(libs.material.kolor)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.guava)

    // Koin
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)

    // Tooling
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    // Watches destroyed screens and reports what keeps them in memory, debug builds only
    debugImplementation(libs.leakcanary)

    // The profile's recorded journey
    baselineProfile(projects.android.baselineProfile)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.junit)
    // Not called by any test, it brings AndroidJUnitRunner
    androidTestImplementation(libs.androidx.espresso.core)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
