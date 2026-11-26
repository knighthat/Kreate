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

import org.junit.Assert.assertTrue
import org.junit.Test

class PoTokenPageTest {

    // The WebView loads the page from the module's resources, which the app's APK carries
    @Test
    fun pageIsAResourceOfTheModule() {
        val page = PoTokenWebView::class.java.classLoader!!
            .getResourceAsStream("po_token.html")!!
            .bufferedReader().use { it.readText() }

        assertTrue(page.contains("</script>"))
    }
}
