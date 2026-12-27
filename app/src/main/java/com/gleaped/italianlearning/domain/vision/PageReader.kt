package com.gleaped.italianlearning.domain.vision

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** A picture as Android gives it: one packed RGB number per pixel, row after row. */
class Picture(val width: Int, val height: Int, val pixels: IntArray) {
    /** The same picture, turned a quarter to the right. */
    fun turned(): Picture {
        val out = IntArray(pixels.size)
        for (y in 0 until height) for (x in 0 until width) out[x * height + (height - 1 - y)] = pixels[y * width + x]
        return Picture(height, width, out)
    }
}

/** Numbers with their shape, as a network takes and gives them. */
class Numbers(val shape: IntArray, val data: FloatArray)

/** A trained network: one block of numbers in, one out. */
fun interface Network {
    fun run(input: Numbers): Numbers
}

/** A stretch of writing in the picture: its middle, its size along and across the writing, and its slope in radians. */
data class Strip(val x: Float, val y: Float, val length: Float, val thickness: Float, val slope: Float) {
    val left: Float get() = x - (length * cos(slope) + thickness * abs(sin(slope))) / 2
    val right: Float get() = x + (length * cos(slope) + thickness * abs(sin(slope))) / 2
    val top: Float get() = y - (thickness * cos(slope) + length * abs(sin(slope))) / 2
    val bottom: Float get() = y + (thickness * cos(slope) + length * abs(sin(slope))) / 2
}

/** What a strip says; [sure] is how certain the network was, from 0 to 1. */
data class ReadLine(val strip: Strip, val text: String, val sure: Float)

/**
 * Reads the writing in a photo, on the phone: one network ([finder]) marks where there is writing, the other ([reader])
 * turns each strip into letters. The networks are the small PP-OCRv5 models of PaddleOCR (Apache 2.0). Pure Kotlin.
 */
class PageReader(private val finder: Network, private val reader: Network, private val letters: List<String>) {

    /** Every line of writing found, from the top; [goOn] is asked between lines, so that a photo closed is left alone. */
    fun read(picture: Picture, goOn: () -> Boolean = { true }): List<ReadLine> {
        val strips = find(picture)
        // A page photographed on its side is turned first, or its lines could not be put in order.
        val long = strips.filter { max(it.length, it.thickness) > 3 * min(it.length, it.thickness) }
        if (long.count { it.thickness > it.length } * 2 > long.size) {
            val one = picture.turned()
            val other = one.turned().turned()
            return listOf(one, other).map { readAll(it, find(it), goOn) }.maxBy { lines -> lines.sumOf { (it.sure * it.text.length).toDouble() } }
        }
        return readAll(picture, strips, goOn)
    }

    private fun readAll(picture: Picture, strips: List<Strip>, goOn: () -> Boolean): List<ReadLine> {
        val lines = mutableListOf<ReadLine>()
        for (strip in strips) {
            if (!goOn()) return emptyList()
            readStrip(picture, strip)?.let(lines::add)
        }
        return lines.sortedBy { it.strip.y }
    }

    // ---- Where there is writing

    internal fun find(picture: Picture): List<Strip> {
        val longest = max(picture.width, picture.height)
        val scale = min(1f, LONGEST_SIDE / longest.toFloat())
        val w = max(GRID, (picture.width * scale / GRID).roundToInt() * GRID)
        val h = max(GRID, (picture.height * scale / GRID).roundToInt() * GRID)
        val input = FloatArray(3 * w * h)
        val stepX = picture.width / w.toFloat()
        val stepY = picture.height / h.toFloat()
        val rgb = FloatArray(3)
        for (y in 0 until h) for (x in 0 until w) {
            // Shrinking by much, one point a pixel would drop thin strokes: the mean of four is taken.
            averaged(picture, x * stepX, y * stepY, stepX, stepY, rgb)
            val at = y * w + x
            for (c in 0..2) input[c * w * h + at] = (rgb[2 - c] / 255f - MEAN[c]) / SPREAD[c]
        }
        val heat = finder.run(Numbers(intArrayOf(1, 3, h, w), input)).data
        return blobs(heat, w, h).map { s -> Strip(s.x * stepX, s.y * stepY, s.length * stepX, s.thickness * stepY, s.slope) }
    }

    /** The connected patches of [heat] above the threshold, each as the slimmest rectangle around it, widened to hold whole letters. */
    private fun blobs(heat: FloatArray, w: Int, h: Int): List<Strip> {
        val seen = BooleanArray(w * h)
        val stack = IntArray(w * h)
        val found = mutableListOf<Strip>()
        for (start in 0 until w * h) {
            if (seen[start] || heat[start] <= SOME) continue
            var top = 0
            stack[top++] = start
            seen[start] = true
            var count = 0
            var sum = 0f
            // How the points lie, for the slope: their sums, squares and products, counted from the first point.
            var sx = 0.0
            var sy = 0.0
            var sxx = 0.0
            var syy = 0.0
            var sxy = 0.0
            // The outermost points of each row are enough for the rectangle.
            val first = HashMap<Int, Int>()
            val last = HashMap<Int, Int>()
            while (top > 0) {
                val p = stack[--top]
                val x = p % w
                val y = p / w
                count++
                sum += heat[p]
                val ox = (x - start % w).toDouble()
                val oy = (y - start / w).toDouble()
                sx += ox
                sy += oy
                sxx += ox * ox
                syy += oy * oy
                sxy += ox * oy
                first.merge(y, x) { a, b -> min(a, b) }
                last.merge(y, x) { a, b -> max(a, b) }
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = x + dx
                    val ny = y + dy
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                    val n = ny * w + nx
                    if (!seen[n] && heat[n] > SOME) {
                        seen[n] = true
                        stack[top++] = n
                    }
                }
            }
            if (count < SMALLEST || sum / count < ENOUGH || found.size >= MOST_STRIPS) continue
            val points = first.keys.flatMap { y ->
                listOf(first.getValue(y) - 0.5f to y - 0.5f, first.getValue(y) - 0.5f to y + 0.5f, last.getValue(y) + 0.5f to y - 0.5f, last.getValue(y) + 0.5f to y + 0.5f)
            }
            val alongX = sxx / count - sx / count * (sx / count)
            val alongY = syy / count - sy / count * (sy / count)
            val both = sxy / count - sx / count * (sy / count)
            val spread = hypot(alongX - alongY, 2 * both)
            // A long patch slopes as its points do: its ends, ragged with tall and hanging letters, would mislead.
            val long = alongX + alongY + spread > LONG * (alongX + alongY - spread)
            val r = around(hull(points), if (long) (atan2(2 * both, alongX - alongY) / 2).toFloat() else null)
            if (min(r.length, r.thickness) < 3f) continue
            val wider = r.length * r.thickness * WIDEN / (2 * (r.length + r.thickness)) * 2
            found += r.copy(length = r.length + wider, thickness = r.thickness + wider)
        }
        return found
    }

    private fun hull(points: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
        val sorted = points.distinct().sortedWith(compareBy({ it.first }, { it.second }))
        if (sorted.size < 3) return sorted
        fun half(all: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
            val out = mutableListOf<Pair<Float, Float>>()
            for (p in all) {
                while (out.size >= 2) {
                    val (a, b) = out[out.size - 2] to out[out.size - 1]
                    if ((b.first - a.first) * (p.second - a.second) - (b.second - a.second) * (p.first - a.first) > 0) break
                    out.removeAt(out.lastIndex)
                }
                out += p
            }
            return out.dropLast(1)
        }
        return half(sorted) + half(sorted.asReversed())
    }

    /** The rectangle around a hull that lies along [slope], or without one that of least area; its slope is within 45 degrees of level. */
    private fun around(hull: List<Pair<Float, Float>>, slope: Float?): Strip {
        var best: Strip? = null
        val sides = if (slope != null) {
            listOf(slope)
        } else {
            hull.indices.map { i ->
                val a = hull[i]
                val b = hull[(i + 1) % hull.size]
                atan2(b.second - a.second, b.first - a.first)
            }
        }
        for (side in sides) {
            var angle = side
            // Every side serves as well as the one across it: turned to within 45 degrees of level.
            val quarter = (Math.PI / 2).toFloat()
            angle -= (angle / quarter).roundToInt() * quarter
            val c = cos(angle)
            val s = sin(angle)
            var u0 = Float.MAX_VALUE
            var u1 = -Float.MAX_VALUE
            var v0 = Float.MAX_VALUE
            var v1 = -Float.MAX_VALUE
            for ((x, y) in hull) {
                val u = x * c + y * s
                val v = y * c - x * s
                u0 = min(u0, u)
                u1 = max(u1, u)
                v0 = min(v0, v)
                v1 = max(v1, v)
            }
            if (best == null || (u1 - u0) * (v1 - v0) < best.length * best.thickness) {
                val u = (u0 + u1) / 2
                val v = (v0 + v1) / 2
                best = Strip(u * c - v * s, u * s + v * c, u1 - u0, v1 - v0, angle)
            }
        }
        return best ?: Strip(0f, 0f, 0f, 0f, 0f)
    }

    // ---- What it says

    private fun readStrip(picture: Picture, strip: Strip): ReadLine? {
        if (strip.thickness < 6f) return null
        // Writing that runs up or down the page is read turned both ways, and the surer reading counts.
        val upright = strip.thickness > strip.length * UPRIGHT
        val ways = if (upright) {
            val quarter = (Math.PI / 2).toFloat()
            listOf(-quarter, quarter).map { strip.copy(length = strip.thickness, thickness = strip.length, slope = strip.slope + it) }
        } else {
            listOf(strip)
        }
        fun best(all: List<Strip>) = all.mapNotNull { way -> letters(picture, way)?.let { (text, sure) -> ReadLine(strip, text, sure) } }.maxByOrNull { it.sure }
        val first = best(ways)
        if (first != null && first.sure >= SURE) return first.takeIf { it.sure >= BELIEVED }
        // Too much paper above and below makes the letters small: a doubtful line is read again cut closer, and wider.
        val again = best(ways.flatMap { way -> CUTS.map { way.copy(thickness = way.thickness * it) } })
        return listOfNotNull(first, again).maxByOrNull { it.sure }?.takeIf { it.sure >= BELIEVED }
    }

    private fun letters(picture: Picture, strip: Strip): Pair<String, Float>? {
        val w = ceil(LINE * strip.length / strip.thickness).toInt().coerceIn(16, WIDEST)
        // Padded on the right with grey, as in training, where short lines had company.
        val full = max(w, NARROWEST)
        val input = FloatArray(3 * LINE * full)
        val c = cos(strip.slope)
        val s = sin(strip.slope)
        val stepU = strip.length / w
        val stepV = strip.thickness / LINE
        val rgb = FloatArray(3)
        for (row in 0 until LINE) for (col in 0 until w) {
            val u = (col + 0.5f) * stepU - strip.length / 2
            val v = (row + 0.5f) * stepV - strip.thickness / 2
            val x = strip.x + u * c - v * s
            val y = strip.y + u * s + v * c
            averaged(picture, x - stepV / 2, y - stepV / 2, stepV, stepV, rgb)
            for (k in 0..2) input[(k * LINE + row) * full + col] = rgb[2 - k] / 127.5f - 1f
        }
        val out = reader.run(Numbers(intArrayOf(1, 3, LINE, full), input))
        val steps = out.shape[1]
        val kinds = out.shape[2]
        val text = StringBuilder()
        var before = 0
        var sure = 0f
        var count = 0
        for (t in 0 until steps) {
            var top = 0
            for (k in 1 until kinds) if (out.data[t * kinds + k] > out.data[t * kinds + top]) top = k
            if (top != 0 && top != before) {
                text.append(letters.getOrElse(top - 1) { " " })
                sure += out.data[t * kinds + top]
                count++
            }
            before = top
        }
        val read = text.toString().trim()
        if (count == 0 || read.isEmpty()) return null
        return read to sure / count
    }

    /** The colour at a place of the picture that covers [w] by [h] of its pixels: one point, or the mean of several when it is larger. */
    private fun averaged(picture: Picture, x: Float, y: Float, w: Float, h: Float, into: FloatArray) {
        val nx = ceil(w / 1.5f).toInt().coerceIn(1, 4)
        val ny = ceil(h / 1.5f).toInt().coerceIn(1, 4)
        into.fill(0f)
        for (j in 0 until ny) for (i in 0 until nx) point(picture, x + (i + 0.5f) * w / nx - 0.5f, y + (j + 0.5f) * h / ny - 0.5f, into)
        for (k in 0..2) into[k] /= nx * ny
    }

    private fun point(picture: Picture, x: Float, y: Float, into: FloatArray) {
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val fx = x - x0
        val fy = y - y0
        for (j in 0..1) for (i in 0..1) {
            val weight = (if (i == 0) 1 - fx else fx) * (if (j == 0) 1 - fy else fy)
            if (weight == 0f) continue
            val p = picture.pixels[(y0 + j).coerceIn(0, picture.height - 1) * picture.width + (x0 + i).coerceIn(0, picture.width - 1)]
            into[0] += weight * (p shr 16 and 255)
            into[1] += weight * (p shr 8 and 255)
            into[2] += weight * (p and 255)
        }
    }

    companion object {
        /** The longer side of the picture the finder sees; it has to be a multiple of [GRID] each way. */
        const val LONGEST_SIDE = 1600
        private const val GRID = 32
        private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
        private val SPREAD = floatArrayOf(0.229f, 0.224f, 0.225f)

        /** How warm a point must be to belong to writing, and a patch on average to count. */
        private const val SOME = 0.3f
        private const val ENOUGH = 0.6f
        private const val SMALLEST = 12

        /** Spread along over spread across (squared), from which a patch counts as long. */
        private const val LONG = 16
        private const val MOST_STRIPS = 250

        /** The finder marks only the heart of a line; this much of area over outline is given back on each side. */
        private const val WIDEN = 1.2f
        private const val UPRIGHT = 1.8f
        private const val LINE = 48
        private const val NARROWEST = 160
        private const val WIDEST = 2400
        private const val BELIEVED = 0.7f

        /** From here on a reading is taken as it is; below, the strip is cut in other ways too. */
        private const val SURE = 0.93f
        private val CUTS = listOf(0.7f, 0.85f, 1.2f)
    }
}

/** Puts lines read from a photo back into the order and the paragraphs a person would read them in. */
object PageLayout {
    fun text(lines: List<ReadLine>): String = blocks(rows(lines)).joinToString("\n\n") { paragraphs(it) }

    /** A line of a page: strips side by side with only a word's space between them (or a price at the far end of a menu's line). */
    private class Row(val parts: MutableList<ReadLine>) {
        val left get() = parts.minOf { it.strip.left }
        val right get() = parts.maxOf { it.strip.right }
        val height get() = parts.map { it.strip.thickness }.average().toFloat()
        val slope get() = parts.map { it.strip.slope }.average().toFloat()
        val text get() = parts.sortedBy { it.strip.x }.joinToString(" ") { it.text }

        /** Where the row's middle passes at [x]: photos are seldom quite level. */
        fun at(x: Float): Float = parts.minBy { abs(it.strip.x - x) }.strip.let { it.y + (x - it.x) * kotlin.math.tan(it.slope) }
    }

    private fun rows(lines: List<ReadLine>): List<Row> {
        val rows = mutableListOf<Row>()
        for (line in lines.sortedBy { it.strip.x }) {
            val s = line.strip
            val home = rows.filter { r ->
                val gap = s.left - r.right
                val same = min(r.height, s.thickness)
                abs(r.at(s.x) - s.y) < same * 0.45f && max(r.height, s.thickness) < same * 1.8f && gap > -same &&
                    (gap < same * 0.4f || PRICE.matches(line.text))
            }.minByOrNull { s.left - it.right }
            if (home != null) home.parts += line else rows += Row(mutableListOf(line))
        }
        return rows
    }

    /** Rows of about one size, close under each other and starting or centred alike, belong together: columns stay apart. */
    private fun blocks(rows: List<Row>): List<List<Row>> {
        val blocks = mutableListOf<MutableList<Row>>()
        fun middle(r: Row) = r.at((r.left + r.right) / 2)
        for (row in rows.sortedBy(::middle)) {
            val home = blocks.filter { b ->
                val above = b.last()
                val size = max(above.height, row.height)
                val step = middle(row) - middle(above)
                val overlap = min(above.right, row.right) - max(above.left, row.left)
                step > 0 && step < size * 2.1f && size < min(above.height, row.height) * 1.6f && overlap > min(above.right - above.left, row.right - row.left) * 0.5f
            }.maxByOrNull { middle(it.last()) }
            if (home != null) home += row else blocks += mutableListOf(row)
        }
        // From the top, but a block that begins beside another one is read after it when it lies to the right.
        return blocks.sortedWith { a, b ->
            val beside = middle(a.first()) < middle(b.last()) && middle(b.first()) < middle(a.last())
            if (beside) a.minOf { it.left }.compareTo(b.minOf { it.left }) else middle(a.first()).compareTo(middle(b.first()))
        }
    }

    /** Rows that ran on to the edge are one sentence broken by the page: joined, and a word cut by a hyphen made whole. */
    private fun paragraphs(rows: List<Row>): String {
        val edge = rows.maxOf { it.right }
        val width = edge - rows.minOf { it.left }
        val out = StringBuilder()
        rows.forEachIndexed { i, row ->
            val text = row.text
            out.append(text)
            val next = rows.getOrNull(i + 1)?.text ?: return@forEachIndexed
            val full = row.right > edge - width * 0.2f && row.text.length >= 18
            val cut = text.length > 2 && text.last() in "-‐­" && text[text.length - 2].isLetter() && next.first().isLowerCase()
            when {
                cut -> out.setLength(out.length - 1)
                full && text.last() !in ".!?:" && !PRICE_LAST.containsMatchIn(text) &&
                    (next.first().isLowerCase() || text.last() == ',' || text.last().isLowerCase() && (next.first().isDigit() || text.length >= LONG_LINE)) -> out.append(' ')
                else -> out.append('\n')
            }
        }
        return out.toString()
    }

    private val PRICE = Regex("""(?:€\s*)?\d{1,4}[.,]\d{2}(?:\s*€)?|€\s*\d{1,4}|\d{1,4}\s*€""")
    private val PRICE_LAST = Regex("(?:${PRICE.pattern})$")

    /** From this many letters on a line is running text, and a capital at the start of the next is a name, not a new item. */
    private const val LONG_LINE = 45
}
