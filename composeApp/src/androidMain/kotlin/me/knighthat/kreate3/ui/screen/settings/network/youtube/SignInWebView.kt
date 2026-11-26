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

package me.knighthat.kreate3.ui.screen.settings.network.youtube

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import com.eygraber.uri.toKmpUri
import me.knighthat.kreate3.provider.SourceProxy

/** Google's sign in page, which lands on YouTube Music once the user is signed in. */
private const val SIGN_IN_URL =
    "https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube&passive=true" +
            "&continue=https%3A%2F%2Fwww.youtube.com%2Fsignin%3Faction_handle_signin%3Dtrue" +
            "%26next%3Dhttps%253A%252F%252Fmusic.youtube.com%252F"

private const val YOUTUBE_MUSIC = "https://music.youtube.com"

/** Whether the device has a WebView to show the sign in page in, some TVs have none. */
fun hasWebView(context: Context): Boolean =
    runCatching { WebViewCompat.getCurrentWebViewPackage(context) != null }.getOrDefault(false)

/** Forgets every cookie and page storage of the app's web views. */
fun clearWebData() {
    CookieManager.getInstance().apply {
        removeAllCookies(null)
        flush()
    }
    WebStorage.getInstance().deleteAllData()
}

/**
 * A web view that opens Google's sign in page from a clean slate, without a session of an earlier
 * attempt. Each time a YouTube Music page finishes loading, [onYouTubeMusic] gets its cookies:
 * once the user is signed in they are the session. Set the proxy with [useInWebViews] first.
 *
 * @param proxySignIn the proxy the page goes through when it asks to be signed in to, `null` when
 * it has no username
 */
@SuppressLint("SetJavaScriptEnabled")
fun signInWebView(
    context: Context,
    proxySignIn: SourceProxy.Ready?,
    onYouTubeMusic: (cookies: String) -> Unit,
): WebView {
    // Signs in to the proxy once, a second ask means it refused
    var proxyAsked = false
    return WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        webViewClient = object : WebViewClient() {
            // YouTube Music finishes loading more than once, the caller keeps the session once
            override fun onPageFinished(view: WebView, url: String?) {
                if (url?.toKmpUri()?.host != YOUTUBE_MUSIC.toKmpUri().host) return
                val cookies = CookieManager.getInstance().getCookie(YOUTUBE_MUSIC) ?: return
                onYouTubeMusic(cookies)
            }

            override fun onReceivedHttpAuthRequest(
                view: WebView,
                handler: HttpAuthHandler,
                host: String,
                realm: String?,
            ) {
                if (
                    proxySignIn == null || proxyAsked ||
                    !host.equals(proxySignIn.host, ignoreCase = true)
                ) return super.onReceivedHttpAuthRequest(view, handler, host, realm)
                proxyAsked = true
                handler.proceed(proxySignIn.username, proxySignIn.password)
            }
        }
        CookieManager.getInstance().removeAllCookies { loadUrl(SIGN_IN_URL) }
    }
}
