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

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/** A map several threads read and write; [snapshot] is what to iterate over. */
internal class ConcurrentMap<K, V> {

    private val lock = SynchronizedObject()
    private val map = HashMap<K, V>()

    fun getOrPut(key: K, create: () -> V): V = synchronized(lock) { map.getOrPut(key, create) }

    fun snapshot(): Map<K, V> = synchronized(lock) { HashMap(map) }
}

/** A set several threads read and write; [snapshot] is what to iterate over. */
internal class ConcurrentSet<T> {

    private val lock = SynchronizedObject()
    private val set = LinkedHashSet<T>()

    fun add(element: T): Boolean = synchronized(lock) { set.add(element) }

    operator fun contains(element: T): Boolean = synchronized(lock) { element in set }

    fun snapshot(): List<T> = synchronized(lock) { set.toList() }
}
