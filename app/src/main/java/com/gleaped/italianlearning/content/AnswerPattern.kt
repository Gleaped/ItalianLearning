package com.gleaped.italianlearning.content

/**
 * A short way to write many right translations: "Me lo [mandi|puoi mandare] per [email|mail]" stands
 * for four sentences. An empty choice leaves the words out: "[tu|]". Pure Kotlin.
 */
object AnswerPattern {
    private val GROUP = Regex("\\[([^\\[\\]]*)]")
    private val SPACES = Regex("\\s+")

    /** Every sentence [pattern] stands for. */
    fun expand(pattern: String): List<String> {
        var out = listOf("")
        var at = 0
        for (group in GROUP.findAll(pattern)) {
            val before = pattern.substring(at, group.range.first)
            val choices = group.groupValues[1].split('|')
            out = out.flatMap { start -> choices.map { start + before + it } }
            at = group.range.last + 1
        }
        return out.map { SPACES.replace(it + pattern.substring(at), " ").trim() }
    }

    /** The sentences of [patterns], with the capital and the full stop of [like], since a learner may be shown one. */
    fun expandAll(patterns: List<String>, like: String): List<String> {
        if (patterns.isEmpty()) return emptyList()
        val capital = like.firstOrNull()?.isUpperCase() == true
        val end = like.takeLastWhile { it in ".!?" }
        return patterns.flatMap(::expand).map { s -> (if (capital) s.replaceFirstChar(Char::uppercaseChar) else s) + end }.distinct()
    }
}
