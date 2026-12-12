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


package me.knighthat.kreate3.patreon.lastfm

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import me.knighthat.kreate3.KreateActivity
import org.koin.android.ext.android.getKoin

/**
 * Where Last.fm sends the browser once the user let the app in (`kreate3://lastfm/callback`,
 * [LASTFM_REDIRECT]). Hands the answer to [LastFm] and brings the app back, showing nothing of
 * its own.
 */
class LastFmCallbackActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Opened again from the recent apps, the answer was already taken. A build without the
        // API account has no Last.fm to take it
        if (savedInstanceState == null)
            intent?.data?.let { getKoin().getOrNull<LastFm>()?.finish(it) }

        startActivity(
            Intent(this, KreateActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        or Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        )
        finish()
    }
}
