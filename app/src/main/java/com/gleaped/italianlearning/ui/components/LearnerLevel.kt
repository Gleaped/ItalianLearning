package com.gleaped.italianlearning.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.progress.CourseProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * The level the learner is working at: that of the next lesson, or C1 when the course is done.
 * Null for the moment it takes to work out.
 */
@Composable
fun rememberLearnerLevel(): String? {
    val container = LocalAppContainer.current
    val level by produceState<String?>(null, container) {
        val settings = container.settings.current()
        val completed = container.learning.completedLessonIds.first()
        value = withContext(Dispatchers.Default) {
            val content = container.content.load()
            CourseProgress(content.course, content.units, completed, settings.unlockAllUnits, settings.startLevel).learnerLevel()
        }
    }
    return level
}

/** The [offered] level that suits the learner: the highest one not above theirs. */
@Composable
fun rememberPracticeLevel(offered: List<String>): String {
    val learner = rememberLearnerLevel() ?: StartLevel.DEFAULT.id
    return StartLevel.fit(learner, offered)
}
