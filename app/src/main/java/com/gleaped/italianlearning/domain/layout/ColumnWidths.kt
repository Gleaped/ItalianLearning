package com.gleaped.italianlearning.domain.layout

/** Shares a table's width between its columns. Pure Kotlin; any one unit of length. */
object ColumnWidths {
    /**
     * Every column gets [longestWord], so no word is ever broken. When that leaves [room], it goes
     * first to columns whose [fullText] needs more, in proportion to what they lack, and then to
     * all alike. The sum is above [room] only when the longest words do not fit side by side.
     */
    fun of(longestWord: List<Float>, fullText: List<Float>, room: Float): List<Float> {
        val spare = room - longestWord.sum()
        if (longestWord.isEmpty() || spare <= 0f) return longestWord
        val lacking = longestWord.indices.map { (fullText[it] - longestWord[it]).coerceAtLeast(0f) }
        val lack = lacking.sum()
        val given = minOf(spare, lack)
        val even = (spare - given) / longestWord.size
        return longestWord.indices.map { i -> longestWord[i] + (if (lack > 0f) given * lacking[i] / lack else 0f) + even }
    }
}
