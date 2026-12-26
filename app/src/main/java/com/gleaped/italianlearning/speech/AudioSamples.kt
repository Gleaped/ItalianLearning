package com.gleaped.italianlearning.speech

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.gleaped.italianlearning.domain.speech.LongRecording
import java.io.File
import java.nio.Buffer
import java.nio.ByteOrder

/** Reads the sound out of a recording, the learner's own or one from the voice pack. */
object AudioSamples {
    /** The recording's sound as mono at [target] hertz, its first [maxSeconds] at most, or null when the file holds none. */
    fun decode(file: File, target: Int = LongRecording.RATE, maxSeconds: Int = NO_LIMIT): FloatArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(file.absolutePath)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return null
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            format.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val decoder = MediaCodec.createDecoderByType(mime).also { codec = it }
            decoder.configure(format, null, null, 0)
            decoder.start()

            var pcm = ShortArray(rate * channels * 60)
            var count = 0
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var idle = 0
            while (idle < MAX_IDLE) {
                if (!inputDone) {
                    val slot = decoder.dequeueInputBuffer(WAIT_US)
                    if (slot >= 0) {
                        val buffer = decoder.getInputBuffer(slot) ?: return null
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(slot, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(slot, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val ready = decoder.dequeueOutputBuffer(info, WAIT_US)
                if (ready == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    rate = decoder.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    channels = decoder.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else if (ready >= 0) {
                    idle = 0
                    val buffer = decoder.getOutputBuffer(ready)
                    if (buffer != null && info.size > 0) {
                        // As a plain Buffer: ByteBuffer's own versions of these do not exist on older Android.
                        (buffer as Buffer).position(info.offset)
                        (buffer as Buffer).limit(info.offset + info.size)
                        val shorts = buffer.order(ByteOrder.nativeOrder()).asShortBuffer()
                        val size = shorts.remaining()
                        if (count + size > pcm.size) pcm = pcm.copyOf(maxOf(pcm.size * 2, count + size))
                        shorts.get(pcm, count, size)
                        count += size
                    }
                    decoder.releaseOutputBuffer(ready, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 || count.toLong() >= maxSeconds.toLong() * rate * channels) break
                } else {
                    idle++
                }
            }
            if (count == 0) return null
            return LongRecording.toMono(pcm.copyOf(count), rate, channels, target)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            extractor.release()
        }
    }

    private const val NO_LIMIT = Int.MAX_VALUE
    private const val WAIT_US = 10_000L

    /** A decoder that gives nothing for this many turns has failed. */
    private const val MAX_IDLE = 300
}
