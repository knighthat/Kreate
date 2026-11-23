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

package me.knighthat.kreate3.source

import coil3.map.Mapper
import coil3.request.Options
import coil3.toUri
import com.eygraber.uri.Uri

/**
 * Lets Coil load a [Uri], it only knows its own address type and Android's. Register it after
 * the mappers that work on a [Uri], like [CoverFiles.Mapper].
 */
class KmpUriMapper : Mapper<Uri, coil3.Uri> {

    override fun map(data: Uri, options: Options): coil3.Uri = data.toString().toUri()
}
