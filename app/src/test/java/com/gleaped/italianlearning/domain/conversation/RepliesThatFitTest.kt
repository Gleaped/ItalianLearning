package com.gleaped.italianlearning.domain.conversation

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** Things real learners said to the scenes that once got an answer to something else, and where each should lead. */
class RepliesThatFitTest {
    private val json = Json { ignoreUnknownKeys = true }

    /** scene/state | what the learner says | the state it leads to. */
    private val said = """
        c1-trattativa/counter | Il tre per cento è un'offesa, non accetto | extras
        c1-trattativa/extras | no non mi basta | last
        c1-trattativa/last | no ci devo pensare | nodeal
        c1-condominio/vote | No, io resto contrario | byeno
        c1-condominio/vote | sì votiamo | bye
        c1-condominio/greet | non sono contrario | terms
        b1-albergo/name | Non voglio più prenotare, grazie | byeno
        b1-albergo/name | Mi chiamo Anna Rossi | confirm
        b1-albergo/discount | no, troppo caro, ci devo pensare | byeno
        b1-affitto/price | No, non mi interessa più, grazie | noDeal
        b1-affitto/rooms | È un po' caro, si può trattare? | discount
        b1-affitto/other | No, il sabato sono via | noDeal
        b2-sorpresa/task | io sabato non posso nemmeno venire | byeno
        b2-sorpresa/task | non posso cucinare, ma penso alla musica | bye
        b2-trasloco/thanks | sabato non ci sono, te l'ho detto! | byeno
        b1-vocale/greet | la macchina ce l'ho, ma domenica devo lavorare | otherday
        b1-vocale/greet | la mia macchina è rotta | train
        a2-telefono/greet | non posso questo weekend vado a londra | idea
        c1-favore/press | va bene mi hai convinto lo tengo | terms
        c1-favore/half | sabato no domenica sì | terms
        c1-favore/half | due giorni li posso anche fare, ma non di più | terms
        b1-assistenza/tech | Non voglio un tecnico, voglio cambiare operatore | cancel
        c1-intervista/concede | Ho fretta, arrivederci! | byeno
        b1-libreria/pay | No, ci devo pensare | byeno
        b1-libreria/long | Cinquecento pagine sono troppe, prendo l'altro | doubt
        b2-vicino/admit | Vorrei che smettesse del tutto | deal
        a2-indicazioni/directions | quindi a sinistra al semaforo | directions
        a2-indicazioni/directions | sì | confirm
        b1-medico/advice | sono incinta posso prendere la medicina | dose
        b1-medico/other | un po' di febbre | advice
        a2-negozio/price | è cara ma la prendo | pay
        a2-negozio/price | quanto costa | price
        a2-negozio/smaller | no è ancora stretta | think
        a2-veterinaria/what | solo un controllo | ate
        a2-stazione/when | Domani, ma dopo le tre del pomeriggio | trainpm
        b1-vacanza/greet | non ancora vado a settembre | homeproblem
        b1-vacanza/advice | a settembre fa freddo | byeno
        b1-smarrimento/block | non c'erano carte | form
        a1-corso/tomorrow | no domani lavoro ma sabato va bene | when
        c1-dibattito/greet | non posso darti torto | agree1
        a1-taxi/where | sono di qui | eat
        a1-taxi/stay | Riparto domani | eat
        a1-famiglia/who | no non ho figli | photo
        a1-famiglia/who | no ma ho due cugini | where
        a1-bar/greet | un cornetto per favore | drink
        a1-bar/drink | un macchiato | pay
        b2-reclamo/detail | Perde acqua e lo scontrino ce l'ho | want
        b2-reclamo/end_ok | vorrei parlare con un responsabile | end2
        a2-mercato/greet | avete le ciliegie | qty
        a2-mercato/extra | sì anche due limoni | extra
        a2-ristorante/drink | non bevo alcol acqua per favore | ask
        b2-opinione/objection | no non credo | whynot
        b2-sogni/dinner | einstein | you
        b1-assistenza/tech | quando può venire | tech
        b1-anagrafe/docs | il passaporto sì ma il codice fiscale no | missing
        b1-anagrafe/visit | non sono mai in casa di giorno | ask
        b1-idraulico/greet | non ho acqua calda | since
        b1-idraulico/when | non può venire oggi | urgent
        b1-idraulico/urgent | per ora niente ho messo un secchio | price
        b1-idraulico/price | no, troppo caro, chiamo un altro | byeno
        b1-pronto-soccorso/where | mi fa male il petto | red
        b1-pronto-soccorso/scale | non è molto forte forse tre | since
        b1-pronto-soccorso/allergy | non sono allergica a niente ma prendo una pastiglia per la pressione | alone
        b2-aperitivo/story | sì tante volte | walk
        b2-aperitivo/walk | mi piacerebbe ma domenica non posso | other
        b2-aperitivo/walk | non amo camminare | other
        b2-aperitivo/bring | non so cucinare | number
        b2-cellulare/greet | non è troppo presto | pro1
        b2-cellulare/greet | non sono contraria | pro1
        b2-cellulare/rules | non di notte | mirror
        c1-turisti/greet | non sono favorevole | con1
        c1-turisti/decide | niente biglietto ma più autobus | traveller
        b1-partita/next | no sabato non ci sono | byeno
        b1-partita/next | perché no, ci sto | bye
        b2-treno/arrive | non mangio dolci | byeno
        b2-treno/arrive | certo, dove la trovo | bye
    """.trimIndent().lines().map { line -> line.split(" | ").map { it.trim() } }

    @Test
    fun theSceneGoesWhereTheAnswerPoints() {
        val wrong = said.mapNotNull { (at, words, to) ->
            val (scene, state) = at.split("/")
            val s = json.decodeFromString<Scenario>(File("src/main/assets/conversations/$scene.json").readText())
            val e = ConversationEngine(s.copy(start = state), Random(1))
            e.open()
            val r = e.respond(listOf(words))
            if (e.current.id == to) null else "$at: \"$words\" went to ${e.current.id}, not $to: ${r.lines}"
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun aDiscountIsNotAReceiptAndTheMedicineIsNotTheMeals() {
        assertEquals(false, IntentMatch.wordMatches("sconto", "scontrino"))
        assertEquals(false, IntentMatch.wordMatches("pasti", "pastiglia"))
        assertEquals(true, IntentMatch.wordMatches("ok", "okay"))
    }
}
