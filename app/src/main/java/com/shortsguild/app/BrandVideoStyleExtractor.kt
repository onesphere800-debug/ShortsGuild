package com.shortsguild.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlin.math.max
import kotlin.math.min

/**
 * Samples a few frames from a user-selected video and derives a reusable
 * dark background palette plus a contrasting accent colour.
 * This is local colour sampling, not AI style or layout recognition.
 */
object BrandVideoStyleExtractor {
    fun extract(context: Context, uri: Uri): Pair<List<Int>, Int> {
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val sampleTimes = listOf(0L, durationMs / 3L, (durationMs * 2L) / 3L).distinct()
            sampleTimes.forEach { time ->
                retriever.getFrameAtTime(time * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { source ->
                    val scaled = Bitmap.createScaledBitmap(source, 96, 96, true)
                    if (scaled !== source) source.recycle()
                    frames.add(scaled)
                }
            }
            require(frames.isNotEmpty()) { "Could not read frames from this video. Try another MP4." }

            var red = 0L
            var green = 0L
            var blue = 0L
            var count = 0L
            var accent = Color.WHITE
            var bestSaturation = -1.0
            frames.forEach { bitmap ->
                val stepX = max(1, bitmap.width / 16)
                val stepY = max(1, bitmap.height / 16)
                var y = 0
                while (y < bitmap.height) {
                    var x = 0
                    while (x < bitmap.width) {
                        val pixel = bitmap.getPixel(x, y)
                        val r = Color.red(pixel)
                        val g = Color.green(pixel)
                        val b = Color.blue(pixel)
                        red += r
                        green += g
                        blue += b
                        count++
                        val high = max(r, max(g, b)).toDouble()
                        val low = min(r, min(g, b)).toDouble()
                        val saturation = if (high == 0.0) 0.0 else (high - low) / high
                        if (saturation > bestSaturation && high > 90.0) {
                            bestSaturation = saturation
                            accent = Color.rgb(r, g, b)
                        }
                        x += stepX
                    }
                    y += stepY
                }
            }
            require(count > 0) { "No usable video colours were found." }
            val avgR = (red / count).toInt()
            val avgG = (green / count).toInt()
            val avgB = (blue / count).toInt()
            val backgrounds = listOf(0.42, 0.55, 0.68, 0.82).map { factor ->
                Color.rgb(
                    (avgR * factor).toInt().coerceIn(0, 255),
                    (avgG * factor).toInt().coerceIn(0, 255),
                    (avgB * factor).toInt().coerceIn(0, 255)
                )
            }
            val safeAccent = if (bestSaturation < 0.12) Color.rgb(190, 190, 255) else accent
            return backgrounds to safeAccent
        } finally {
            frames.forEach { it.recycle() }
            try { retriever.release() } catch (_: Exception) {}
        }
    }
}
