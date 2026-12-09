package com.metrolist.innertubex

import com.metrolist.innertubex.models.YouTubeLocale
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InnerTubeIsolatedSessionTest {
    @Test
    fun isolatedSessionCopiesOneSnapshotDuringConcurrentUpdates() {
        val client = HttpClient(MockEngine { error("No network expected") })
        val innerTube = InnerTube(client)
        innerTube.locale = YouTubeLocale("US", "en-0")
        innerTube.regionOverrideActive = true
        innerTube.visitorData = "0"
        val running = AtomicBoolean(true)
        val started = CountDownLatch(1)
        val writer =
            thread(name = "isolated-session-writer") {
                var index = 0
                while (running.get()) {
                    index++
                    innerTube.locale = YouTubeLocale("US", "en-$index")
                    innerTube.regionOverrideActive = index % 2 == 0
                    innerTube.visitorData = index.toString()
                    started.countDown()
                    Thread.yield()
                }
            }
        try {
            started.await()
            repeat(64) {
                val isolated = innerTube.createIsolatedSession(includeAccount = false)
                try {
                    val snapshot = isolated.sessionSnapshot()
                    val localeIndex =
                        snapshot.locale.hl
                            .substringAfter("en-")
                            .toInt()
                    val visitorIndex = requireNotNull(snapshot.visitorData).toInt()
                    // The writer advances locale, then region, then visitor. These are its only possible snapshots.
                    assertTrue(visitorIndex == localeIndex || visitorIndex == localeIndex - 1)
                    if (visitorIndex == localeIndex) assertEquals(localeIndex % 2 == 0, snapshot.regionOverrideActive)
                } finally {
                    isolated.close()
                }
            }
        } finally {
            running.set(false)
            writer.join()
            innerTube.close()
            client.close()
        }
    }
}
