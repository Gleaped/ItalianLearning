package com.gleaped.italianlearning.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.gleaped.italianlearning.ui.components.ChoiceChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.conversation.Correction
import com.gleaped.italianlearning.domain.conversation.SayAgain
import com.gleaped.italianlearning.domain.conversation.SecondGo
import com.gleaped.italianlearning.domain.phrases.Phrase
import com.gleaped.italianlearning.domain.speech.Patience
import com.gleaped.italianlearning.speech.SpeechFocus
import com.gleaped.italianlearning.speech.TtsManager
import com.gleaped.italianlearning.ui.components.KeepScreenOn
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.lesson.SpeakOrType
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** The microphone opens this long after the partner's last word, so it does not hear the echo. */
private const val MIC_DELAY_MS = 250L

/** Hands-free: this long without any speech means the partner was cut short, and the microphone opens anyway. */
private const val QUIET_MS = 4_000L
private const val QUIET_STEP_MS = 400L

/** So many slips of one talk come back in "Parla". */
private const val MAX_KEPT = 2

/**
 * A talk with one partner: what was said, the partner's voice, and with hands-free the microphone that opens after
 * each of their turns. The words come from elsewhere: "Fai tu le domande" and the free conversation both use it.
 */
class Talk internal constructor(
    private val tts: TtsManager,
    private val scope: CoroutineScope,
    val partnerIsMan: Boolean,
    /** Whatever the learner says goes to their repertoire; the phrases new to it come back. */
    private val counted: suspend (String) -> List<Phrase>,
    /** A slip, to be said right on another day. */
    private val keep: (SecondGo) -> Unit,
) {
    internal val messages = mutableStateListOf<Message>()
    internal var handsFree by mutableStateOf(false)
    internal var listenNow by mutableIntStateOf(0)
    var paused by mutableStateOf(false)
        internal set

    /** Counts the partner's turns; [awaiting] is the one after which the microphone still has to open. */
    internal var turn by mutableIntStateOf(0)
    internal var awaiting by mutableIntStateOf(0)
    private var silences = 0
    private var lastLine = ""
    private var lastByMan = partnerIsMan
    private var kept = 0

    fun partnerSays(lines: List<String>, slow: Boolean = false, aloud: Boolean = true) {
        val said = lines.filter { it.isNotBlank() }
        said.forEach { messages.add(Message(Who.PARTNER, it)) }
        if (said.isNotEmpty()) lastLine = said.joinToString(" ")
        lastByMan = partnerIsMan
        if (aloud) speak(said.map { it to partnerIsMan }, slow)
    }

    /** Several people talk, to each other or to the learner. */
    fun peopleSay(turns: List<Pair<Speaker, String>>, slow: Boolean = false) {
        turns.forEach { (who, line) -> messages.add(Message(Who.PARTNER, line, by = who)) }
        turns.lastOrNull()?.let { (who, line) ->
            lastLine = line
            lastByMan = who.isMan
        }
        speak(turns.map { (who, line) -> line to who.isMan }, slow)
    }

    fun help(text: String, sub: String? = null) {
        messages.add(Message(Who.HELP, text, sub))
    }

    /** The learner has spoken; the microphone waits until the partner has answered. */
    fun learnerSays(text: String, note: String? = null, slips: List<Correction> = emptyList()) {
        tts.stop()
        awaiting = 0
        silences = 0
        paused = false
        messages.add(Message(Who.YOU, text, slips.firstOrNull()?.let { "Si dice: “${it.better}”" } ?: note))
        if (slips.isNotEmpty() && lastLine.isNotBlank() && kept++ < MAX_KEPT) keep(SecondGo(lastLine, slips.first().said, SayAgain.repaired(text, slips), slips.first().better, lastByMan))
        scope.launch { counted(text).forEach { messages.add(Message(Who.PHRASE, "Nuova nel tuo repertorio: “${it.it}”", it.en)) } }
    }

    private fun speak(lines: List<Pair<String, Boolean>>, slow: Boolean) {
        val mine = ++turn
        awaiting = mine
        // Back to nothing: a microphone new on the screen would take the last number for a new one, and hear the partner.
        listenNow = 0
        tts.speakTurns(lines, slow = slow) {
            scope.launch {
                delay(MIC_DELAY_MS)
                openMic(mine)
            }
        }
    }

    internal fun openMic(ofTurn: Int) {
        if (awaiting != ofTurn) return
        awaiting = 0
        if (handsFree && !paused) listenNow++
    }

    /** It is the learner's turn although the partner said nothing just now: hands-free, the microphone opens. */
    fun listen() {
        tts.stop()
        awaiting = 0
        if (handsFree && !paused) listenNow++
    }

    fun pause() {
        tts.stop()
        paused = true
    }

    /** Nothing was said: the line once more, slowly, then a wait for a tap. */
    internal fun silence() {
        if (!handsFree || paused) return
        if (silences++ == 0) speak(listOf(lastLine to lastByMan), slow = true) else paused = true
    }
}

/** [over]: the talk has ended, so nothing listens any more. */
@Composable
fun rememberTalk(key: Any?, partnerIsMan: Boolean, over: Boolean): Talk {
    val container = LocalAppContainer.current
    val tts = container.tts
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val talk = remember(key) {
        Talk(
            tts, scope, partnerIsMan,
            counted = { said ->
                // Outlives the screen: the last words of a talk count too.
                container.appScope.launch {
                    container.talkLog.add(said)
                    container.words.record(said)
                }
                container.phrases.record(said).firsts
            },
            keep = { go -> container.appScope.launch { container.sayAgain.add(listOf(go), LocalDate.now().toEpochDay()) } },
        )
    }
    val live = settings?.handsFree == true && settings?.speechNow() == true && !over
    LaunchedEffect(talk, live) { talk.handsFree = live }
    val current by rememberUpdatedState(talk)

    // Another line tapped while the partner speaks cuts them short; once all is quiet for a while, the microphone opens anyway.
    LaunchedEffect(talk, talk.turn, live) {
        val mine = talk.turn
        var quiet = 0L
        while (live && mine > 0 && talk.awaiting == mine) {
            delay(QUIET_STEP_MS)
            quiet = if (tts.isSpeaking) 0L else quiet + QUIET_STEP_MS
            if (quiet >= QUIET_MS) talk.openMic(mine)
        }
    }
    val context = LocalContext.current
    val focus = remember { SpeechFocus(context) { if (tts.isSpeaking) current.pause() } }
    KeepScreenOn(live && !talk.paused)
    DisposableEffect(live, talk.paused) {
        if (live && !talk.paused) {
            tts.soundHeldByTalk = true
            focus.take()
        }
        onDispose {
            tts.soundHeldByTalk = false
            focus.release()
        }
    }
    LaunchedEffect(tts) { tts.unplugged.drop(1).collect { if (current.handsFree) current.pause() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { current.pause() }
    DisposableEffect(Unit) { onDispose { tts.stop() } }
    return talk
}

/** The talk on screen: [pinned], which stays in view, then [header], what was said, [footer], and at the bottom the microphone while [asking]. */
@Composable
fun TalkView(
    talk: Talk,
    partnerName: String,
    asking: Boolean,
    onSaid: (List<String>) -> Unit,
    onSkip: () -> Unit,
    pinned: @Composable ColumnScope.() -> Unit = {},
    header: @Composable ColumnScope.() -> Unit = {},
    footer: @Composable ColumnScope.() -> Unit = {},
    showText: Boolean = true,
    between: (@Composable () -> Unit)? = null,
    /** What the way past a turn is called here. */
    skipLabel: String = "Skip",
) {
    val container = LocalAppContainer.current
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val scroll = rememberScrollState()
    val revealed = remember(talk) { mutableStateListOf<Int>() }
    // Whoever types goes on typing, also after a turn in which there was nothing to answer.
    val typing = remember(settings?.speechNow()) { mutableStateOf(settings?.speechNow() == false) }
    LaunchedEffect(talk.messages.size, talk.messages.lastOrNull(), asking) {
        delay(80)
        if (talk.messages.size > 1) scroll.animateScrollTo(scroll.maxValue)
    }
    Column(Modifier.fillMaxSize()) {
        pinned()
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            header()
            talk.messages.forEachIndexed { index, m ->
                Bubble(
                    m,
                    partnerName = partnerName,
                    partnerIsMan = talk.partnerIsMan,
                    hidden = m.who == Who.PARTNER && !showText && index !in revealed,
                    onReveal = { revealed.add(index) },
                )
            }
            footer()
        }
        if (asking) {
            HorizontalDivider()
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Offered until the first answer; whoever has it on can always switch it off here.
                if (settings?.speechNow() == true && (talk.handsFree || talk.messages.none { it.who == Who.YOU })) {
                    ChoiceChip(
                        selected = talk.handsFree,
                        onClick = {
                            val on = !talk.handsFree
                            container.appScope.launch { container.settings.setHandsFree(on) }
                            if (on) {
                                talk.handsFree = true
                                // While the partner is speaking, the microphone waits for the end.
                                if (talk.awaiting == 0) talk.listen()
                            }
                        },
                        label = { Text("Hands-free: the microphone opens by itself") },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
                if (talk.handsFree && talk.paused) {
                    Text(
                        "In pausa. Tap the mic when you are ready.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
                SpeakOrType(
                    answered = false,
                    speechEnabled = settings?.speechNow() ?: true,
                    onResponses = onSaid,
                    onSkip = onSkip,
                    clearAfterAnswer = true,
                    patience = Patience.TALKING,
                    listenNow = if (talk.handsFree) talk.listenNow else 0,
                    onSilence = { talk.silence() },
                    onFailure = { if (talk.handsFree) talk.pause() },
                    between = between,
                    skipLabel = skipLabel,
                    typingChosen = typing,
                )
            }
        }
    }
}
