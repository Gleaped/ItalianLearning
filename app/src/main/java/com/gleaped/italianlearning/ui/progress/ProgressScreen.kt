package com.gleaped.italianlearning.ui.progress

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LARGE_TEXT
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.ScrollableTabRow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import com.gleaped.italianlearning.domain.practice.RealItalian
import com.gleaped.italianlearning.domain.practice.RealLog
import com.gleaped.italianlearning.domain.progress.CourseProgress
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.life.LifeCard
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.TabRow
import androidx.compose.material3.Tab
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import com.gleaped.italianlearning.ui.components.Loading
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gleaped.italianlearning.AppContainer
import com.gleaped.italianlearning.domain.oral.OralCriterion
import com.gleaped.italianlearning.domain.oral.OralLog
import com.gleaped.italianlearning.domain.progress.ExamReadiness
import com.gleaped.italianlearning.domain.progress.Readiness
import com.gleaped.italianlearning.domain.progress.SkillScore
import com.gleaped.italianlearning.domain.progress.Standing
import com.gleaped.italianlearning.domain.progress.SkillStats
import com.gleaped.italianlearning.domain.progress.WeakTopic
import com.gleaped.italianlearning.domain.progress.TalkLog
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.gleaped.italianlearning.content.ListenChoose
import com.gleaped.italianlearning.content.ListenTranscribe
import com.gleaped.italianlearning.content.Reading
import com.gleaped.italianlearning.domain.coverage.TextCoverage
import com.gleaped.italianlearning.domain.progress.InputVolume
import com.gleaped.italianlearning.domain.progress.Volume
import com.gleaped.italianlearning.domain.progress.Accuracy
import com.gleaped.italianlearning.domain.progress.Retention

/** A weak topic with the unit's title and grammar focus for display. */
data class WeakTopicRow(val topic: WeakTopic, val title: String, val focus: String)

data class ProgressUiState(
    val skills: List<SkillScore>,
    val weak: List<WeakTopicRow>,
    val totalAnswers: Int,
    val readiness: Readiness,
    val volume: Volume,
    val delayed: Accuracy,
    val examMatters: Boolean,
    val real: RealLog = RealLog(),
)

class ProgressViewModel(private val container: AppContainer) : ViewModel() {
    val state: StateFlow<ProgressUiState?> = container.learning.attempts.map { attempts ->
        val weak = SkillStats.weakestTopics(attempts).map { topic ->
            // Only the few units listed are parsed.
            val unit = runCatching { container.content.unit(topic.unitId) }.getOrNull()
            WeakTopicRow(topic, unit?.title ?: topic.unitId, unit?.grammarFocus.orEmpty())
        }
        val today = LocalDate.now().toEpochDay()
        val skills = SkillStats.bySkill(attempts, today)
        val volume = volumeOf(attempts, today).plus(container.settings.radioWords.first(), today).plusRead(container.settings.outsideWords.first(), today)
        val settings = container.settings.current()
        val content = container.content.load()
        val level = CourseProgress(content.course, content.units, container.learning.completedLessonIds.first(), settings.unlockAllUnits, settings.startLevel).learnerLevel()
        ProgressUiState(
            skills = skills,
            weak = weak,
            totalAnswers = attempts.size,
            readiness = ExamReadiness.fromPapers(
                results = container.mocks.load(),
                oralPoints = container.oral.run { load(); OralLog.rehearsalPoints(entries.value) },
                attempts = attempts,
                mockLessonIds = ExamReadiness.mockLessonIds(content.units.values),
                todayEpochDay = today,
            ),
            volume = volume,
            delayed = Retention.delayed(attempts),
            examMatters = StartLevel.examMatters(level, settings.examDateEpochDay),
            real = container.settings.realLog.first(),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Words behind each reading and listening exercise, found by lesson id and index. */
    private var wordCounts: Map<Pair<String, Int>, Int>? = null

    private suspend fun volumeOf(attempts: List<com.gleaped.italianlearning.domain.practice.AttemptRecord>, today: Long): Volume {
        val counts = wordCounts ?: withContext(Dispatchers.Default) {
            val map = HashMap<Pair<String, Int>, Int>()
            container.content.load().units.values.forEach { unit ->
                unit.lessons.forEach { lesson ->
                    lesson.exercises.forEachIndexed { index, e ->
                        val text = when (e) {
                            is Reading -> e.passage
                            is ListenTranscribe -> e.audioText
                            is ListenChoose -> e.audioText
                            else -> null
                        }
                        if (text != null) map[lesson.id to index] = TextCoverage.tokens(text).size
                    }
                }
            }
            map
        }.also { wordCounts = it }
        return InputVolume.compute(attempts, today) { lessonId, index -> counts[lessonId to index] ?: 0 }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { ProgressViewModel(container) }
        }
    }
}

/** Accuracy by skill and the weakest grammar topics, from every answer given in lessons. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(onBack: (() -> Unit)?, onExamSettings: () -> Unit = {}, onOpenUnit: (String) -> Unit, onOpenWriting: () -> Unit, onOpenOral: () -> Unit = {}, onOpenPapers: () -> Unit = {}, onDrillErrors: () -> Unit = {}, onOpenRule: (topicId: String) -> Unit = {}, onOpenConversation: () -> Unit = {}, onOpenDiary: () -> Unit = {}, onOpenGrowth: () -> Unit = {}, onOpenEarTest: () -> Unit = {}, onOpenLife: () -> Unit = {}) {
    val container = LocalAppContainer.current
    val vm: ProgressViewModel = viewModel(factory = ProgressViewModel.factory(container))
    val state by vm.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            // As a bottom-bar tab the app's own top bar shows; a back arrow only when opened on its own.
            if (onBack != null) {
                ItalianoTopBar(
                    title = { Text("I tuoi progressi") },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    },
                )
            }
        },
    ) { padding ->
        val s = state
        if (s == null) {
            Box(Modifier.fillMaxSize().padding(padding)) { Loading(Modifier.align(Alignment.Center)) }
            return@Scaffold
        }
        // Four tabs instead of one long scroll, so each question has its own place:
        // how am I doing, what do I get wrong, am I ready for the exam, what have I written.
        // The exam has its place only for someone it matters to.
        val tabs = ProgressTab.entries.filter { it != ProgressTab.EXAM || s.examMatters }
        var picked by rememberSaveable { mutableStateOf(ProgressTab.CAN_DO) }
        val tab = picked.takeIf { it in tabs } ?: ProgressTab.CAN_DO
        val scroll = rememberScrollState()
        LaunchedEffect(tab) { scroll.scrollTo(0) }
        Column(Modifier.fillMaxSize().padding(padding)) {
        val tabItems = @Composable {
            tabs.forEach { t ->
                Tab(selected = tab == t, onClick = { picked = t }, text = { Text(t.label, maxLines = 1, softWrap = false) })
            }
        }
        // With large text four tabs don't fit side by side, and a word must never break in the middle.
        if (LocalDensity.current.fontScale > LARGE_TEXT) {
            ScrollableTabRow(selectedTabIndex = tabs.indexOf(tab), edgePadding = 0.dp, tabs = tabItems)
        } else {
            TabRow(selectedTabIndex = tabs.indexOf(tab), tabs = tabItems)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (tab) {
                ProgressTab.CAN_DO -> {
                    LifeCard(onOpen = onOpenLife)

                    CanDoSection()

                    VocabSection()

                    MemorySection()

                    VoiceTimelineSection()

                    // Only what has something to say: empty sections would just be homework.
                    if (s.totalAnswers > 0) {
                        Text("Abilità", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                        s.skills.filter { it.overall.percent != null }.forEach { SkillRow(it) }
                        Text(
                            "How often your answers were right. Lessons get harder as you go, so a steady figure means you are moving forward. Writing and speaking are a rough guide.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    val spoken by produceState<TalkLog.Summary?>(null) { value = container.talkLog.summary() }
                    if (!s.volume.isEmpty || s.real.minutes > 0 || spoken?.isEmpty == false) {
                        Text("Quanto italiano", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                        if (!s.volume.isEmpty) Text("Read: ${s.volume.readTotal} words in all, ${s.volume.readWeek} this week", style = MaterialTheme.typography.bodyLarge)
                        if (!s.volume.isEmpty) Text("Heard: ${s.volume.heardTotal} words in all, ${s.volume.heardWeek} this week", style = MaterialTheme.typography.bodyLarge)
                        if (s.real.minutes > 0) {
                            Text(
                                "Podcasts, radio and series: ${RealItalian.hours(s.real.minutes)} in all, ${RealItalian.hours(s.real.week(LocalDate.now().toEpochDay()))} this week",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                        spoken?.takeUnless { it.isEmpty }?.let { t ->
                            Text("Said in your own words: ${t.words} words in all, ${t.week} this week", style = MaterialTheme.typography.bodyLarge)
                            val now = t.perTurn?.let { "%.1f".format(Locale.ENGLISH, it) }
                            val before = t.perTurnBefore?.let { "%.1f".format(Locale.ENGLISH, it) }
                            Text(
                                "Your longest answer in a conversation: ${t.longest} words." +
                                    (if (now == null) "" else " On average $now" + (if (before == null) "." else ", a month earlier $before.")),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    EarSection(onOpen = onOpenEarTest)

                    s.delayed.percent?.let {
                        Text("Quello che resta", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                        Text("Asked again three weeks later or more, you get $it% right.", style = MaterialTheme.typography.bodyLarge)
                    }

                    if (s.examMatters) CTestSection(onTake = { onOpenUnit(com.gleaped.italianlearning.domain.progress.CTestHistory.UNIT_ID) })
                }
                ProgressTab.ERRORS -> {
                    ErrorProfileSection(onDrill = onDrillErrors)

                    NotebookSection(onOpenRule = onOpenRule)

                    if (s.weak.isNotEmpty()) Text("Weakest grammar topics", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    s.weak.forEach { row ->
                        Card(onClick = { onOpenUnit(row.topic.unitId) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(row.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    Text("${row.topic.percent}%", style = MaterialTheme.typography.titleMedium)
                                }
                                if (row.focus.isNotBlank()) {
                                    Text(
                                        row.focus,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text("Last ${row.topic.answers} answers. Tap to open the unit.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                }
                ProgressTab.EXAM -> {
                    Text("CELI 3 estimate by part", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    ReadinessTable(s.readiness)

                    Text("Real practice papers", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text(
                        "Score a past paper you did on paper and compare it with the pass marks.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(onClick = onOpenPapers, modifier = Modifier.fillMaxWidth()) { Text("Prove ufficiali: log a paper") }

                    Text("Speaking practice", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    OralSummary()
                    OutlinedButton(onClick = onOpenOral, modifier = Modifier.fillMaxWidth()) { Text("Prova orale: record and score yourself") }

                    RepertoireSection(onPractise = onOpenConversation)

                }
                ProgressTab.TEXTS -> {
                    Text("Writing", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text(
                        "Every text you finish in a writing exercise is kept, with the model answer and your own scores.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = onOpenWriting, modifier = Modifier.fillMaxWidth()) { Text("I miei testi") }
                    OutlinedButton(onClick = onOpenDiary, modifier = Modifier.fillMaxWidth()) { Text("Diario: a few sentences a day") }
                    OutlinedButton(onClick = onOpenGrowth, modifier = Modifier.fillMaxWidth()) { Text("Il tuo italiano cresce: how your writing has grown") }
                }
            }
        }
        }
    }
}

/** The Progress tabs, in order: what I can do, what slips, the exam, what I have written. */
private enum class ProgressTab(val label: String) { CAN_DO("So fare"), ERRORS("Errori"), EXAM("Esame"), TEXTS("Testi") }

@Composable
private fun SkillRow(score: SkillScore) {
    val overall = score.overall.percent
    val recent = score.recent.percent
    val summary = when {
        overall == null -> "Not enough answers yet (${score.overall.answers})"
        recent == null -> "$overall% of ${score.overall.answers} answers"
        else -> "The last two weeks. Since the start: $overall% of ${score.overall.answers} answers"
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(score.skill.italian, style = MaterialTheme.typography.titleMedium)
                Text(score.skill.english, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text((recent ?: overall)?.let { "$it%" } ?: "–", style = MaterialTheme.typography.headlineSmall)
        }
        ProgressBar(
            progress = { (recent ?: overall ?: 0) / 100f },
            // The figures are in the text; the bar only repeats them.
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
        )
        Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The estimated points per exam part with the pass marks, as a short table. */
@Composable
private fun ReadinessTable(r: Readiness) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            if (r.parts.all { it.points == null }) {
                "This fills in once you do a Simulazione d'esame in the course, under CELI 3. " +
                    "Lesson answers are easier than exam tasks, so they are not counted here."
            } else {
                "From your answers in the simulated exams, on the exam's own scale. " +
                    "Writing and speaking are your own marks, so read this as a guide, not a forecast."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        r.parts.forEach { est ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${est.part.italian}: ${est.part.english}", style = MaterialTheme.typography.bodyLarge)
                }
                Text(
                    est.points?.let { "$it / ${est.part.max}" } ?: "not enough answers",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        val rows = listOf(
            Triple("Written total", r.written, ExamReadiness.WRITTEN_MAX to ExamReadiness.WRITTEN_PASS),
            Triple("Oral total", r.oral, ExamReadiness.ORAL_MAX to ExamReadiness.ORAL_PASS),
            Triple("Overall", r.overall, 200 to ExamReadiness.OVERALL_PASS),
        )
        rows.forEach { (label, points, scale) ->
            val (max, pass) = scale
            val standing = points?.let { ExamReadiness.standing(it, pass, max) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.titleMedium)
                    Text("Pass mark $pass of $max", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(points?.let { "$it / $max" } ?: "–", style = MaterialTheme.typography.titleMedium)
                    standing?.let {
                        Text(
                            when (it) {
                                Standing.ABOVE -> "above"
                                Standing.NEAR -> "close"
                                Standing.BELOW -> "below"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

/** Your own scores from the oral practice, averaged over the latest answers. */
@Composable
private fun OralSummary() {
    val container = LocalAppContainer.current
    val entries by container.oral.entries.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(Unit) { container.oral.load() }
    val averages = OralLog.averages(entries)
    if (averages.isEmpty()) {
        Text(
            "Record yourself answering an exam-style task, listen back and score yourself. Your averages appear here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Your own scores over the last ${minOf(entries.count { it.scores.isNotEmpty() }, 10)} answers",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OralCriterion.entries.forEach { c ->
            averages[c]?.let { Text("${c.italian}: ${"%.1f".format(it)} of ${OralCriterion.MAX_SCORE}", style = MaterialTheme.typography.bodyLarge) }
        }
    }
}

/**
 * C-test scores over time: a quick gauge of general level, taken every four weeks, that shows
 * growth between mock papers.
 */
@Composable
private fun CTestSection(onTake: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = remember { com.gleaped.italianlearning.data.progress.CTestRepository.get(context) }
    LaunchedEffect(repo) { repo.load() }
    val scores by repo.scores.collectAsStateWithLifecycle()
    val all = scores ?: return
    val today = java.time.LocalDate.now().toEpochDay()
    val levels = com.gleaped.italianlearning.domain.progress.CTestHistory.levels(all)
    val wait = com.gleaped.italianlearning.domain.progress.CTestHistory.daysUntilRetake(all, today)
    Text("C-test", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    Text(
        "Three short texts with letters missing, every four weeks: a rough idea of your level. A few points up or down mean nothing.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (levels.isEmpty()) {
        Text("Not taken yet. It takes about ten minutes.", style = MaterialTheme.typography.bodyMedium)
    }
    levels.forEach { l ->
        val change = l.change?.let { c -> if (c > 0) ", up $c points" else if (c < 0) ", down ${-c} points" else ", same as last time" }.orEmpty()
        val date = java.time.LocalDate.ofEpochDay(l.latest.epochDay)
            .format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.ITALIAN))
        Text("${l.level}: ${l.latest.percent}% ($date$change)", style = MaterialTheme.typography.bodyLarge)
    }
    when {
        wait == null || wait == 0L -> androidx.compose.material3.OutlinedButton(onClick = onTake) {
            Text(if (wait == null) "Take the C-test" else "Take it again")
        }
        else -> Text(
            if (wait == 1L) "Next take in 1 day." else "Next take in $wait days.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
