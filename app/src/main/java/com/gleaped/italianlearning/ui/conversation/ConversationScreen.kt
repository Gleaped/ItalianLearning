package com.gleaped.italianlearning.ui.conversation

import com.gleaped.italianlearning.domain.speech.Patience
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.gleaped.italianlearning.ui.components.ChoiceChip
import com.gleaped.italianlearning.ui.components.BEGINNER_LEVELS
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LookupHint
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import androidx.compose.ui.platform.LocalContext
import com.gleaped.italianlearning.speech.SpeechFocus
import com.gleaped.italianlearning.domain.conversation.Response
import com.gleaped.italianlearning.domain.conversation.PartnerLines
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.gleaped.italianlearning.ui.components.Loading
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.conversation.ConversationEngine
import com.gleaped.italianlearning.domain.conversation.ConversationLog
import com.gleaped.italianlearning.domain.conversation.Debrief
import com.gleaped.italianlearning.domain.conversation.SavedConversation
import com.gleaped.italianlearning.domain.conversation.Scenario
import com.gleaped.italianlearning.domain.conversation.SecondGo
import com.gleaped.italianlearning.domain.speech.SpokenWords
import com.gleaped.italianlearning.ui.lesson.MarkedSentence
import java.time.LocalDate
import com.gleaped.italianlearning.domain.phrases.Phrase
import com.gleaped.italianlearning.domain.phrases.Repertoire
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.domain.writing.WritingNote
import com.gleaped.italianlearning.ui.components.KeepScreenOn
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.LookupText
import com.gleaped.italianlearning.ui.components.SpeakerButton
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.components.rememberLeaveGuard
import androidx.activity.compose.BackHandler
import com.gleaped.italianlearning.ui.lesson.SpeakOrType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.random.Random

/** The conversation practice: pick a scene, then talk with a partner who reacts to what you say. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    onBack: () -> Unit,
    /** Opens this scene at once: the conversation step of the day's session. */
    startScene: String? = null,
    onFinished: (() -> Unit)? = null,
    finishLabel: String = "",
) {
    val container = LocalAppContainer.current
    var scenarios by remember { mutableStateOf<List<Scenario>?>(null) }
    var lines by remember { mutableStateOf(PartnerLines()) }
    val first = remember { startScene }
    // Kept when Android closes the app behind another one: the learner comes back to the scene, not to the list.
    var chosenId by rememberSaveable { mutableStateOf(first) }
    val chosen = scenarios?.firstOrNull { it.id == chosenId }
    // The level the learner picked in the list, kept while a scene is played.
    var level by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        container.conversations.loadLog()
        lines = container.conversations.partnerLines()
        scenarios = container.conversations.scenarios()
    }
    DisposableEffect(Unit) { onDispose { container.tts.stop() } }

    // The learner has spoken in this scene and it is not over yet: leaving would lose the talk.
    var underWay by remember { mutableStateOf(false) }
    LaunchedEffect(underWay) { GuidedSessionHolder.talking.value = underWay }
    DisposableEffect(Unit) { onDispose { GuidedSessionHolder.talking.value = false } }
    val leave = rememberLeaveGuard(
        active = underWay,
        title = "Leave this conversation?",
        text = "It isn't finished, so it won't be kept. You can start it again whenever you like.",
        onLeave = {
            container.tts.stop()
            underWay = false
            if (chosen != null && first == null) chosenId = null else onBack()
        },
    )
    // In a scene opened from the list, Back goes to the list.
    BackHandler(enabled = !underWay && chosen != null && first == null) { leave() }

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text(chosen?.title ?: "Conversazione") },
                navigationIcon = {
                    IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        val list = scenarios
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                list == null -> Loading(Modifier.align(Alignment.Center))
                chosen != null -> ScenePlayer(
                    plain = chosen, lines = lines, onUnderWay = { underWay = it }, onExit = { chosenId = null }, onFinished = onFinished,
                    finishLabel = finishLabel,
                )
                else -> ScenarioList(list, level, onLevel = { level = it }, onChoose = { chosenId = it.id })
            }
        }
    }
}

/** One level at a time, the learner's own first: the scenes not yet finished stand before the others. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScenarioList(scenarios: List<Scenario>, picked: String?, onLevel: (String) -> Unit, onChoose: (Scenario) -> Unit) {
    val container = LocalAppContainer.current
    val log by container.conversations.entries.collectAsStateWithLifecycle()
    val done = ConversationLog.completions(log)
    val levels = remember(scenarios) { scenarios.map { it.level }.distinct() }
    val learner = rememberLearnerLevel()
    val level = picked ?: learner?.takeIf { levels.isNotEmpty() }?.let { StartLevel.fit(it, levels) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "They answer what you say. Corrections come at the end.",
            style = MaterialTheme.typography.bodyMedium,
        )
        if (scenarios.isEmpty()) Text("No scenes were found.", style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            levels.forEach { l -> ChoiceChip(selected = l == level, onClick = { onLevel(l) }, label = { Text(l) }) }
        }
        scenarios.filter { it.level == level }.sortedBy { (done[it.id] ?: 0) > 0 }.forEach { s ->
            OutlinedCard(onClick = { onChoose(s) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(s.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        val count = done[s.id] ?: 0
                        if (count > 0) Text("done $count×", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(s.setting, style = MaterialTheme.typography.bodyMedium)
                    Text("${s.partner.replaceFirstChar { it.uppercase() }} · about ${s.minutes} min", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

internal enum class Who { PARTNER, YOU, HELP, PHRASE }

/** Shown for a turn the learner passed on. */
private const val SKIPPED = "…"

internal class Message(
    val who: Who,
    val text: String,
    val sub: String? = null,
    /** Where more than one person talks to the learner: who this was. */
    val by: Speaker? = null,
)

/** One of several people in a talk. */
class Speaker(val name: String, val isMan: Boolean)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScenePlayer(
    plain: Scenario,
    lines: PartnerLines,
    onUnderWay: (Boolean) -> Unit,
    onExit: () -> Unit,
    onFinished: (() -> Unit)?,
    finishLabel: String,
) {
    val container = LocalAppContainer.current
    val tts = container.tts
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val speech = settings?.speechNow() ?: true
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    var round by remember { mutableIntStateOf(0) }
    // Played before: something may go differently this time.
    val twist = remember(plain, round) { plain.twistAt(ConversationLog.completions(container.conversations.entries.value)[plain.id] ?: 0) }
    val scenario = remember(plain, twist) { plain.with(twist) }
    val partnerIsMan = scenario.partnerVoice != "woman"
    // When Android closes the app behind another one, the talk is played through again up to where it was:
    // the same answers and the same chance give the same scene.
    val chance = rememberSaveable(round) { Random.nextInt() }
    var heardSoFar by rememberSaveable(round) { mutableStateOf<List<String>>(emptyList()) }
    // Played to its end: after Android closed the app the scene does not begin again by itself.
    var over by rememberSaveable(round) { mutableStateOf(false) }
    val engine = remember(scenario, round) {
        ConversationEngine(
            scenario,
            random = Random(chance),
            lines = lines,
            canSay = { tts.hasVoiceFor(it, second = partnerIsMan) },
            metBefore = container.conversations.entries.value.any { it.scenarioId == scenario.id },
        )
    }
    val messages = remember(scenario, round) { mutableStateListOf<Message>() }
    var ended by remember(scenario, round) { mutableStateOf(over) }
    var debrief by remember(scenario, round) { mutableStateOf<Debrief?>(null) }
    // Grammar slips across the whole scene, from the dictionary; they arrive a moment after the end.
    var grammar by remember(scenario, round) { mutableStateOf<List<WritingNote>>(emptyList()) }
    var showText by remember { mutableStateOf(true) }
    var showHints by remember { mutableStateOf(true) }
    var showOptions by remember { mutableStateOf(false) }
    val revealed = remember(scenario, round) { mutableStateListOf<Int>() }
    // One phrase from the repertoire to try in this scene, and the ones the learner actually used.
    var target by remember(scenario, round) { mutableStateOf<Phrase?>(null) }
    val used = remember(scenario, round) { mutableStateListOf<Phrase>() }
    val scroll = rememberScrollState()

    // Hands-free: the microphone opens after each line of the partner, until the learner goes quiet.
    val handsFree = settings?.handsFree == true && speech
    val handsFreeNow by rememberUpdatedState(handsFree && !ended)
    var listenNow by remember(scenario, round) { mutableIntStateOf(0) }
    var silences by remember(scenario, round) { mutableIntStateOf(0) }
    var paused by remember(scenario, round) { mutableStateOf(false) }
    var lastLine by remember(scenario, round) { mutableStateOf("") }
    // Counts the partner's turns; [awaiting] is the one after which the microphone still has to open.
    var turn by remember(scenario, round) { mutableIntStateOf(0) }
    var awaiting by remember(scenario, round) { mutableIntStateOf(0) }

    fun openMic(ofTurn: Int) {
        if (awaiting != ofTurn) return
        awaiting = 0
        if (handsFreeNow && !paused) listenNow++
    }

    fun speakThenListen(spoken: List<String>, slow: Boolean, readingMillis: Long = 0L) {
        val mine = ++turn
        awaiting = mine
        tts.speakSequence(spoken, slow = slow, second = partnerIsMan) {
            scope.launch {
                delay(MIC_DELAY_MS + readingMillis)
                openMic(mine)
            }
        }
    }
    // Another line tapped while the partner speaks cuts the partner short, and nothing would open the
    // microphone: once all is quiet for a while, it opens anyway.
    LaunchedEffect(turn, handsFree) {
        val mine = turn
        var quiet = 0L
        while (handsFree && awaiting == mine && mine > 0) {
            delay(QUIET_STEP_MS)
            quiet = if (tts.isSpeaking) 0L else quiet + QUIET_STEP_MS
            if (quiet >= QUIET_MS) openMic(mine)
        }
    }

    fun partnerSays(said: List<String>, slow: Boolean, readingMillis: Long = 0L, aloud: Boolean = true) {
        val spoken = said.filter { it.isNotBlank() }
        spoken.forEach { messages.add(Message(Who.PARTNER, it)) }
        spoken.lastOrNull()?.let { lastLine = it }
        if (aloud) speakThenListen(spoken, slow, readingMillis)
    }

    fun pause() {
        tts.stop()
        paused = true
    }

    /** Nothing was said: say it again slowly, then show help, then wait for the learner. */
    fun silence() {
        if (!handsFreeNow || paused) return
        silences++
        when (silences) {
            1 -> speakThenListen(listOf(lastLine), slow = true)
            2 -> {
                val (hint, model) = engine.help()
                messages.add(Message(Who.HELP, hint ?: "Answer in your own words.", model?.let { "Try: $it" }))
                speakThenListen(emptyList(), slow = false, readingMillis = READING_MS)
            }
            else -> paused = true
        }
    }

    val context = LocalContext.current
    // Listening takes the sound too, so only a loss while the partner speaks means a call or another app.
    // "Ancora" starts a new round with a new pause, so these two must always reach the present one.
    val currentPause by rememberUpdatedState(newValue = { pause() })
    val focus = remember { SpeechFocus(context) { if (tts.isSpeaking) currentPause() } }
    KeepScreenOn(handsFree && !ended && !paused)
    DisposableEffect(handsFree, ended, paused) {
        if (handsFree && !ended && !paused) {
            tts.soundHeldByTalk = true
            focus.take()
        }
        onDispose {
            tts.soundHeldByTalk = false
            focus.release()
        }
    }
    // Earbuds pulled out: the talk waits for a tap instead of going on aloud.
    LaunchedEffect(tts) {
        tts.unplugged.drop(1).collect { if (handsFreeNow) currentPause() }
    }
    // Leaving the app stops the partner; hands-free waits for a tap instead of listening on.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { pause() }

    fun finish() {
        ended = true
        over = true
        heardSoFar = emptyList()
        onUnderWay(false)
        val d = engine.debrief()
        debrief = d
        val now = System.currentTimeMillis()
        val said = messages.filter { it.who == Who.YOU && it.text != SKIPPED }.map { it.text }
        val answers = said.size
        container.appScope.launch {
            val slips = container.dictionary.checkSpoken(said, d.corrections.map { it.said })
            grammar = slips
            container.mistakes.addOwn(slips)
        }
        container.appScope.launch { container.sayAgain.add(d.secondGoes, LocalDate.now().toEpochDay()) }
        // Outlives this screen, so leaving at once still counts the talk.
        container.appScope.launch {
            container.conversations.save(
                SavedConversation(scenario.id, d.goalReached, d.understood, d.missed, d.corrections.size, now),
            )
            container.learning.recordExtraPractice(answers)
        }
    }

    LaunchedEffect(scenario, round) {
        container.phrases.load()
        val text = (scenario.states.mapNotNull { it.model } + scenario.phrases.map { it.it }).joinToString(". ")
        target = Repertoire.forScene(
            container.phrases.bank(), container.phrases.uses.value, scenario.level.ifBlank { "B1" }, text, argues = ARGUES.containsMatchIn(scenario.goal),
        )
    }
    LaunchedEffect(messages.size, ended) {
        delay(80)
        scroll.animateScrollTo(scroll.maxValue)
    }

    /** One turn of the learner. [again] when a talk cut short is being put back: nothing is spoken or counted twice. */
    fun learnerSaid(alternatives: List<String>, skipped: Boolean, again: Boolean = false) {
        if (ended) return
        onUnderWay(true)
        if (!again) {
            GuidedSessionHolder.touch()
            heardSoFar = heardSoFar + if (skipped) SKIPPED else alternatives.joinToString("\n")
        }
        awaiting = 0
        silences = 0
        paused = false
        val said = alternatives.firstOrNull { it.isNotBlank() }
        val r = engine.respond(alternatives, skipped)
        if (!again && r.kind == Response.Kind.MATCHED && r.corrections.isEmpty() && said != null) {
            GuidedSessionHolder.note { it.withSaid(said, aloud = true) }
        }
        // A slip gets one quiet line under the answer; its explanation waits until the end.
        messages.add(Message(Who.YOU, if (skipped) SKIPPED else said.orEmpty(), r.corrections.firstOrNull()?.let { "Si dice: “${it.better}”" }))
        if (!again && !skipped && !said.isNullOrBlank()) {
            container.appScope.launch { container.talkLog.add(said) }
            scope.launch {
                launch { container.words.record(said) }
                val caught = container.phrases.record(said)
                caught.found.filter { f -> used.none { it.id == f.id } }.forEach { used.add(it) }
                caught.firsts.forEach { p ->
                    messages.add(Message(Who.PHRASE, "Nuova nel tuo repertorio: “${p.it}”", p.en))
                }
            }
        }
        if (!again) r.asked?.let { asked ->
            scope.launch {
                val meaning = r.kind == Response.Kind.MEANING
                val found = if (meaning) {
                    listOfNotNull(container.dictionary.entryFor(asked))
                } else {
                    container.dictionary.fromEnglish(asked).take(ANSWERS_SHOWN)
                }
                messages.add(
                    if (found.isEmpty()) {
                        Message(Who.HELP, "“$asked” is not in the dictionary. Try another word.")
                    } else {
                        Message(Who.HELP, found.joinToString("\n") { "${it.lemma}: ${it.glossEn.substringBefore(" ; ")}" })
                    },
                )
            }
        }
        val helpShown = r.hint != null && showHints
        partnerSays(r.lines, slow = r.slow, readingMillis = if (helpShown || r.asked != null) READING_MS else 0L, aloud = !again)
        if (helpShown) {
            messages.add(Message(Who.HELP, r.hint.orEmpty(), r.model?.let { "Try: $it" }))
        }
        if (r.ended) finish()
    }

    LaunchedEffect(scenario, round) {
        if (over) return@LaunchedEffect
        val before = heardSoFar
        partnerSays(engine.open().lines, slow = false, aloud = before.isEmpty())
        before.forEach { t -> learnerSaid(if (t == SKIPPED) emptyList() else t.split("\n"), skipped = t == SKIPPED, again = true) }
        // Back after a while: hands-free waits for a tap.
        if (before.isNotEmpty()) paused = true
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                listOfNotNull(scenario.setting, twist?.setting).joinToString(" "),
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
            )
            if (scenario.level in BEGINNER_LEVELS) LookupHint()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Goal: ${scenario.goal}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { showOptions = !showOptions }) {
                    Icon(Icons.Filled.Settings, contentDescription = if (showOptions) "Hide the scene's settings" else "Text, hints and hands-free")
                }
            }
            target?.let { PhraseTarget(it, done = used.any { u -> u.id == it.id }) }
            if (showOptions) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip(selected = showText, onClick = { showText = !showText }, label = { Text("Show text") })
                ChoiceChip(selected = showHints, onClick = { showHints = !showHints }, label = { Text("Hints") })
                if (speech) {
                    ChoiceChip(
                        selected = handsFree,
                        onClick = {
                            val on = !handsFree
                            container.appScope.launch { container.settings.setHandsFree(on) }
                            paused = false
                            silences = 0
                            if (on && !ended && !tts.isSpeaking) listenNow++
                        },
                        label = { Text("Hands-free") },
                    )
                }
            }
            messages.forEachIndexed { index, m ->
                Bubble(
                    m,
                    partnerName = scenario.partner,
                    partnerIsMan = scenario.partnerVoice != "woman",
                    hidden = m.who == Who.PARTNER && !showText && index !in revealed,
                    onReveal = { revealed.add(index) },
                )
            }
            if (over && debrief == null) PlayedCard(onAgain = { round++ }, onExit = onExit, onFinished = onFinished, finishLabel = finishLabel)
            debrief?.let { DebriefCard(scenario, it, grammar, used.toList(), onAgain = { round++ }, onExit = onExit, onFinished = onFinished, finishLabel = finishLabel) }
        }
        if (!ended) {
            HorizontalDivider()
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (handsFree && paused) {
                    Text(
                        "In pausa. Tap the mic when you are ready.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
                SpeakOrType(
                    answered = false,
                    speechEnabled = speech,
                    onResponses = { learnerSaid(it, skipped = false) },
                    onSkip = { learnerSaid(emptyList(), skipped = true) },
                    clearAfterAnswer = true,
                    patience = Patience.TALKING,
                    listenNow = if (handsFree) listenNow else 0,
                    onSilence = { silence() },
                    onFailure = { if (handsFreeNow) pause() },
                    between = if (showHints) {
                        {
                            TextButton(
                                onClick = {
                                    val (hint, model) = engine.help()
                                    messages.add(Message(Who.HELP, hint ?: "Answer the question in your own words.", model?.let { "Try: $it" }))
                                },
                            ) { Text("Help me say it") }
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

/** The microphone opens this long after the partner's last word, so it does not hear the echo. */
private const val MIC_DELAY_MS = 250L

/** Extra time to read a hint before the microphone opens. */
private const val READING_MS = 3_000L

/** Hands-free: this long without any speech means the partner was cut short. Longer than [READING_MS], so a hint can be read. */
private const val QUIET_MS = 4_000L
private const val QUIET_STEP_MS = 400L
private const val ANSWERS_SHOWN = 3

/** Goals of the scenes in which one takes a side. */
private val ARGUES = Regex("defend|opinion|raise your doubts|take a side|present your idea", RegexOption.IGNORE_CASE)

@Composable
internal fun Bubble(m: Message, partnerName: String, partnerIsMan: Boolean, hidden: Boolean, onReveal: () -> Unit) {
    val partner = m.who == Who.PARTNER
    val you = m.who == Who.YOU
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (you) Arrangement.End else Arrangement.Start,
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = when (m.who) {
                    Who.PARTNER -> MaterialTheme.colorScheme.surfaceVariant
                    Who.YOU -> MaterialTheme.colorScheme.primaryContainer
                    Who.HELP -> MaterialTheme.colorScheme.secondaryContainer
                    Who.PHRASE -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                },
            ),
            // Help arrives without a voice, so a screen reader says it.
            modifier = Modifier.fillMaxWidth(if (partner || you) 0.88f else 1f)
                .then(if (partner || you) Modifier else Modifier.semantics { liveRegion = LiveRegionMode.Polite }),
        ) {
            Column(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp)) {
                val name = m.by?.name ?: partnerName
                if (partner && name.isNotBlank()) {
                    Text(name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hidden) {
                        Text("Ascolta…", style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic, modifier = Modifier.weight(1f))
                        TextButton(onClick = onReveal) { Text("Show text") }
                    } else if (partner || you) {
                        LookupText(m.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    } else {
                        Text(m.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                    if (partner) SpeakerButton(m.text, second = m.by?.isMan ?: partnerIsMan)
                }
                m.sub?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

/** What to do once a scene is over. */
@Composable
private fun AfterScene(onAgain: () -> Unit, onExit: () -> Unit, onFinished: (() -> Unit)?, finishLabel: String) {
    if (onFinished != null) {
        Button(onClick = onFinished, modifier = Modifier.fillMaxWidth()) { Text(finishLabel) }
        TextButton(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text("Play it again") }
    } else {
        Button(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text("Play it again") }
        OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text("Choose another scene") }
    }
}

/** A finished scene come back to after Android closed the app: it is counted, only its details are gone. */
@Composable
private fun PlayedCard(onAgain: () -> Unit, onExit: () -> Unit, onFinished: (() -> Unit)?, finishLabel: String) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Scena finita", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text("You played this one to the end, and it is saved.", style = MaterialTheme.typography.bodyMedium)
            AfterScene(onAgain, onExit, onFinished, finishLabel)
        }
    }
}

@Composable
private fun DebriefCard(
    scenario: Scenario,
    d: Debrief,
    grammar: List<WritingNote>,
    used: List<Phrase>,
    onAgain: () -> Unit,
    onExit: () -> Unit,
    onFinished: (() -> Unit)?,
    finishLabel: String,
) {
    // The numbers and lists wait behind one tap: what went well and one thing to say better come first.
    var more by remember(d) { mutableStateOf(false) }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when {
                    d.goalReached -> "Obiettivo raggiunto!"
                    d.understood > 0 -> "Scena finita"
                    else -> "This one was hard. Try it once more, slowly."
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text("Goal: ${scenario.goal}", style = MaterialTheme.typography.bodyMedium)
            d.wellSaid?.takeIf { line -> grammar.none { n -> n.quote?.let { line.contains(it, ignoreCase = true) } == true } }?.let { Text("Well said: “$it”", style = MaterialTheme.typography.bodyLarge) }
            if (d.corrections.isNotEmpty() || grammar.isNotEmpty()) {
                Text("Worth fixing", style = MaterialTheme.typography.titleSmall)
                d.corrections.forEach { c ->
                    Column {
                        Text("“${c.said}” → “${c.better}”", style = MaterialTheme.typography.bodyLarge)
                        Text(c.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            grammar.forEach { note ->
                Column {
                    Text("“${note.quote}”", style = MaterialTheme.typography.bodyLarge)
                    Text(note.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            d.secondGoes.firstOrNull()?.let { SecondGoCard(it) }
            if (used.isNotEmpty()) {
                Text("Your phrases in this scene", style = MaterialTheme.typography.titleSmall)
                Text(
                    used.joinToString("  ·  ") { it.it },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            TextButton(onClick = { more = !more }) { Text(if (more) "Show less" else "More from this scene") }
            if (more) {
                Text(
                    "Answered at the first try: ${d.understood}\nNeeded help: ${d.missed}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (d.uncounted > 0) {
                    Text(
                        if (d.uncounted == 1) {
                            "One answer went beyond what this scene listens for, so it isn't counted. It may well be fine."
                        } else {
                            "${d.uncounted} answers went beyond what this scene listens for, so they aren't counted. They may well be fine."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (d.practise.isNotEmpty()) {
                    Text("To say next time", style = MaterialTheme.typography.titleSmall)
                    d.practise.forEach { model ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LookupText(model, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            SpeakerButton(model)
                        }
                    }
                }
                if (d.phrases.isNotEmpty()) {
                    Text("Useful phrases", style = MaterialTheme.typography.titleSmall)
                    d.phrases.forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.it, style = MaterialTheme.typography.bodyLarge)
                                Text(p.en, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            SpeakerButton(p.it)
                        }
                    }
                }
            }
            AfterScene(onAgain, onExit, onFinished, finishLabel)
        }
    }
}

/** "Ridillo meglio": the partner's question once more, and one answer said as it should sound. It comes back in Parla on another day. */
@Composable
private fun SecondGoCard(go: SecondGo) {
    val container = LocalAppContainer.current
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    var heard by remember(go) { mutableStateOf<String?>(null) }
    var closed by remember(go) { mutableStateOf(false) }
    if (closed) return
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Ridillo meglio", style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                LookupText(go.question, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                SpeakerButton(go.question, second = go.manVoice)
            }
            val said = heard
            if (said == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LookupText(go.better, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    SpeakerButton(go.better)
                }
                SpeakOrType(
                    answered = false,
                    speechEnabled = settings?.speechNow() ?: true,
                    onResponses = { heard = SpokenWords.best(it, go.better) },
                    onSkip = { closed = true },
                    expected = go.better,
                )
            } else {
                val words = SpokenWords.mark(said, go.better)
                MarkedSentence(words, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (SpokenWords.allHeard(words)) "Proprio così!" else "The underlined words weren't heard.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                TextButton(onClick = { heard = null }) { Text("Once more") }
            }
        }
    }
}

/** "Prova a usare": one phrase from the repertoire that fits this scene, ticked once said. */
@Composable
private fun PhraseTarget(p: Phrase, done: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (done) "✓ “${p.it}”: detto!" else "Prova a usare: “${p.it}” (${p.en})",
            style = MaterialTheme.typography.bodyMedium,
            color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        SpeakerButton(p.it)
    }
}
