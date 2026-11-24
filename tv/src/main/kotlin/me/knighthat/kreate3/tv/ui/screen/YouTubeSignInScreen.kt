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

package me.knighthat.kreate3.tv.ui.screen

import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.youtube.youTubeProxy
import me.knighthat.kreate3.tv.R
import me.knighthat.kreate3.ui.screen.settings.network.youtube.SignInProxy
import me.knighthat.kreate3.ui.screen.settings.network.youtube.clearWebData
import me.knighthat.kreate3.ui.screen.settings.network.youtube.clearWebViewProxy
import me.knighthat.kreate3.ui.screen.settings.network.youtube.hasWebView
import me.knighthat.kreate3.ui.screen.settings.network.youtube.keepYouTubeSession
import me.knighthat.kreate3.ui.screen.settings.network.youtube.signInWebView
import me.knighthat.kreate3.ui.screen.settings.network.youtube.useInWebViews
import org.jetbrains.compose.resources.stringResource as stringResourceOf

/**
 * Google's sign in page in a web view, the whole screen. The user signs in there with the D-pad
 * and the TV's own keyboard, the app never sees the password: once the page lands on YouTube Music
 * signed in, its cookies are kept as the session of the account's own channel, the account is
 * turned on, and the screen closes. Leaving before that keeps nothing, and the web view forgets
 * what the page left either way.
 *
 * Back goes back a page, and leaves on the first one. The page goes through YouTube's proxy like
 * on the phone; when it can't, or the TV has no WebView, the reason shows instead.
 *
 * @param onDone called once signed in, or to leave
 */
@Composable
fun YouTubeSignInScreen(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val canShow = remember { hasWebView(context) }

    var webView by remember { mutableStateOf<WebView?>(null) }
    // The page waits for YouTube's proxy, it never loads without it
    var proxy by remember { mutableStateOf<SignInProxy?>(null) }
    var signedIn by remember { mutableStateOf(false) }
    BackHandler(enabled = !signedIn) { webView?.takeIf { it.canGoBack() }?.goBack() ?: onDone() }

    if (canShow) {
        LaunchedEffect(Unit) { proxy = useInWebViews(youTubeProxy()) }
        DisposableEffect(Unit) {
            onDispose {
                webView?.destroy()
                clearWebData()
                // Even while it is still being set, the clearing comes after it
                clearWebViewProxy()
            }
        }
    }

    val current = proxy
    if (!canShow || signedIn || current == null || current is SignInProxy.Unavailable) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
        ) {
            when {
                !canShow -> Text(
                    stringResource(R.string.setting_description_sign_in_no_webview),
                    textAlign = TextAlign.Center
                )

                current is SignInProxy.Unavailable ->
                    Text(stringResourceOf(current.reason), textAlign = TextAlign.Center)

                else -> CircularProgressIndicator()
            }
        }
        return
    }

    val proxySignIn = (current as? SignInProxy.Applied)?.proxy?.takeIf { it.username.isNotEmpty() }
    AndroidView(
        factory = { viewContext ->
            signInWebView(viewContext, proxySignIn) { cookies ->
                if (!signedIn && keepYouTubeSession(cookies)) {
                    signedIn = true
                    Preferences.YOUTUBE_ACCOUNT_ENABLED.update(true)
                    onDone()
                }
            }.also {
                webView = it
                // The D-pad starts in the page
                it.requestFocus()
            }
        },
        modifier = modifier.fillMaxSize(),
    )
}
