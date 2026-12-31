package com.shortsguild.app

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import android.provider.MediaStore
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * On-device, zero-cloud-cost scene-card renderer.
 * Produces a real AVC MP4 slideshow with burned-in script text.
 * It is intentionally not described as generative AI video.
 */
object LocalShortRenderer {
    private const val WIDTH = 360
    private const val HEIGHT = 640
    private const val FPS = 15
    private const val SECONDS_PER_SCENE = 3
    private const val BIT_RATE = 1_000_000

    fun render(context: Context, script: String, brand: BrandPreset? = null): String {
        val scenes = script.split(Regex("(?<=[.!?।])\\s+|\\n+"))
            .map { it.trim() }.filter { it.isNotBlank() }.take(20)
        require(scenes.isNotEmpty()) { "Please add a script before exporting." }

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "ShortsGuild_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ShortsGuild")
        }
        val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create the video file.")
        var muxer: MediaMuxer? = null
        var outputDescriptor: android.os.ParcelFileDescriptor? = null
        var codec: MediaCodec? = null
        var muxerStarted = false
        var trackIndex = -1
        try {
            outputDescriptor = context.contentResolver.openFileDescriptor(uri, "w")
                ?: error("Could not open the video file.")
            muxer = MediaMuxer(outputDescriptor!!.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val encoder = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                .firstOrNull { info ->
                    info.isEncoder && info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) } &&
                        info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC).colorFormats.any {
                            it == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar ||
                                it == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
                        }
                } ?: error("This phone does not expose an AVC encoder with a supported YUV420 input format.")
            val supportedFormats = encoder.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC).colorFormats
            val colorFormat = when {
                supportedFormats.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar) ->
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar
                else -> MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
            }
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, WIDTH, HEIGHT).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, colorFormat)
                setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
                setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            codec = MediaCodec.createByCodecName(encoder.name)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            val info = MediaCodec.BufferInfo()
            val frame = ByteArray(WIDTH * HEIGHT * 3 / 2)
            var frameNumber = 0
            var outputDone = false
            var eosQueued = false
            val totalFrames = scenes.size * SECONDS_PER_SCENE * FPS

            while (!outputDone) {
                if (frameNumber < totalFrames) {
                    val sceneIndex = frameNumber / (SECONDS_PER_SCENE * FPS)
                    val bitmap = drawScene(scenes[sceneIndex], sceneIndex, scenes.size, brand)
                    bitmapToYuv420(bitmap, frame, colorFormat)
                    bitmap.recycle()
                    val inputIndex = codec.dequeueInputBuffer(10_000)
                    if (inputIndex >= 0) {
                        val input = codec.getInputBuffer(inputIndex) ?: error("Encoder input buffer unavailable.")
                        input.clear()
                        if (input.remaining() < frame.size) {
                            codec.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            error("This phone's video encoder input buffer is too small for a ShortsGuild frame.")
                        }
                        input.put(frame)
                        val pts = frameNumber * 1_000_000L / FPS
                        codec.queueInputBuffer(inputIndex, 0, frame.size, pts, 0)
                        frameNumber++
                    }
                } else if (!eosQueued) {
                    val inputIndex = codec.dequeueInputBuffer(10_000)
                    if (inputIndex >= 0) {
                        codec.queueInputBuffer(inputIndex, 0, 0, frameNumber * 1_000_000L / FPS, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        eosQueued = true
                    }
                }

                var outputIndex = codec.dequeueOutputBuffer(info, 10_000)
                while (outputIndex >= 0) {
                    val output = codec.getOutputBuffer(outputIndex)
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                    if (info.size > 0 && output != null) {
                        if (!muxerStarted) error("Encoder did not provide output format.")
                        output.position(info.offset)
                        output.limit(info.offset + info.size)
                        muxer.writeSampleData(trackIndex, output, info)
                    }
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    codec.releaseOutputBuffer(outputIndex, false)
                    outputIndex = codec.dequeueOutputBuffer(info, 0)
                }
                if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    trackIndex = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    muxerStarted = true
                }
            }
            return uri.toString()
        } catch (t: Throwable) {
            context.contentResolver.delete(uri, null, null)
            throw t
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { if (muxerStarted) muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
            try { outputDescriptor?.close() } catch (_: Exception) {}
        }
    }

    private fun drawScene(text: String, index: Int, count: Int, brand: BrandPreset?): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val (backgrounds, accentColor) = brand?.let { BrandPresetStore.colors(it) } ?: BrandPresetStore.colors("Midnight Violet")
        canvas.drawColor(backgrounds[index % backgrounds.size])

        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            alpha = 48
        }
        canvas.drawCircle(WIDTH - 25f, 150f, 135f, glow)
        canvas.drawCircle(25f, HEIGHT - 150f, 90f, glow.apply { alpha = 25 })

        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 14f
            letterSpacing = 0.12f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
        }
        canvas.drawText((brand?.name ?: "SHORTSGUILD").uppercase().take(22), 26f, 58f, label)

        val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = 235
            textSize = 82f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        }
        canvas.drawText("%02d".format(index + 1), 26f, 205f, numberPaint)

        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFBDB4FF.toInt()
            textSize = 16f
            letterSpacing = 0.08f
        }
        canvas.drawText("SCENE ${index + 1}  /  $count", 29f, 242f, sectionPaint)

        // Each sentence is displayed as a timed subtitle for its scene interval.
        val captionTop = 365f
        val captionBottom = 570f
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE6171928.toInt()
        }
        canvas.drawRoundRect(18f, captionTop, WIDTH - 18f, captionBottom, 22f, 22f, cardPaint)

        val captionLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFBDB4FF.toInt()
            textSize = 12f
            letterSpacing = 0.1f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
        }
        canvas.drawText("CAPTION", 34f, captionTop + 32f, captionLabel)

        val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 23f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
        val lines = wrap(text, captionPaint, WIDTH - 68f).take(5)
        val lineHeight = 31f
        var y = captionTop + 75f
        lines.forEach { line ->
            canvas.drawText(line, 34f, y, captionPaint)
            y += lineHeight
        }

        val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFA7AEC2.toInt()
            textSize = 13f
        }
        canvas.drawText((brand?.tagline ?: "Create. Grow. Repeat.").take(34), 26f, HEIGHT - 30f, footer)
        return bitmap
    }

    private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var line = ""
        words.forEach { word ->
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                lines.add(line); line = word
            } else line = candidate
        }
        if (line.isNotEmpty()) lines.add(line)
        return lines.ifEmpty { listOf(text) }.take(8)
    }

    private fun bitmapToYuv420(bitmap: Bitmap, output: ByteArray, colorFormat: Int) {
        val pixels = IntArray(WIDTH * HEIGHT)
        bitmap.getPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT)
        val ySize = WIDTH * HEIGHT
        val chromaSize = ySize / 4
        var yIndex = 0
        var chromaIndex = ySize
        val planar = colorFormat == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar
        val uPlaneStart = ySize
        val vPlaneStart = ySize + chromaSize
        for (row in 0 until HEIGHT) {
            for (col in 0 until WIDTH) {
                val c = pixels[row * WIDTH + col]
                val r = Color.red(c); val g = Color.green(c); val b = Color.blue(c)
                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                output[yIndex++] = y.coerceIn(0, 255).toByte()
                if (row % 2 == 0 && col % 2 == 0) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    if (planar) {
                        val chromaOffset = (row / 2) * (WIDTH / 2) + col / 2
                        output[uPlaneStart + chromaOffset] = u.coerceIn(0, 255).toByte()
                        output[vPlaneStart + chromaOffset] = v.coerceIn(0, 255).toByte()
                    } else {
                        output[chromaIndex++] = u.coerceIn(0, 255).toByte()
                        output[chromaIndex++] = v.coerceIn(0, 255).toByte()
                    }
                }
            }
        }
    }
}
