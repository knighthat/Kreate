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

package me.knighthat.kreate3.preferences

import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Every secret of the app, like passwords, API keys and account names. Values belong to the
 * active profile, except the device's (see the Device section).
 *
 * Anything that lets someone sign in as the user, or tells who they are on a service, goes here,
 * never in [Preferences]. Names are stored on disk, never rename a secret.
 */
object Secrets : KoinComponent {

    private val store: SecretStore by inject()

    /** Username on the OpenSubsonic server, used when [Preferences.OPEN_SUBSONIC_AUTH] is `PASSWORD`. */
    val OPEN_SUBSONIC_USERNAME by lazy { store.secret("open_subsonic_username") }

    /** Password of the OpenSubsonic server, used when [Preferences.OPEN_SUBSONIC_AUTH] is `PASSWORD`. */
    val OPEN_SUBSONIC_PASSWORD by lazy { store.secret("open_subsonic_password") }

    /** Replaces the username and password, used when [Preferences.OPEN_SUBSONIC_AUTH] is `API_KEY`. */
    val OPEN_SUBSONIC_API_KEY by lazy { store.secret("open_subsonic_api_key") }

    /**
     * Cookies of the YouTube session the user signed in to, as a `Cookie` header. Empty while
     * nobody is signed in. They are a whole Google session, keep them out of logs and addresses.
     */
    val YOUTUBE_COOKIES by lazy { store.secret("youtube_cookies") }

    /**
     * Page id of the YouTube channel the signed in user acts as, when their Google account has
     * several (brand accounts). Empty for the account's own channel. It only picks a channel, the
     * session itself is [YOUTUBE_COOKIES].
     */
    val YOUTUBE_PAGE_ID by lazy { store.secret("youtube_page_id") }

    /**
     * The kind of proxy of [Preferences.YOUTUBE_PROXY_ENABLED], the name of a `ProxyType`,
     * read with `ProxyType.of`. A proxy's address is kept here to stay out of backups.
     */
    val YOUTUBE_PROXY_TYPE by lazy { store.secret("youtube_proxy_type") }

    /** Host name or IP address of the proxy of [Preferences.YOUTUBE_PROXY_ENABLED]. */
    val YOUTUBE_PROXY_HOST by lazy { store.secret("youtube_proxy_host") }

    /** Port of the proxy of [Preferences.YOUTUBE_PROXY_ENABLED], as text. */
    val YOUTUBE_PROXY_PORT by lazy { store.secret("youtube_proxy_port") }

    /** Like [YOUTUBE_PROXY_TYPE], for [Preferences.OPEN_SUBSONIC_PROXY_ENABLED]. */
    val OPEN_SUBSONIC_PROXY_TYPE by lazy { store.secret("open_subsonic_proxy_type") }

    /** Like [YOUTUBE_PROXY_HOST], for [Preferences.OPEN_SUBSONIC_PROXY_ENABLED]. */
    val OPEN_SUBSONIC_PROXY_HOST by lazy { store.secret("open_subsonic_proxy_host") }

    /** Like [YOUTUBE_PROXY_PORT], for [Preferences.OPEN_SUBSONIC_PROXY_ENABLED]. */
    val OPEN_SUBSONIC_PROXY_PORT by lazy { store.secret("open_subsonic_proxy_port") }

    /** Like [YOUTUBE_PROXY_TYPE], for [Preferences.NETWORK_PROXY_ENABLED]. */
    val NETWORK_PROXY_TYPE by lazy { store.secret("network_proxy_type") }

    /** Like [YOUTUBE_PROXY_HOST], for [Preferences.NETWORK_PROXY_ENABLED]. */
    val NETWORK_PROXY_HOST by lazy { store.secret("network_proxy_host") }

    /** Like [YOUTUBE_PROXY_PORT], for [Preferences.NETWORK_PROXY_ENABLED]. */
    val NETWORK_PROXY_PORT by lazy { store.secret("network_proxy_port") }

    /**
     * Username on the proxy of [Preferences.YOUTUBE_PROXY_ENABLED], empty for a proxy that
     * needs no sign in.
     */
    val YOUTUBE_PROXY_USERNAME by lazy { store.secret("youtube_proxy_username") }

    /** Password of [YOUTUBE_PROXY_USERNAME]. */
    val YOUTUBE_PROXY_PASSWORD by lazy { store.secret("youtube_proxy_password") }

    /** Like [YOUTUBE_PROXY_USERNAME], for [Preferences.OPEN_SUBSONIC_PROXY_ENABLED]. */
    val OPEN_SUBSONIC_PROXY_USERNAME by lazy { store.secret("open_subsonic_proxy_username") }

    /** Password of [OPEN_SUBSONIC_PROXY_USERNAME]. */
    val OPEN_SUBSONIC_PROXY_PASSWORD by lazy { store.secret("open_subsonic_proxy_password") }

    /** Username on the Jellyfin server, to show who is signed in. The password is not kept. */
    val JELLYFIN_USERNAME by lazy { store.secret("jellyfin_username") }

    /** Id of the signed in user on the Jellyfin server. */
    val JELLYFIN_USER_ID by lazy { store.secret("jellyfin_user_id") }

    /** Token of the sign in to the Jellyfin server, empty while nobody is signed in. */
    val JELLYFIN_TOKEN by lazy { store.secret("jellyfin_token") }

    /** The id this profile presents itself to the Jellyfin server with, made at its first use. */
    val JELLYFIN_DEVICE_ID by lazy { store.secret("jellyfin_device_id") }

    /** Like [YOUTUBE_PROXY_TYPE], for [Preferences.JELLYFIN_PROXY_ENABLED]. */
    val JELLYFIN_PROXY_TYPE by lazy { store.secret("jellyfin_proxy_type") }

    /** Like [YOUTUBE_PROXY_HOST], for [Preferences.JELLYFIN_PROXY_ENABLED]. */
    val JELLYFIN_PROXY_HOST by lazy { store.secret("jellyfin_proxy_host") }

    /** Like [YOUTUBE_PROXY_PORT], for [Preferences.JELLYFIN_PROXY_ENABLED]. */
    val JELLYFIN_PROXY_PORT by lazy { store.secret("jellyfin_proxy_port") }

    /** Like [YOUTUBE_PROXY_USERNAME], for [Preferences.JELLYFIN_PROXY_ENABLED]. */
    val JELLYFIN_PROXY_USERNAME by lazy { store.secret("jellyfin_proxy_username") }

    /** Password of [JELLYFIN_PROXY_USERNAME]. */
    val JELLYFIN_PROXY_PASSWORD by lazy { store.secret("jellyfin_proxy_password") }

    /** Like [YOUTUBE_PROXY_USERNAME], for [Preferences.NETWORK_PROXY_ENABLED]. */
    val NETWORK_PROXY_USERNAME by lazy { store.secret("network_proxy_username") }

    /** Password of [NETWORK_PROXY_USERNAME]. */
    val NETWORK_PROXY_PASSWORD by lazy { store.secret("network_proxy_password") }

    /**
     * OAuth2 token Discord gave the app when the user signed in, sent as `Bearer` to set their
     * presence. Empty while nobody is signed in. It runs out at [DISCORD_TOKEN_EXPIRES], then
     * [DISCORD_REFRESH_TOKEN] gets a new one.
     */
    val DISCORD_ACCESS_TOKEN by lazy { store.secret("discord_access_token") }

    /** Trades for a new [DISCORD_ACCESS_TOKEN], Discord gives a new one each time. */
    val DISCORD_REFRESH_TOKEN by lazy { store.secret("discord_refresh_token") }

    /** When [DISCORD_ACCESS_TOKEN] runs out, in seconds since the epoch, as text. */
    val DISCORD_TOKEN_EXPIRES by lazy { store.secret("discord_token_expires") }

    /**
     * The user token listens are sent to ListenBrainz with, copied from its settings page. Empty
     * while nobody is signed in.
     */
    val LISTENBRAINZ_TOKEN by lazy { store.secret("listenbrainz_token") }

    /** Name of the ListenBrainz account [LISTENBRAINZ_TOKEN] belongs to; personal, never logged. */
    val LISTENBRAINZ_USER by lazy { store.secret("listenbrainz_user") }

    /**
     * Signs the user's requests to Last.fm, from its sign in page; it doesn't run out. Empty while
     * nobody is signed in. Only the patreon build signs in.
     */
    val LASTFM_SESSION_KEY by lazy { store.secret("lastfm_session_key") }

    /** Name of the Last.fm account [LASTFM_SESSION_KEY] belongs to; personal, never logged. */
    val LASTFM_USER by lazy { store.secret("lastfm_user") }

    //<editor-fold defaultstate="collapsed" desc="Device">
    // Belong to the device, not a profile: the same for every profile, kept through resets

    /**
     * Kreate API's token from the Patreon sign in (a JWT), sent as `Bearer`. Empty while nobody is
     * signed in. Only the patreon build signs in.
     */
    val PATREON_TOKEN by lazy { store.secret("patreon_token", device = true) }

    /**
     * Trades for a new [PATREON_TOKEN], replaced by every refresh. Anyone with it can sign in as
     * the user.
     */
    val PATREON_REFRESH by lazy { store.secret("patreon_refresh", device = true) }

    /** Who signed in to Patreon, as `PatreonProfile.encode` writes it; personal, never logged. */
    val PATREON_PROFILE by lazy { store.secret("patreon_profile", device = true) }
    //</editor-fold>

    /**
     * Deletes every secret of the active profile: it is signed out of everything. The device's
     * stay. Nothing is told
     * to the services, a sign out that should tell one does so first.
     *
     * @return `false` when it couldn't be saved, which is reported and changes nothing
     */
    suspend fun clearAll(): Boolean = store.clearAll()
}
