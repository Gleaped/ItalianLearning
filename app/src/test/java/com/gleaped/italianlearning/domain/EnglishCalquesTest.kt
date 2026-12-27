package com.gleaped.italianlearning.domain

import com.gleaped.italianlearning.domain.writing.EnglishCalques
import org.junit.Assert.assertEquals
import org.junit.Test

class EnglishCalquesTest {
    private fun seen(text: String, spoken: Boolean = false) = EnglishCalques.find(text, spoken).map { text.substring(it.range) }

    /** Each line: what a learner writes, and the same said well. */
    private val pairs = """
        Non conosco dove abita. | Non so dove abita.
        Il mio telefono non lavora. | Il mio telefono non funziona.
        Salvo i soldi per il viaggio. | Risparmio per il viaggio.
        Ti chiamo indietro. | Ti richiamo.
        Prendo cura dei bambini. | Mi prendo cura dei bambini.
        Sono bene, grazie. | Sto bene, grazie.
        Parla inglese molto buono. | Parla molto bene l'inglese.
        Chi è il tuo colore preferito? | Qual è il tuo colore preferito?
        Quanto anni hai? | Quanti anni hai?
        Che ora sono? | Che ore sono?
        La persona chi parla è mio zio. | La persona che parla è mio zio.
        Il libro che ho parlato è bello. | Il libro di cui ho parlato è bello.
        Studio italiano per due anni. | Studio italiano da due anni.
        Rispondo la domanda. | Rispondo alla domanda.
        Ho chiesto lui di venire. | Gli ho chiesto di venire.
        Dico Marco la verità. | Dico a Marco la verità.
        Vado a lavorare per piedi. | Vado a lavorare a piedi.
        Vengo da Inghilterra. | Vengo dall'Inghilterra.
        Mi sono innamorato con lei. | Mi sono innamorato di lei.
        Sono finito il lavoro alle sei. | Ho finito il lavoro alle sei.
        Abbiamo arrivati tardi. | Siamo arrivati tardi.
        Si ha svegliato tardi. | Si è svegliato tardi.
        Maria è partito ieri. | Maria è partita ieri.
        Mio padre è stanca. | Mio padre è stanco.
        Loro sono andato via. | Loro sono andati via.
        Vorrei che tu verrai. | Vorrei che tu venissi.
        Ognuno hanno la sua opinione. | Ognuno ha la sua opinione.
        Non c'è nessuno problema. | Non c'è nessun problema.
        Tutta settimana ho lavorato. | Tutta la settimana ho lavorato.
        Io lavo le mie mani. | Mi lavo le mani.
        Voglio comprare lo. | Voglio comprarlo.
        Marco è più alto che Luca. | Marco è più alto di Luca.
        Preferisco il tè che il caffè. | Preferisco il tè al caffè.
        Quando ero giovane, sono andato al mare ogni estate. | Quando ero giovane, andavo al mare ogni estate.
        Secondo di me è una buona idea. | Secondo me è una buona idea.
        Gli italiani piace il calcio. | Agli italiani piace il calcio.
        Mia madre piace cucinare. | A mia madre piace cucinare.
        Ci vuole due ore per arrivare. | Ci vogliono due ore per arrivare.
        Il treno prende tre ore. | Il treno ci mette tre ore.
        Buon fortuna! | Buona fortuna!
        Come bello! | Che bello!
        Ho un sacco amici. | Ho un sacco di amici.
        Quanto costa questi? | Quanto costano questi?
        Fai parli inglese? | Parli inglese?
        Voglio lui venire. | Voglio che lui venga.
        Vado a cinema. | Vado al cinema.
        Vado in letto. | Vado a letto.
        Sono entrato la stanza. | Sono entrato nella stanza.
        Ho visto a Marco ieri. | Ho visto Marco ieri.
        Amo cucinando. | Amo cucinare.
        Senza di dire niente. | Senza dire niente.
        Se ero ricco, comprerei una casa. | Se fossi ricco, comprerei una casa.
        La casa è stata costruito nel 1900. | La casa è stata costruita nel 1900.
        Le ragazze sono stanchi. | Le ragazze sono stanche.
        Quell'ragazza è bella. | Quella ragazza è bella.
    """.trimIndent().lines().map { it.substringBefore(" | ") to it.substringAfter(" | ") }

    @Test
    fun seesWhatEnglishPutsIntoItalian() {
        assertEquals(emptyList<String>(), pairs.map { it.first }.filter { seen(it).isEmpty() })
    }

    @Test
    fun leavesTheSameSaidWellAlone() {
        assertEquals(emptyList<String>(), pairs.map { it.second }.filter { seen(it).isNotEmpty() })
    }

    @Test
    fun leavesLookAlikesAlone() {
        val right = listOf(
            "Lo conosco come le mie tasche.", "Il computer lavora tutta la notte.", "È sposato a Roma.", "Tom parla un tedesco molto buono.",
            "Parlo circa tre lingue.", "Sono interessato, però non ho tempo.", "Lei è andato a casa, signor Rossi?", "So che Marco ha ragione.",
            "La prossima settimana parto.", "Prima che arrivi Luca, mangiamo.", "Lavoro qui per due anni all'estero.", "È una ragazza tutta casa e chiesa.",
            "Ci vuole un'ora.", "Ho chiesto aiuto a Marco.", "Il premio è andato a Tom.", "È stato stupendo.", "Quanto costa il biglietto?", "Quando è bello, esco.",
        )
        assertEquals(emptyList<String>(), right.filter { seen(it).isNotEmpty() })
    }

    @Test
    fun showsOnlyThePhraseItself() {
        assertEquals(listOf("So Marco"), seen("So Marco da anni."))
        assertEquals(listOf("sono andato"), seen("Quando ero giovane sono andato al mare ogni estate."))
    }

    @Test
    fun spellingIsLeftToTheRecogniser() {
        assertEquals(listOf("Lunedì"), seen("Vado a Roma Lunedì."))
        assertEquals(emptyList<String>(), seen("Vado a Roma Lunedì.", spoken = true))
    }
}
