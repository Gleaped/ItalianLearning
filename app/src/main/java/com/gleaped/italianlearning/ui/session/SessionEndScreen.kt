package com.gleaped.italianlearning.ui.session

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.data.db.ReminderEntity
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.domain.progress.CourseProgress
import com.gleaped.italianlearning.domain.progress.HearIt
import com.gleaped.italianlearning.domain.speech.AudioKey
import com.gleaped.italianlearning.reminders.Notifications
import com.gleaped.italianlearning.reminders.toMask
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

/** The two goodbyes, by the man and the woman on alternate days. Recorded; mirrored in render_pack.py. */
private const val GOODBYE_MAN = "A domani!"
private const val GOODBYE_WOMAN = "Arrivederci!"

/** The hour of the gentle reminder offered after the first session. */
private const val REMINDER_HOUR = 19

/**
 * The end of the day's session: what went well, one line to hear again, and what comes tomorrow.
 * Never a score, never what is still waiting.
 */
@Composable
fun SessionEndScreen(onClose: () -> Unit, onMore: () -> Unit) {
    val container = LocalAppContainer.current
    val tts = container.tts
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val session = remember { GuidedSessionHolder.ended }
    val log = session?.log
    val mansDay = remember { LocalDate.now().toEpochDay() % 2 == 0L }
    // A line of today that exists as a recording, in the voice whose day it is when there is one.
    val again = remember {
        val voice = if (mansDay) AudioKey.VOICE_SECOND else AudioKey.VOICE_MAIN
        log?.lines.orEmpty()
            .filter { tts.hasVoiceFor(it, second = AudioKey.autoVoice(it) == AudioKey.VOICE_SECOND) }
            .let { lines -> lines.lastOrNull { AudioKey.autoVoice(it) == voice } ?: lines.lastOrNull() }
    }
    val tomorrow by produceState<Lesson?>(null) {
        val content = container.content.load()
        val now = container.settings.current()
        value = CourseProgress(content.course, content.units, container.learning.completedLessonIds.first(), now.unlockAllUnits, now.startLevel)
            .nextLesson()?.second
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        val name = settings?.userName?.trim().orEmpty()
        Column {
            Text(
                when {
                    session?.whole == false -> "Bene così"
                    name.isEmpty() -> "Fatto!"
                    else -> "Fatto, $name!"
                },
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                if (session?.whole == false) "You did some Italian today. Your place is saved." else "That's today's Italian done.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val said = log?.best().orEmpty()
        if (said.isNotEmpty()) {
            Section("Oggi hai detto", "Today you said") {
                said.forEach { LookupText("“$it”", style = MaterialTheme.typography.titleMedium) }
            }
        }
        log?.learned?.lastOrNull()?.let { item ->
            Section("Ora la sai", "Now you've got it") {
                LookupText(item, style = MaterialTheme.typography.titleMedium)
            }
        }
        again?.let { line ->
            Section("Riascolta", "Listen once more") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LookupText(line, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    SpeakerButton(line)
                }
            }
        }
        ReminderQuestion()
        tomorrow?.let { next ->
            // A line of it to hear, when it is recorded: something to be curious about.
            val taste = remember(next) {
                HearIt.taste(next)?.takeIf { tts.hasVoiceFor(it.text, second = it.man ?: (AudioKey.autoVoice(it.text) == AudioKey.VOICE_SECOND)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Domani: ${next.title}", style = MaterialTheme.typography.bodyLarge)
                    if (taste != null) {
                        Text("Hear how it starts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (taste != null) SpeakerButton(taste.text, second = taste.man)
            }
        }
        Button(
            onClick = {
                // With sound on, the session closes with a goodbye.
                if (settings?.autoPlayAudio == true) tts.speak(if (mansDay) GOODBYE_MAN else GOODBYE_WOMAN, second = mansDay)
                onClose()
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { Text("A domani") }
        TextButton(onClick = onMore, modifier = Modifier.fillMaxWidth()) { Text("Ancora un po'? A little more") }
    }
}

@Composable
private fun Section(title: String, english: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        Text(english, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

/** Asked once, after the first finished session, and only when there is no reminder yet. */
@Composable
private fun ReminderQuestion() {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    var answer by remember { mutableStateOf<String?>(null) }
    val ask by produceState(false) {
        value = !container.settings.reminderAsked.first() && container.database.reminderDao().all().isEmpty()
    }
    if (!ask) return

    fun close(reminder: Boolean, text: String) {
        answer = text
        container.appScope.launch {
            container.settings.markReminderAsked()
            if (reminder) {
                container.database.reminderDao().insert(
                    ReminderEntity(hour = REMINDER_HOUR, minute = 0, daysMask = DayOfWeek.entries.toSet().toMask(), enabled = true),
                )
                container.reminderScheduler.reschedule()
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        close(
            reminder = granted,
            text = if (granted) "Va bene, alle 19:00. You can change it in Settings." else "No reminder then. You can add one in Settings, Promemoria.",
        )
    }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val said = answer
            if (said != null) {
                Text(said, style = MaterialTheme.typography.bodyLarge)
            } else {
                Text("Ti va un promemoria?", style = MaterialTheme.typography.titleMedium)
                Text("Would a gentle reminder help?", style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifications.canPost(context)) {
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            close(reminder = true, text = "Va bene, alle 19:00. You can change it in Settings.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Sì, alle 19:00") }
                OutlinedButton(onClick = { close(reminder = false, text = "Va bene. You can add one later in Settings.") }, modifier = Modifier.fillMaxWidth()) {
                    Text("No, grazie")
                }
            }
        }
    }
}
