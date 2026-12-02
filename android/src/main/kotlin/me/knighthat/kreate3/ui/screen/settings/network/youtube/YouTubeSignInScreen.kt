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

import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_skip
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_proxy_incomplete
import me.knighthat.kreate3.composeapp.resources.sign_in_to
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.provider.youtube.YouTubeChannel
import me.knighthat.kreate3.provider.youtube.youTubeProxy
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SecureScreen
import me.knighthat.kreate3.ui.screen.detail.DetailScaffold
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel

@Composable
private fun SignInScaffold(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) = DetailScaffold(
    stringResource(
        Res.string.sign_in_to,
        stringResource(Res.string.source_ytm)
    ), onBack, modifier, content = content
)

/**
 * What shows in place of the page: a spinner while it isn't ready, or the [reason] it can't load.
 */
@Composable
private fun SignInStatus(reason: StringResource?, innerPadding: PaddingValues) =
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(24.dp),
    ) {
        if (reason != null)
            Text(stringResource(reason), textAlign = TextAlign.Center)
        else
            CircularProgressIndicator()
    }

/**
 * Google's sign in page in a web view. The user signs in there, the app never sees the password:
 * once the page lands on YouTube Music signed in, its cookies are kept as the session and the web
 * view forgets them. Leaving before that keeps nothing. An account with several channels then
 * picks the one to act as.
 *
 * The page goes through YouTube's proxy while it shows, so Google sees the sign in from where the
 * requests come from after it. When it can't, the page doesn't load at all.
 */
@Composable
fun YouTubeSignInScreen(
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: YouTubeAccountViewModel = koinViewModel(),
) = YouTubeSignInContent(
    onBack = onBack,
    onSignedIn = onSignedIn,
    signIn = viewModel::signIn,
    channelsAfterSignIn = viewModel::channelsAfterSignIn,
    finishSignIn = viewModel::finishSignIn,
    modifier = modifier,
)

/**
 * [YouTubeSignInScreen] with what happens to the session given, so the setup wizard can keep it
 * without the account's view model, which reaches the database.
 *
 * @param signIn keeps the session of the cookies, `false` when they are not of a signed in one
 * @param channelsAfterSignIn the channels of the account just signed in, empty to use its own
 * @param finishSignIn acts as the channel chosen, `null` for the account's own
 */
@Composable
internal fun YouTubeSignInContent(
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
    signIn: (String) -> Boolean,
    channelsAfterSignIn: suspend () -> List<YouTubeChannel>,
    finishSignIn: (YouTubeChannel?) -> Unit,
    modifier: Modifier = Modifier,
) {
    SecureScreen()

    var webView by remember { mutableStateOf<WebView?>(null) }
    // The page waits for YouTube's proxy, it never loads without it
    var proxy by remember { mutableStateOf<SignInProxy?>(null) }
    // The session is kept, what is left is choosing a channel
    var signedIn by remember { mutableStateOf(false) }
    var channels by remember { mutableStateOf<List<YouTubeChannel>?>(null) }
    BackHandler(enabled = !signedIn) { webView?.takeIf { it.canGoBack() }?.goBack() ?: onBack() }

    val finish = { channel: YouTubeChannel? ->
        finishSignIn(channel)
        onSignedIn()
    }
    LaunchedEffect(signedIn) {
        if (!signedIn) return@LaunchedEffect
        val found = channelsAfterSignIn()
        // An account with a single channel has nothing to choose
        if (found.size > 1) channels = found else finish(null)
    }

    LaunchedEffect(Unit) { proxy = useInWebViews(youTubeProxy()) }
    DisposableEffect(Unit) {
        onDispose {
            webView?.destroy()
            // What the page left behind, signed in or half way, is not kept here
            clearWebData()
            // Even while it is still being set, the clearing comes after it
            clearWebViewProxy()
        }
    }

    channels?.let { found ->
        YouTubeChannelPicker(
            channels = found,
            pageId = "",
            onPick = { finish(it) },
            // Without a choice the account's own channel is used
            onDismiss = { finish(null) },
            dismissLabel = stringResource(Res.string.action_skip),
        )
    }

    SignInScaffold(onBack, modifier) { innerPadding ->
        val current = proxy
        if (signedIn || current == null || current is SignInProxy.Unavailable) {
            SignInStatus((current as? SignInProxy.Unavailable)?.reason, innerPadding)
            return@SignInScaffold
        }
        val proxySignIn =
            (current as? SignInProxy.Applied)?.proxy?.takeIf { it.username.isNotEmpty() }
        AndroidView(
            factory = { context ->
                signInWebView(context, proxySignIn) { cookies ->
                    if (!signedIn && signIn(cookies)) signedIn = true
                }.also { webView = it }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        )
    }
}

@ScreenPreviews
@Composable
private fun YouTubeSignInPreview() = PreviewTheme {
    SignInScaffold(onBack = {}) {
        SignInStatus(Res.string.setting_description_sign_in_proxy_incomplete, it)
    }
}
