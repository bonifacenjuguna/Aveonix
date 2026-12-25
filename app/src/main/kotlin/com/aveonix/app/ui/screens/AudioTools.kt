package com.aveonix.app.ui.screens

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteOrder

/** Decodes the sound between two times to 16-bit samples, whatever the file type. */
internal fun decodeAudio(
    file: File, fromUs: Long, toUs: Long, stop: () -> Boolean,
    chunk: (samples: ShortArray, rate: Int, channels: Int, timeUs: Long) -> Unit,
) {
    val extractor = MediaExtractor()
    var codec: MediaCodec? = null
    try {
        extractor.setDataSource(file.path)
        val track = (0 until extractor.trackCount).first {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")
        }
        val format = extractor.getTrackFormat(track)
        extractor.selectTrack(track)
        extractor.seekTo(fromUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        val decoder = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        codec = decoder
        decoder.configure(format, null, null, 0)
        decoder.start()
        val info = MediaCodec.BufferInfo()
        var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        var floats = false
        var fed = false
        while (!stop()) {
            if (!fed) {
                val slot = decoder.dequeueInputBuffer(10_000)
                if (slot >= 0) {
                    val size = extractor.readSampleData(decoder.getInputBuffer(slot)!!, 0)
                    if (size < 0 || extractor.sampleTime > toUs) {
                        decoder.queueInputBuffer(slot, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        fed = true
                    } else {
                        decoder.queueInputBuffer(slot, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val out = decoder.dequeueOutputBuffer(info, 10_000)
            if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val now = decoder.outputFormat
                rate = now.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                channels = now.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                floats = now.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                    now.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
            } else if (out >= 0) {
                if (info.size > 0) {
                    val buffer = decoder.getOutputBuffer(out)!!
                    buffer.position(info.offset)
                    buffer.limit(info.offset + info.size)
                    val data = buffer.order(ByteOrder.nativeOrder())
                    val samples = if (floats) {
                        val f = data.asFloatBuffer()
                        ShortArray(f.remaining()) { (f.get().coerceIn(-1f, 1f) * 32767).toInt().toShort() }
                    } else {
                        val s = data.asShortBuffer()
                        ShortArray(s.remaining()).also { s.get(it) }
                    }
                    // Keep only the frames inside the chosen times.
                    val frames = samples.size / channels
                    val first = ((fromUs - info.presentationTimeUs) * rate / 1_000_000).coerceIn(0L, frames.toLong()).toInt()
                    val last = ((toUs - info.presentationTimeUs) * rate / 1_000_000).coerceIn(0L, frames.toLong()).toInt()
                    if (last > first) {
                        chunk(
                            samples.copyOfRange(first * channels, last * channels), rate, channels,
                            info.presentationTimeUs + first * 1_000_000L / rate,
                        )
                    }
                }
                decoder.releaseOutputBuffer(out, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
        }
    } finally {
        runCatching { codec?.stop() }
        codec?.release()
        extractor.release()
    }
}

/** Writes the chosen part with its effects. Without [into], a new M4A beside the original. */
internal fun exportAudio(
    source: File, fromUs: Long, toUs: Long, fx: Fx, peak: Float, into: File? = null,
    name: String = "${source.nameWithoutExtension} (edited)", type: String = "m4a", kbps: Int = 192,
    stop: () -> Boolean = { false },
    progress: (Float) -> Unit,
): File? {
    var number = 1
    var target = into ?: File(source.parentFile, "$name.$type")
    while (into == null && target.exists()) target = File(source.parentFile, "$name (${++number}).$type")
    var encoder: MediaCodec? = null
    var muxer: MediaMuxer? = null
    var track = -1
    var written = false
    var raw: java.io.RandomAccessFile? = null
    var lame = 0L
    val info = MediaCodec.BufferInfo()

    /** Moves finished AAC data into the file. With [end] it waits for the last piece. */
    fun drain(end: Boolean) {
        val codec = encoder ?: return
        var waits = 0
        while (true) {
            val out = codec.dequeueOutputBuffer(info, if (end) 10_000L else 0L)
            if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                track = muxer!!.addTrack(codec.outputFormat)
                muxer!!.start()
            } else if (out >= 0) {
                if (type == "flac" && info.size > 0) {
                    val data = codec.getOutputBuffer(out)!!
                    val bytes = ByteArray(info.size)
                    data.position(info.offset)
                    data.get(bytes)
                    raw!!.write(bytes)
                    written = true
                }
                if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && track >= 0) {
                    muxer!!.writeSampleData(track, codec.getOutputBuffer(out)!!, info)
                    written = true
                }
                codec.releaseOutputBuffer(out, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            } else if (!end || ++waits > 500) {
                return
            }
        }
    }

    val ok = runCatching {
        var rate = 0
        var channels = 0
        var frames = 0L
        var rack: Rack? = null
        var position = 0.0 // next source frame to read, within the current chunk
        var last = FloatArray(2)
        var read = 0L
        val feed = { samples: ShortArray, inRate: Int, inChannels: Int ->
            if (rack == null) {
                rate = inRate
                channels = minOf(inChannels, 2)
                val mime = if (type == "flac") MediaFormat.MIMETYPE_AUDIO_FLAC else MediaFormat.MIMETYPE_AUDIO_AAC
                val format = MediaFormat.createAudioFormat(mime, rate, channels).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, kbps * 1000)
                }
                if (type == "mp3") lame = Mp3.open(rate, channels, kbps).also { check(it != 0L) }
                if (type != "wav" && type != "mp3") encoder = MediaCodec.createEncoderByType(mime).apply {
                    configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    start()
                }
                if (type == "m4a") muxer = MediaMuxer(target.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                else raw = java.io.RandomAccessFile(target, "rw").apply { setLength(0); if (type == "wav") seek(44) }
                rack = Rack(fx, rate, channels, ((toUs - fromUs) / 1e6 * rate / fx.speed).toLong(), peak)
            }
            val count = samples.size / inChannels
            var shaped = ShortArray(((count / fx.speed).toInt() + 2) * channels)
            var size = 0
            val frame = FloatArray(2)
            while (position < count - 1) {
                val i = kotlin.math.floor(position).toInt()
                val part = (position - i).toFloat()
                for (c in 0 until channels) {
                    val a = if (i < 0) last[c] else samples[i * inChannels + c] / 32768f
                    val b = samples[(i + 1) * inChannels + c] / 32768f
                    frame[c] = a + (b - a) * part
                }
                rack!!.run(frame)
                for (c in 0 until channels) shaped[size++] = (frame[c] * 32767).toInt().coerceIn(-32768, 32767).toShort()
                position += fx.speed
            }
            position -= count
            if (count > 0) for (c in 0 until channels) last[c] = samples[(count - 1) * inChannels + c] / 32768f
            read += count
            shaped = shaped.copyOf(size)
            var done = 0
            if (type == "mp3") {
                raw!!.write(Mp3.encode(lame, shaped))
                done = shaped.size
                written = true
            }
            if (type == "wav") {
                val bytes = java.nio.ByteBuffer.allocate(shaped.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                bytes.asShortBuffer().put(shaped)
                raw!!.write(bytes.array())
                frames += shaped.size / channels
                done = shaped.size
                written = true
            }
            while (done < shaped.size) {
                val codec = encoder!!
                val slot = codec.dequeueInputBuffer(10_000)
                if (slot >= 0) {
                    val buffer = codec.getInputBuffer(slot)!!.order(ByteOrder.nativeOrder())
                    buffer.clear()
                    val take = minOf(shaped.size - done, buffer.remaining() / 2 / channels * channels)
                    buffer.asShortBuffer().put(shaped, done, take)
                    codec.queueInputBuffer(slot, 0, take * 2, frames * 1_000_000 / rate, 0)
                    done += take
                    frames += take / channels
                }
                drain(false)
            }
            progress((read * 1e6f / rate / (toUs - fromUs)).coerceIn(0f, 1f))
        }
        if (fx.reverse) {
            // Read five-second blocks from the end and turn each one round.
            var high = toUs
            while (high > fromUs && !stop()) {
                val bottom = maxOf(fromUs, high - 5_000_000)
                val parts = mutableListOf<ShortArray>()
                var inRate = 0
                var n = 1
                decodeAudio(source, bottom, high, stop) { samples, r, ch, _ -> parts.add(samples); inRate = r; n = ch }
                val all = ShortArray(parts.sumOf { it.size })
                var at = 0
                for (p in parts) { p.copyInto(all, at); at += p.size }
                val turned = ShortArray(all.size) { all[(all.size / n - 1 - it / n) * n + it % n] }
                if (turned.isNotEmpty()) feed(turned, inRate, n)
                high = bottom
            }
        } else {
            decodeAudio(source, fromUs, toUs, stop) { samples, r, ch, _ -> feed(samples, r, ch) }
        }
        check(!stop())
        if (type == "mp3") {
            raw!!.write(Mp3.close(lame))
            lame = 0L
            return@runCatching written
        }
        if (type == "wav") {
            val data = (frames * channels * 2).toInt()
            val h = java.nio.ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            h.put("RIFF".toByteArray()).putInt(36 + data).put("WAVEfmt ".toByteArray()).putInt(16)
                .putShort(1).putShort(channels.toShort()).putInt(rate).putInt(rate * channels * 2)
                .putShort((channels * 2).toShort()).putShort(16).put("data".toByteArray()).putInt(data)
            raw!!.seek(0)
            raw!!.write(h.array())
            return@runCatching written
        }
        val codec = encoder!!
        var slot = -1
        var tries = 0
        while (slot < 0 && tries++ < 500) {
            slot = codec.dequeueInputBuffer(10_000)
            drain(false)
        }
        codec.queueInputBuffer(slot, 0, 0, frames * 1_000_000 / rate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
        drain(true)
        muxer?.stop()
        written
    }.getOrDefault(false)
    runCatching { encoder?.stop() }
    encoder?.release()
    runCatching { muxer?.release() }
    runCatching { raw?.close() }
    if (lame != 0L) Mp3.close(lame)
    if (!ok) target.delete()
    return target.takeIf { ok }
}
