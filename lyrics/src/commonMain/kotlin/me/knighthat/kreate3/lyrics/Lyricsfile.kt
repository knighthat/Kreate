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
package me.knighthat.kreate3.lyrics

private val ITEM = Regex("""^(\s*)- (\w+):\s*(.*)$""")
private val KEY = Regex("""^(\s*)(\w+):\s*(.*)$""")

private class Timed(var text: String = "", var start: Long? = null, var end: Long? = null)

/**
 * Turns the `lyricsfile` of an LRCLIB entry, YAML with a `lines:` list whose entries have `text`,
 * `start_ms`, `end_ms` and `words` (each with `text` and `start_ms`), into enhanced LRC:
 *
 * ```
 * [00:10.960]<00:10.960>Slip <00:11.639>away, <00:14.652>gone<00:15.880>
 * ```
 *
 * Only that shape is read, not YAML in general.
 *
 * @return `null` when no line has a timed word
 */
internal fun lyricsfileToLrc(yaml: String): String? {
    val lines = mutableListOf<Pair<Timed, List<Timed>>>()
    var inLines = false
    var lineIndent = -1
    var line: Timed? = null
    var words = mutableListOf<Timed>()
    var word: Timed? = null
    var inWords = false

    fun finishLine() {
        line?.let { lines += it to words }
        line = null
        words = mutableListOf()
        word = null
        inWords = false
    }

    for (raw in yaml.lines()) {
        if (!inLines) {
            inLines = raw.trimEnd() == "lines:"
            continue
        }
        if (raw.isBlank()) continue
        if (!raw.startsWith(" ") && !raw.startsWith("- ")) break

        val item = ITEM.matchEntire(raw)
        val key = item ?: KEY.matchEntire(raw) ?: continue
        val indent = key.groupValues[1].length + if (item != null) 2 else 0
        val name = key.groupValues[2]
        val value = key.groupValues[3].yamlScalar()

        if (item != null) {
            if (lineIndent < 0) lineIndent = key.groupValues[1].length
            if (key.groupValues[1].length <= lineIndent) {
                finishLine()
                line = Timed()
            } else {
                word = Timed().also { words += it }
            }
        }
        val target = if (inWords && indent > lineIndent + 2) word else line
        when (name) {
            "text" -> target?.text = value
            "start_ms" -> target?.start = value.toLongOrNull()
            "end_ms" -> target?.end = value.toLongOrNull()
            "words" -> inWords = true
        }
    }
    finishLine()

    val out = lines.mapNotNull { (l, w) ->
        val start = l.start ?: w.firstOrNull()?.start ?: return@mapNotNull null
        val timed = w.filter { it.start != null && it.text.isNotEmpty() }
        if (timed.isEmpty())
            return@mapNotNull "[${start.clock()}]${l.text}"

        buildString {
            append('[').append(start.clock()).append(']')
            timed.forEach { append('<').append(it.start!!.clock()).append('>').append(it.text) }
            l.end?.let { append('<').append(it.clock()).append('>') }
        }
    }
    return out.takeIf { lines.any { (_, w) -> w.any { it.start != null } } }
        ?.joinToString("\n")
}

private fun Long.clock(): String {
    val minutes = this / 60_000
    val seconds = this / 1_000 % 60
    val millis = this % 1_000
    return "${minutes.toString().padStart(2, '0')}:" +
            "${seconds.toString().padStart(2, '0')}." +
            millis.toString().padStart(3, '0')
}

/** A plain, 'single quoted' or "double quoted" YAML scalar, on one line. */
private fun String.yamlScalar(): String = when {
    length >= 2 && first() == '\'' && last() == '\'' -> substring(1, length - 1).replace("''", "'")
    length >= 2 && first() == '"' && last() == '"' -> substring(1, length - 1).unescapeDouble()
    else -> this
}

private fun String.unescapeDouble(): String = buildString {
    var i = 0
    while (i < this@unescapeDouble.length) {
        val c = this@unescapeDouble[i]
        if (c != '\\' || i + 1 >= this@unescapeDouble.length) {
            append(c)
            i++
            continue
        }
        val next = this@unescapeDouble[i + 1]
        i += 2
        when (next) {
            'n' -> append('\n')
            't' -> append('\t')
            'u' -> {
                val hex = this@unescapeDouble.substring(i, minOf(i + 4, this@unescapeDouble.length))
                hex.toIntOrNull(16)?.let { append(it.toChar()) }
                i += hex.length
            }

            else -> append(next)
        }
    }
}
