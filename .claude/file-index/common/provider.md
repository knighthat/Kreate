# File index: `:provider`

Paths are relative to `provider/src/commonMain/kotlin/me/knighthat/kreate3/`, except where a folder
is named; checked against the tree on
2026-10-20, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

Kotlin Multiplatform: `commonMain` (everything that needs no platform), `androidMain` and
`jvmMain`. The OkHttp files (proxies, trust of self-signed servers, actuals) exist twice, the
same in both, change both; `androidMain` adds the WebView and Context. Files, relative to the same
package:

- `commonMain`: `Platform.kt` (expect: `StreamClient`, `CertificateException`, `isTlsFailure`,
  `normalizeCompatibility`, `DeviceLocale`, `deviceLocale`), `SystemCountry.kt` (expect
  `systemCountry`), `SourceProxy.kt`
  (`SourceProxy`, `sourceProxy`, `networkProxy`), `Concurrent.kt` (`ConcurrentMap`, `Counter`),
  opensubsonic/`SelfSignedCertificate.kt` (`CertificatePin`, `SelfSignedCertificate` and their
  exceptions), youtube/`YouTubeClients.kt` (interface, `youTubeProxy`, `isYouTubeHost`), youtube/
  `PoTokenProviderFactory.kt`, youtube/`YouTubeRegion.kt`.
- `androidMain` and `jvmMain` (the same): `Platform.android.kt`/`Platform.jvm.kt` (the actuals),
  `HttpClientFactory.kt`,
  `OkHttpProxies.kt` (`OkHttpClient.Builder.proxy`, SOCKS credentials), opensubsonic/
  `OpenSubsonicClients.kt`, opensubsonic/`OpenSubsonicProviders.kt`
  (`OpenSubsonicProvider(base, json)`, `stagedOpenSubsonicProvider`), opensubsonic/
  `SelfSignedTrustManager.kt`, youtube/`OkHttpYouTubeClients.kt`, youtube/`YouTubeProviders.kt`
  (`YouTubeProvider(base, factory, json, poTokens)`).
- `androidMain` only: `ProviderModule.kt` (Koin, gives the YouTube provider its WebView PO tokens),
  `SystemCountry.android.kt`, youtube/`PoTokenWebView.kt`, youtube/`WebPoTokenProvider.kt`;
  `resources/po_token.html` is the page the WebView loads (read through the class loader).
- `jvmMain` only: nothing besides its `SystemCountry.jvm.kt` (androidMain has its own).

- `Provider.kt` — interface every source implements (search, details, library sections); answers
  with DB models, never writes. `Providers.kt` — Origin → Provider lookup. `ProviderModule.kt` —
  Koin (register new providers here and in `Origin`). `SearchResults.kt`, `LibrarySection.kt`
  (synced library parts). `ReactionSender.kt` (shared by the OpenSubsonic and YouTube libraries:
  saves a song reaction, sends it, takes it back on failure; keeps a liked-songs pull that
  overlapped one from being stored; `isLike`/`isDislike`).
- local/`LocalProvider.kt` — reads device songs back from DB.
- `ServerConnection.kt` (how to reach a server the user set up: self-signed trust, proxy).
- jellyfin/ — `JellyfinProvider.kt` (the `Provider`: paged finds, `check`, sign in, certificate
trust, pictures, `streamClient`), `JellyfinMappers.kt` (items → models), `JellyfinClient.kt` (HTTP API: server version, sign in,
  songs/albums, album artists, favorites, stream and picture addresses; `JellyfinType`),
  `JellyfinLibrary.kt` (favorite songs ⇄ liked songs, sends reactions, stored albums'/artists' bookmark and follow),
  `JellyfinSettings.kt` (interface, `JellyfinSession`, `JellyfinDevice`), `JellyfinItem.kt`
  (`JellyfinItem` and its JSON reading, `JellyfinPage`), `JellyfinException.kt`; the profile's
  settings are `ProfileJellyfinSettings`, and `JellyfinClients.kt` (androidMain and jvmMain) makes the
  client, on `OpenSubsonicClients`.
- opensubsonic/ — `OpenSubsonicProvider.kt` (API client: ping, auth check, library, details, shares,
  cover URLs, `stream(id, quality)` via transcode decision or maxBitRate, `extensions()`; gated by
  `OPEN_SUBSONIC_ENABLED` — `.claude/rules/android/sources.md`), `OpenSubsonicLibrary.kt`
  (starred-song
  sync both ways: pulls stars, `react` stars/unstars a song liked/unliked in the app),
  `OpenSubsonicSettings.kt`, `OpenSubsonicClients.kt` (dedicated OkHttp client),
  `ServerPlaylist.kt` (a server playlist with its songs and whether it's editable),
  `OpenSubsonicMappers.kt` (JSON → models, `toSongFormat` = `raw`,
  `toTranscodedFormat`), `ServerStream.kt` (`ServerStream`, `RAW_FORMAT`, Content-Type → format
  tag), `SelfSignedTrustManager.kt` (cert pinning), `ServerCheck.kt`
  (`ServerInfo.name`),
  `OpenSubsonicServer.kt` (object: what the app knows about the server and the signed in account,
  in memory: `name`/`version` of the active profile's server (every answer of `request` records
  it), and once `follow`ed at the app's start `server`/`credentials` (`CheckState`), `user` and
  `login` (`isLoggedIn`/`isLoggedOut`), redone when the settings change or on `refresh()`),
  `CheckState.kt`, `OpenSubsonicUser.kt` (`getUser`: name, email, avatar address, roles),
  `OpenSubsonicLyrics.kt` (`ServerLyrics`: `lyrics(songId)` = `getLyricsBySongId`, first synced
  entry,
  offset applied, needs the `songLyrics` extension), `ServerException.kt`, `OpenSubsonicSearch.kt`
  (`searchLibrary` result: RemoteSong/RemoteItem
  lists), `Shareable.kt`, `ArtistWithSongs.kt`.
- youtube/ — `YouTubeProvider.kt` (public API: search, suggestions, album/artist/playlist pages,
  browse, sign-in session, channels, lyrics; `isYouTubeSession`; `songDetailsOf(ids)` =
  `music/get_queue`,
  100 ids a request, a 404 or 500 splits the request in halves to drop unknown ids;
  `lookUpSongs(ids)` = `get_queue` batches of 1000, never split, one visitor-id retry, one refused
  batch → `null`; answers paired by position → `SongLookup`
  Found/Unplayable, unknown ids left out; `isPlayable(id)`
  = one `get_queue` (`unplayableText` or 404/500 → `false`); `songMatching` = one songs search for
  another service's track (length ±2 s, `TitleMatch`, the
  same `VERSION_WORDS` (instrumental, remix, live, …), a result of other artists only with the
  same folded title, credited ones first); `foldedWords` (top level) = the folding both use ("ft",
  "featuring" → "feat"); `replacementOf` = one songs search,
  length ±2 s, folded title equal, holding the old one or sharing half the shorter one's words
  (`TitleMatch`), artist id only a tiebreak; each result logged at
  `d`), `InnerTube.kt`
  (HTTP +
  `YouTubeSession` + `YouTubeException`; `stream` delegates to `YouTubeStreams.kt`, the innertubex
  extractor: signed-out and session extractors, `StreamQuality.audioQuality`, Original = session +
  premium hint; asks for songs in parts first while `YouTubeSabr.kt`'s switch is on),
  `SabrSource.kt` (a SABR
  song read like a file from any byte, PO token late; `SabrReadException`), `ClusterIndex.kt` +
  `WebmIndex.kt` (Cues) + `Mp4Index.kt` (sidx): where the parts start, for
  seeks, `WebPoTokenProvider.kt` + `PoTokenWebView.kt` + `BotGuard.kt` (PO tokens via a
  hidden WebView, page in `provider/src/androidMain/resources/po_token.html`), `YouTubeParser.kt`
  (InnerTube
  JSON → models), `YouTubeJson.kt` (JSON path helpers), `YouTubeModels.kt` (`YouTubeItem`,
  page/section/account/channel models, `YouTubeSearchFilter`, `YouTubeStream`, `SongLookup`),
  `YouTubeAccountStore.kt` (`YouTubeAccountState` + who is signed in, asked at the app's start and
  when the session, channel or account switch change: `state`, `account`, `isSignedIn`,
  `isLoggedOut`, `refresh()`),
  `YouTubeRegion.kt` (`YOUTUBE_REGIONS` from YouTube's location picker, `youTubeRegion()`: the
  `gl` sent, chosen or the device's), `YouTubeLibrary.kt` (liked-song sync both ways: pulls "Liked
  Music", `react` sends like,
  dislike or neither while signed in; `youTubeSyncSetting`), `YouTubeLinks.kt` (share links,
  `parse`/`find` read `music.youtube.com` links back into a `YouTubeLink` Song/Album/Artist/
  Playlist, `resizeArtwork`).
- test resources: `provider/src/test/resources/youtube/*.json` (captured InnerTube responses),
  `certs/*.pem`.

## Proxies (provider and app)

Provider `SourceProxy.kt` (`SourceProxy` Off/Incomplete/Ready, `sourceProxy()` reader) and
`OkHttpProxies.kt` (`OkHttpClient.Builder.proxy(source, proxy)` — HTTP proxyAuthenticator, SOCKS via
a process-wide
java.net.Authenticator keyed by proxy host:port, Incomplete = interceptor that fails every request),
`HttpClientFactory.kt` (app's Ktor setup, bound in NetworkModule), `youtube/YouTubeClients.kt`
(rebuilt per proxy with own pool; `youTubeProxy()`, `isYouTubeHost()`); `OpenSubsonicClients` keys
on
proxy too. App: `source/SourceNetworkClient.kt` (Coil routes YouTube hosts to
`YouTubeProvider.httpClient()`; a `ytimg.com` picture that answered 404 answers 404 without a
request for the rest of the run), `SongDataSource` has a YouTube upstream (
`YouTubeProvider.streamClient()`), settings `ProxySettings.kt` (section at the end of both source
pages and the Network page, its values edited on `ProxyEditorScreen.kt`; `PreviewProxySettings` is
an off proxy for previews), `network/youtube/SignInProxy.kt` (`:composeApp` `androidMain`,
androidx.webkit ProxyController override while the sign-in
screen shows; SOCKS with a username refused, Chromium can't sign in to SOCKS).
