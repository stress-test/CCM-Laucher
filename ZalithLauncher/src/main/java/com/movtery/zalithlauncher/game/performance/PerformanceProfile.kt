// SPDX-License-Identifier: GPL-3.0-or-later
package com.movtery.zalithlauncher.game.performance

import kotlin.math.roundToInt

/** Upper bounds only. A player's lower resolution or chunk distance wins. */
enum class PerformanceProfile(val scale: Int, val chunks: Int) {
    ORIGINAL(100, 0),
    BALANCED(80, 8),
    FAST(65, 5),
    MAX(50, 3);

    /** Use the same factor on both axes, including for custom aspect ratios. */
    fun renderFactor(screenWidth: Int, screenHeight: Int, width: Int, height: Int): Double {
        if (this == ORIGINAL || minOf(screenWidth, screenHeight, width, height) <= 0) return 1.0
        val native = minOf(screenWidth.toDouble() / width, screenHeight.toDouble() / height)
        // Leave room for menus and labels on lower resolution phones.
        val floor = maxOf(360.0 / minOf(width, height), 640.0 / maxOf(width, height))
        return (native * scale / 100.0).coerceAtLeast(floor).coerceAtMost(1.0)
    }

    fun scaledSide(side: Int, factor: Double): Int =
        if (factor >= 1.0 || side < 2) side
        else ((side * factor / 2.0).roundToInt() * 2).coerceIn(2, side)

    internal fun videoValues(base: Map<String, String>): Map<String, String> {
        if (this == ORIGINAL) return emptyMap()
        fun cap(key: String, limit: Int): String =
            (base[key]?.toIntOrNull()?.takeIf { it > 0 }?.coerceAtMost(limit) ?: limit).toString()

        return buildMap {
            put("renderDistance", cap("renderDistance", chunks))
            put("simulationDistance", cap("simulationDistance", maxOf(5, chunks)))
            if (this@PerformanceProfile == BALANCED) return@buildMap
            put("maxFps", "260")
            put("enableVsync", "false")
            put("graphicsMode", "0")
            put("fancyGraphics", "false")
            put("entityShadows", "false")
            put("renderClouds", "false")
            if ("clouds" in base) put("clouds", "false")
            put("particles", if (this@PerformanceProfile == MAX || base["particles"] == "2") "2" else "1")
            if (this@PerformanceProfile == MAX) {
                put("ao", if (base["ao"]?.toIntOrNull() != null) "0" else "false")
                put("biomeBlendRadius", "0")
                put("mipmapLevels", "0")
                val distance = base["entityDistanceScaling"]?.toDoubleOrNull()
                if (distance == null || distance > 0.5) put("entityDistanceScaling", "0.5")
            }
        }
    }
}
