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

package me.knighthat.kreate3.provider

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/** A map several threads read and write, with the operations that look and change in one step. */
internal class ConcurrentMap<K, V : Any> {

    private val lock = SynchronizedObject()
    private val map = HashMap<K, V>()

    operator fun get(key: K): V? = synchronized(lock) { map[key] }

    /** @return the value that was there, `null` when it took [value] */
    fun putIfAbsent(key: K, value: V): V? = synchronized(lock) {
        map[key] ?: run {
            map[key] = value
            null
        }
    }

    /** @return whether [key] held [expected] and now holds [value] */
    fun replace(key: K, expected: V, value: V): Boolean = synchronized(lock) {
        if (map[key] == expected) {
            map[key] = value
            true
        } else {
            false
        }
    }

    fun remove(key: K): V? = synchronized(lock) { map.remove(key) }

    fun clear() = synchronized(lock) { map.clear() }
}

/** A count several threads change. */
internal class Counter {

    private val lock = SynchronizedObject()
    private var count = 0L

    fun get(): Long = synchronized(lock) { count }

    fun incrementAndGet(): Long = synchronized(lock) { ++count }

    fun decrementAndGet(): Long = synchronized(lock) { --count }
}
