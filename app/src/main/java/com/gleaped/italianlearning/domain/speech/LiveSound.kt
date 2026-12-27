package com.gleaped.italianlearning.domain.speech

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/** Where a piece of talk is heard. [italian] is the line shown to the learner. */
enum class Place(val id: String, val italian: String) {
    PHONE("phone", "Al telefono"),
    BAR("bar", "Al bar"),
    STATION("station", "In stazione"),
    STREET("street", "Per strada"),
    TABLE("table", "A tavola, con altri che parlano"),
    TV("tv", "A casa, con la TV accesa"),
    HOME("home", "In una stanza tranquilla"),
    ;

    companion object {
        fun of(id: String): Place? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Puts clean recordings into the places where Italian is really heard: a phone line, a bar full of
 * people, the loudspeakers of a station. The voices of the crowd are the app's own recordings, laid
 * over one another. Everything is mono between -1 and 1 at [RATE]. Pure Kotlin.
 */
object LiveSound {
    const val RATE = 24_000

    /** How loud the voices come out, as the root mean square of the parts where somebody speaks. */
    private const val VOICE_LEVEL = 0.11f

    /**
     * [turns] one after another, heard in [place] with the voices [snr] decibels above what goes on around them.
     * [gapMs] is the pause between two speakers; below zero the next one starts before the last has finished.
     * [crowd] holds other recordings, for the places where people talk in the background.
     */
    fun mix(turns: List<FloatArray>, place: Place, snr: Float, gapMs: Int, crowd: List<FloatArray>, random: Random): FloatArray {
        val lead = RATE * LEAD_MS / 1000
        val speech = join(turns.map(::levelled), gapMs)
        val voices = FloatArray(lead + speech.size + RATE * TAIL_MS / 1000)
        speech.copyInto(voices, lead)
        val heard = when (place) {
            Place.PHONE -> band(voices, 320f, 3_300f).also { x -> for (i in x.indices) x[i] = tanh(x[i] * 2.2f) / 1.9f }
            Place.STATION -> echo(band(voices, 350f, 3_800f), seconds = 1.5f, wet = 0.42f)
            Place.BAR, Place.TABLE, Place.TV, Place.HOME -> echo(voices, seconds = 0.45f, wet = 0.12f)
            Place.STREET -> voices.copyOf()
        }
        val around = around(place, voices.size, crowd, random)
        val gain = level(heard).let { v -> level(around).let { n -> if (n > 0f) v / n * 10f.pow(-snr / 20f) else 0f } }
        val out = FloatArray(heard.size) { heard[it] + around[it] * gain }
        fade(out)
        return limited(out)
    }

    /** What goes on in [place] while people talk, [size] samples of it, at no particular loudness. */
    private fun around(place: Place, size: Int, crowd: List<FloatArray>, random: Random): FloatArray = when (place) {
        Place.PHONE -> hiss(size, random)
        Place.HOME -> FloatArray(size)
        Place.BAR -> plus(babble(size, crowd, voicesAtOnce = 6, random), clinks(size, random), 0.5f)
        Place.STATION -> plus(echo(babble(size, crowd, voicesAtOnce = 5, random), 1.5f, 0.6f), rumble(size, random), 0.5f)
        Place.STREET -> traffic(size, random)
        Place.TABLE -> babble(size, crowd, voicesAtOnce = 2, random)
        Place.TV -> band(babble(size, crowd, voicesAtOnce = 1, random), 250f, 5_000f)
    }

    /** [seconds] of [place] without anybody in front, [snr] decibels under a voice: to be played beside recordings. */
    fun backdrop(place: Place, seconds: Int, snr: Float, crowd: List<FloatArray>, random: Random): FloatArray {
        val x = around(place, RATE * seconds, crowd, random)
        val l = level(x)
        if (l == 0f) return x
        val g = VOICE_LEVEL / l * 10f.pow(-snr / 20f)
        return limited(FloatArray(x.size) { x[it] * g }.also(::fade))
    }

    /** [mono] at the level every voice has in a mix, without the silence at its ends. */
    fun levelled(mono: FloatArray): FloatArray {
        val x = trimmed(mono)
        val l = level(x)
        if (l == 0f) return x
        val g = VOICE_LEVEL / l
        return FloatArray(x.size) { x[it] * g }
    }

    /** The root mean square over the stretches where there is sound, so that pauses do not count as quiet speech. */
    fun level(x: FloatArray): Float {
        val window = RATE / 50
        val energies = ArrayList<Float>(x.size / window + 1)
        var i = 0
        while (i < x.size) {
            val end = min(i + window, x.size)
            var e = 0f
            for (j in i until end) e += x[j] * x[j]
            energies += e / (end - i)
            i = end
        }
        val loudest = energies.maxOrNull() ?: return 0f
        val active = energies.filter { it >= loudest * 0.003f }
        return if (loudest == 0f) 0f else sqrt(active.average()).toFloat()
    }

    private fun trimmed(x: FloatArray): FloatArray {
        val loud = (x.maxOfOrNull { abs(it) } ?: 0f) * 0.02f
        if (loud == 0f) return x
        val pad = RATE / 50
        val from = max(0, x.indexOfFirst { abs(it) > loud } - pad)
        val to = min(x.size, x.indexOfLast { abs(it) > loud } + pad)
        return x.copyOfRange(from, to)
    }

    private fun join(turns: List<FloatArray>, gapMs: Int): FloatArray {
        val starts = ArrayList<Int>()
        var at = 0
        var end = 0
        turns.forEachIndexed { i, t ->
            // Nobody starts before the middle of what the other is saying, however short it is.
            if (i > 0) at = max(end + RATE / 1000 * gapMs, end - turns[i - 1].size / 2)
            starts += at
            end = at + t.size
        }
        val out = FloatArray(end)
        turns.forEachIndexed { i, t -> for (j in t.indices) out[starts[i] + j] += t[j] }
        return out
    }

    /** Several people talking at once: each goes through the recordings of [crowd] in an order of their own. */
    private fun babble(size: Int, crowd: List<FloatArray>, voicesAtOnce: Int, random: Random): FloatArray {
        val out = FloatArray(size)
        val pool = crowd.filter { it.size > RATE / 2 }.map(::levelled)
        // Without other recordings a murmur has to do.
        if (pool.isEmpty()) return band(rumble(size, random), 200f, 1_500f)
        repeat(voicesAtOnce) { n ->
            val order = pool.shuffled(random)
            val loud = 0.6f + 0.4f * random.nextFloat()
            var i = 0
            // Everyone is in the middle of a sentence when the scene begins.
            var skip = random.nextInt(order[n % order.size].size)
            var k = n
            while (i < size) {
                val x = order[k++ % order.size]
                for (j in skip until x.size) {
                    if (i >= size) break
                    out[i++] += x[j] * loud
                }
                skip = 0
                i += random.nextInt(RATE / 5, RATE)
            }
        }
        return out
    }

    private fun hiss(size: Int, random: Random): FloatArray =
        band(FloatArray(size) { random.nextFloat() * 2 - 1 }, 500f, 3_000f)

    /** Low, soft noise: engines far away, the air of a big hall. */
    private fun rumble(size: Int, random: Random): FloatArray {
        val out = FloatArray(size)
        var y = 0f
        for (i in out.indices) {
            y = 0.985f * y + 0.1f * (random.nextFloat() * 2 - 1)
            out[i] = y
        }
        return out
    }

    /** Rumble, and every few seconds a car that comes and goes. */
    private fun traffic(size: Int, random: Random): FloatArray {
        val base = rumble(size, random)
        val tyres = band(FloatArray(size) { random.nextFloat() * 2 - 1 }, 300f, 1_800f)
        val swell = FloatArray(size)
        var at = -random.nextInt(RATE)
        while (at < size) {
            val length = random.nextInt(RATE * 2, RATE * 4)
            val loud = 0.4f + 0.6f * random.nextFloat()
            for (j in 0 until length) {
                val i = at + j
                if (i in 0 until size) swell[i] = max(swell[i], loud * sin(PI * j / length).toFloat().pow(2))
            }
            at += length / 2 + random.nextInt(RATE * 2)
        }
        val a = level(base)
        val b = level(tyres)
        return FloatArray(size) { base[it] / a * 0.5f + tyres[it] / b * swell[it] }
    }

    /** Cups and spoons. */
    private fun clinks(size: Int, random: Random): FloatArray {
        val out = FloatArray(size)
        var at = random.nextInt(RATE)
        while (at < size) {
            val tone = 2_600f + random.nextFloat() * 2_400f
            val loud = 0.2f + 0.5f * random.nextFloat()
            for (j in 0 until RATE / 6) {
                if (at + j >= size) break
                val t = j.toFloat() / RATE
                out[at + j] += loud * exp(-t * 38f) * (sin(2 * PI * tone * t) + 0.6 * sin(2 * PI * tone * 1.71f * t)).toFloat()
            }
            at += random.nextInt(RATE / 3, RATE * 3)
        }
        return out
    }

    /** [b] on top of [a], at [share] of its level. */
    private fun plus(a: FloatArray, b: FloatArray, share: Float): FloatArray {
        val la = level(a)
        val lb = level(b)
        if (la == 0f || lb == 0f) return a
        return FloatArray(a.size) { a[it] + b[it] * la / lb * share }
    }

    /** What is left of [x] between [low] and [high] hertz. */
    fun band(x: FloatArray, low: Float, high: Float): FloatArray {
        var y = x
        repeat(2) { y = filtered(filtered(y, low, highPass = true), high, highPass = false) }
        return y
    }

    /** A second-order Butterworth filter. */
    private fun filtered(x: FloatArray, hertz: Float, highPass: Boolean): FloatArray {
        val w = 2 * PI * hertz / RATE
        val alpha = sin(w) / sqrt(2.0)
        val c = cos(w)
        val a0 = 1 + alpha
        val b1 = (if (highPass) -(1 + c) else 1 - c) / a0
        val b0 = abs(b1) / 2
        val a1 = -2 * c / a0
        val a2 = (1 - alpha) / a0
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        return FloatArray(x.size) {
            val x0 = x[it].toDouble()
            val y0 = b0 * x0 + b1 * x1 + b0 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0
            y0.toFloat()
        }
    }

    /** The room: [seconds] until an echo has died away, [wet] how much of it is heard. */
    private fun echo(x: FloatArray, seconds: Float, wet: Float): FloatArray {
        val sum = FloatArray(x.size)
        for (delayMs in COMBS) {
            val d = (RATE * delayMs / 1000).toInt()
            val back = 10f.pow(-3f * delayMs / 1000f / seconds)
            val y = FloatArray(x.size)
            for (i in x.indices) {
                y[i] = x[i] + if (i >= d) back * y[i - d] else 0f
                sum[i] += y[i] / COMBS.size
            }
        }
        var y = sum
        for (delayMs in ALL_PASS) {
            val d = (RATE * delayMs / 1000).toInt()
            val z = FloatArray(x.size)
            for (i in y.indices) z[i] = -0.7f * y[i] + if (i >= d) y[i - d] + 0.7f * z[i - d] else 0f
            y = z
        }
        return FloatArray(x.size) { x[it] * (1 - wet) + y[it] * wet }
    }

    private val COMBS = floatArrayOf(29.7f, 37.1f, 41.1f, 43.7f)
    private val ALL_PASS = floatArrayOf(5f, 1.7f)

    private fun fade(x: FloatArray) {
        val n = min(RATE / 5, x.size / 2)
        for (i in 0 until n) {
            x[i] *= i.toFloat() / n
            x[x.size - 1 - i] *= i.toFloat() / n
        }
    }

    /** Never louder than the loudest a phone can play. */
    private fun limited(x: FloatArray): FloatArray {
        val peak = x.maxOfOrNull { abs(it) } ?: 0f
        if (peak <= 0.95f) return x
        return FloatArray(x.size) { x[it] * 0.95f / peak }
    }

    /** [x] as the bytes of a WAV file. */
    fun wav(x: FloatArray): ByteArray {
        val out = ByteArray(44 + x.size * 2)
        fun text(at: Int, s: String) = s.forEachIndexed { i, c -> out[at + i] = c.code.toByte() }
        fun number(at: Int, value: Int, bytes: Int) = repeat(bytes) { out[at + it] = (value shr (8 * it)).toByte() }
        text(0, "RIFF")
        number(4, 36 + x.size * 2, 4)
        text(8, "WAVEfmt ")
        number(16, 16, 4)
        number(20, 1, 2)
        number(22, 1, 2)
        number(24, RATE, 4)
        number(28, RATE * 2, 4)
        number(32, 2, 2)
        number(34, 16, 2)
        text(36, "data")
        number(40, x.size * 2, 4)
        for (i in x.indices) number(44 + i * 2, (x[i].coerceIn(-1f, 1f) * 32_767).toInt(), 2)
        return out
    }

    /** The place is heard for a moment before anybody speaks. */
    private const val LEAD_MS = 700
    private const val TAIL_MS = 500
}
