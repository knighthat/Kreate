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

package me.knighthat.kreate3.provider.youtube

import com.metrolist.innertubex.extraction.TokenProvider
import io.ktor.client.HttpClient

/**
 * Makes what mints the PO tokens playing needs, on a platform that has a way to: the WebView of
 * Android runs YouTube's BotGuard.
 */
fun interface PoTokenProviderFactory {

    /** @param client the client the minting asks YouTube with */
    fun create(client: suspend () -> HttpClient): TokenProvider
}
