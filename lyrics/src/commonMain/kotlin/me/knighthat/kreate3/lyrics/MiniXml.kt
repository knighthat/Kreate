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

/** The attributes of an element, found by name or by namespace and name. */
internal class XmlAttributes(
    private val raw: List<Pair<String, String>>,
    private val namespaces: Map<String, String>,
) {

    /** The value of the attribute [name] has no prefix of, `null` when it has none. */
    fun value(name: String): String? = raw.firstOrNull { it.first == name }?.second

    /** The value of the attribute [local] of the namespace [namespace], `null` when it has none. */
    fun value(namespace: String, local: String): String? = raw.firstOrNull { (name, _) ->
        name.contains(':')
                && name.substringAfter(':') == local
                && namespaces[name.substringBefore(':')] == namespace
    }?.second
}

/** What [readXml] tells of a document, in its order. Names are the elements' own, without prefix. */
internal interface XmlHandler {

    fun start(name: String, attributes: XmlAttributes)

    fun text(text: String)

    fun end(name: String)
}

/**
 * Reads XML with only what Apple's TTML and the like need: elements, attributes, text, CDATA and
 * the five named and the numeric entities. Comments, the declaration and a doctype are skipped,
 * and nothing of a doctype is ever fetched. Prefixes are resolved through `xmlns` declarations; an
 * unknown prefix just matches nothing.
 *
 * @throws IllegalArgumentException when the text isn't well formed: an element left open, an end
 * tag that closes another or text after the root
 */
internal fun readXml(source: String, handler: XmlHandler) {
    // The namespaces each open element sees, and its own name to match its end tag with
    val scopes = ArrayDeque<Map<String, String>>()
    val names = ArrayDeque<String>()
    var rootSeen = false
    var i = 0
    val length = source.length

    fun fail(message: String): Nothing = throw IllegalArgumentException("$message at $i")

    while (i < length) {
        if (source[i] != '<') {
            val next = source.indexOf('<', i).let { if (it < 0) length else it }
            val text = decodeEntities(source.substring(i, next))
            if (names.isEmpty()) {
                if (text.isNotBlank()) fail("Text outside the root")
            } else {
                handler.text(text)
            }
            i = next
            continue
        }

        when {
            source.startsWith("<!--", i) -> {
                val close = source.indexOf("-->", i + 4)
                if (close < 0) fail("Comment never closes")
                i = close + 3
            }

            source.startsWith("<![CDATA[", i) -> {
                val close = source.indexOf("]]>", i + 9)
                if (close < 0) fail("CDATA never closes")
                if (names.isNotEmpty()) handler.text(source.substring(i + 9, close))
                i = close + 3
            }

            source.startsWith("<?", i) -> {
                val close = source.indexOf("?>", i + 2)
                if (close < 0) fail("Declaration never closes")
                i = close + 2
            }

            source.startsWith("<!", i) -> {
                // A doctype, which may hold an internal subset in brackets
                var depth = 0
                var j = i + 2
                while (j < length && !(source[j] == '>' && depth == 0)) {
                    if (source[j] == '[') depth++
                    if (source[j] == ']') depth--
                    j++
                }
                if (j >= length) fail("Doctype never closes")
                i = j + 1
            }

            source.startsWith("</", i) -> {
                val close = source.indexOf('>', i)
                if (close < 0) fail("End tag never closes")
                val qName = source.substring(i + 2, close).trim()
                if (names.isEmpty() || names.removeLast() != qName) fail("Unexpected end of $qName")
                scopes.removeLast()
                handler.end(qName.substringAfter(':'))
                i = close + 1
            }

            else -> {
                var j = i + 1
                while (j < length && !source[j].isWhitespace() && source[j] != '>' && source[j] != '/') j++
                val qName = source.substring(i + 1, j)
                if (qName.isEmpty()) fail("Element without a name")

                val raw = mutableListOf<Pair<String, String>>()
                var empty = false
                while (true) {
                    while (j < length && source[j].isWhitespace()) j++
                    if (j >= length) fail("Element never closes")
                    if (source[j] == '>') {
                        j++
                        break
                    }
                    if (source[j] == '/') {
                        empty = true
                        j = source.indexOf('>', j)
                            .also { if (it < 0) fail("Element never closes") } + 1
                        break
                    }
                    val nameEnd = source.indexOf('=', j)
                    if (nameEnd < 0) fail("Attribute without a value")
                    val name = source.substring(j, nameEnd).trim()
                    var k = nameEnd + 1
                    while (k < length && source[k].isWhitespace()) k++
                    val quote = source.getOrNull(k)
                    if (quote != '"' && quote != '\'') fail("Attribute value without quotes")
                    val valueEnd = source.indexOf(quote, k + 1)
                    if (valueEnd < 0) fail("Attribute value never closes")
                    raw += name to decodeEntities(source.substring(k + 1, valueEnd))
                    j = valueEnd + 1
                }

                if (names.isEmpty() && rootSeen) fail("A second root")
                val parent = scopes.lastOrNull().orEmpty()
                val declared = raw.filter { it.first == "xmlns" || it.first.startsWith("xmlns:") }
                val scope = if (declared.isEmpty())
                    parent
                else
                    parent + declared.associate { (name, value) ->
                        name.substringAfter(
                            "xmlns:",
                            ""
                        ) to value
                    }
                rootSeen = true
                handler.start(qName.substringAfter(':'), XmlAttributes(raw, scope))
                if (empty) {
                    handler.end(qName.substringAfter(':'))
                } else {
                    scopes.addLast(scope)
                    names.addLast(qName)
                }
                i = j
            }
        }
    }
    if (names.isNotEmpty()) fail("${names.last()} never closes")
}

private val ENTITIES = Regex("&(#x[0-9A-Fa-f]+|#[0-9]+|amp|lt|gt|quot|apos);")

private fun decodeEntities(text: String): String {
    if ('&' !in text) return text
    return ENTITIES.replace(text) { match ->
        when (val entity = match.groupValues[1]) {
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos" -> "'"
            else -> {
                val code =
                    if (entity.startsWith("#x")) entity.drop(2).toIntOrNull(16) else entity.drop(1)
                        .toIntOrNull()
                code?.takeIf { it in 1..0x10FFFF }?.let { appendCodePoint(it) } ?: match.value
            }
        }
    }
}

private fun appendCodePoint(code: Int): String =
    if (code < 0x10000)
        code.toChar().toString()
    else
        (code - 0x10000).let { "${(0xD800 + (it shr 10)).toChar()}${(0xDC00 + (it and 0x3FF)).toChar()}" }
