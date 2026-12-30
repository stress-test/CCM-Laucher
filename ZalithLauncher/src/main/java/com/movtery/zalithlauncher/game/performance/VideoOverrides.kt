// SPDX-License-Identifier: GPL-3.0-or-later
package com.movtery.zalithlauncher.game.performance

import java.io.File
import java.io.IOException
import java.util.Properties
import java.util.UUID

/** Only CCM-owned video fields are tracked. Each isolated game directory gets its own journal. */
internal object VideoOverrides {
    fun journal(root: File, gameDir: File): File {
        val id = UUID.nameUUIDFromBytes(gameDir.canonicalPath.toByteArray(Charsets.UTF_8))
        return File(root, "ccm-video/$id.properties")
    }

    private fun writeBackup(journal: File, data: Properties) {
        val folder = requireNotNull(journal.parentFile)
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("Video journal folder unavailable")
        val temp = File.createTempFile("ccm-video-", ".tmp", folder)
        try {
            temp.outputStream().use { out ->
                data.store(out, "CCM video settings")
                out.fd.sync()
            }
            if (!temp.renameTo(journal)) throw IOException("Failed to replace video journal")
        } finally {
            temp.delete()
        }
    }

    /**
     * Returns a completion callback. Keep both the last committed fields and any pending
     * overrides until the atomic options.txt replacement succeeds. Interrupted launches
     * can then recover either version of the file. Preserve unrelated and user-edited keys.
     */
    fun prepare(journal: File, profile: PerformanceProfile, current: MutableMap<String, String>): () -> Unit {
        if (profile == PerformanceProfile.ORIGINAL && !journal.exists()) return {}
        val history = Properties()
        if (journal.exists()) journal.inputStream().buffered().use { history.load(it) }
        val base = current.toMutableMap()
        val managed = PerformanceProfile.MAX.videoValues(mapOf("clouds" to "false")).keys
        val previous = Properties()
        for (key in managed) {
            val value = current[key] ?: continue
            val prefix = when (value) {
                history.getProperty("applied.$key") -> ""
                history.getProperty("prior.applied.$key") -> "prior."
                else -> continue
            }
            val original = history.getProperty("${prefix}original.$key")
            if (original == null) base.remove(key) else {
                base[key] = original
                previous.setProperty("prior.original.$key", original)
            }
            previous.setProperty("prior.applied.$key", value)
        }
        val desired = profile.videoValues(base)
        val next = Properties()
        for ((key, value) in desired) {
            if (base[key] == value) continue
            base[key]?.let { next.setProperty("original.$key", it) }
            next.setProperty("applied.$key", value)
        }
        if (next != history && next.isNotEmpty()) {
            writeBackup(journal, Properties().apply { putAll(previous); putAll(next) })
        }
        for (key in managed) {
            val value = desired[key] ?: base[key]
            if (value == null) current.remove(key) else current[key] = value
        }
        return {
            if (next.isEmpty()) {
                journal.delete()
            } else if (next != history && previous.isNotEmpty()) {
                writeBackup(journal, next)
            }
        }
    }
}
