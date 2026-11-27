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

package me.knighthat.kreate3.utils

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.core.content.getSystemService

/** F-Droid's page of the phone app, `me.knighthat.kreate3`. */
const val FDROID_PHONE_APP_URL = "https://f-droid.org/packages/me.knighthat.kreate3/"

/** F-Droid's page of KreateTV, `me.knighthat.kreate3.tv`. */
const val FDROID_TV_APP_URL = "https://f-droid.org/packages/me.knighthat.kreate3.tv/"

/**
 * Whether this device is a TV: the system runs in TV mode (Android TV, Google TV, Fire TV), or it
 * has the leanback launcher, which boxes that don't set TV mode have too.
 */
val Context.isTelevision: Boolean
    get() = getSystemService<UiModeManager>()?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
            || packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
