package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.conversation.CallEngine
import com.gleaped.italianlearning.domain.conversation.CompanyEngine
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class LearnerAnswersTest {
    @Test
    fun whatLearnersSayGetsAnAnswerThatFits() {
        val calls = CallEngine.parse(File("src/main/assets/practice/calls.txt").readText()).associateBy { it.id }
        val company = CompanyEngine.parse(File("src/main/assets/practice/company.txt").readText()).associateBy { it.id }
        val wrong = File("src/test/resources/conversation/answers.txt").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { row ->
            val (id, turn, words, expected) = row.split('|')
            val answer = calls[id]?.let { call ->
                CallEngine(call).apply { repeat(turn.toInt()) { goOn() } }.respond(listOf(words)).lines.first()
            } ?: CompanyEngine(company.getValue(id)).apply { repeat(turn.toInt()) { goOn() } }.respond(listOf(words)).lines.first().line
            "$row  GOT  $answer".takeIf { !answer.startsWith(expected) }
        }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }
}
