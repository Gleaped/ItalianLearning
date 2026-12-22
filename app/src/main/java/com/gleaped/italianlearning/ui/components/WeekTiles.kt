package com.gleaped.italianlearning.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val DAYS = 7
private const val POINTS = 8

/** How far in the star's inner corners lie: two crossed squares, as on a painted tile. */
private const val INNER = 0.765f

/** The last seven days as small painted tiles, today on the right: filled when there was some Italian that day. */
@Composable
fun WeekTiles(activeDays: Set<Long>, today: Long, modifier: Modifier = Modifier) {
    val week = (DAYS - 1 downTo 0).map { today - it }
    val count = week.count { it in activeDays }
    val filled = MaterialTheme.colorScheme.primary
    val heart = MaterialTheme.colorScheme.background
    val empty = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier.clearAndSetSemantics { contentDescription = "Practised on $count of the last $DAYS days" },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        week.forEach { day ->
            Canvas(Modifier.size(15.dp)) {
                if (day in activeDays) {
                    drawPath(star(size), filled)
                    drawCircle(heart, radius = size.minDimension * 0.13f)
                } else {
                    val line = 1.dp.toPx()
                    drawPath(star(size, inset = line / 2), empty, style = Stroke(line))
                }
            }
        }
    }
}

/** An eight-pointed star that fills [size]. */
private fun star(size: Size, inset: Float = 0f): Path {
    val radius = size.minDimension / 2 - inset
    return Path().apply {
        for (i in 0 until POINTS * 2) {
            val r = if (i % 2 == 0) radius else radius * INNER
            val angle = PI * i / POINTS - PI / 2
            val x = size.width / 2 + (r * cos(angle)).toFloat()
            val y = size.height / 2 + (r * sin(angle)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}
