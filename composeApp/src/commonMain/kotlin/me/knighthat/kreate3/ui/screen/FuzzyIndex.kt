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

package me.knighthat.kreate3.ui.screen

import io.github.likhithsj.kmatch.Fuzz
import io.github.likhithsj.kmatch.searchFold

/**
 * What a fuzzy search bar looks through: the words of every item of a list, read and folded (case,
 * accents and punctuation gone) once when the index is made, so each keystroke only scores, and
 * each distinct word of the list is scored once per search, however many items it is in.
 * Kept in memory for as long as the list it indexes, never stored.
 *
 * Each word typed has to find a word of the item, from any of its fields, that it resembles
 * ([wordScore]): so a typo in one word, words in another order, and words from different fields
 * all match, while one word in common is not enough when the others find nothing. An item that
 * contains the whole text typed comes first whatever its score, so whatever an exact search
 * keeps, this keeps too.
 *
 * @param fields what to read from an item to search in, e.g. a song's title, artists and album
 */
class FuzzyIndex<T>(private val items: List<T>, fields: List<(T) -> String>) {

    // Each item's fields, folded, one string per item
    private val haystacks: List<String> =
        items.map { item -> searchFold(fields.joinToString("\n") { it(item) }) }

    // Every distinct word of the list, once, whichever items and fields it is in
    private val vocabulary = ArrayList<String>()

    // The words of each item as indexes into [vocabulary], so a word is scored once per search
    private val wordIds: List<IntArray> = run {
        val ids = HashMap<String, Int>()
        haystacks.map { text ->
            text.split(SEPARATORS)
                .filter { it.isNotEmpty() }
                .map { word ->
                    ids.getOrPut(word) {
                        vocabulary += word
                        vocabulary.size - 1
                    }
                }
                .distinct()
                .toIntArray()
        }
    }

    /**
     * The items that contain [query] (case and accents aside), as an exact search keeps them, and
     * then those where every word of [query] resembles a word with a score of at least [cutoff]
     * of 100, the best match first. Every item for a blank [query].
     */
    fun search(query: String, cutoff: Double = DEFAULT_CUTOFF): List<T> {
        if (query.isBlank()) return items
        val folded = searchFold(query.trim())
        val typed = folded.split(SEPARATORS).filter { it.isNotEmpty() }
        if (typed.isEmpty()) return items

        // How each word typed scores against each word of the vocabulary, NaN until it is needed
        val scores = Array(typed.size) { DoubleArray(vocabulary.size) { Double.NaN } }

        val containing = ArrayList<T>()
        val scored = ArrayList<Pair<Double, T>>()
        for (index in items.indices) {
            if (folded in haystacks[index]) {
                containing += items[index]
                continue
            }
            val itemWords = wordIds[index]
            var total = 0.0
            var matched = true
            for (position in typed.indices) {
                val scoresOfWord = scores[position]
                var best = 0.0
                for (id in itemWords) {
                    var score = scoresOfWord[id]
                    if (score.isNaN()) {
                        score = wordScore(typed[position], vocabulary[id])
                        scoresOfWord[id] = score
                    }
                    if (score > best) best = score
                }
                if (best < cutoff) {
                    matched = false
                    break
                }
                total += best
            }
            if (matched) scored += (total / typed.size) to items[index]
        }
        // The sort is stable: items as good stay in the list's order
        return containing + scored.sortedByDescending { it.first }.map { it.second }
    }

    companion object {

        /** The lowest score, of 100, that counts as a match unless the setting says otherwise. */
        const val DEFAULT_CUTOFF = 80.0

        private val SEPARATORS = Regex("\\s+")

        /**
         * How much [typed] resembles [word], of 100: 100 when the word contains it, else how
         * alike the two are as a whole.
         */
        internal fun wordScore(typed: String, word: String): Double =
            if (typed in word) 100.0 else Fuzz.ratio(typed, word)
    }
}
