package com.aveonix.app.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

// Makes the files the editor needs: photo clips, reversed clips and the mixed sound.

/** A chosen photo, upright and at most [most] on its long side. */
internal fun readPhoto(context: Context, uri: Uri, most: Int = 1920): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val long = maxOf(info.size.width, info.size.height)
            if (long > most) decoder.setTargetSize((info.size.width * most / long).coerceAtLeast(1), (info.size.height * most / long).coerceAtLeast(1))
        }
    } else {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        options.inSampleSize = 1
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > most) options.inSampleSize *= 2
        options.inJustDecodeBounds = false
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }
}.getOrNull()

private fun block(side: Int) = (side / 16 * 16).coerceAtLeast(64)

/** Encodes [frames] drawn pictures into a silent MP4. */
private fun encode(
    into: File, width: Int, height: Int, fps: Int, frames: Int,
    stop: () -> Boolean, progress: (Float) -> Unit, draw: (Canvas, Int) -> Unit,
): Boolean {
    var codec: MediaCodec? = null
    var muxer: MediaMuxer? = null
    var surface: android.view.Surface? = null
    return try {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, (width * height * fps * 0.18f).toInt())
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        codec = encoder
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val input = encoder.createInputSurface()
        surface = input
        encoder.start()
        val writer = MediaMuxer(into.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        muxer = writer
        val info = MediaCodec.BufferInfo()
        var track = -1
        var written = 0
        fun drain(end: Boolean) {
            var waits = 0
            while (true) {
                val out = encoder.dequeueOutputBuffer(info, if (end) 10_000L else 0L)
                if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    track = writer.addTrack(encoder.outputFormat)
                    writer.start()
                } else if (out >= 0) {
                    if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && track >= 0) {
                        // The surface stamps wall-clock time, so each frame is timed again.
                        info.presentationTimeUs = written++ * 1_000_000L / fps
                        writer.writeSampleData(track, encoder.getOutputBuffer(out)!!, info)
                    }
                    encoder.releaseOutputBuffer(out, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                } else if (!end || ++waits > 500) return
            }
        }
        for (i in 0 until frames) {
            check(!stop())
            val canvas = input.lockHardwareCanvas()
            try {
                draw(canvas, i)
            } finally {
                input.unlockCanvasAndPost(canvas)
            }
            drain(false)
            progress((i + 1f) / frames)
        }
        encoder.signalEndOfInputStream()
        drain(true)
        writer.stop()
        written > 0
    } catch (e: Exception) {
        false
    } finally {
        runCatching { codec?.stop() }
        codec?.release()
        surface?.release()
        runCatching { muxer?.release() }
    }
}

/** A photo as a clip: still for up to 15 seconds, or four seconds of slow zoom. */
internal fun photoClip(context: Context, photo: Bitmap, moving: Boolean, id: Long, origin: String, stop: () -> Boolean): Clip? {
    val s = minOf(1f, 1920f / maxOf(photo.width, photo.height))
    val width = block((photo.width * s).toInt())
    val height = block((photo.height * s).toInt())
    val length = if (moving) 4000L else 15_000L
    val into = File(madeFolder(context), "photo-${System.nanoTime()}.mp4")
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    val frames = (length * 30 / 1000).toInt()
    val ok = encode(into, width, height, 30, frames, stop, {}) { canvas, i ->
        val zoom = if (moving) 1f + 0.18f * i / frames else 1f
        canvas.scale(zoom, zoom, width / 2f, height / 2f)
        canvas.drawBitmap(photo, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), paint)
    }
    if (!ok) {
        into.delete()
        return null
    }
    return Clip(id, into.path, length, 0, if (moving) length else 3000, origin = origin, photo = true, moving = moving)
}

private fun join(video: File, sound: File, into: File): Boolean = runCatching {
    val muxer = MediaMuxer(into.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    val inputs = listOf(video, sound).map { file ->
        MediaExtractor().apply { setDataSource(file.path); selectTrack(0) }
    }
    try {
        val tracks = inputs.map { muxer.addTrack(it.getTrackFormat(0)) }
        muxer.start()
        val buffer = ByteBuffer.allocate(4 shl 20)
        val info = MediaCodec.BufferInfo()
        inputs.forEachIndexed { i, input ->
            while (true) {
                val size = input.readSampleData(buffer, 0)
                if (size < 0) break
                val key = if (input.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                info.set(0, size, input.sampleTime, key)
                muxer.writeSampleData(tracks[i], buffer, info)
                input.advance()
            }
        }
        muxer.stop()
    } finally {
        inputs.forEach { it.release() }
        muxer.release()
    }
    true
}.getOrDefault(false)

/** Writes the clip's chosen part backwards, picture and sound, at 24 frames a second. */
internal fun reverseClip(context: Context, clip: Clip, stop: () -> Boolean, progress: (Float) -> Unit): Clip? {
    val folder = madeFolder(context)
    val silent = File(context.cacheDir, "reverse.mp4")
    val sound = File(context.cacheDir, "reverse.m4a")
    val into = File(folder, "reverse-${System.nanoTime()}.mp4")
    val span = clip.to - clip.from
    val first = frameOf(clip.path, clip.to - 1) ?: return null
    val s = minOf(1f, 1280f / maxOf(first.width, first.height))
    val width = block((first.width * s).toInt())
    val height = block((first.height * s).toInt())
    val frames = (span * 24 / 1000).toInt().coerceAtLeast(1)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    val reader = android.media.MediaMetadataRetriever()
    try {
        reader.setDataSource(clip.path)
        var last = first
        val ok = encode(silent, width, height, 24, frames, stop, progress) { canvas, i ->
            val at = (clip.to - (i + 1) * 1000L / 24).coerceAtLeast(clip.from)
            last = reader.getFrameAtTime(at * 1000, android.media.MediaMetadataRetriever.OPTION_CLOSEST) ?: last
            canvas.drawBitmap(last, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), paint)
        }
        if (!ok) return null
        val heard = exportAudio(File(clip.path), clip.from * 1000, clip.to * 1000, Fx(reverse = true), 1f, sound, stop = stop) {}
        // A video without sound keeps just its picture.
        if (heard == null || !join(silent, sound, into)) silent.copyTo(into, overwrite = true)
        val length = probe(into.path)?.length ?: return null
        return clip.copy(path = into.path, length = length, from = 0, to = length, origin = clip.path, originFrom = clip.from, originTo = clip.to)
    } catch (e: Exception) {
        into.delete()
        return null
    } finally {
        reader.release()
        silent.delete()
        sound.delete()
    }
}

/** Mixes every track, trimmed, placed, looped and faded, into one WAV as long as the video. */
internal fun mixTracks(project: Project, into: File, stop: () -> Boolean): Boolean = runCatching {
    val rate = 44_100
    val total = project.duration
    val frames = total * rate / 1000
    val bytes = frames * 4
    RandomAccessFile(into, "rw").use { out ->
        out.setLength(0)
        out.setLength(44 + bytes)
        val head = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        head.put("RIFF".toByteArray()).putInt((36 + bytes).toInt()).put("WAVEfmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(2).putInt(rate).putInt(rate * 4).putShort(4).putShort(16).put("data".toByteArray()).putInt(bytes.toInt())
        out.write(head.array())
        for (track in project.tracks) {
            val end = track.end(total)
            var placed = track.start
            while (placed < end && !stop()) {
                decodeAudio(File(track.path), track.from * 1000, track.to * 1000, stop) { samples, inRate, channels, timeUs ->
                    val count = samples.size / channels
                    val offset = (timeUs / 1e6 - track.from / 1000.0)
                    val base = placed * rate / 1000
                    val first = base + Math.ceil(offset * rate).toLong()
                    val last = minOf(base + Math.ceil((offset + count.toDouble() / inRate) * rate).toLong(), end * rate / 1000, frames)
                    if (last > first && first >= 0) {
                        val chunk = ByteArray(((last - first) * 4).toInt())
                        out.seek(44 + first * 4)
                        out.readFully(chunk)
                        val mixed = ByteBuffer.wrap(chunk).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        for (i in 0 until (last - first).toInt()) {
                            val frame = first + i
                            val source = (((frame - base).toDouble() / rate - offset) * inRate).toInt().coerceIn(0, count - 1)
                            val gain = track.gain(frame * 1000 / rate, total)
                            for (c in 0..1) {
                                val value = samples[source * channels + minOf(c, channels - 1)] * gain
                                mixed.put(i * 2 + c, (mixed.get(i * 2 + c) + value).toInt().coerceIn(-32768, 32767).toShort())
                            }
                        }
                        out.seek(44 + first * 4)
                        out.write(chunk)
                    }
                }
                if (!track.loop) break
                placed += track.part
            }
        }
    }
    !stop()
}.getOrDefault(false)
