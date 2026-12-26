package com.gleaped.italianlearning.domain.conversation

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class ConversationEngineTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun scenarios(): List<Pair<String, Scenario>> {
        val dir = listOf(File("src/main/assets/conversations"), File("app/src/main/assets/conversations")).firstOrNull { it.isDirectory }
        assertNotNull("conversations folder", dir)
        return dir!!.listFiles { f -> f.extension == "json" }!!.sortedBy { it.name }
            .map { it.name to json.decodeFromString(Scenario.serializer(), it.readText()) }
    }

    @Test
    fun everyScenarioIsStructurallySound() {
        val all = scenarios()
        assertTrue(all.size >= 10)
        for ((name, s) in all) assertEquals("$name: ${ScenarioCheck.problems(s)}", emptyList<String>(), ScenarioCheck.problems(s))
        assertEquals("ids are unique", all.size, all.map { it.second.id }.toSet().size)
    }

    @Test
    fun aPartnerMetBeforeOpensLikeSomeoneWhoRemembers() {
        for ((name, s) in scenarios()) {
            assertTrue("$name has an opening for a second meeting", s.again.isNotEmpty())
            val first = s.states.first { it.id == s.start }.say
            assertTrue(name, ConversationEngine(s, Random(1)).open().lines.single() in first)
            val again = ConversationEngine(s, Random(1), metBefore = true)
            val line = again.open().lines.single()
            assertTrue(name, line in s.again)
            assertEquals("$name repeats what it said", listOf(line), again.respond(listOf("Può ripetere, per favore?")).lines)
            assertTrue("$name: not recorded yet", ConversationEngine(s, Random(1), canSay = { it !in s.again }, metBefore = true).open().lines.single() in first)
        }
    }

    @Test
    fun theModelAnswerOfEveryMomentIsUnderstoodAndReachesTheGoal() {
        for ((name, s) in scenarios()) {
            val e = ConversationEngine(s, Random(1))
            e.open()
            var guard = 0
            while (!e.ended && guard++ < 30) {
                val model = e.current.model
                assertNotNull("$name/${e.current.id} needs a model answer", model)
                val r = e.respond(listOf(model!!))
                assertEquals("$name/${e.current.id}: model not understood", Response.Kind.MATCHED, r.kind)
            }
            assertTrue("$name ends", e.ended)
            assertTrue("$name goal", e.debrief().goalReached)
        }
    }

    @Test
    fun aLearnerWhoSaysNothingUsefulIsMovedOnAndTheSceneStillEnds() {
        for ((name, s) in scenarios()) {
            val e = ConversationEngine(s, Random(2))
            e.open()
            var turns = 0
            while (!e.ended && turns++ < 60) e.respond(listOf("blorp zzz"))
            assertTrue("$name ends", e.ended)
            assertTrue(e.debrief().missed > 0)
        }
    }

    private fun bar() = scenarios().first { it.second.id == "a1-bar" }.second

    @Test
    fun theFirstMatchingBranchWinsAndSlotsAreRemembered() {
        val e = ConversationEngine(bar(), Random(3))
        e.open()
        val r = e.respond(listOf("Vorrei un cappuccino per favore"))
        assertEquals(Response.Kind.MATCHED, r.kind)
        assertEquals("un cappuccino", e.slots["drink"])
        assertEquals("food", e.current.id)
        e.respond(listOf("no grazie"))
        val pay = e.respond(listOf("ecco"))
        assertTrue(pay.lines.joinToString(" "), pay.lines.any { it.contains("cappuccino") || it.contains("resto") })
    }

    @Test
    fun aRequestToRepeatRepeatsSlowlyWithoutCountingAsAMiss() {
        val e = ConversationEngine(bar(), Random(4))
        val first = e.open().lines.single()
        val r = e.respond(listOf("Può ripetere, per favore?"))
        assertEquals(Response.Kind.REPEAT, r.kind)
        assertEquals(first, r.lines.single())
        assertTrue(r.slow)
        assertEquals(0, e.debrief().missed)
    }

    @Test
    fun aMisunderstoodAnswerIsRepairedThenHelpedThenMovedOn() {
        val e = ConversationEngine(bar(), Random(5))
        e.open()
        val first = e.respond(listOf("blorp"))
        assertEquals(Response.Kind.REPAIR, first.kind)
        assertEquals(null, first.hint)
        val second = e.respond(listOf("blorp"))
        assertEquals(Response.Kind.REPAIR, second.kind)
        assertNotNull(second.hint)
        assertNotNull(second.model)
        val third = e.respond(listOf("blorp"))
        assertEquals(Response.Kind.MOVED_ON, third.kind)
        assertEquals("what", e.current.id)
    }

    private fun scene(id: String) = ConversationEngine(scenarios().first { it.second.id == id }.second, Random(11)).also { it.open() }

    /** Answers with the models until the scene is at [state]. */
    private fun ConversationEngine.goTo(state: String) = apply {
        var guard = 0
        while (current.id != state && !ended && guard++ < 20) respond(listOf(current.model!!))
        assertEquals(state, current.id)
    }

    @Test
    fun badNewsIsNeverPraised() {
        val food = scene("a2-ristorante").goTo("ask").respond(listOf("No, è freddo e non mi piace"))
        assertFalse(food.lines.toString(), food.lines.any { "piacere" in it })
        val work = scene("b1-colloquio").goTo("strength").respond(listOf("Non sono puntuale"))
        assertFalse(work.lines.toString(), work.lines.any { "Ottimo" in it })
    }

    @Test
    fun aDeniedWordChoosesTheOtherAnswer() {
        val first = scene("b1-colloquio").goTo("experience").respond(listOf("Non ho mai lavorato"))
        assertTrue(first.lines.toString(), first.lines.first().contains("primo lavoro"))
        val table = scene("a2-ristorante").respond(listOf("No, non abbiamo prenotato"))
        assertTrue(table.lines.toString(), table.lines.first().contains("Nessun problema"))
        val snack = scene("a1-bar").goTo("food").respond(listOf("No, vorrei un panino"))
        assertFalse(snack.lines.toString(), snack.lines.any { "solo da bere" in it })
        val tea = scene("a1-bar")
        tea.respond(listOf("Non voglio il caffè, vorrei un tè"))
        assertEquals("un tè", tea.slots["drink"])
    }

    @Test
    fun theNewerPartnersHearWhatIsMeant() {
        fun reply(id: String, state: String, said: String) = scene(id).goTo(state).respond(listOf(said)).lines.first()
        assertEquals("Allora tutto l'amore è per Lei!", reply("a1-famiglia", "who", "No, non ho fratelli"))
        assertEquals("Non fa niente, un'altra volta.", reply("a1-famiglia", "coffee", "Mi dispiace, oggi non posso"))
        assertEquals("Allora dopo mezz'ora andiamo a prendere un gelato!", scene("a2-telefono").goTo("idea").run {
            respond(listOf("Andiamo al concerto"))
            respond(listOf("No, non mi piace"))
        }.lines.first())
        assertEquals("Grazie della sincerità, cerco un altro posto.", reply("b1-vacanza", "advice", "No, non te lo consiglio"))
        assertEquals("Che fortuna! Allora il prossimo viaggio lo faccio con te.", reply("b1-vacanza", "problem", "No, è andato tutto bene, nessun problema"))
        assertEquals("Perfetto, allora facciamo qualcosa insieme!", reply("a2-telefono", "greet", "Non ho programmi"))
        assertEquals("Lo temo anch'io.", reply("b2-trasloco", "brother", "Non credo che venga"))
        assertEquals("Nessun rimpianto. Complimenti.", reply("b2-sogni", "past", "Non cambierei niente"))
        assertEquals("Condizioni chiare, le metto a verbale.", reply("c1-condominio", "terms", "Sono d'accordo, purché i tempi siano certi"))
    }

    @Test
    fun nonsenseDoesNotReachTheGoal() {
        for ((name, s) in scenarios()) {
            val e = ConversationEngine(s, Random(12))
            e.open()
            var turns = 0
            while (!e.ended && turns++ < 80) e.respond(listOf("banana"))
            assertFalse(name, e.debrief().goalReached)
        }
    }

    private fun bare(text: String) = text.lowercase().replace(Regex("[^\\p{L}\\d' ]+"), " ").replace(Regex(" +"), " ").trim()

    /** How many scenes reach their goal when every turn gets the answer of [say]. */
    private fun goals(say: (scene: String, state: ConvState, turn: Int) -> String?): List<String> = scenarios().map { it.second }.filter { s ->
        listOf(false, true).any { stripped ->
            val e = ConversationEngine(s, Random(5))
            e.open()
            var turns = 0
            while (!e.ended && turns < 80) {
                val text = say(s.id, e.current, turns++) ?: e.fill(e.current.model ?: "Sì, grazie")
                e.respond(listOf(if (stripped) bare(text) else text))
            }
            e.debrief().goalReached
        }
    }.map { it.id }

    @Test
    fun italianThatAnswersNothingReachesNoGoal() {
        assertEquals(emptyList<String>(), goals { _, _, _ -> "Il mio gatto è sul tavolo" })
        assertEquals(emptyList<String>(), goals { _, _, _ -> "No, non voglio" })
        assertEquals(emptyList<String>(), goals { _, _, _ -> "Come si chiama il tuo cane?" })
        val rambling = listOf(
            "Ho comprato le scarpe nuove", "Mi piace la pizza", "Fa molto freddo", "Ho sete", "Il treno è in ritardo",
            "Mio figlio gioca a calcio", "Oggi è martedì", "Ho una bicicletta", "Il mio gatto è sul tavolo",
        )
        assertTrue(goals { _, _, turn -> rambling[turn % rambling.size] }.size <= 2)
    }

    @Test
    fun goodAnswersInAnybodysWordsReachTheGoal() {
        val replies = File("src/test/resources/conversation/replies.txt").readLines().filter { ": " in it }
            .associate { it.substringBefore(": ") to it.substringAfter(": ").split(" | ") }
        val all = scenarios().map { it.second.id }
        assertEquals(all, goals { _, _, _ -> null })
        for (kind in 0..2) assertEquals("kind $kind", all, goals { scene, state, _ -> replies["$scene/${state.id}"]?.get(kind) })
    }

    @Test
    fun aRefusalIsNotTakenForAYes() {
        fun end(scene: String, state: String, said: String): Response {
            val s = scenarios().first { it.second.id == scene }.second
            return ConversationEngine(s.copy(start = state), Random(1)).also { it.open() }.respond(listOf(said))
        }
        assertTrue(end("b1-affitto", "name", "Ci ho ripensato, non mi interessa più").lines.last().startsWith("Capisco, nessun problema"))
        assertTrue(end("b1-affitto", "visit", "giovedì non ce la faccio").lines.none { "Perfetto" in it })
        assertTrue(end("b2-vicino", "react", "Non importa, lasci stare").ended)
        assertTrue(end("b1-assistenza", "phone", "Non voglio un tecnico").ended)
        assertFalse(end("a1-presentarsi", "job", "Lavoro in un ospedale come infermiera").lines.any { "dispiace" in it })
        // A sentence of the learner's own, not a question about the word "torna".
        assertFalse(end("c1-cena", "end", "Significa che lei torna").kind == Response.Kind.MEANING)
        assertEquals(Response.Kind.MATCHED, end("b1-vocale", "otherday", "ci sta, dai").kind)
        assertEquals(Response.Kind.ANSWERED, end("b2-sogni", "place", "e tu cosa faresti").kind)
    }

    @Test
    fun anOpenQuestionTakesAnyRealAnswerAndAsksForMoreAfterAShortOne() {
        val e = scene("c1-intervista")
        assertEquals(Response.Kind.MATCHED, e.respond(listOf("Io adoro i turisti, portano allegria")).kind)
        assertEquals(Response.Kind.MATCHED, e.respond(listOf("A Barcellona la gente protesta ogni estate")).kind)
        val short = scene("c1-intervista").respond(listOf("Risorsa"))
        assertEquals(Response.Kind.FOLLOW_UP, short.kind)
    }

    @Test
    fun askingAboutTheLanguageOrForAMomentIsNotAMiss() {
        val e = scene("a2-ristorante")
        val how = e.respond(listOf("Come si dice receipt in italiano?"))
        assertEquals(Response.Kind.HOW_TO_SAY, how.kind)
        assertEquals("receipt", how.asked)
        assertEquals("scontrino", e.respond(listOf("Che cosa significa scontrino?")).asked)
        assertEquals(Response.Kind.WAIT, e.respond(listOf("Un momento, per favore")).kind)
        val stuck = e.respond(listOf("Non lo so"))
        assertEquals(Response.Kind.WAIT, stuck.kind)
        assertNotNull(stuck.model)
        assertEquals(0, e.debrief().missed)
        assertEquals("greet", e.current.id)
    }

    /** Good answers in words the scenes did not expect at first ("scene/state > next state: answer"). */
    @Test
    fun goodAnswersInOtherWordsAreUnderstood() {
        val scenes = scenarios().associate { it.second.id to it.second }
        val wrong = File("src/test/resources/conversation/other-words.txt").readLines().filter { ": " in it }.mapNotNull { line ->
            val (place, said) = line.split(": ", limit = 2)
            val (scene, state, next) = place.split("/", " > ")
            val e = ConversationEngine(scenes.getValue(scene).copy(start = state), Random(11)).also { it.open() }
            val r = e.respond(listOf(said))
            "$line => ${r.kind}, ${e.current.id}: ${r.lines}"
                .takeIf { r.kind == Response.Kind.REPAIR || "Questo non lo so." in r.lines || e.current.id != next }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    /** Natural replies that once got a wrong reaction, or none. */
    @Test
    fun ordinaryRepliesAreUnderstood() {
        fun check(scene: String, state: String, said: String, next: String, reaction: String? = null) {
            val e = ConversationEngine(scenarios().first { it.second.id == scene }.second.copy(start = state), Random(11)).also { it.open() }
            val r = e.respond(listOf(said))
            assertEquals("$scene/$state: $said", next, e.current.id)
            if (reaction != null) assertEquals("$scene/$state: $said", reaction, r.lines.first())
        }
        // Bad news is never praised.
        check("a1-famiglia", "who", "Mia madre è morta l'anno scorso", "like", "Oh, mi dispiace tanto.")
        check("a1-presentarsi", "job", "Sono disoccupato", "nice", "In bocca al lupo, allora!")
        check("b1-vacanza", "solve", "Male, abbiamo pagato un altro biglietto", "best", "Che peccato, mi dispiace.")
        // What is turned down is not what was chosen, wherever the "non" stands.
        check("a2-telefono", "idea", "Il cinema non mi piace, preferisco il concerto", "music")
        check("a2-telefono", "day", "Venerdì non posso, facciamo sabato", "where", "Sabato va benissimo.")
        check("a2-telefono", "film", "Odio le commedie", "day", "Capisco.")
        // The fuller match wins over a word that happens to fill a slot.
        check("a1-famiglia", "who", "Sono figlio unico", "where", "Allora tutto l'amore è per Lei!")
        // "Aspetto" is not "aspetta".
        check("a1-bar", "greet", "Niente, grazie, aspetto un'amica", "what", "Va bene, con calma.")
        // Names and towns no list can hold.
        check("b1-albergo", "name", "Mario Verdi", "confirm")
        check("b1-affitto", "name", "Anna Rossi, tre tre tre quattro cinque sei", "bye")
        check("a2-stazione", "where", "Per Orvieto", "when")
        // Other wishes than the obvious ones.
        check("a2-indicazioni", "ask", "Cerco il museo", "directions", "È proprio vicino alla stazione.")
        check("a1-farmacia", "greet", "Mi fa male la schiena", "since")
        check("a2-negozio", "try", "Non mi piace", "think")
        check("a2-negozio", "try", "Mi sta benissimo", "price")
        check("a2-ristorante", "ask", "È freddo", "bill", "Mi scusi tanto, glielo cambio subito.")
        check("b1-albergo", "greet", "Vorrei cancellare la mia prenotazione", "bye")
        check("b1-affitto", "visit", "Alle sei non posso, alle sette?", "name", "Alle sette, va bene.")
        // An answer and a question in one breath: both count.
        check("a1-presentarsi", "where", "Di Londra, e tu?", "job", "Io sono di Bologna e faccio il cuoco.")
        check("a1-corso", "hello", "Bene, e tu?", "why")
        check("a1-taxi", "where", "Di Berlino, e Lei?", "stay")
        // "Non saprei" can open an answer, and "quando" is not "quanto".
        check("b2-sogni", "greet", "Non saprei, forse girerei il mondo", "place")
        check("b1-affitto", "free", "Da quando è libero?", "free", "È libero dal primo del mese.")
        check("b2-reclamo", "receipt", "No, l'ho buttato", "want", "Non è un problema, cerchiamo il suo ordine nel sistema.")
    }

    @Test
    fun afterAnAnswerThePartnerDoesNotRepeatAWholeSpeech() {
        val r = scene("b1-affitto").goTo("free").respond(listOf("C'è il balcone?"))
        assertEquals(Response.Kind.ANSWERED, r.kind)
        assertEquals("Sì, c'è un piccolo balcone sul cortile.", r.lines.first())
        assertTrue(r.lines.last(), r.lines.last().length < 60 && r.lines.last().endsWith("?"))
    }

    @Test
    fun theLearnersOwnQuestionsAreAnswered() {
        val menu = scene("a2-ristorante").goTo("table").respond(listOf("Avete qualcosa senza carne?"))
        assertEquals(Response.Kind.ANSWERED, menu.kind)
        assertTrue(menu.lines.first(), "senza carne" in menu.lines.first())
        assertEquals("the question comes back", 2, menu.lines.size)
        val price = scene("a1-bar").respond(listOf("Quanto costa un caffè?"))
        assertEquals(Response.Kind.ANSWERED, price.kind)
        // Invited questions move the interview on.
        val job = scene("b1-colloquio").goTo("question")
        val answer = job.respond(listOf("Quando posso iniziare?"))
        assertEquals(Response.Kind.MATCHED, answer.kind)
        assertTrue(answer.lines.first(), "mese" in answer.lines.first())
        assertEquals("close", job.current.id)
        // At the till the price is what the scene expects.
        val pay = scene("a1-bar").goTo("pay").respond(listOf("Quant'è? Quanto costa?"))
        assertEquals(Response.Kind.MATCHED, pay.kind)
    }

    @Test
    fun anAnswerInEnglishGetsHelpAtOnce() {
        val r = scene("a1-bar").respond(listOf("I would like to have the coffee please"))
        // "coffee" is no Italian word, so the partner asks for Italian and shows how.
        assertEquals(Response.Kind.REPAIR, r.kind)
        assertNotNull(r.model)
    }

    @Test
    fun aLineThatCannotBeSpokenIsLeftOut() {
        val s = scenarios().first { it.second.id == "c1-intervista" }.second
        val e = ConversationEngine(s, Random(13), canSay = { false })
        e.open()
        val r = e.respond(listOf("Risorsa"))
        assertEquals(Response.Kind.MATCHED, r.kind)
        assertEquals(1, r.lines.size)
    }

    @Test
    fun theSharedLinesAreShortAndComplete() {
        val lines = PartnerLines.parse(File("src/main/assets/partner/lines.json").readText())
        assertTrue(lines.all.all { it.isNotBlank() && it.length < 45 })
        assertEquals(lines.all.toSet(), lines.all.toSet() + PartnerLines().run { neutral + followUp.take(1) })
        // Nobody is addressed as tu or Lei, so one set fits every scene.
        assertTrue(lines.all.none { Regex("(?i)\\b(scusi|scusa|dimmi|mi dica|preoccuparti|preoccupi)\\b").containsMatchIn(it) })
    }

    @Test
    fun skippingIsStuckAtOnce() {
        val e = ConversationEngine(bar(), Random(6))
        e.open()
        val r = e.respond(emptyList(), skipped = true)
        assertEquals(Response.Kind.MOVED_ON, r.kind)
    }

    @Test
    fun theRecognisersLaterGuessesAreUsed() {
        val e = ConversationEngine(bar(), Random(7))
        e.open()
        val r = e.respond(listOf("bla bla", "un caffè"))
        assertEquals(Response.Kind.MATCHED, r.kind)
        assertEquals("un caffè", e.slots["drink"])
    }

    @Test
    fun correctionsAreCollectedOncePerKind() {
        val e = ConversationEngine(bar(), Random(8))
        e.open()
        e.respond(listOf("io sono 25 anni e vorrei un caffè"))
        val d = e.debrief()
        assertEquals(listOf("age-essere"), d.corrections.map { it.id })
        assertFalse(d.corrections.isEmpty())
    }

    @Test
    fun slotsAreFilledWithADefaultWhenUnknown() {
        val e = ConversationEngine(bar(), Random(9))
        assertEquals("Un caffè, grazie", e.fill("{drink|un caffè}, grazie"))
        assertEquals("Ciao", e.fill("ciao {drink|}"))
    }

    @Test
    fun aQuestionAboutTheQuestionIsNotTakenForAnAnswer() {
        val interview = scenarios().first { it.second.id == "b1-colloquio" }.second
        val e = ConversationEngine(interview, Random(3))
        e.open()
        val again = e.respond(listOf("Che cosa vuole sapere?"))
        assertEquals(Response.Kind.REPEAT, again.kind)
        assertEquals(listOf("Mi dica qualcosa su di lei."), again.lines)
        val asked = e.respond(listOf("Quando mi chiamate?"))
        assertEquals(Response.Kind.ANSWERED, asked.kind)
        assertEquals("greet", e.current.id)
    }

    @Test
    fun theNeighbourKeepsTheHourHeWasAskedFor() {
        val e = ConversationEngine(scenarios().first { it.second.id == "b2-vicino" }.second, Random(4))
        e.open()
        while (e.current.id != "admit") e.respond(listOf(e.current.model!!))
        val r = e.respond(listOf("Può abbassare la musica dopo le dieci?"))
        assertTrue(r.lines.last().startsWith("Alle dieci"))
    }

    @Test
    fun theDayChosenCountsNotTheDayTurnedDown() {
        for (said in listOf("Sabato lavoro, meglio domenica a pranzo", "Sabato no, facciamo domenica")) {
            val e = ConversationEngine(scenarios().first { it.second.id == "b1-organizzare" }.second, Random(5))
            e.open()
            assertEquals(said, "Domenica, d'accordo.", e.respond(listOf(said)).lines.first())
            assertEquals(said, "domenica", e.slots["day"])
        }
    }

    @Test
    fun whatIsTooDearIsNotChosen() {
        val e = ConversationEngine(scenarios().first { it.second.id == "a2-telefono" }.second, Random(6))
        e.open()
        while (e.current.id != "idea") e.respond(listOf(e.current.model!!))
        assertEquals("Allora il concerto: è gratis!", e.respond(listOf("Il cinema è troppo caro")).lines.first())
        assertEquals("music", e.current.id)
    }

    @Test
    fun aDrinkAndACroissantAreOrderedInOneSentence() {
        val e = ConversationEngine(bar(), Random(7))
        e.open()
        e.respond(listOf("Vorrei un cappuccino e un cornetto, per favore"))
        assertEquals("pay", e.current.id)
        assertEquals("un cappuccino", e.slots["drink"])
    }

    /** The phone's own recogniser writes no commas and no question marks. */
    @Test
    fun withoutPunctuationTheSameThingsAreUnderstood() {
        fun at(scene: String, state: String): ConversationEngine {
            val e = ConversationEngine(scenarios().first { it.second.id == scene }.second, Random(8))
            e.open()
            while (e.current.id != state) e.respond(listOf(e.current.model!!))
            return e
        }
        assertEquals("Domenica va benissimo.", at("a2-telefono", "day").respond(listOf("sabato non posso facciamo domenica")).lines.first())
        for ((scene, state, said) in listOf(
            Triple("a1-gelateria", "flavour", "che gusti avete"),
            Triple("a2-negozio", "colour", "non c'è in rosso"),
            Triple("a2-stazione", "train", "qual è il più veloce"),
            Triple("b1-albergo", "confirm", "devo pagare subito"),
        )) {
            assertEquals(said, Response.Kind.ANSWERED, at(scene, state).respond(listOf(said)).kind)
        }
        assertFalse(Heard.of("che bel bambino").isQuestion)
        assertTrue("casa" in Heard.of("non ho tempo libero ho una casa grande").affirmed)
        assertFalse("casa" in Heard.of("non credo che mi serva una casa").affirmed)
    }

    @Test
    fun aSlowConnectionIsNotARequestToSpeakSlowly() {
        fun kind(scene: String, state: String, said: String): Response.Kind =
            scene(scene).goTo(state).respond(listOf(said)).kind
        assertEquals(Response.Kind.MATCHED, kind("b1-assistenza", "greet", "La connessione è molto lenta la sera"))
        assertEquals(Response.Kind.MATCHED, kind("c1-cena", "end", "Non ho capito se torna o no, il regista lascia decidere noi"))
        assertEquals(Response.Kind.REPEAT, kind("b1-assistenza", "greet", "Scusi, non ho capito"))
        assertEquals(Response.Kind.REPEAT, kind("b1-assistenza", "greet", "Può parlare più lentamente, per favore?"))
        assertEquals(Response.Kind.REPEAT, kind("b1-assistenza", "greet", "Me lo può ripetere?"))
    }

    @Test
    fun yesOrNoIsNoAnswerToWhatOrWhen() {
        for ((scene, state) in listOf("a1-albergo" to "name", "a1-presentarsi" to "hello", "a1-taxi" to "greet", "b1-albergo" to "name")) {
            for (said in listOf("Sì.", "No.", "No, grazie", "Certo", "Forse")) {
                assertEquals("$scene $said", Response.Kind.REPAIR, scene(scene).goTo(state).respond(listOf(said)).kind)
            }
        }
        // Where the scene listens for a yes or a no, it still is one.
        assertEquals(Response.Kind.MATCHED, scene("a1-taxi").goTo("eat").respond(listOf("Sì.")).kind)
        assertEquals(Response.Kind.MATCHED, scene("b1-assistenza").goTo("phone").respond(listOf("No.")).kind)
    }

    /** Questions that a yes or no answers. Either word alone must be enough. */
    @Test
    fun aBareYesAnswersAYesOrNoQuestion() {
        val yesNo = Regex("(?:^|[.!?…] )(?:Allora, |E |Ma )?(?:Le va|Ti va bene|Va bene|Va meglio|Le piace|Ti piace|Ha |Hai |Avete |Vuole |Vuoi |Posso |Tutto bene|Siamo d'accordo|Allora siamo d'accordo|Capito|C'è )[^.!?]*\\?$")
        // These name two things, or ask which one.
        val choice = Regex(" o |quale|quali|quando|quant|come |dove|chi |cosa|che ", RegexOption.IGNORE_CASE)
        val refused = scenarios().map { it.second }.flatMap { s ->
            s.states.filter { st -> !st.end && !st.open && !st.anything && st.say.all { yesNo.containsMatchIn(it) && !choice.containsMatchIn(it.substringAfterLast(". ")) } }
                // The scene opened at that very moment, since not every one lies on the shortest way.
                .filter { st -> ConversationEngine(s.copy(start = st.id), Random(3)).also { it.open() }.respond(listOf("Sì")).kind == Response.Kind.REPAIR }
                .map { "${s.id}/${it.id}: ${it.say}" }
        }
        assertEquals(emptyList<String>(), refused)
    }

    @Test
    fun aYesToAnyMoreQuestionsWaitsForTheQuestion() {
        for ((id, state) in listOf("b1-albergo" to "confirm", "b1-colloquio" to "question", "b2-reclamo" to "end_ok", "b2-vicino" to "intro")) {
            val e = scene(id).goTo(state)
            assertEquals(id, "Mi dica pure.", e.respond(listOf("Sì.")).lines.last())
            assertFalse(id, e.ended)
        }
    }

    @Test
    fun aDayWithWorkOnItIsNotTheDayChosen() {
        fun day(scene: String, state: String, said: String) = scene(scene).goTo(state).also { it.respond(listOf(said)) }.slots["day"]
        for ((scene, state) in listOf("b1-organizzare" to "greet", "a2-telefono" to "day")) {
            for (said in listOf("Venerdì lavoro, sabato va bene", "venerdì lavoro sabato va bene", "Venerdì no, sabato sì", "venerdì no sabato sì", "Venerdì ho un impegno, facciamo sabato", "sabato va bene venerdì lavoro", "meglio sabato venerdì lavoro", "venerdì ho da fare sabato va bene")) {
                assertEquals("$scene: $said", "sabato", day(scene, state, said))
            }
            assertEquals("venerdì", day(scene, state, "Venerdì dopo il lavoro"))
            assertEquals("sabato", day(scene, state, "Sabato possiamo fare una cena"))
            assertEquals("domenica", day(scene, state, "Domenica! E tu, come stai?"))
            assertEquals("venerdì", day(scene, state, "Venerdì non lavoro, va bene"))
        }
    }

    @Test
    fun numbersWrittenAsDigitsAreHeardAsWords() {
        fun next(scene: String, state: String, said: String) = scene(scene).goTo(state).also { it.respond(listOf(said)) }.current.id
        assertEquals("name", next("b1-affitto", "visit", "Alle 7"))
        assertEquals("gift", next("b1-vocale", "time", "Alle 10:30"))
        assertEquals("gift", next("b1-vocale", "time", "alle 11.00"))
        assertEquals("flavour", next("a1-gelateria", "size", "2 gusti"))
        assertEquals("colour", next("a2-negozio", "size", "la 46"))
    }

    @Test
    fun comeStaiGetsAnAnswer() {
        val e = scene("a1-gelateria")
        val r = e.respond(listOf("Ciao, come stai?"))
        assertTrue(r.lines.toString(), r.lines.first() in PartnerLines().wellThanks)
        assertEquals(Response.Kind.ANSWERED, r.kind)
        assertTrue(scene("a1-gelateria").respond(listOf("Un cono, grazie. E tu, come stai?")).lines.first() in PartnerLines().wellThanks)
        assertFalse(scene("a1-gelateria").respond(listOf("Come va il lavoro?")).lines.first() in PartnerLines().wellThanks)
    }

    @Test
    fun aShortFactIsAWholeAnswer() {
        for ((scene, state, said) in listOf(
            Triple("a1-presentarsi", "where", "Bristol"), Triple("a1-presentarsi", "job", "cuoco"), Triple("a2-telefono", "where", "Al parco"),
            Triple("b1-organizzare", "who", "Gli amici"), Triple("a1-famiglia", "where", "A Bari"), Triple("b1-vocale", "greet", "Sì"),
        )) assertEquals("$scene/$state: $said", Response.Kind.MATCHED, scene(scene).goTo(state).respond(listOf(said)).kind)
    }

    @Test
    fun yesAtTheMarketIsAskedWhatElse() {
        val market = scene("a2-mercato").goTo("more")
        market.respond(listOf("Sì, grazie"))
        assertEquals("which", market.current.id)
        val named = scene("a2-mercato").goTo("more")
        named.respond(listOf("Sì, anche un'insalata"))
        assertEquals("extra", named.current.id)
    }

    @Test
    fun everydayWordsAreNotHeardAsTheirNeighbours() {
        for ((heard, wanted) in listOf("certo" to "corto", "certo" to "cerco", "sento" to "cento", "tanto" to "canto", "perché" to "purché")) {
            assertFalse("$heard is not $wanted", IntentMatch.score(IntentMatch.tokens(heard), wanted) > 0)
        }
        // Endings and real slips still count.
        for ((heard, wanted) in listOf("certa" to "certo", "tutti" to "tutto", "capucino" to "cappucino", "prenotato" to "prenotazione")) {
            assertTrue("$heard is $wanted", IntentMatch.wordMatches(heard, wanted))
        }
        // "Quanto li tagliamo? Molto o poco?" "Certo.": asked again, not cut short.
        assertEquals(Response.Kind.REPAIR, scene("a2-parrucchiere").goTo("length").respond(listOf("Certo")).kind)
    }

    @Test
    fun anotherTimeAndTheFirstFloorAreAnswers() {
        fun at(scene: String, state: String, said: String): String =
            scene(scene).goTo(state).also { it.respond(listOf(said)) }.current.id
        assertEquals("tomorrow", at("a1-corso", "coffee", "Un'altra volta"))
        assertEquals("breakfast", at("a1-albergo", "room", "Al primo piano, per favore"))
        for (said in listOf("Piano", "Piano, per favore", "Può parlare piano?", "Più piano", "Lentamente, per favore")) {
            assertEquals(said, Response.Kind.REPEAT, scene("a1-albergo").goTo("room").respond(listOf(said)).kind)
        }
        assertEquals(Response.Kind.REPEAT, scene("a1-bar").goTo("food").respond(listOf("Un'altra volta, per favore")).kind)
    }
}
