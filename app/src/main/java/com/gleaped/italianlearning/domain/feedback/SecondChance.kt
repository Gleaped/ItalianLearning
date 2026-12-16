package com.gleaped.italianlearning.domain.feedback

/**
 * Prompt first, answer second. Classroom studies find that prompting a learner to correct
 * themselves (a hint, then another try) beats simply showing the right form, so a wrong typed
 * answer gets one more go before the answer is revealed.
 */
object SecondChance {
    /** A hint that narrows the answer down without giving it away. */
    fun hint(expected: String?): String {
        val answer = expected?.trim().orEmpty()
        if (answer.isEmpty()) return "Not quite. Look at it again and have another go."
        val words = answer.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val first = words.first().firstOrNull { it.isLetter() }
        val count = if (words.size == 1) "one word" else "${words.size} words"
        return if (first != null) {
            "Not quite. The answer is $count and starts with “${first.lowercaseChar()}”. Have another go."
        } else {
            "Not quite. The answer is $count. Have another go."
        }
    }

    /** Whether a wrong answer is held back for a second try. */
    fun offered(wrong: Boolean, typed: Boolean, inReAskRound: Boolean, alreadyTried: Boolean): Boolean =
        wrong && typed && !inReAskRound && !alreadyTried
}
