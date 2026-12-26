package com.gleaped.italianlearning.ui.conversation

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gleaped.italianlearning.domain.conversation.Correction
import com.gleaped.italianlearning.domain.conversation.LearnerErrors
import com.gleaped.italianlearning.domain.conversation.PartnerLines
import com.gleaped.italianlearning.domain.partner.FreeTalk
import com.gleaped.italianlearning.domain.partner.Friend
import com.gleaped.italianlearning.domain.partner.LocalReply
import com.gleaped.italianlearning.domain.partner.TalkLine
import com.gleaped.italianlearning.domain.partner.TalkTopic
import com.gleaped.italianlearning.domain.writing.WritingNote
import com.gleaped.italianlearning.speech.PartnerEngine
import com.gleaped.italianlearning.speech.PartnerModel
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.components.ProgressBar
import com.gleaped.italianlearning.ui.components.rememberLearnerLevel
import com.gleaped.italianlearning.ui.components.rememberLeaveGuard
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import kotlinx.coroutines.launch

/**
 * "Quattro chiacchiere": a talk about anything, with no script. A language model on the phone plays the other
 * person; the app keeps to itself what the model is bad at (grammar, what a word means, what it is).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FreeTalkScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val partner = container.partner
    val state by partner.state.collectAsStateWithLifecycle()
    val level = rememberLearnerLevel()
    var topicName by rememberSaveable { mutableStateOf<String?>(null) }
    // Whoever comes back meets the other one: one talk each, by turns.
    var man by rememberSaveable { mutableStateOf(kotlin.random.Random.nextBoolean()) }
    var underWay by remember { mutableStateOf(false) }
    val topic = topicName?.let { n -> TalkTopic.entries.firstOrNull { it.name == n } }
    LaunchedEffect(underWay) { GuidedSessionHolder.talking.value = underWay }
    DisposableEffect(Unit) {
        onDispose {
            GuidedSessionHolder.talking.value = false
            container.appScope.launch { partner.release() }
        }
    }
    val leave = rememberLeaveGuard(
        active = underWay,
        title = "Leave this conversation?",
        text = "What you said is not kept. To see what is worth fixing, say goodbye first.",
        onLeave = {
            container.tts.stop()
            underWay = false
            if (topic != null) topicName = null else onBack()
        },
    )
    androidx.activity.compose.BackHandler(enabled = !underWay && topic != null) { leave() }

    Scaffold(
        topBar = {
            ItalianoTopBar(
                title = { Text(topic?.label ?: "Quattro chiacchiere") },
                navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (level == null) return@Box
            if (topic != null && state.installed != null) {
                Chat(partner, topic, if (man) Friend.MARCO else Friend.GIULIA, level, onUnderWay = { underWay = it }, onExit = { topicName = null; man = !man })
                return@Box
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "A real chat: no script, and nothing to get right. Giulia and Marco are characters played by a language model on this phone. " +
                        "They can get facts wrong, so take them as company, not as teachers.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (state.installed == null) {
                    PartnerDownload(partner)
                } else {
                    val friend = if (man) Friend.MARCO else Friend.GIULIA
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Today with ${friend.label}", style = MaterialTheme.typography.titleMedium)
                            Text(friend.about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { man = !man }) { Text(if (man) "Giulia instead" else "Marco instead") }
                    }
                    TalkTopic.forLevel(level).forEach { t ->
                        OutlinedCard(onClick = { topicName = t.name }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(t.label, style = MaterialTheme.typography.titleMedium)
                                    Text(t.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (t != TalkTopic.ANYTHING) Text(t.level, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    TextButton(onClick = { container.appScope.launch { partner.delete() } }) {
                        Text("Remove the model (frees ${gigabytes(state.installed!!)})")
                    }
                }
            }
        }
    }
}

private fun gigabytes(model: PartnerModel) = "%.1f GB".format(java.util.Locale.ENGLISH, model.bytes / 1e9)

@Composable
private fun PartnerDownload(partner: PartnerEngine) {
    val container = LocalAppContainer.current
    val state by partner.state.collectAsStateWithLifecycle()
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val reason = state.unsupportedReason
            if (reason != null) {
                Text("Not on this phone", style = MaterialTheme.typography.titleMedium)
                Text("$reason The scenes in Conversazione work on every phone.", style = MaterialTheme.typography.bodyMedium)
                return@Column
            }
            Text("One big download, then offline", style = MaterialTheme.typography.titleMedium)
            Text(
                "The model is Google's Gemma 4. It comes from Hugging Face, once, over Wi-Fi if you can. After that everything stays on this phone.",
                style = MaterialTheme.typography.bodyMedium,
            )
            val loading = state.downloading
            if (loading != null) {
                Text(if (state.percent < 100) "Downloading ${loading.label}… ${state.percent}%" else "Checking the file…", style = MaterialTheme.typography.bodySmall)
                ProgressBar(progress = { state.percent / 100f }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { partner.pauseDownload() }, modifier = Modifier.fillMaxWidth()) { Text("Pause") }
            } else {
                PartnerModel.entries.sortedByDescending { it == partner.advised }.forEach { m ->
                    val go = { container.appScope.launch { partner.fetch(m) }; Unit }
                    val label = "Download ${m.label} (${gigabytes(m)})"
                    if (m == partner.advised) Button(onClick = go, modifier = Modifier.fillMaxWidth()) { Text(label) }
                    else OutlinedButton(onClick = go, modifier = Modifier.fillMaxWidth()) { Text(label) }
                    Text(m.note + if (m == partner.advised) " Suggested for yours." else "", style = MaterialTheme.typography.bodySmall)
                }
            }
            state.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun Chat(partner: PartnerEngine, topic: TalkTopic, friend: Friend, level: String, onUnderWay: (Boolean) -> Unit, onExit: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val instructions = remember(topic, friend, level) { FreeTalk.instructions(friend, topic, level) }
    var lines by remember { mutableStateOf(PartnerLines()) }
    // The talk so far, as the model is to remember it.
    val history = remember { ArrayList<TalkLine>() }
    val spares = remember { ArrayDeque(topic.asks.shuffled()) }
    val corrections = remember { LinkedHashMap<String, Correction>() }
    val askedWords = remember { mutableStateListOf<String>() }
    val mine = remember { ArrayList<String>() }
    var thinking by remember { mutableStateOf(false) }
    var over by remember { mutableStateOf(false) }
    var grammar by remember { mutableStateOf<List<WritingNote>>(emptyList()) }
    var sinceStart by remember { mutableStateOf(0) }
    val talk = rememberTalk(topic to friend, friend.isMan, over || thinking)

    fun partnerSays(line: String, slow: Boolean = false, keep: Boolean = true) {
        if (keep) history += TalkLine(false, line)
        talk.partnerSays(listOf(line), slow = slow)
    }

    LaunchedEffect(Unit) {
        lines = container.conversations.partnerLines()
        partnerSays(topic.openingBy(friend))
        // The model wakes up while the first line is spoken.
        partner.begin(instructions, history.toList())
    }

    fun spare(): String = spares.removeFirstOrNull() ?: lines.followUp.random()

    fun finish() {
        over = true
        onUnderWay(false)
        val said = mine.toList()
        container.appScope.launch {
            partner.release()
            container.learning.recordExtraPractice(said.size)
            val slips = container.dictionary.checkSpoken(said, corrections.values.map { it.said })
            grammar = slips
            container.mistakes.addOwn(slips)
        }
    }

    fun say(alternatives: List<String>) {
        if (over || thinking) return
        val said = alternatives.firstOrNull { it.isNotBlank() } ?: return
        onUnderWay(true)
        GuidedSessionHolder.touch()
        val slips = LearnerErrors.find(said)
        slips.forEach { corrections.putIfAbsent(it.id, it) }
        talk.learnerSays(said, slips = slips)
        val lastLine = history.lastOrNull { !it.byLearner }?.text.orEmpty()
        val local = FreeTalk.local(alternatives, lastLine, ::spare, lines)
        if (local != null) {
            // Only a new question belongs to the talk; the rest is about it.
            partnerSays(local.line, slow = local.slow, keep = local.kind == LocalReply.Kind.ASK)
            local.word?.let { word ->
                scope.launch {
                    val found = if (local.kind == LocalReply.Kind.MEANING) listOfNotNull(container.dictionary.entryFor(word)) else container.dictionary.fromEnglish(word).take(ANSWERS_SHOWN)
                    if (found.isNotEmpty()) askedWords += "${found.first().lemma}: ${found.first().glossEn.substringBefore(" ; ")}"
                    talk.help(
                        if (found.isEmpty()) "“$word” is not in the dictionary. Try another word."
                        else found.joinToString("\n") { "${it.lemma}: ${it.glossEn.substringBefore(" ; ")}" },
                    )
                }
            }
            return
        }
        mine += said
        if (FreeTalk.leaves(said)) {
            partnerSays("Ciao, a presto!")
            finish()
            return
        }
        thinking = true
        scope.launch {
            // What was said is given to the model apart, so the history stops before it.
            val before = history.takeLast(FreeTalk.REMEMBERED)
            history += TalkLine(true, said)
            if (++sinceStart % FRESH_EVERY == 0) partner.forget()
            val raw = partner.answer(said, instructions, before)
            val line = raw?.let { FreeTalk.tidy(it, friend) }?.takeUnless { FreeTalk.repeats(it, history) } ?: spare()
            thinking = false
            if (!over) partnerSays(line)
        }
    }

    TalkView(
        talk = talk,
        partnerName = friend.label,
        asking = !over && !thinking,
        onSaid = { say(it) },
        onSkip = { partnerSays(spare()) },
        footer = {
            if (thinking) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.padding(4.dp))
                    Text("${friend.label} is thinking…", style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (!over && !thinking && mine.size >= 2) {
                OutlinedButton(onClick = { partnerSays("Ciao, a presto!"); finish() }, modifier = Modifier.fillMaxWidth()) { Text("Say goodbye") }
            }
            if (over) Afterwards(mine, corrections.values.toList(), grammar, askedWords, onExit)
        },
        skipLabel = "Ask me something else",
    )
}

private const val ANSWERS_SHOWN = 3

/** After so many turns the model starts afresh with the latest lines, before its memory is full. */
private const val FRESH_EVERY = 25

@Composable
private fun Afterwards(mine: List<String>, corrections: List<Correction>, grammar: List<WritingNote>, words: List<String>, onExit: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Bella chiacchierata!", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            val count = mine.sumOf { m -> m.split(' ').count { it.isNotBlank() } }
            Text("You said $count words of your own in ${mine.size} turns.", style = MaterialTheme.typography.bodyMedium)
            if (corrections.isNotEmpty() || grammar.isNotEmpty()) {
                Text("Worth fixing", style = MaterialTheme.typography.titleSmall)
                corrections.forEach { c ->
                    Text("“${c.said}” → “${c.better}”", style = MaterialTheme.typography.bodyLarge)
                    Text(c.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                grammar.forEach { note ->
                    Text("“${note.quote}”", style = MaterialTheme.typography.bodyLarge)
                    Text(note.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (words.isNotEmpty()) {
                Text("Words you needed", style = MaterialTheme.typography.titleSmall)
                words.distinct().forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
            }
            Button(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text("Fatto") }
        }
    }
}
