// SPDX-License-Identifier: GPL-3.0-or-later
package com.movtery.zalithlauncher.game.performance

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files

class PerformanceProfileTest {
    private val max = PerformanceProfile.MAX

    @Test fun nativeAndLowResolution() {
        assertEquals(0.5, max.renderFactor(2400, 1080, 2400, 1080), 0.0)
        assertEquals(1200, max.scaledSide(2400, 0.5))
        assertEquals(1.0, max.renderFactor(2400, 1080, 960, 432), 0.0)
        assertEquals(1.0, max.renderFactor(640, 360, 640, 360), 0.0)
        assertEquals(1.0, max.renderFactor(0, 0, 0, 0), 0.0)
        assertEquals(1.0, PerformanceProfile.ORIGINAL.renderFactor(2400, 1080, 4800, 2160), 0.0)
    }

    @Test fun boundedAcrossCustomRatios() {
        for (w in 320..3840 step 16) for (h in 180..2160 step 16) {
            var previous = w
            for (profile in PerformanceProfile.values()) {
                val f = profile.renderFactor(2400, 1080, w, h)
                val x = profile.scaledSide(w, f)
                val y = profile.scaledSide(h, f)
                assertTrue(x in 2..previous && y in 2..h)
                assertTrue(x % 2 == 0 && y % 2 == 0)
                assertTrue(kotlin.math.abs(x.toDouble() / w - y.toDouble() / h) <= 1.0 / w + 1.0 / h + 1e-9)
                previous = x
            }
        }
    }

    @Test fun preservesLowerChunkDistancesAndModernBooleans() {
        val v = max.videoValues(mapOf("renderDistance" to "2", "ao" to "true"))
        assertEquals("2", v["renderDistance"])
        assertEquals("false", v["ao"])
        assertEquals("0", max.videoValues(mapOf("ao" to "2"))["ao"])
        assertEquals("false", v["enableVsync"])
        assertEquals("260", v["maxFps"])
        assertTrue(PerformanceProfile.ORIGINAL.videoValues(emptyMap()).isEmpty())
    }

    @Test fun restoreAndKeepUserEdits() = withBackup { journal ->
        val original = mapOf("renderDistance" to "16", "key_key.jump" to "key.keyboard.r", "lang" to "vi_vn", "clouds" to "true")
        val now = original.toMutableMap()
        VideoOverrides.prepare(journal, max, now).invoke()
        assertEquals("3", now["renderDistance"])
        val first = now.toMap()
        VideoOverrides.prepare(journal, max, now).invoke()
        assertEquals(first, now)
        VideoOverrides.prepare(journal, PerformanceProfile.FAST, now).invoke()
        assertEquals("5", now["renderDistance"])
        now["particles"] = "0"
        VideoOverrides.prepare(journal, PerformanceProfile.BALANCED, now).invoke()
        assertEquals("8", now["renderDistance"])
        assertEquals("true", now["clouds"])
        VideoOverrides.prepare(journal, PerformanceProfile.ORIGINAL, now).invoke()
        assertEquals(original + ("particles" to "0"), now)
    }

    @Test fun interruptedChangeCanRestoreEitherOptionsFile() = withBackup { journal ->
        val initial = mapOf("renderDistance" to "16", "particles" to "0", "lang" to "vi_vn")
        for (afterWrite in listOf(false, true)) {
            val now = initial.toMutableMap()
            VideoOverrides.prepare(journal, max, now).invoke()
            val lastSaved = now.toMutableMap()
            VideoOverrides.prepare(journal, PerformanceProfile.FAST, now) // simulate crash before completion
            val recovered = if (afterWrite) now else lastSaved
            VideoOverrides.prepare(journal, PerformanceProfile.ORIGINAL, recovered).invoke()
            assertEquals(initial, recovered)
            assertFalse(journal.exists())
        }
    }

    @Test fun manualModeHasNoSideEffects() = withBackup { journal ->
        val now = mutableMapOf("custom" to "mod:unrelated")
        VideoOverrides.prepare(journal, PerformanceProfile.ORIGINAL, now).invoke()
        assertEquals(mapOf("custom" to "mod:unrelated"), now)
        assertFalse(journal.exists())
    }

    @Test fun cannotBackUpMeansNoEdits() = withBackup { journal ->
        val now = mutableMapOf("renderDistance" to "10")
        journal.parentFile!!.writeText("not a directory")
        assertThrows(IOException::class.java) { VideoOverrides.prepare(journal, max, now) }
        assertEquals("10", now["renderDistance"])
        Unit
    }

    private inline fun withBackup(block: (File) -> Unit) {
        val root = Files.createTempDirectory("ccm-test").toFile()
        try {
            val first = VideoOverrides.journal(root, File(root, "version-a"))
            assertNotEquals(first, VideoOverrides.journal(root, File(root, "version-b")))
            block(first)
        } finally { root.deleteRecursively() }
    }
}
