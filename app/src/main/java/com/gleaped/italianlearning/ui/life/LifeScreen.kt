package com.gleaped.italianlearning.ui.life

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.conversation.ConversationLog
import com.gleaped.italianlearning.domain.life.LetterPart
import com.gleaped.italianlearning.domain.life.Life
import com.gleaped.italianlearning.domain.life.LifeBook
import com.gleaped.italianlearning.domain.life.LifeLine
import com.gleaped.italianlearning.domain.life.LifeNeed
import com.gleaped.italianlearning.domain.life.LifeStage
import com.gleaped.italianlearning.domain.life.LifeStep
import com.gleaped.italianlearning.domain.life.Lived
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.progress.CourseProgress
import com.gleaped.italianlearning.domain.progress.Pace
import com.gleaped.italianlearning.domain.progress.PaceReport
import com.gleaped.italianlearning.ui.components.ItalianText
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.lesson.AnswerField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The road and where the learner stands on it. */
data class LifeState(val book: LifeBook, val steps: List<LifeStep>, val next: LifeStep?, val pace: PaceReport? = null) {
    fun count(stage: LifeStage): Int = steps.count { it.stage == stage }
}

/** The moments with today's progress; null while they load. */
@Composable
fun rememberLife(): LifeState? {
    val container = LocalAppContainer.current
    val completed by container.learning.completedLessonIds.collectAsStateWithLifecycle(null)
    val played by container.conversations.entries.collectAsStateWithLifecycle()
    val lived by container.life.lived.collectAsStateWithLifecycle()
    val days by container.learning.lessonDays.collectAsStateWithLifecycle(emptyList())
    LaunchedEffect(Unit) {
        container.conversations.loadLog()
        container.life.load()
    }
    val state by produceState<LifeState?>(null, completed, played, lived, days) {
        val done = completed ?: return@produceState
        value = withContext(Dispatchers.Default) {
            val book = container.life.book()
            val content = container.content.load()
            val settings = container.settings.current()
            val progress = CourseProgress(content.course, content.units, done, settings.unlockAllUnits, settings.startLevel)
            val steps = Life.steps(book, content.units, progress::isUnitComplete, { it in done }, ConversationLog.completions(played).keys, lived, settings.startLevel)
            // Only the course's own lessons, added ones that are skipped left out: what stands between here and the end of a level.
            val left = progress.studyPath.filter { it.available }.groupBy { it.level }
                .map { (level, refs) -> level to refs.sumOf { r -> content.units[r.id]?.lessons.orEmpty().count { it.id !in done && !progress.skipped(r.id, it) } } }
            val own = progress.studyPath.flatMap { r -> content.units[r.id]?.lessons.orEmpty().map { it.id } }.toSet()
            val pace = Pace.report(left, days.filter { it.first in own }.map { it.second }, LocalDate.now().toEpochDay())
            LifeState(book, steps, Life.next(steps, settings.startLevel), pace)
        }
    }
    return state
}

/** "La tua vita in italiano": twenty-five moments, from the first coffee to speaking in public. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeScreen(onBack: () -> Unit, onOpen: (id: String) -> Unit, onLetter: () -> Unit = {}) {
    val state = rememberLife()
    Scaffold(topBar = { LifeBar("La tua vita in italiano", onBack) }) { padding ->
        if (state == null) {
            Box(Modifier.fillMaxSize().padding(padding)) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("This is where it is going: a life that happens in Italian.", style = MaterialTheme.typography.bodyLarge)
            Text(
                summary(state),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.next?.let { NextCard(it) { onOpen(it.moment.id) } }
            LetterCard(state, onLetter)
            state.pace?.let { PaceNote(it) }
            val byId = state.steps.associateBy { it.moment.id }
            state.book.chapters.forEach { chapter ->
                Column(Modifier.padding(top = 12.dp)) {
                    Text("${chapter.title} · ${chapter.level}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text(chapter.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    state.pace?.of(chapter.level)?.let {
                        Text("A questo ritmo: ${Pace.month(it.day)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Column {
                    val steps = chapter.moments.mapNotNull { byId[it.id] }
                    steps.forEachIndexed { i, step -> MomentRow(step, first = i == 0, last = i == steps.lastIndex) { onOpen(step.moment.id) } }
                }
            }
        }
    }
}

private fun summary(state: LifeState): String {
    val lived = state.count(LifeStage.LIVED)
    val rehearsed = state.count(LifeStage.REHEARSED)
    val all = state.steps.size
    return when {
        lived == all -> "All $all moments have really happened. This is your life now."
        lived > 0 -> "$lived of $all have really happened" + if (rehearsed > 0) ", and $rehearsed more are rehearsed." else "."
        rehearsed > 0 -> "$rehearsed of $all rehearsed. The next step is to try one for real."
        else -> "$all moments. Prepare each one, rehearse it here, then live it for real."
    }
}

@Composable
private fun NextCard(step: LifeStep, onOpen: () -> Unit) {
    Card(
        onClick = onOpen,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Il prossimo", style = MaterialTheme.typography.titleSmall)
            Text(step.moment.title, style = MaterialTheme.typography.titleLarge)
            Text(todo(step), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** How much of the letter can be read in Italian. */
private fun letterCount(parts: List<LetterPart>): String {
    val open = parts.count { it.open }
    return if (open == parts.size) "All of it is in Italian now." else "$open of ${parts.size} parts are in Italian. The rest changes as you go."
}

/** What the dates beside the chapters rest on, and what one lesson a week more would change. */
@Composable
private fun PaceNote(pace: PaceReport) {
    val last = pace.arrivals.lastOrNull() ?: return
    val week = Math.round(pace.perWeek).coerceAtLeast(1)
    val rate = if (week == 1L) "about one lesson a week" else "about $week lessons a week"
    val sooner = Pace.month(last.sooner).takeIf { it != Pace.month(last.day) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("A questo ritmo", style = MaterialTheme.typography.titleMedium)
        Text(
            "You do $rate. At that pace the ${last.level} lessons end in ${Pace.month(last.day)}" +
                (sooner?.let { ", and with one more a week in $it." } ?: ".") + " The dates below move with you.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun LetterCard(state: LifeState, onLetter: () -> Unit) {
    OutlinedCard(onClick = onLetter, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Una lettera dal futuro", style = MaterialTheme.typography.titleLarge)
            Text("From you, a few years from now. " + letterCount(Life.letter(state.book, state.steps)), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** The letter from the future: every part in Italian once its moment is within reach, in English until then. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeLetterScreen(onBack: () -> Unit, onOpen: (id: String) -> Unit) {
    val container = LocalAppContainer.current
    val state = rememberLife()
    var english by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { container.tts.stop() } }
    Scaffold(topBar = { LifeBar("Una lettera dal futuro", onBack) }) { padding ->
        if (state == null) {
            Box(Modifier.fillMaxSize().padding(padding)) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
            return@Scaffold
        }
        val parts = Life.letter(state.book, state.steps)
        val next = parts.firstOrNull { !it.open }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(letterCount(parts), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { english = !english }) { Text(if (english) "Hide the English" else "Show the English too") }
            parts.forEach { part ->
                if (part.open) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f).padding(top = 10.dp)) {
                            LookupText(part.text.it, style = MaterialTheme.typography.titleMedium)
                            if (english) Text(part.text.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                        }
                        SpeakerButton(part.text.it)
                    }
                } else {
                    Text(part.text.en, style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // Only the first one still closed says what opens it: a button under each would drown the letter.
                    val moment = part.moment
                    if (part === next && moment != null) {
                        OutlinedButton(onClick = { onOpen(moment.id) }, modifier = Modifier.fillMaxWidth()) { Text("Turn this into Italian: ${moment.title}") }
                    }
                }
            }
        }
    }
}

/** What is left to do for a moment, in a few words. */
fun todo(step: LifeStep): String {
    val missing = step.needs.count { !it.done }
    return when (step.stage) {
        LifeStage.AHEAD -> if (missing == 1) "One lesson or unit away" else "$missing lessons or units away"
        LifeStage.READY -> "Ready to rehearse"
        LifeStage.REHEARSED -> "Rehearsed. Now for real"
        LifeStage.LIVED -> "It has happened"
    }
}

/** One moment on the road: a dot that fills as it comes closer, on a line that joins it to the others. */
@Composable
private fun MomentRow(step: LifeStep, first: Boolean, last: Boolean, onOpen: () -> Unit) {
    val colour = MaterialTheme.colorScheme.primary
    val faint = MaterialTheme.colorScheme.outlineVariant
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 60.dp).clickable(onClick = onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.width(32.dp).fillMaxHeight()) {
            val centre = Offset(size.width / 2, size.height / 2)
            val r = 8.dp.toPx()
            val line = 2.dp.toPx()
            if (!first) drawLine(faint, Offset(centre.x, 0f), Offset(centre.x, centre.y - r), line)
            if (!last) drawLine(faint, Offset(centre.x, centre.y + r), Offset(centre.x, size.height), line)
            when (step.stage) {
                LifeStage.LIVED -> drawCircle(colour, r, centre)
                LifeStage.REHEARSED -> {
                    drawArc(colour, 90f, 180f, true, Offset(centre.x - r, centre.y - r), androidx.compose.ui.geometry.Size(2 * r, 2 * r))
                    drawCircle(colour, r - line / 2, centre, style = Stroke(line))
                }
                LifeStage.READY -> drawCircle(colour, r - line / 2, centre, style = Stroke(line))
                LifeStage.AHEAD -> drawCircle(faint, r - line / 2, centre, style = Stroke(line))
            }
        }
        Column(Modifier.weight(1f).padding(start = 8.dp, top = 8.dp, bottom = 8.dp)) {
            Text(step.moment.title, style = MaterialTheme.typography.titleMedium)
            Text(
                "${step.moment.`when`} · ${step.stage.english}",
                style = MaterialTheme.typography.bodyMedium,
                color = if (step.stage == LifeStage.AHEAD) MaterialTheme.colorScheme.onSurfaceVariant else colour,
            )
        }
    }
}

/** One moment: the story, what to have ready, a rehearsal and the real thing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeMomentScreen(id: String, onBack: () -> Unit, onOpenNeed: (LifeNeed) -> Unit, onRehearse: (scene: String) -> Unit, onSay: () -> Unit = {}) {
    val container = LocalAppContainer.current
    val state = rememberLife()
    val step = state?.steps?.firstOrNull { it.moment.id == id }
    DisposableEffect(Unit) { onDispose { container.tts.stop() } }
    Scaffold(topBar = { LifeBar(step?.moment?.title.orEmpty(), onBack) }) { padding ->
        if (step == null) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                if (state == null) CircularProgressIndicator(Modifier.align(Alignment.Center)) else Text("This moment is no longer here.", Modifier.padding(20.dp))
            }
            return@Scaffold
        }
        val m = step.moment
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("${m.`when`} · ${m.level} · ${step.stage.english}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            var english by rememberSaveable { mutableStateOf(false) }
            Column {
                LookupText(m.story, style = MaterialTheme.typography.titleMedium.copy(fontStyle = FontStyle.Normal))
                if (english) Text(m.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SpeakerButton(m.story)
                    TextButton(onClick = { english = !english }) { Text(if (english) "Hide the English" else "In English") }
                }
            }

            Part("Frasi pronte", "Lines to have ready")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                m.phrases.forEach { p ->
                    Column {
                        ItalianText(p.it)
                        Text(p.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Part("Che cosa serve", "The lessons that get you there")
            OutlinedCard(Modifier.fillMaxWidth()) {
                step.needs.forEachIndexed { i, need ->
                    if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpenNeed(need) }.heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(need.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(
                            if (need.done) "✓" else if (need.lessonId == null) "Unit" else "Lesson",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Part("Prova generale", "Rehearse it with somebody who answers")
            if (step.stage == LifeStage.AHEAD) {
                OutlinedButton(onClick = { onRehearse(m.scene) }, modifier = Modifier.fillMaxWidth()) { Text("Try it anyway") }
            } else {
                Button(onClick = { onRehearse(m.scene) }, modifier = Modifier.fillMaxWidth()) { Text(if (step.stage == LifeStage.READY) "Rehearse the scene" else "Rehearse it again") }
            }

            Part("Dal vivo", "Then for real, away from the app")
            RealLife(m.inItaly, "In Italy")
            RealLife(m.anywhere, "Wherever you are")
            Happened(step)
            if (step.lived != null) {
                // What was missing there is the next thing worth learning.
                Text("Was there something you couldn't say?", style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(onClick = onSay, modifier = Modifier.fillMaxWidth()) { Text("Come si dice…?") }
            }
        }
    }
}

@Composable
private fun RealLife(task: LifeLine, where: String) {
    Column {
        Text(where, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        LookupText(task.it, style = MaterialTheme.typography.bodyLarge)
        Text(task.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val dayFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ITALIAN)

/** Saying that a moment has really happened, with a few words about it. */
@Composable
private fun Happened(step: LifeStep) {
    val container = LocalAppContainer.current
    val id = step.moment.id
    val lived = step.lived
    var writing by rememberSaveable(id) { mutableStateOf(false) }
    var note by rememberSaveable(id) { mutableStateOf("") }
    var failed by rememberSaveable(id) { mutableStateOf(false) }
    if (lived != null && !writing) {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Vissuto il ${LocalDate.ofEpochDay(lived.epochDay).format(dayFormat)}", style = MaterialTheme.typography.titleMedium)
                if (lived.note.isNotBlank()) LookupText(lived.note, style = MaterialTheme.typography.bodyLarge)
                Row {
                    TextButton(onClick = { note = lived.note; writing = true }) { Text(if (lived.note.isBlank()) "Write about it" else "Edit") }
                    TextButton(onClick = { container.appScope.launch { container.life.remove(id) } }) { Text("Not yet, after all") }
                }
            }
        }
        return
    }
    if (!writing) {
        OutlinedButton(onClick = { writing = true }, modifier = Modifier.fillMaxWidth()) { Text("È successo davvero") }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Com'è andata?", style = MaterialTheme.typography.titleMedium)
        Text("A line or two, in Italian if you can. You can also leave it empty.", style = MaterialTheme.typography.bodyMedium)
        AnswerField(value = note, onValueChange = { note = it }, enabled = true, onDone = {}, label = "Scrivi qui", singleLine = false, minLines = 3)
        Button(
            onClick = {
                val first = lived == null
                val entry = Lived(id, LocalDate.now().toEpochDay(), note)
                container.appScope.launch {
                    val stored = container.life.add(entry)
                    failed = !stored
                    if (stored) {
                        writing = false
                        // Italian spoken outside the app is a day of Italian too.
                        if (first) runCatching { container.learning.recordExtraPractice(1) }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (lived == null) "Mark it as lived" else "Save") }
        TextButton(onClick = { writing = false }) { Text("Cancel") }
        if (failed) {
            Text("This could not be saved. Free some space on the phone and try again.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun Part(title: String, english: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LifeBar(title: String, onBack: () -> Unit) {
    ItalianoTopBar(
        title = { Text(title) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
    )
}

/** The next moment, as a card where progress is shown. */
@Composable
fun LifeCard(onOpen: () -> Unit) {
    val state = rememberLife() ?: return
    if (state.steps.isEmpty()) return
    OutlinedCard(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("La tua vita in italiano", style = MaterialTheme.typography.titleLarge)
            Text(summary(state), style = MaterialTheme.typography.bodyMedium)
            state.next?.let { Text("Il prossimo: ${it.moment.title}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary) }
        }
    }
}
