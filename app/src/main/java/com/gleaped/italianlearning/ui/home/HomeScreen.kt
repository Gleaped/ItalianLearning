package com.gleaped.italianlearning.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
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
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.gleaped.italianlearning.ui.practice.rememberDrillRevisits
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
    onGym: () -> Unit = {},
    onStartSession: (List<SessionStep>) -> Unit = {},
    onResumeSession: () -> Unit = {},
    onEndSession: () -> Unit = {},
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
    val majorca = LocalUiStyle.current == UiStyle.MAJORCA
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Today is built in four calm layers, each with one job:
        // 1) where you are (greeting and streak), 2) the one thing to do now (the session),
        // 3) shortcuts if you'd rather choose, 4) a few suggestions and your path to the exam.
        HomeHeader(greeting, o.streak, o.practicedToday, majorca)

        if (o.content.loadErrors.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(
                    "Some course content could not be loaded:\n" + o.content.loadErrors.joinToString("\n"),
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        // At most one notice at a time, so news never crowds out the day's work.
        val recap by vm.recap.collectAsStateWithLifecycle()
        val news = o.whatsNew
        val week = recap
        when {
            news != null -> Notice("What's new", news.text, "Got it") { scope.launch { container.settings.markWhatsNewSeen(news.id) } }
            week != null -> Notice("Your week", week.text, "OK") { scope.launch { container.settings.markRecapSeen(week.weekStartEpochDay) } }
        }

        // The one thing to do now: the guided session runs review, a lesson, weak spots, a drill and speaking in turn.
        val session by GuidedSessionHolder.state.collectAsStateWithLifecycle()
        val lastSessionDay by container.settings.lastSessionDay.collectAsStateWithLifecycle(0L)
        val sessionDoneToday = lastSessionDay == LocalDate.now().toEpochDay()
        val active = session
        val sessionErrors by container.settings.errorLog.collectAsStateWithLifecycle(emptyList())
        val revisit = rememberDrillRevisits()
        val saved = o.checkpoint
        val savedUnit = saved?.let { o.content.units[it.unitId] }
        val savedLesson = savedUnit?.lessons?.firstOrNull { it.id == saved?.lessonId }
        val next = o.progress.nextLesson()
        val planned = run {
            val lesson = if (savedUnit != null && savedLesson != null) {
                GuidedSession.NextLesson(savedUnit.id, savedLesson.id, savedLesson.title, savedLesson.minutes)
            } else {
                next?.let { (u, l) -> GuidedSession.NextLesson(u.id, l.id, l.title, l.minutes) }
            }
            GuidedSession.plan(
                o.dueReviews + o.newCards, lesson, o.weakDue, o.speakAvailable, o.speakDoneToday,
                drill = com.gleaped.italianlearning.domain.practice.DailyDrill.choose(
                    LocalDate.now().toEpochDay(),
                    ErrorLog.profile(sessionErrors, LocalDate.now().toEpochDay()).firstOrNull()?.kind,
                    revisit,
                ),
            )
        }
        val sessionShown = active != null || planned.isNotEmpty() || sessionDoneToday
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
        val openLesson: () -> Unit = when {
            savedUnit != null && savedLesson != null -> ({ onStartLesson(savedUnit.id, savedLesson.id) })
            next != null -> ({ onStartLesson(next.first.id, next.second.id) })
            else -> onCourse
        }
        if (!sessionShown) {
            // No session to offer (nothing due, nothing new): the next lesson is the one thing to do.
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (next != null) {
                        Text("Next lesson", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(next.second.title, style = MaterialTheme.typography.titleLarge)
                        Text("${next.first.title} · ${next.first.level} · about ${next.second.minutes} min", style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = openLesson, modifier = Modifier.fillMaxWidth()) { Text("Start lesson") }
                    } else {
                        Text("You're up to date!", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Every lesson is done. Review, the Palestra and the exam papers keep it all fresh.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedButton(onClick = onCourse, modifier = Modifier.fillMaxWidth()) { Text("Open the course") }
                    }
                }
            }
        }

        // Shortcuts, for when you'd rather choose: four tiles, always in the same place.
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Scegli tu", "Or pick one thing yourself")
            val reviewReady = o.dueReviews + o.newCards
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeTile(
                    "🃏", "Ripasso",
                    when {
                        reviewReady == 0 -> "All done"
                        reviewReady > 20 -> "A few minutes is plenty"
                        else -> "$reviewReady cards, about ${(reviewReady + 5) / 6} min"
                    },
                    TileStyle.TERRACOTTA, majorca, Modifier.weight(1f), onReview,
                )
                HomeTile(
                    "📘",
                    if (savedLesson != null) "Continua" else "Lezione",
                    savedLesson?.title ?: next?.second?.title ?: "The course map",
                    TileStyle.BLUE, majorca, Modifier.weight(1f), openLesson,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeTile("🗣", "Parlare", "Talk with a partner who answers", TileStyle.PLAIN, majorca, Modifier.weight(1f), onConversation)
                HomeTile("🏋", "Palestra", "Short drills, one skill at a time", TileStyle.PLAIN, majorca, Modifier.weight(1f), onGym)
            }
        }

        // A few suggestions picked for today, most useful first; the rest one tap away.
        val errorLog by container.settings.errorLog.collectAsStateWithLifecycle(emptyList())
        val topError = ErrorLog.profile(errorLog, LocalDate.now().toEpochDay()).firstOrNull()
        val weakRound = minOf(o.weakDue, WeakSpots.SESSION_SIZE)
        val suggestions = buildList<Suggestion> {
            if (o.weakDue > 0) {
                add(Suggestion("Punti deboli", (if (o.weakDue == 1) "1 item you missed is" else "${o.weakDue} items you missed are") + " ready for another go, about ${(weakRound + 1) / 2} min", onPractice))
            }
            if (o.speakAvailable && !o.speakDoneToday) {
                add(Suggestion("Parla", "${SpeakingMix.SIZE} things to say aloud, about ${SpeakingMix.SIZE} min", onSpeak))
            }
            topError?.let { e ->
                add(Suggestion("I tuoi errori: ${e.kind.italian.lowercase()}", "Your commonest slip lately (${e.percent}%). A short round on just that", onErrors))
            }
            o.readSuggestion?.let { r ->
                add(Suggestion("Leggere: ${r.title}", "You know about ${r.percent}% of the words", { onStartLesson(r.unitId, r.lessonId) }))
            }
            o.listenSuggestion?.let { l ->
                add(Suggestion("Ascoltare: ${l.title}", "You know about ${l.percent}% of the words", { onStartLesson(l.unitId, l.lessonId) }))
            }
            if (o.probeAvailable) add(Suggestion("Ripasso a distanza", "Questions from weeks ago: what has really stayed?", onProbe))
            if (o.mixAvailable && !o.mixDoneToday) {
                add(Suggestion("Mix del giorno", "${DailyMix.SIZE} mixed questions from finished lessons, about ${DailyMix.SIZE / 2} min", onMix))
            }
        }
        if (suggestions.isNotEmpty()) {
            var showAll by rememberSaveable { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionTitle("Suggeriti", "Picked for today")
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        (if (showAll) suggestions else suggestions.take(SUGGESTIONS_SHOWN)).forEach { sug ->
                            PlanRow(done = false, title = sug.title, detail = sug.detail, onClick = sug.onClick)
                        }
                        if (suggestions.size > SUGGESTIONS_SHOWN) {
                            TextButton(onClick = { showAll = !showAll }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (showAll) "Show fewer" else "Show all ${suggestions.size}")
                            }
                        }
                    }
                }
            }
        }

        // Where you are on the way: the current level, the exam, and the way into Progress.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionTitle("Il tuo percorso", "Your level and the exam")
            PathCard(o, onCourse = onCourse, onProgress = onProgress, onSettings = onExamSettings, onOralExam = onOralExam, onOral = onOral)
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** How many suggestions show before "Show all". */
private const val SUGGESTIONS_SHOWN = 3

private class Suggestion(val title: String, val detail: String, val onClick: () -> Unit)

/** The greeting and, under it, the streak in words. */
@Composable
private fun HomeHeader(greeting: String, streak: Int, practicedToday: Boolean, majorca: Boolean) {
    val line = when {
        streak > 1 && practicedToday -> "$streak giorni di fila. Today counts already."
        streak > 1 -> "$streak giorni di fila"
        practicedToday -> "You've practised today"
        else -> "Ogni giorno conta"
    }
    if (majorca) {
        Column {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Majorca.Blue, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Text(greeting, style = MaterialTheme.typography.headlineMedium, color = Majorca.Cream)
                Text(line, style = MaterialTheme.typography.bodyMedium, color = Majorca.Cream.copy(alpha = 0.85f))
            }
            Box(Modifier.fillMaxWidth().height(6.dp).background(Majorca.Terracotta))
        }
    } else {
        Column {
            Text(greeting, style = MaterialTheme.typography.headlineMedium)
            Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A section heading: Italian title, English line under it. */
@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One dismissible notice (what's new, the weekly recap). */
@Composable
private fun Notice(title: String, text: String, dismiss: String, onDismiss: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 8.dp, top = 2.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text(dismiss) }
        }
    }
}

/** The current level with its bar, the exam countdown and a rough estimate, and links to Progress and the oral. */
@Composable
private fun PathCard(
    o: Overview,
    onCourse: () -> Unit,
    onProgress: () -> Unit,
    onSettings: () -> Unit,
    onOralExam: () -> Unit,
    onOral: () -> Unit,
) {
    val today = LocalDate.now().toEpochDay()
    val foundation = o.content.course.levels.filter { it.alwaysOpen }.map { it.id }.toSet()
    val levels = o.progress.levelProgress().filter { lp -> lp.total > 0 && lp.levelId !in foundation }
    val current = levels.firstOrNull { it.completed < it.total } ?: levels.lastOrNull()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (current != null) {
                Column(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onCourse),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row {
                        Text(current.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text("${current.completed} of ${current.total} lessons", style = MaterialTheme.typography.bodySmall)
                    }
                    LinearProgressIndicator(progress = { current.fraction }, modifier = Modifier.fillMaxWidth())
                }
            }
            if (o.examDateEpochDay <= 0L) {
                Text("CELI 3: set the exam day for a countdown and a weekly pace.", style = MaterialTheme.typography.bodyMedium)
            } else {
                val left = ExamPlan.daysLeft(o.examDateEpochDay, today)
                val pace = ExamPlan.lessonsPerWeek(o.remainingLessons, left)
                Text(
                    when {
                        left > 1 -> "CELI 3 in $left days" + (pace?.let { " · about $it lessons a week" } ?: "")
                        left == 1 -> "CELI 3 tomorrow. In bocca al lupo!"
                        left == 0 -> "CELI 3 today. In bocca al lupo!"
                        else -> "The exam date has passed; set a new one in Settings."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
            }
            estimateLine(o.readiness)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onProgress) { Text("Progressi") }
                TextButton(onClick = onOralExam) { Text("Esame orale") }
                if (o.examDateEpochDay <= 0L) {
                    TextButton(onClick = onSettings) { Text("Set date") }
                } else {
                    TextButton(onClick = onOral) { Text("Prova orale") }
                }
            }
        }
    }
}

/** One line: a rough score against the pass marks, or null before there are enough answers. */
private fun estimateLine(r: Readiness): String? {
    fun part(label: String, points: Int?, max: Int, pass: Int): String? {
        if (points == null) return null
        val where = when (ExamReadiness.standing(points, pass, max)) {
            Standing.ABOVE -> "above"
            Standing.NEAR -> "near"
            Standing.BELOW -> "below"
        }
        return "$label about $points/$max ($where the pass mark of $pass)"
    }
    val parts = listOfNotNull(
        part("Written", r.written, ExamReadiness.WRITTEN_MAX, ExamReadiness.WRITTEN_PASS),
        part("oral", r.oral, ExamReadiness.ORAL_MAX, ExamReadiness.ORAL_PASS),
    )
    if (parts.isEmpty()) return null
    return parts.joinToString(", ").replaceFirstChar { it.uppercase() } + ". A rough guide, not a prediction."
}

/** A shortcut tile: Majorca's ceramic tile, or a tonal card in the plain style. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTile(
    icon: String,
    title: String,
    subtitle: String,
    style: TileStyle,
    majorca: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    if (majorca) {
        MajorcaTile(icon, title, subtitle, style, modifier, onClick)
        return
    }
    val container = when (style) {
        TileStyle.PLAIN -> MaterialTheme.colorScheme.surfaceVariant
        TileStyle.BLUE -> MaterialTheme.colorScheme.primaryContainer
        TileStyle.TERRACOTTA -> MaterialTheme.colorScheme.tertiaryContainer
    }
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = container),
        modifier = modifier.height(TILE_HEIGHT),
    ) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.Bottom) {
            Text(icon, fontSize = 24.sp, modifier = Modifier.padding(bottom = 4.dp).clearAndSetSemantics { })
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 2)
        }
    }
}

private val TILE_HEIGHT = 112.dp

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
            .height(TILE_HEIGHT)
            .clip(shape)
            .background(bg)
            .border(BorderStroke(3.dp, border), shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text(icon, fontSize = 26.sp, modifier = Modifier.padding(bottom = 6.dp).clearAndSetSemantics { })
        Text(title, color = fg, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, color = fg.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, maxLines = 2)
    }
}
