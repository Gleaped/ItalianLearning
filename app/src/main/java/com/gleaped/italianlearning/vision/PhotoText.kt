package com.gleaped.italianlearning.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import com.gleaped.italianlearning.domain.vision.PageLayout
import com.gleaped.italianlearning.domain.vision.PageReader
import com.gleaped.italianlearning.domain.vision.Picture
import kotlin.math.max
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/** Reads the writing in a photo without sending it anywhere: the networks come with the app and run on the phone. */
object PhotoText {
    val available: Boolean get() = EyesNative.available

    /** The photo at [uri], upright and no larger than reading needs; null when it cannot be opened. */
    suspend fun load(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= LONGEST) sample *= 2
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options) }!!
            val scale = minOf(1f, LONGEST / max(raw.width, raw.height).toFloat())
            val turn = runCatching { resolver.openInputStream(uri)!!.use { quarterTurns(it) } }.getOrDefault(0)
            if (scale == 1f && turn == 0) return@runCatching raw
            val matrix = Matrix().apply {
                postScale(scale, scale)
                postRotate(turn * 90f)
            }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        }.getOrNull()
    }

    /** What is written in [photo], in reading order; empty when there is nothing, null when the phone could not do it. */
    suspend fun read(context: Context, photo: Bitmap): String? = withContext(Dispatchers.Default) {
        if (!available) return@withContext null
        try {
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)
            val assets = context.assets
            val pixels = IntArray(photo.width * photo.height)
            photo.getPixels(pixels, 0, photo.width, 0, 0, photo.width, photo.height)
            val letters = assets.open("eyes/letters.txt").bufferedReader(Charsets.UTF_8).use { it.readLines() }
            EyesNative.open(assets.open("eyes/finder.onnx").use { it.readBytes() }, threads)?.use { finder ->
                EyesNative.open(assets.open("eyes/reader.onnx").use { it.readBytes() }, threads)?.use { reader ->
                    val lines = PageReader(finder, reader, letters).read(Picture(photo.width, photo.height, pixels)) { isActive }
                    ensureActive()
                    PageLayout.text(lines)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    /** How far a camera turned the picture, by the note it leaves in the file (android.media's reader does for that). */
    @Suppress("ExifInterface")
    private fun quarterTurns(photo: java.io.InputStream): Int =
        when (android.media.ExifInterface(photo).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 1
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 2
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 3
            else -> 0
        }

    /** Enough for a page of small print; a phone's camera takes twice as much. */
    private const val LONGEST = 2400
}
