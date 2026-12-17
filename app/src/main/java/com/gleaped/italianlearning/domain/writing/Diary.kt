package com.gleaped.italianlearning.domain.writing

/** A diary question: Italian, English, and the structure it invites. */
data class DiaryPrompt(val level: String, val italian: String, val english: String, val focus: String)

/**
 * "Diario": a few sentences a day about the learner's own life. Writing about oneself is the
 * most personally relevant output there is, and a question that invites one structure (a past
 * tense, a conditional, a subjunctive after an opinion) makes it practice as well as expression.
 * Entries are kept with the other texts in "I miei testi".
 */
object Diary {
    const val ID_PREFIX = "diario:"
    const val TARGET_SENTENCES = 3
    val LEVELS = listOf("A2", "B1", "B2", "C1")

    val PROMPTS: List<DiaryPrompt> = listOf(
        DiaryPrompt("A2", "Che cosa hai fatto ieri sera?", "What did you do last night?", "passato prossimo"),
        DiaryPrompt("A2", "Che cosa hai mangiato oggi?", "What have you eaten today?", "passato prossimo"),
        DiaryPrompt("A2", "Com'è il tempo oggi dove sei?", "What's the weather like where you are?", "che tempo fa, presente"),
        DiaryPrompt("A2", "Che cosa fai di solito il sabato?", "What do you usually do on Saturdays?", "presente, di solito, a volte"),
        DiaryPrompt("A2", "Descrivi una persona della tua famiglia.", "Describe someone in your family.", "aggettivi, essere e avere"),
        DiaryPrompt("A2", "Che cosa farai questo fine settimana?", "What will you do this weekend?", "futuro semplice"),
        DiaryPrompt("A2", "Descrivi la tua casa o la tua stanza.", "Describe your home or your room.", "c'è, ci sono, preposizioni di luogo"),
        DiaryPrompt("A2", "Che cosa ti piace fare quando sei libero?", "What do you like doing in your free time?", "mi piace, mi piacciono"),
        DiaryPrompt("A2", "A che ora ti sei svegliato oggi? Che cosa hai fatto dopo?", "When did you wake up today? What did you do next?", "verbi riflessivi al passato"),
        DiaryPrompt("A2", "Qual è il tuo piatto preferito e perché?", "What's your favourite dish, and why?", "perché, aggettivi"),
        DiaryPrompt("A2", "Dove sei andato in vacanza l'ultima volta?", "Where did you last go on holiday?", "passato prossimo con essere"),
        DiaryPrompt("A2", "Che cosa hai comprato di recente?", "What have you bought recently?", "pronomi diretti: l'ho comprato"),

        DiaryPrompt("B1", "Com'era la tua vita dieci anni fa?", "What was your life like ten years ago?", "imperfetto"),
        DiaryPrompt("B1", "Racconta una cosa divertente che ti è successa.", "Tell a funny thing that happened to you.", "passato prossimo e imperfetto insieme"),
        DiaryPrompt("B1", "Che cosa faresti con un giorno libero in più ogni settimana?", "What would you do with one extra free day a week?", "condizionale presente"),
        DiaryPrompt("B1", "Che cosa avevi già fatto oggi prima delle dieci?", "What had you already done today before ten?", "trapassato prossimo"),
        DiaryPrompt("B1", "Dai un consiglio a un amico che vuole imparare l'italiano.", "Give advice to a friend who wants to learn Italian.", "imperativo, dovresti"),
        DiaryPrompt("B1", "Descrivi un luogo dove ti senti bene.", "Describe a place where you feel good.", "pronomi relativi: che, dove, in cui"),
        DiaryPrompt("B1", "Quali sono i tuoi progetti per il prossimo anno?", "What are your plans for next year?", "futuro, avere intenzione di"),
        DiaryPrompt("B1", "Che cosa ti ha fatto arrabbiare ultimamente?", "What's made you angry lately?", "pronomi indiretti, passato prossimo"),
        DiaryPrompt("B1", "Racconta un film o un libro che ti è piaciuto.", "Tell about a film or book you liked.", "mi è piaciuto, trama al presente"),
        DiaryPrompt("B1", "Come sarebbe la tua giornata ideale?", "What would your ideal day be like?", "condizionale"),
        DiaryPrompt("B1", "Ci sono abitudini che vorresti cambiare?", "Are there habits you'd like to change?", "ci, vorrei + infinito"),
        DiaryPrompt("B1", "Che cosa ti ricordi del tuo primo giorno di lavoro o di scuola?", "What do you remember of your first day at work or school?", "ricordarsi di, imperfetto"),

        DiaryPrompt("B2", "Pensi che la tecnologia ci renda più felici?", "Do you think technology makes us happier?", "congiuntivo dopo penso che"),
        DiaryPrompt("B2", "Che cosa avresti fatto diversamente quest'anno?", "What would you have done differently this year?", "condizionale passato"),
        DiaryPrompt("B2", "Se potessi vivere in un'altra città, quale sceglieresti?", "If you could live in another city, which would you choose?", "periodo ipotetico del secondo tipo"),
        DiaryPrompt("B2", "Descrivi una decisione difficile che hai preso.", "Describe a hard decision you made.", "connettivi: sebbene, nonostante, perciò"),
        DiaryPrompt("B2", "Che cosa speri che succeda nei prossimi mesi?", "What do you hope will happen in the coming months?", "congiuntivo dopo spero che"),
        DiaryPrompt("B2", "È meglio vivere in città o in campagna? Argomenta.", "Is it better to live in town or the country? Argue.", "da un lato, dall'altro, comparativi"),
        DiaryPrompt("B2", "Racconta una notizia che ti ha colpito.", "Tell a piece of news that struck you.", "passivo, si impersonale"),
        DiaryPrompt("B2", "Che consiglio daresti a te stesso di cinque anni fa?", "What advice would you give yourself five years ago?", "condizionale, imperativo con pronomi"),
        DiaryPrompt("B2", "Qual è una cosa che non sopporti? Perché?", "What's one thing you can't stand? Why?", "mi dà fastidio che + congiuntivo"),
        DiaryPrompt("B2", "Descrivi una tradizione del tuo paese a un italiano.", "Describe a tradition of your country to an Italian.", "si impersonale, relativi"),
        DiaryPrompt("B2", "Che cosa ti ha insegnato un errore che hai fatto?", "What has a mistake of yours taught you?", "pronomi combinati, gerundio"),
        DiaryPrompt("B2", "Bisogna che tutti imparino una lingua straniera?", "Should everyone learn a foreign language?", "bisogna che, è importante che + congiuntivo"),

        DiaryPrompt("C1", "Se avessi scelto un'altra carriera, come sarebbe oggi la tua vita?", "If you'd chosen another career, what would your life be like today?", "periodo ipotetico misto"),
        DiaryPrompt("C1", "Commenta una frase che ti ha fatto riflettere.", "Comment on a sentence that made you think.", "registro formale, nominalizzazioni"),
        DiaryPrompt("C1", "Qual è il ruolo del turismo nelle città d'arte?", "What is tourism's role in cities of art?", "argomentare: per quanto riguarda, ne consegue che"),
        DiaryPrompt("C1", "Descrivi un cambiamento che hai notato nella tua città.", "Describe a change you've noticed in your town.", "gerundio, participio presente e passato"),
        DiaryPrompt("C1", "Racconta un ricordo d'infanzia come se fosse un romanzo.", "Tell a childhood memory as if it were a novel.", "passato remoto, imperfetto narrativo"),
        DiaryPrompt("C1", "Che cosa pensi che rimarrà di quest'epoca tra cento anni?", "What do you think will remain of this era in a hundred years?", "congiuntivo futuro: penso che rimarrà/rimanga"),
        DiaryPrompt("C1", "Esiste un lavoro perfetto? Argomenta.", "Is there such a thing as a perfect job? Argue.", "concessive: per quanto, benché, pur + gerundio"),
        DiaryPrompt("C1", "Scrivi una breve lettera formale per lamentarti di un servizio.", "Write a short formal letter complaining about a service.", "registro formale: Le scrivo per, distinti saluti"),
        DiaryPrompt("C1", "Quale libro dovrebbero leggere tutti? Convincimi.", "Which book should everyone read? Convince me.", "condizionale, congiuntivo, connettivi"),
        DiaryPrompt("C1", "Riporta una conversazione di oggi con il discorso indiretto.", "Report a conversation from today in indirect speech.", "discorso indiretto, concordanza dei tempi"),
        DiaryPrompt("C1", "Che cosa significa per te sentirsi a casa?", "What does feeling at home mean to you?", "nominalizzazione, relativi con il quale"),
        DiaryPrompt("C1", "Quali compromessi accetteresti per vivere in Italia?", "What compromises would you accept to live in Italy?", "condizionale, purché + congiuntivo"),
    )

    fun idFor(epochDay: Long): String = "$ID_PREFIX$epochDay"

    fun isDiary(entry: SavedWriting): Boolean = entry.exerciseId?.startsWith(ID_PREFIX) == true

    fun dayOf(entry: SavedWriting): Long? = entry.exerciseId?.removePrefix(ID_PREFIX)?.toLongOrNull()?.takeIf { isDiary(entry) }

    /** The day's question at [level]; [shift] steps through others ("another question"). */
    fun promptFor(epochDay: Long, level: String, shift: Int = 0): DiaryPrompt {
        val pool = PROMPTS.filter { it.level == level }.ifEmpty { PROMPTS }
        val index = Math.floorMod(epochDay + shift, pool.size.toLong()).toInt()
        return pool[index]
    }

    /** Sentences in [text], counted loosely: runs ending in . ! ? or the end of the text. */
    fun sentenceCount(text: String): Int =
        text.split('.', '!', '?', '…').count { part -> part.count { it.isLetter() } >= 3 }

    /** Days in a row, ending today or yesterday, with a diary entry. */
    fun streak(entries: List<SavedWriting>, today: Long): Int {
        val days = entries.mapNotNull { dayOf(it) }.toSet()
        var day = if (today in days) today else today - 1
        var count = 0
        while (day in days) {
            count++
            day--
        }
        return count
    }
}
