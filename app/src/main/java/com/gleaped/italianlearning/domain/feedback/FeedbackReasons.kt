package com.gleaped.italianlearning.domain.feedback

/**
 * How much of "why" the answer panel shows at once. A wrong answer gets one reason; a right one
 * gets none unless asked. The rest waits behind a tap, so the panel stays short. Pure Kotlin.
 */
data class FeedbackReasons(val shown: String?, val more: List<String>) {
    companion object {
        fun of(whys: List<String>, explanation: String?, right: Boolean): FeedbackReasons {
            val all = (whys + listOfNotNull(explanation)).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            return if (right) FeedbackReasons(null, all) else FeedbackReasons(all.firstOrNull(), all.drop(1))
        }
    }
}
