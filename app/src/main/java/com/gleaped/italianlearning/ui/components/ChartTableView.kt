package com.gleaped.italianlearning.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.content.reference.ChartTable
import com.gleaped.italianlearning.domain.layout.ColumnWidths

/** Space around the text of a cell, left and right together, and the row's own edge. */
private val CellPadding = 12.dp
private val RowPadding = 4.dp

/**
 * A compact chart: optional header row, zebra rows, cells that wrap between words, never inside one
 * ("cercar/e" is no use to a learner). Each column is at least as wide as its longest word; the
 * room left over goes to the columns with the longest text. Only when the longest words do not fit
 * side by side does the table scroll sideways.
 */
@Composable
fun ChartTableView(table: ChartTable, modifier: Modifier = Modifier, showTitle: Boolean = true) {
    val width = table.width
    if (width == 0 || table.rows.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        if (showTitle && table.title.isNotBlank()) {
            Text(
                table.title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        OutlinedCard(Modifier.fillMaxWidth()) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val measurer = rememberTextMeasurer()
                val density = LocalDensity.current
                val headerStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                val cellStyle = MaterialTheme.typography.bodyMedium
                val room = maxWidth - RowPadding * 2
                val widths = remember(table, room, density, cellStyle) {
                    val longestWord = FloatArray(width)
                    val fullText = FloatArray(width)
                    fun measure(column: Int, cell: String, style: TextStyle) {
                        val text = inlineMarkup(cell).text
                        text.split(' ', '\n').filter { it.isNotEmpty() }.forEach {
                            longestWord[column] = maxOf(longestWord[column], measurer.measure(it, style, softWrap = false).size.width.toFloat())
                        }
                        fullText[column] = maxOf(fullText[column], measurer.measure(text, style, softWrap = false).size.width.toFloat())
                    }
                    if (table.hasHeader) table.columns.take(width).forEachIndexed { i, c -> measure(i, c, headerStyle) }
                    // Bold marks widen a word a little, so every word is measured as if bold.
                    table.rows.indices.forEach { r -> table.cells(r).take(width).forEachIndexed { i, c -> measure(i, c, cellStyle.copy(fontWeight = FontWeight.Bold)) } }
                    with(density) { ColumnWidths.of(longestWord.map { it + CellPadding.toPx() + 1f }, fullText.map { it + CellPadding.toPx() + 1f }, room.toPx()).map { it.toDp() } }
                }
                val total = widths.fold(0.dp) { a, b -> a + b } + RowPadding * 2
                val scroll = total > maxWidth + 1.dp
                val body = @Composable {
                    Column(if (scroll) Modifier.width(total) else Modifier.fillMaxWidth()) {
                        if (table.hasHeader) {
                            TableRow(
                                cells = table.columns + List((width - table.columns.size).coerceAtLeast(0)) { "" },
                                header = true,
                                background = MaterialTheme.colorScheme.surfaceVariant,
                                firstIsLabel = false,
                                widths = widths,
                            )
                        }
                        table.rows.indices.forEach { i ->
                            if (i > 0 || table.hasHeader) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            TableRow(
                                cells = table.cells(i),
                                header = false,
                                background = if (i % 2 == 1) MaterialTheme.colorScheme.surfaceContainerLow else Color.Transparent,
                                firstIsLabel = table.columns.firstOrNull()?.isBlank() == true && width > 1,
                                widths = widths,
                            )
                        }
                    }
                }
                if (scroll) {
                    Row(Modifier.horizontalScroll(rememberScrollState())) { body() }
                } else {
                    body()
                }
            }
        }
        table.note?.takeIf { it.isNotBlank() }?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun TableRow(cells: List<String>, header: Boolean, background: Color, firstIsLabel: Boolean, widths: List<Dp>) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(background)
            .padding(horizontal = RowPadding),
    ) {
        cells.forEachIndexed { i, cell ->
            val label = firstIsLabel && i == 0
            Text(
                text = inlineMarkup(cell, highlightColor()),
                style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                fontWeight = if (header) FontWeight.SemiBold else null,
                color = if (label) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .width(widths.getOrElse(i) { 72.dp })
                    .padding(horizontal = CellPadding / 2, vertical = 8.dp),
            )
        }
    }
}
