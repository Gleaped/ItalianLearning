package com.gleaped.italianlearning.ui.practice

import android.content.Context
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.core.content.edit
import com.gleaped.italianlearning.domain.practice.HubTurns
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.gleaped.italianlearning.domain.practice.DailyDrill
import com.gleaped.italianlearning.domain.profile.StartLevel
import com.gleaped.italianlearning.ui.components.ItalianoTopBar
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.gleaped.italianlearning.ui.progress.NotebookSection
import com.gleaped.italianlearning.ui.session.GuidedSessionHolder
import com.gleaped.italianlearning.domain.practice.SessionStep
import com.gleaped.italianlearning.domain.practice.GuidedSession
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedCard
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gleaped.italianlearning.domain.feedback.ErrorLog
import com.gleaped.italianlearning.domain.practice.DailyMix
import com.gleaped.italianlearning.domain.practice.SpeakingMix
import com.gleaped.italianlearning.domain.practice.WeakSpots
import com.gleaped.italianlearning.ui.components.LocalAppContainer
import com.gleaped.italianlearning.ui.home.OverviewViewModel
import java.time.LocalDate

/** One round or drill behind a door. */
data class Drill(
    val title: String,
    val detail: String,
    val minutes: String,
    val onOpen: () -> Unit,
    /** Long lists are cut in parts: the drills with the same group stand together under its name; without one, [HubTurns] says where it stands. */
    val group: String = "",
)

private const val WITH_SOMEBODY = "Con qualcuno · With somebody"
private const val READY_WORDS = "Pronti in bocca · Quick answers"
private const val ON_YOUR_OWN = "Per conto tuo · On your own"

/** The doors of Pratica: what you feel like doing, each with one recommended round and then its list. */
enum class PracticeDoor(val id: String, val title: String, val english: String) {
    SPEAK("parlare", "Parlare", "Talk with someone, or say it aloud"),
    READ("leggere", "Leggere e ascoltare", "A text or a recording at your level"),
    ERRORS("errori", "I tuoi errori", "A second go at what slipped"),
    TRAIN("allenamento", "Allenamento", "A quick drill"),
    WRITE("scrivere", "Scrivere", "A few lines of your own"),
    EXAM("esame", "Esame", "Get ready for CELI 3"),
    ;

    companion object {
        fun of(id: String?): PracticeDoor? = entries.firstOrNull { it.id == id }
    }
}

/**
 * The Pratica tab: for after today's session, whenever you feel like more. It shows a few doors;
 * behind each ([door]) is one recommended round and the rest of its list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeHubScreen(
    onBack: (() -> Unit)?,
    onEars: () -> Unit,
    onNumbers: () -> Unit,
    onRadio: () -> Unit,
    onLive: () -> Unit = {},
    onOutside: () -> Unit = {},
    onReal: () -> Unit = {},
    onOverheard: () -> Unit = {},
    onWritten: () -> Unit = {},
    onSmall: () -> Unit = {},
    onTable: () -> Unit = {},
    onDrama: () -> Unit = {},
    onVoiceNotes: () -> Unit = {},
    onEarTest: () -> Unit = {},
    onNews: () -> Unit = {},
    onSpoken: () -> Unit = {},
    onSigns: () -> Unit = {},
    onWalk: () -> Unit,
    onVerbs: () -> Unit,
    onPronouns: () -> Unit,
    onPrepositions: () -> Unit,
    onConnectors: () -> Unit = {},
    onCollocations: () -> Unit = {},
    onFamilies: () -> Unit = {},
    onTraps: () -> Unit,
    onDiary: () -> Unit,
    onFormal: () -> Unit = {},
    onFluency: () -> Unit = {},
    onStories: () -> Unit = {},
    onSay: () -> Unit = {},
    onPosta: () -> Unit = {},
    onADue: () -> Unit = {},
    onPensieri: () -> Unit = {},
    onFornelli: () -> Unit = {},
    onBivio: () -> Unit = {},
    onReactions: () -> Unit = {},
    onAsking: () -> Unit = {},
    onDescribe: () -> Unit = {},
    onMoves: () -> Unit = {},
    onArgue: () -> Unit = {},
    onInterpret: () -> Unit = {},
    onCall: () -> Unit = {},
    onRetell: () -> Unit = {},
    onCompany: () -> Unit = {},
    onRapid: () -> Unit = {},
    onFreeTalk: () -> Unit = {},
    onOwnSentence: () -> Unit = {},
    onDictogloss: () -> Unit = {},
    onConversation: () -> Unit = {},
    onOralExam: () -> Unit = {},
    onOral: () -> Unit = {},
    onSpeak: () -> Unit = {},
    onWeak: () -> Unit = {},
    onErrors: () -> Unit = {},
    onMix: () -> Unit = {},
    onProbe: () -> Unit = {},
    onOpenLesson: (unitId: String, lessonId: String) -> Unit = { _, _ -> },
    onPapers: () -> Unit = {},
    /** Starts a chain of the drills with items due again. */
    onRevisitAll: (List<SessionStep>) -> Unit = {},
    /** The door that is open, or null on the tab itself. */
    door: PracticeDoor? = null,
    onDoor: (PracticeDoor) -> Unit = {},
    onTexts: () -> Unit = {},
    onOpenRule: (topicId: String) -> Unit = {},
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val vm: OverviewViewModel = viewModel(factory = OverviewViewModel.factory(container))
    val overview by vm.overview.collectAsStateWithLifecycle()
    val o = overview
    val errorLog by container.settings.errorLog.collectAsStateWithLifecycle(emptyList())
    val topError = ErrorLog.profile(errorLog, LocalDate.now().toEpochDay()).firstOrNull()
    val revisit = rememberDrillRevisits()

    val running by GuidedSessionHolder.state.collectAsStateWithLifecycle()

    val speaking = buildList {
        add(Drill("Conversazione", "Talk with a partner who answers what you say", "5 min", onConversation))
        add(Drill("Fai tu le domande", "Somebody new: ask your way to six things about them", "4 min", onAsking, WITH_SOMEBODY))
        add(Drill("Fai da interprete", "Sam speaks only English: speak for both", "5 min", onInterpret, WITH_SOMEBODY))
        add(Drill("In compagnia", "Two Italians talk to each other: follow, answer, break in", "5 min", onCompany, WITH_SOMEBODY))
        add(Drill("Pronto?", "The phone rings: only a voice, and it wants something", "4 min", onCall, WITH_SOMEBODY))
        add(Drill("Passaparola", "Hear a voice message, then tell somebody what it said", "5 min", onRetell, WITH_SOMEBODY))
        add(Drill("Non sono d'accordo", "They have an opinion, you hold the other one", "5 min", onArgue, WITH_SOMEBODY))
        add(Drill("Dillo con altre parole", "A word you don't have: describe it until they guess it", "4 min", onDescribe, WITH_SOMEBODY))
        add(Drill("Quattro chiacchiere", "Talk about anything with a partner who lives on your phone", "5 min", onFreeTalk, WITH_SOMEBODY))
        add(Drill("La tua mossa", "Agree, break in, change the subject, take your leave", "4 min", onMoves, READY_WORDS))
        add(Drill("Reagisci al volo", "Somebody tells you something: react at once", "3 min", onReactions, READY_WORDS))
        add(Drill("A raffica", "Hear a sentence, change it at speed: ieri, penso che, te lo do", "3 min", onRapid, READY_WORDS))
        if (o != null && o.speakAvailable) {
            add(
                Drill(
                    "Parla",
                    if (o.speakDoneToday) "Done today. Tap to say a few more" else "Things from your lessons to say aloud",
                    "${SpeakingMix.SIZE} min",
                    onSpeak,
                    READY_WORDS,
                ),
            )
        }
        add(Drill("Le tue storie", "What people always ask you, until you can tell it without the page", "5 min", onStories, ON_YOUR_OWN))
        add(Drill("A due", "An Italian beside you? Games for two, with one phone", "20 min", onADue, WITH_SOMEBODY))
        add(Drill("Tra te e te", "Think in Italian about what is around you, without a sound if you like", "2 min", onPensieri, ON_YOUR_OWN))
        add(Drill("Come si dice…?", "Find how to say a whole sentence, and keep it", "", onSay, READY_WORDS))
        add(Drill("Una frase tua", "Words you know but don't use yet, in a sentence about you", "4 min", onOwnSentence, ON_YOUR_OWN))
        add(Drill("Scioltezza", "One story told three times, faster each time", "5 min", onFluency, ON_YOUR_OWN))
        add(Drill("In cammino", "Hands-free: recall your words, or answer questions aloud", "5 min", onWalk, ON_YOUR_OWN))
    }
    val readListen = buildList {
        o?.nextEpisode?.let { e -> add(Drill("${e.series}: ${e.title}", "The next episode of the story", "5 min", { onOpenLesson(e.unitId, e.lessonId) })) }
        o?.readSuggestion?.let { r -> add(Drill("Leggere: ${r.title}", "You know about ${r.percent}% of the words", "5 min", { onOpenLesson(r.unitId, r.lessonId) })) }
        o?.listenSuggestion?.let { l -> add(Drill("Ascoltare: ${l.title}", "You know about ${l.percent}% of the words", "5 min", { onOpenLesson(l.unitId, l.lessonId) })) }
        add(Drill("Dal vivo", "People talking in a bar, on the phone, in a station", "4 min", onLive))
        add(Drill("A tavola", "A family at dinner, all talking at once, and you among them", "5 min", onTable))
        add(Drill("Radiodramma", "La valigia sbagliata: a mystery in episodes, only for the ear", "5 min", onDrama))
        add(Drill("Vocali", "Long, untidy voice messages: what do they want from you?", "3 min", onVoiceNotes))
        add(Drill("Parole piccole", "Catch the little words that vanish when people talk fast", "3 min", onSmall))
        add(Drill("Come dicono davvero", "Mi sa che, daje, cmq: what no textbook sentence prepares you for", "3 min", onSpoken))
        add(Drill("Cartelli e bollette", "Signs, tickets, labels and letters as they really are", "3 min", onSigns))
        add(Drill("Notizie", "Today's radio news in plain Italian, and the papers' headlines", "5 min", onNews))
        add(Drill("Prova d'orecchio", "Once a month: how much you catch when real people speak", "5 min", onEarTest))
        add(Drill("Dal mondo", "Bring any Italian here: an article, a message, subtitles", "", onOutside))
        add(Drill("Che hanno detto?", "Point the microphone at Italian you can't follow and read it", "", onOverheard))
        add(Drill("Che c'è scritto?", "Photograph a sign, a menu or a letter and read it", "", onWritten))
        add(Drill("Italiano vero", "Podcasts, radio and series that suit your level", "", onReal))
        add(Drill("Al bivio", "Stories that ask you what to do next", "5 min", onBivio))
        add(Drill("Ai fornelli", "Cook a real dish while somebody tells you in Italian what to do", "30 min", onFornelli))
        add(Drill("Ricostruisci", "Hear a short text twice, then write it back", "5 min", onDictogloss))
        add(Drill("Radio", "Recordings and texts you know, with the screen off if you like", "10 min", onRadio))
    }
    val mistakes = buildList {
        val weak = o?.weakDue ?: 0
        if (weak > 0) {
            val round = minOf(weak, WeakSpots.SESSION_SIZE)
            add(Drill("Punti deboli", "Questions you missed, ready for another go", "${(round + 1) / 2} min", onWeak))
        }
        topError?.let { e -> add(Drill("Il tuo errore più comune", "Lately: ${e.kind.italian.lowercase()}", "5 min", onErrors)) }
        if (o?.probeAvailable == true) {
            add(Drill("Ripasso a distanza", "Questions from weeks ago, to see what has stayed", "5 min", onProbe))
        }
    }
    val (suited, later) = listOf(
        DailyDrill.VERBS to Drill("Coniuga", "Ten verb forms in the tenses you choose", "3 min", onVerbs),
        DailyDrill.PRONOUNS to Drill("Pronomi", "From lo to gliel'ha data and dammelo", "3 min", onPronouns),
        DailyDrill.PREPOSITIONS to Drill("Preposizioni", "A Milano, in Spagna, dal medico, finire di", "3 min", onPrepositions),
        DailyDrill.CONNECTORS to Drill("Connettivi", "Perché, invece, sebbene, purché", "3 min", onConnectors),
        DailyDrill.COLLOCATIONS to Drill("Collocazioni", "Fare una passeggiata, dare un'occhiata, avere fretta", "3 min", onCollocations),
        DailyDrill.FAMILIES to Drill("Famiglie di parole", "Decidere, la decisione, deciso, decisivo", "3 min", onFamilies),
        DailyDrill.FORMAL to Drill("Dare del Lei", "Tu into Lei and back: come sta?, si sieda!", "3 min", onFormal),
        DailyDrill.TRAPS to Drill("Trappole", "False friends and English-shaped sentences", "3 min", onTraps),
        DailyDrill.EARS to Drill("Orecchio", "Hear a word, pick which of two it was: pala or palla?", "3 min", onEars),
        DailyDrill.SMALL to Drill("Parole piccole", "Me l'ha detto, ce n'è: the little words, by ear", "3 min", onSmall),
        DailyDrill.SPOKEN to Drill("Come dicono davvero", "What friends say and write, from anywhere in Italy", "3 min", onSpoken),
        DailyDrill.SIGNS to Drill("Cartelli e bollette", "Signs, tickets, labels and letters as they really are", "3 min", onSigns),
        DailyDrill.LIVE to Drill("Dal vivo", "Real talk with noise around it, faster as you follow it", "4 min", onLive),
        DailyDrill.NUMBERS to Drill("Numeri al volo", "Prices, times, dates and phone numbers said fast", "3 min", onNumbers),
    ).let { all ->
        // At A1 and A2 the drills that need later grammar wait behind one line, so the first one offered can be done.
        val fits = DailyDrill.suited(o?.learnerLevel ?: StartLevel.DEFAULT.id) { o?.progress?.isUnitComplete(it) == true }
        all.partition { it.first in fits }
    }
    var showLater by remember { mutableStateOf(false) }
    val training = buildList {
        val steps = GuidedSession.revisit(revisit)
        // Not while the day's session is running: starting this would replace it.
        if (steps.isNotEmpty() && running == null) {
            add(Drill("Da rivedere", steps.joinToString(" · ") { it.label }, "${GuidedSession.minutes(steps)} min", { onRevisitAll(steps) }))
        }
        if (o != null && o.mixAvailable) {
            add(
                Drill(
                    "Mix del giorno",
                    if (o.mixDoneToday) "Done today. Tap for another mix" else "Mixed questions from lessons you have finished",
                    "${DailyMix.SIZE / 2} min",
                    onMix,
                ),
            )
        }
        // These have their place under Leggere e ascoltare.
        addAll(suited.filter { it.first !in listOf(DailyDrill.LIVE, DailyDrill.SMALL, DailyDrill.SPOKEN, DailyDrill.SIGNS) }.map { it.second })
    }
    val writing = listOf(
        Drill("La posta", "Messages from people who wait for your answer", "3 min", onPosta),
        Drill("Diario", "Today's question, in three sentences", "5 min", onDiary),
        Drill("I miei testi", "Everything you have written, with its model answer", "", onTexts),
    )
    val exam = buildList {
        add(Drill("Esame orale", "With an examiner: the whole of it, or one part", "8–30 min", onOralExam))
        add(Drill("Prova orale", "Three short tasks: record, listen back, score yourself", "15 min", onOral))
        o?.nextExam?.let { (unit, lesson) -> add(Drill(lesson.title, unit.title, "", { onOpenLesson(unit.id, lesson.id) })) }
        o?.progress?.nextTimedPaper()?.let { (unit, lesson) ->
            add(Drill(unit.title, "${lesson.title}. For a day with time to spare", "", { onOpenLesson(unit.id, lesson.id) }))
        }
        add(Drill("Prove ufficiali", "Score a past paper you did on paper", "", onPapers))
    }

    Scaffold(
        topBar = {
            if (onBack != null) {
                ItalianoTopBar(
                    title = { Text(door?.title ?: "Pratica") },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    },
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (door == null) {
                Text(
                    "Quando ne hai voglia",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Text(
                    "Whenever you feel like more.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                PracticeDoor.entries.filter { it != PracticeDoor.EXAM || o?.examMatters == true }.forEach { d -> DoorCard(d) { onDoor(d) } }
                return@Column
            }
            val drills = when (door) {
                PracticeDoor.SPEAK -> speaking
                PracticeDoor.READ -> readListen
                PracticeDoor.ERRORS -> mistakes
                PracticeDoor.TRAIN -> training
                PracticeDoor.WRITE -> writing
                PracticeDoor.EXAM -> exam
            }
            Text(
                door.english,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            // Where many activities stand behind one door, each gets its turn as the one proposed.
            val many = door == PracticeDoor.SPEAK || door == PracticeDoor.READ
            val opened = remember { HubOpened(context) }
            // Read once as the door opens: back from a round, the next in line is proposed.
            val lastOpened = remember(door) { opened.all() }
            val turn = if (many) HubTurns.next(drills.map { it.title }, lastOpened) else null
            val first = drills.firstOrNull { it.title == turn } ?: drills.firstOrNull()
            val noted: (Drill) -> Drill = { d -> if (many) d.copy(onOpen = { opened.note(HubTurns.key(d.title), LocalDate.now().toEpochDay()); d.onOpen() }) else d }
            if (first == null) {
                Text("Niente da ripassare.", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 4.dp))
                Text("Nothing to go over right now.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 4.dp))
            } else {
                RecommendedCard(noted(first))
            }
            if (drills.size > 1) {
                Text("Scegli tu", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                val rest = drills.filter { it !== first }.map(noted)
                val groups = if (many && rest.size > LONG_LIST) rest.groupBy { it.group.ifEmpty { HubTurns.groupOf(it.title).label } } else mapOf(null to rest)
                groups.forEach { (group, inGroup) ->
                    if (group != null) {
                        Text(
                            group,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp).semantics { heading() },
                        )
                    }
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        inGroup.forEachIndexed { i, drill ->
                            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            DrillRow(drill)
                        }
                    }
                }
            }
            if (door == PracticeDoor.TRAIN && later.isNotEmpty()) {
                if (showLater) {
                    Text("Più avanti", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                    Text(
                        "For later: these use grammar from A2 and B1.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        later.forEachIndexed { i, (_, drill) ->
                            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            DrillRow(drill)
                        }
                    }
                } else {
                    TextButton(onClick = { showLater = true }) { Text("More drills, for later") }
                }
            }
            if (door == PracticeDoor.ERRORS) {
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { NotebookSection(onOpenRule = onOpenRule) }
            }
        }
    }
}

/** A list longer than this is read in groups. */
private const val LONG_LIST = 6

/** The day each activity was last opened from Pratica, on this phone. */
private class HubOpened(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("hub_opened", Context.MODE_PRIVATE)

    fun all(): Map<String, Long> = prefs.all.mapNotNull { (title, day) -> (day as? Long)?.let { title to it } }.toMap()

    fun note(title: String, day: Long) = prefs.edit { putLong(title, day) }
}

/** One door: a name, what is behind it, and nothing else. */
@Composable
private fun DoorCard(door: PracticeDoor, onOpen: () -> Unit) {
    OutlinedCard(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(door.title, style = MaterialTheme.typography.titleMedium)
                Text(door.english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The round to start with, for anyone who would rather not choose. */
@Composable
private fun RecommendedCard(drill: Drill) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(drill.title, style = MaterialTheme.typography.titleMedium)
            Text(drill.detail, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = drill.onOpen, modifier = Modifier.fillMaxWidth()) {
                Text(if (drill.minutes.isBlank()) "Inizia" else "Inizia · ${drill.minutes}")
            }
        }
    }
}

@Composable
private fun DrillRow(drill: Drill) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = drill.onOpen)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(drill.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                drill.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (drill.minutes.isNotBlank()) {
            Text(
                drill.minutes,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}
