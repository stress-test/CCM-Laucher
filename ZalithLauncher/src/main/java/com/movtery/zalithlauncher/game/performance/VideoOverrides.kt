// SPDX-License-Identifier: GPL-3.0-or-later
package com.movtery.zalithlauncher.game.performance

import java.io.File
import java.io.IOException
import java.util.Properties
import java.util.UUID

/**
 * Journal only launcher-managed video fields. The original is retained across profile
 * changes. A game-side edit that differs from the previous override becomes the new base.
 * The private journal is per game directory, including shared non-isolated versions.
 */
internal object VideoOverrides {
    fun journal(root: File, gameDir: File): File {
        val id = UUID.nameUUIDFromBytes(gameDir.canonicalPath.toByteArray(Charsets.UTF_8))
        return File(root, "ccm-video/$id.properties")
    }

    fun prepare(journal: File, profile: PerformanceProfile, current: MutableMap<String, String>) {
        if (profile == PerformanceProfile.ORIGINAL && !journal.exists()) return
        val history = Properties()
        if (journal.exists()) journal.inputStream().buffered().use { history.load(it) }
        val base = current.toMutableMap()
        // Ignore unknown keys even if the journal was modified or came from a newer version.
        val managed = PerformanceProfile.MAX.videoValues(mapOf("clouds" to "false")).keys
        for (key in managed) {
            val last = history.getProperty("applied.$key") ?: continue
            if (current[key] != last) continue
            val original = history.getProperty("original.$key")
            if (original == null) base.remove(key) else base[key] = original
        }
        val desired = profile.videoValues(base)
        val next = Properties()
        for ((key, value) in desired) {
            if (base[key] == value) continue
            base[key]?.let { next.setProperty("original.$key", it) }
            next.setProperty("applied.$key", value)
        }
        if (next != history && next.isNotEmpty()) {
            val folder = requireNotNull(journal.parentFile)
            if (!folder.isDirectory && !folder.mkdirs()) throw IOException("Video journal folder unavailable")
            val temp = File.createTempFile("ccm-video-", ".tmp", folder)
            try {
                temp.outputStream().use { out ->
                    next.store(out, "CCM video settings")
                    out.fd.sync()
                }
                if (!temp.renameTo(journal)) throw IOException("Failed to replace video journal")
            } finally {
                temp.delete()
            }
        }
        // Change the map only after a successful backup. A failed options.txt write
        // leaves the restore journal available for the next launch.
        for (key in managed) {
            val value = desired[key] ?: base[key]
            if (value == null) current.remove(key) else current[key] = value
        }
    }
}
