package com.shortsguild.app

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Adds an on-device Hindi TTS narration track to a locally rendered MP4.
 * No network service or paid API is used.
 */
object HindiVoiceoverExporter {
    private data class WavPcm(
        val bytes: ByteArray,
        val sampleRate: Int,
        val channels: Int,
        val bitsPerSample: Int
    )
    private data class EncodedSample(val bytes: ByteArray, val ptsUs: Long, val flags: Int)

    fun render(context: Context, script: String, brand: BrandPreset? = null): String {
        AppContextHolder.context = context.applicationContext
        require(script.isNotBlank()) { "Please enter a script first." }
        val wav = File(context.cacheDir, "shortsguild_voiceover_${System.currentTimeMillis()}.wav")
        var sourceVideo: String? = null
        try {
            synthesizeHindi(context.applicationContext, script, wav)
            sourceVideo = LocalShortRenderer.render(context.applicationContext, script, brand)
            return muxVoiceover(context.applicationContext, Uri.parse(sourceVideo), wav)
        } finally {
            wav.delete()
            sourceVideo?.let { uriString ->
                try { context.contentResolver.delete(Uri.parse(uriString), null, null) } catch (_: Exception) {}
            }
        }
    }

    private fun synthesizeHindi(context: Context, text: String, output: File) {
        val ready = CountDownLatch(1)
        val finished = CountDownLatch(1)
        var engine: TextToSpeech? = null
        var initStatus = TextToSpeech.ERROR
        var synthStatus = TextToSpeech.ERROR
        val utteranceId = "shortsguild-export-${System.currentTimeMillis()}"
        try {
            engine = TextToSpeech(context.applicationContext) { status ->
                initStatus = status
                ready.countDown()
            }
            check(ready.await(30, TimeUnit.SECONDS)) { "Hindi speech engine took too long to start." }
            check(initStatus == TextToSpeech.SUCCESS) { "Could not initialise the phone's speech engine." }
            val tts = engine ?: error("Speech engine unavailable.")
            val language = tts.setLanguage(Locale("hi", "IN"))
            check(language >= TextToSpeech.LANG_AVAILABLE) {
                "Hindi voice data is not installed. Install a Hindi voice in your phone's Text-to-Speech settings."
            }
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) { if (id == utteranceId) finished.countDown() }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) { if (id == utteranceId) finished.countDown() }
                override fun onError(id: String?, errorCode: Int) { if (id == utteranceId) finished.countDown() }
            })
            synthStatus = tts.synthesizeToFile(text, Bundle(), output, utteranceId)
            check(synthStatus == TextToSpeech.SUCCESS) { "The phone could not create the Hindi voice file." }
            check(finished.await(120, TimeUnit.SECONDS)) { "Hindi voice generation timed out." }
            check(output.exists() && output.length() > 44) { "Hindi voice generation failed. Check Hindi voice data." }
        } finally {
            try { engine?.stop() } catch (_: Exception) {}
            try { engine?.shutdown() } catch (_: Exception) {}
        }
    }

    private fun muxVoiceover(context: Context, videoUri: Uri, wavFile: File): String {
        val pcm = readWav(wavFile)
        require(pcm.bitsPerSample == 16) { "This phone produced an unsupported voice audio format." }
        val audio = encodeAac(pcm)
        require(audio.second.isNotEmpty()) { "Could not encode the Hindi voiceover on this phone." }

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "ShortsGuild_Voiceover_${System.currentTimeMillis()}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ShortsGuild")
        }
        val outputUri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create the final video file.")
        var extractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        var descriptor: android.os.ParcelFileDescriptor? = null
        var started = false
        try {
            extractor = MediaExtractor()
            extractor.setDataSource(context, videoUri, null)
            val videoTrack = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: error("The rendered video track could not be found.")
            extractor.selectTrack(videoTrack)
            descriptor = context.contentResolver.openFileDescriptor(outputUri, "w")
                ?: error("Could not open the final video file.")
            muxer = MediaMuxer(descriptor.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outVideoTrack = muxer.addTrack(extractor.getTrackFormat(videoTrack))
            val outAudioTrack = muxer.addTrack(audio.first)
            muxer.start()
            started = true

            // Encoded AVC samples are normally small at 360x640; keep headroom for device variation.
            val videoBuffer = ByteBuffer.allocate(4 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            var videoPts = extractor.sampleTime
            var audioIndex = 0
            while (videoPts >= 0 || audioIndex < audio.second.size) {
                val takeVideo = videoPts >= 0 &&
                    (audioIndex >= audio.second.size || videoPts <= audio.second[audioIndex].ptsUs)
                if (takeVideo) {
                    videoBuffer.clear()
                    val size = extractor.readSampleData(videoBuffer, 0)
                    if (size < 0) {
                        videoPts = -1L
                    } else {
                        info.set(0, size, videoPts, extractor.sampleFlags)
                        videoBuffer.position(0)
                        videoBuffer.limit(size)
                        muxer.writeSampleData(outVideoTrack, videoBuffer, info)
                        extractor.advance()
                        videoPts = extractor.sampleTime
                    }
                } else {
                    val sample = audio.second[audioIndex++]
                    val buffer = ByteBuffer.wrap(sample.bytes)
                    info.set(0, sample.bytes.size, sample.ptsUs, sample.flags)
                    muxer.writeSampleData(outAudioTrack, buffer, info)
                }
            }
            return outputUri.toString()
        } catch (t: Throwable) {
            context.contentResolver.delete(outputUri, null, null)
            throw t
        } finally {
            try { extractor?.release() } catch (_: Exception) {}
            try { if (started) muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
            try { descriptor?.close() } catch (_: Exception) {}
        }
    }

    private fun readWav(file: File): WavPcm {
        val data = file.readBytes()
        require(data.size >= 44 && String(data, 0, 4) == "RIFF" && String(data, 8, 4) == "WAVE") {
            "The phone returned an invalid voice audio file."
        }
        var offset = 12
        var sampleRate = 0
        var channels = 0
        var bits = 0
        var pcm: ByteArray? = null
        while (offset + 8 <= data.size) {
            val id = String(data, offset, 4)
            val size = ByteBuffer.wrap(data, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            val start = offset + 8
            if (size < 0 || start + size > data.size) break
            if (id == "fmt " && size >= 16) {
                val fmt = ByteBuffer.wrap(data, start, size).order(ByteOrder.LITTLE_ENDIAN)
                val encoding = fmt.short.toInt() and 0xffff
                channels = fmt.short.toInt() and 0xffff
                sampleRate = fmt.int
                fmt.int
                fmt.short
                bits = fmt.short.toInt() and 0xffff
                require(encoding == 1) { "Hindi voice output is not uncompressed PCM." }
            } else if (id == "data") {
                pcm = data.copyOfRange(start, start + size)
            }
            offset = start + size + (size and 1)
        }
        val bytes = pcm ?: error("No PCM audio data was found in the Hindi voice file.")
        require(sampleRate > 0 && channels in 1..2) { "Unsupported Hindi voice audio settings." }
        return WavPcm(bytes, sampleRate, channels, bits)
    }

    private fun encodeAac(pcm: WavPcm): Pair<MediaFormat, List<EncodedSample>> {
        val sampleRate = pcm.sampleRate
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 64000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val samples = mutableListOf<EncodedSample>()
        var outputFormat: MediaFormat? = null
        var inputOffset = 0
        var inputEos = false
        var outputEos = false
        val bytesPerFrame = pcm.channels * 2
        val totalFrames = pcm.bytes.size / bytesPerFrame
        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()
            val info = MediaCodec.BufferInfo()
            while (!outputEos) {
                if (!inputEos) {
                    val inputIndex = encoder.dequeueInputBuffer(10000)
                    if (inputIndex >= 0) {
                        val input = encoder.getInputBuffer(inputIndex) ?: error("AAC input buffer unavailable.")
                        input.clear()
                        val remainingFrames = totalFrames - inputOffset / bytesPerFrame
                        val maxFrames = input.remaining() / bytesPerFrame
                        val frames = minOf(remainingFrames, maxFrames)
                        if (frames > 0) {
                            val chunkBytes = frames * bytesPerFrame
                            if (pcm.channels == 1) {
                                input.put(pcm.bytes, inputOffset, chunkBytes)
                            } else {
                                var p = inputOffset
                                repeat(frames) {
                                    val left = ((pcm.bytes[p].toInt() and 0xff) or (pcm.bytes[p + 1].toInt() shl 8)).toShort().toInt()
                                    val right = ((pcm.bytes[p + 2].toInt() and 0xff) or (pcm.bytes[p + 3].toInt() shl 8)).toShort().toInt()
                                    val mono = ((left + right) / 2).toShort()
                                    input.put(mono.toByte())
                                    input.put((mono.toInt() shr 8).toByte())
                                    p += 4
                                }
                            }
                            val pts = (inputOffset / bytesPerFrame).toLong() * 1_000_000L / sampleRate
                            encoder.queueInputBuffer(inputIndex, 0, if (pcm.channels == 1) chunkBytes else frames * 2, pts, 0)
                            inputOffset += chunkBytes
                        } else {
                            encoder.queueInputBuffer(inputIndex, 0, 0, totalFrames.toLong() * 1_000_000L / sampleRate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputEos = true
                        }
                    }
                }
                var outIndex = encoder.dequeueOutputBuffer(info, 10000)
                while (outIndex >= 0) {
                    val out = encoder.getOutputBuffer(outIndex)
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                    if (info.size > 0 && out != null) {
                        val copy = ByteArray(info.size)
                        out.position(info.offset)
                        out.limit(info.offset + info.size)
                        out.get(copy)
                        samples.add(EncodedSample(copy, info.presentationTimeUs, 0))
                    }
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputEos = true
                    encoder.releaseOutputBuffer(outIndex, false)
                    outIndex = encoder.dequeueOutputBuffer(info, 0)
                }
                if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) outputFormat = encoder.outputFormat
            }
            return (outputFormat ?: error("AAC encoder did not provide an output format.")) to samples
        } finally {
            try { encoder.stop() } catch (_: Exception) {}
            encoder.release()
        }
    }
}
