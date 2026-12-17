package com.gleaped.italianlearning.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.gleaped.italianlearning.data.settings.UiStyle
import com.gleaped.italianlearning.ui.theme.LocalUiStyle
import com.gleaped.italianlearning.ui.theme.Majorca
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.gleaped.italianlearning.domain.practice.DailyMix
import com.gleaped.italianlearning.domain.practice.SpeakingMix
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.gleaped.italianlearning.domain.progress.ExamPlan
import com.gleaped.italianlearning.domain.progress.ExamReadiness
import com.gleaped.italianlearning.domain.progress.Readiness
import com.gleaped.italianlearning.domain.progress.Standing
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gleaped.italianlearning.domain.practice.WeakSpots
import com.gleaped.italianlearning.domain.feedback.ErrorLog
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import java.time.LocalDate
import com.gleaped.italianlearning.domain.practice.GuidedSession
import com.gleaped.italianlearning.domain.practice.SessionStep
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import com.gleaped.italianlearning.ui.session.SessionCard
import java.time.LocalTime

@Composable
fun HomeScreen(
    onStartLesson: (unitId: String, lessonId: String) -> Unit,
    onReview: () -> Unit,
    onCourse: () -> Unit,
    onPractice: () -> Unit = {},
    onProgress: () -> Unit = {},
    onMix: () -> Unit = {},
    onSpeak: () -> Unit = {},
    onProbe: () -> Unit = {},
    onErrors: () -> Unit = {},
    onExamSettings: () -> Unit = {},
    onOral: () -> Unit = {},
    onConversation: () -> Unit = {},
    onOralExam: () -> Unit = {},
    onVerbs: () -> Unit = {},
    onStartSession: (List<SessionStep>) -> Unit = {},
    onResumeSession: () -> Unit = {},
    onEndSession: () -> Unit = {},
    onEars: () -> Unit = {},
    onWalk: () -> Unit = {},
    onDiary: () -> Unit = {},
    onRadio: () -> Unit = {},
    onTraps: () -> Unit = {},
    onNumbers: () -> Unit = {},
    onPronouns: () -> Unit = {},
    onPrepositions: () -> Unit = {},
) {
    val container = LocalAppContainer.current
    val vm: OverviewViewModel = viewModel(factory = OverviewViewModel.factory(container))
    val overview by vm.overview.collectAsStateWithLifecycle()
    val o = overview
    if (o == null) {
        Box(Modifier.fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
        return
    }
    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "Buongiorno!"
        in 12..17 -> "Buon pomeriggio!"
        else -> "Buonasera!"
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val majorca = LocalUiStyle.current == UiStyle.MAJORCA
        if (majorca) {
            Column {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Majorca.Blue, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Text(greeting, style = MaterialTheme.typography.headlineMedium, color = Majorca.Cream)
                    Text(
                        if (o.streak > 0) "${o.streak} giorni di fila" else "Ogni giorno conta",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Majorca.Cream.copy(alpha = 0.85f),
                    )
                }
                Box(Modifier.fillMaxWidth().height(6.dp).background(Majorca.Terracotta))
            }
        } else {
            Text(greeting, style = MaterialTheme.typography.headlineMedium)
        }

        if (o.content.loadErrors.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(
                    "Some course content could not be loaded:\n" + o.content.loadErrors.joinToString("\n"),
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        // One button for the whole day: the session runs review, a lesson, weak spots and speaking in turn.
        val session by GuidedSessionHolder.state.collectAsStateWithLifecycle()
        val lastSessionDay by container.settings.lastSessionDay.collectAsStateWithLifecycle(0L)
        val sessionDoneToday = lastSessionDay == LocalDate.now().toEpochDay()
        val active = session
        val planned = run {
            val saved = o.checkpoint
            val savedUnit = saved?.let { o.content.units[it.unitId] }
            val savedLesson = savedUnit?.lessons?.firstOrNull { it.id == saved?.lessonId }
            val lesson = if (savedUnit != null && savedLesson != null) {
                GuidedSession.NextLesson(savedUnit.id, savedLesson.id, savedLesson.title, savedLesson.minutes)
            } else {
                o.progress.nextLesson()?.let { (u, l) -> GuidedSession.NextLesson(u.id, l.id, l.title, l.minutes) }
            }
            GuidedSession.plan(o.dueReviews + o.newCards, lesson, o.weakDue, o.speakAvailable, o.speakDoneToday)
        }
        SessionCard(
            active = active,
            planned = planned,
            doneToday = sessionDoneToday,
            onStart = { onStartSession(planned) },
            onResume = onResumeSession,
            onEnd = onEndSession,
        )

        if (o.reviewEased && !o.practicedToday) {
            Text(
                "Welcome back. Today is a light day: a short round is plenty and the rest can wait.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val recap by vm.recap.collectAsStateWithLifecycle()
        recap?.let { week ->
            val scope = rememberCoroutineScope()
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Your week", style = MaterialTheme.typography.titleSmall)
                    Text(week.text, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { scope.launch { container.settings.markRecapSeen(week.weekStartEpochDay) } }) { Text("OK") }
                }
            }
        }

        o.whatsNew?.let { note ->
            val scope = rememberCoroutineScope()
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("What's new", style = MaterialTheme.typography.titleSmall)
                    Text(note.text, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { scope.launch { container.settings.markWhatsNewSeen(note.id) } }) { Text("Got it") }
                }
            }
        }

        if (majorca) {
            val nextLesson = o.progress.nextLesson()
            val reviewCount = o.dueReviews + o.newCards
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MajorcaTile(
                        "🃏", "Ripasso", if (reviewCount == 0) "tutto fatto" else if (reviewCount > 20) "con calma" else "$reviewCount carte",
                        TileStyle.TERRACOTTA, Modifier.weight(1f), onReview,
                    )
                    MajorcaTile(
                        "📘", "Lezione", nextLesson?.second?.title ?: "il corso",
                        TileStyle.BLUE, Modifier.weight(1f),
                    ) {
                        if (nextLesson != null) onStartLesson(nextLesson.first.id, nextLesson.second.id) else onCourse()
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MajorcaTile("🗣", "Parlare", "una missione", TileStyle.PLAIN, Modifier.weight(1f), onConversation)
                    MajorcaTile("📈", "Progressi", "per abilità", TileStyle.PLAIN, Modifier.weight(1f), onProgress)
                }
            }
        }

        // With a session to do, the other choices fold away: one clear thing to start with.
        val sessionFocus = !sessionDoneToday && (active != null || planned.isNotEmpty())
        var showChoices by rememberSaveable { mutableStateOf(false) }
        if (sessionFocus) {
            TextButton(onClick = { showChoices = !showChoices }, modifier = Modifier.fillMaxWidth()) {
                Text(if (showChoices) "Hide the other choices" else "Or choose for yourself")
            }
        }
        if (!sessionFocus || showChoices) {
        // Next lesson
        val next = o.progress.nextLesson()
        // A lesson left part-way comes first: finishing it is the quickest win.
        val saved = o.checkpoint
        val savedUnit = saved?.let { o.content.units[it.unitId] }
        val savedLesson = savedUnit?.lessons?.firstOrNull { it.id == saved?.lessonId }
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (saved != null && savedUnit != null && savedLesson != null) {
                    val total = savedLesson.exercises.size
                    Text("Continue your lesson", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(savedLesson.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${savedUnit.title} · step ${minOf(saved.index + 1, total)} of $total",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(onClick = { onStartLesson(savedUnit.id, savedLesson.id) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Continue lesson")
                    }
                } else if (next != null) {
                    val (unit, lesson) = next
                    Text("Next lesson", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(lesson.title, style = MaterialTheme.typography.titleLarge)
                    Text("${unit.title} · ${unit.level} · about ${lesson.minutes} min", style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { onStartLesson(unit.id, lesson.id) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Start lesson")
                    }
                } else {
                    Text("You're up to date!", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "All available lessons are done. New units will appear as content is added — meanwhile, review or revisit a refresher.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(onClick = onCourse, modifier = Modifier.fillMaxWidth()) { Text("Open course map") }
                }
            }
        }

        // Today's plan: what is worth doing today, ticked off as it gets done.
        val reviewReady = o.dueReviews + o.newCards
        val lessonTarget: (() -> Unit)? = when {
            saved != null && savedUnit != null && savedLesson != null -> ({ onStartLesson(savedUnit.id, savedLesson.id) })
            next != null -> ({ onStartLesson(next.first.id, next.second.id) })
            else -> null
        }
        val weakRound = minOf(o.weakDue, WeakSpots.SESSION_SIZE)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Il piano di oggi", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text(
                        when {
                            o.streak > 1 -> "${o.streak} days in a row"
                            o.streak == 1 -> "1 day so far"
                            else -> ""
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    when {
                        o.practicedToday -> "You have practised today. Anything more is a bonus."
                        o.streak > 0 -> "Any one of these keeps your streak going."
                        else -> "Any one of these counts as practice for today."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
                // The card above already offers the next lesson; here it only shows once done.
                if (o.lessonsToday > 0) {
                    PlanRow(
                        done = true,
                        title = "A lesson",
                        detail = if (o.lessonsToday == 1) "Done: 1 lesson today" else "Done: ${o.lessonsToday} lessons today",
                        onClick = lessonTarget,
                    )
                }
                PlanRow(
                    done = reviewReady == 0,
                    title = "Review cards",
                    detail = when {
                        reviewReady == 0 -> "Nothing waiting right now"
                        reviewReady > 20 -> "A few minutes is plenty today, the rest can wait"
                        o.reviewEased -> "${o.dueReviews} for today, the rest can wait. About ${(reviewReady + 5) / 6} min"
                        o.newCards > 0 -> "${o.dueReviews} due and ${o.newCards} new, about ${(reviewReady + 5) / 6} min"
                        else -> "${o.dueReviews} due, about ${(reviewReady + 5) / 6} min"
                    },
                    onClick = onReview,
                )
                if (o.weakDue > 0) {
                    PlanRow(
                        done = false,
                        title = "Punti deboli",
                        detail = (if (o.weakDue == 1) "1 item you missed is" else "${o.weakDue} items you missed are") +
                            " ready for another go, about ${(weakRound + 1) / 2} min",
                        onClick = onPractice,
                    )
                }
                if (o.speakAvailable) {
                    PlanRow(
                        done = o.speakDoneToday,
                        title = "Parla",
                        detail = if (o.speakDoneToday) {
                            "Done today. Tap to say a few more"
                        } else {
                            "${SpeakingMix.SIZE} things to say aloud, about ${SpeakingMix.SIZE} min"
                        },
                        onClick = onSpeak,
                    )
                }
                var showMore by rememberSaveable { mutableStateOf(false) }
                val errorLog by container.settings.errorLog.collectAsStateWithLifecycle(emptyList())
                val topError = ErrorLog.profile(errorLog, LocalDate.now().toEpochDay()).firstOrNull()
                val moreCount = listOf(true, topError != null, true, true, true, o.readSuggestion != null, o.listenSuggestion != null, o.probeAvailable, o.mixAvailable).count { it }
                if (showMore) {
                PlanRow(
                    done = false,
                    title = "Coniuga",
                    detail = "Ten verb forms in the tenses you choose, about 3 min",
                    onClick = onVerbs,
                )
                topError?.let { e ->
                    PlanRow(
                        done = false,
                        title = "I tuoi errori: ${e.kind.italian.lowercase()}",
                        detail = "Your commonest slip lately (${e.percent}%). A short round on just that, about 5 min",
                        onClick = onErrors,
                    )
                }
                PlanRow(
                    done = false,
                    title = "Orecchio",
                    detail = "Hear a word, pick which of two it was: pala or palla? Six voices, about 3 min",
                    onClick = onEars,
                )
                PlanRow(
                    done = false,
                    title = "In cammino",
                    detail = "Hands-free: hear the English, say the Italian aloud. For a walk or the commute, about 5 min",
                    onClick = onWalk,
                )
                PlanRow(
                    done = false,
                    title = "Diario",
                    detail = "Today's question about your own life, in three sentences, about 5 min",
                    onClick = onDiary,
                )
                PlanRow(
                    done = false,
                    title = "Radio",
                    detail = "The recordings of lessons you've finished, back to back at natural speed. Just listen",
                    onClick = onRadio,
                )
                PlanRow(
                    done = false,
                    title = "Trappole",
                    detail = "The mistakes English speakers make in Italian, met on purpose. About 3 min",
                    onClick = onTraps,
                )
                PlanRow(
                    done = false,
                    title = "Numeri al volo",
                    detail = "Prices, times, dates and phone numbers said fast. You type the digits. About 3 min",
                    onClick = onNumbers,
                )
                PlanRow(
                    done = false,
                    title = "Pronomi",
                    detail = "Rewrite sentences with pronouns, from lo to gliel'ha data and dammelo. About 3 min",
                    onClick = onPronouns,
                )
                PlanRow(
                    done = false,
                    title = "Preposizioni",
                    detail = "A Milano, in Spagna, dal medico, finire di: fill the gap. About 3 min",
                    onClick = onPrepositions,
                )
                o.readSuggestion?.let { r ->
                    PlanRow(
                        done = false,
                        title = "Leggere: ${r.title}",
                        detail = "About ${r.percent}% of the words are ones you know. Reading a little every day pays off.",
                        onClick = { onStartLesson(r.unitId, r.lessonId) },
                    )
                }
                o.listenSuggestion?.let { l ->
                    PlanRow(
                        done = false,
                        title = "Ascoltare: ${l.title}",
                        detail = "About ${l.percent}% of the words are ones you know.",
                        onClick = { onStartLesson(l.unitId, l.lessonId) },
                    )
                }
                if (o.probeAvailable) {
                    PlanRow(
                        done = false,
                        title = "Ripasso a distanza",
                        detail = "Questions you first answered weeks ago, to see what has really stayed",
                        onClick = onProbe,
                    )
                }
                if (o.mixAvailable) {
                    PlanRow(
                        done = o.mixDoneToday,
                        title = "Mix del giorno",
                        detail = if (o.mixDoneToday) {
                            "Done today. Tap for another mix"
                        } else {
                            "${DailyMix.SIZE} mixed questions from lessons you have finished, about ${DailyMix.SIZE / 2} min"
                        },
                        onClick = onMix,
                    )
                }
                }
                TextButton(onClick = { showMore = !showMore }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (showMore) "Show less" else "More practice ($moreCount)")
                }
            }
        }
        }

        SpeakingCard(onConversation = onConversation, onOralExam = onOralExam, onOral = onOral)

        ExamCard(o, onProgress = onProgress, onSettings = onExamSettings, onOral = onOral)

        OutlinedButton(onClick = onProgress, modifier = Modifier.fillMaxWidth()) {
            Text("Progress by skill and my writing")
        }

        // Level progress
        Text("Your levels", style = MaterialTheme.typography.titleMedium)
        val foundation = o.content.course.levels.filter { it.alwaysOpen }.map { it.id }.toSet()
        o.progress.levelProgress().filter { lp -> lp.total > 0 && (lp.levelId !in foundation || lp.completed > 0) }.forEach { lp ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    Text(lp.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text(
                        if (lp.total == 0) "coming soon" else "${lp.completed}/${lp.total} lessons",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                LinearProgressIndicator(progress = { lp.fraction }, modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Entry to the speaking practice: free conversation scenes and the exam oral rehearsal. */
@Composable
private fun SpeakingCard(onConversation: () -> Unit, onOralExam: () -> Unit, onOral: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Parliamo!", style = MaterialTheme.typography.titleMedium)
            Text(
                "Talk with a partner who answers what you say, from your first day to the exam oral.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onConversation) { Text("Conversazione") }
                OutlinedButton(onClick = onOralExam) { Text("Esame orale") }
            }
            TextButton(onClick = onOral) { Text("Quick speaking rounds") }
        }
    }
}

/** Countdown to the exam, the weekly pace that keeps to it, and a rough score against the pass marks. */
@Composable
private fun ExamCard(o: Overview, onProgress: () -> Unit, onSettings: () -> Unit, onOral: () -> Unit) {
    val today = LocalDate.now().toEpochDay()
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Esame CELI 3", style = MaterialTheme.typography.titleMedium)
            if (o.examDateEpochDay <= 0L) {
                Text(
                    "Set the day of your exam to see a countdown and how many lessons a week keep you on course. It is optional.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onSettings) { Text("Set exam date") }
            } else {
                val left = ExamPlan.daysLeft(o.examDateEpochDay, today)
                Text(
                    when {
                        left > 1 -> "$left days to go"
                        left == 1 -> "The exam is tomorrow"
                        left == 0 -> "The exam is today. In bocca al lupo!"
                        else -> "The exam date has passed. You can set a new one in Settings."
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
                val pace = ExamPlan.lessonsPerWeek(o.remainingLessons, left)
                val paceLine = when {
                    left < 0 -> null
                    o.remainingLessons == 0 -> "You have finished every lesson up to B2. Keep going with reviews and the mock papers."
                    pace == null -> null
                    else -> "${o.remainingLessons} lessons to finish B2: about $pace a week gets you there."
                }
                paceLine?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            ReadinessLines(o.readiness)
            Row {
                TextButton(onClick = onProgress) { Text("Estimate by part") }
                TextButton(onClick = onOral) { Text("Prova orale") }
            }
        }
    }
}

@Composable
private fun ReadinessLines(r: Readiness) {
    val written = r.written
    val oral = r.oral
    if (written == null && oral == null) {
        Text(
            "A score estimate appears once you have answered enough in each skill.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    fun line(label: String, points: Int?, max: Int, pass: Int): String {
        if (points == null) return "$label: not enough answers yet"
        val where = when (ExamReadiness.standing(points, pass, max)) {
            Standing.ABOVE -> "above the pass mark"
            Standing.NEAR -> "close to the pass mark"
            Standing.BELOW -> "below the pass mark"
        }
        return "$label: about $points of $max, $where ($pass)"
    }
    Text(line("Written", written, ExamReadiness.WRITTEN_MAX, ExamReadiness.WRITTEN_PASS), style = MaterialTheme.typography.bodyMedium)
    Text(line("Oral", oral, ExamReadiness.ORAL_MAX, ExamReadiness.ORAL_PASS), style = MaterialTheme.typography.bodyMedium)
    Text(
        "A rough guide from your lesson answers, not a prediction.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** One line of today's plan: a tick or an open circle, what it is, and how much there is. */
@Composable
private fun PlanRow(done: Boolean, title: String, detail: String, onClick: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            if (done) "✓" else "○",
            style = MaterialTheme.typography.titleLarge,
            color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            // The detail line already says whether it is done.
            modifier = Modifier.clearAndSetSemantics { },
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (detail.isNotBlank()) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private enum class TileStyle { PLAIN, BLUE, TERRACOTTA }

/** A square "ceramic tile" shortcut: thick blue border, a faint dotted pattern and a big icon. */
@Composable
private fun MajorcaTile(
    icon: String,
    title: String,
    subtitle: String,
    style: TileStyle,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val bg = when (style) {
        TileStyle.PLAIN -> Color.White
        TileStyle.BLUE -> Majorca.Blue
        TileStyle.TERRACOTTA -> Majorca.Terracotta
    }
    val fg = if (style == TileStyle.PLAIN) Majorca.Blue else Color.White
    val border = if (style == TileStyle.TERRACOTTA) Majorca.TerracottaDark else Majorca.Blue
    val shape = RoundedCornerShape(6.dp)
    Column(
        modifier = modifier
            .aspectRatio(1.1f)
            .clip(shape)
            .background(bg)
            .border(BorderStroke(3.dp, border), shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text(icon, fontSize = 30.sp, modifier = Modifier.padding(bottom = 6.dp).clearAndSetSemantics { })
        Text(title, color = fg, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, color = fg.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, maxLines = 2)
    }
}
