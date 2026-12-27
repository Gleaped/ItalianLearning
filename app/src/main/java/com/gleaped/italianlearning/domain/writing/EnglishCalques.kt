package com.gleaped.italianlearning.domain.writing

/**
 * Whole phrases that English speakers carry over word for word: "conosco dove abita", "salvo i soldi",
 * "il telefono non lavora". Each is a fixed pattern that good Italian does not contain; every one was tried
 * on half a million correct sentences. [GrammarScan] adds them to what it finds itself. Pure Kotlin.
 */
internal object EnglishCalques {

    class Calque(val pattern: Regex, val message: String, val topic: String? = null, /** A matter of spelling, which a recogniser decides by itself. */ val written: Boolean = false)

    /** One hit: where it stands in the text, and what to say about it. */
    class Hit(val range: IntRange, val calque: Calque)

    private const val OPEN = "(?<![\\p{L}'’])"
    private const val SHUT = "(?![\\p{L}])"
    /** Right after it the clause ends. */
    private const val END = "(?=\\s*(?:[.!?,;:]|$))"
    /** Only at the start of a sentence. */
    private const val START = "(?:^|[.!?…\\n«\"]\\s*)"

    private const val THE = "(?:il|lo|la|i|gli|le|l['’])"
    private const val HAVE = "(?:ho|hai|ha|abbiamo|avete|hanno)"
    private const val MONTHS = "(?:gennaio|febbraio|marzo|aprile|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre)"
    private const val PERIODS = "(?:anni|mesi|settimane)"
    private const val MANY = "(?:\\d+|due|tre|quattro|cinque|sei|sette|otto|nove|dieci|dodici|quindici|venti|trenta|molti|tanti|molte|tante|pochi|poche|alcuni|alcune)"
    private const val COUNTRY = "(?:Inghilterra|America|Italia|Francia|Spagna|Germania|Irlanda|Scozia|Australia|Olanda|Svizzera|Polonia|Russia|Cina|India|Grecia|Austria)"
    private const val MOVED = "(?:andat|arrivat|venut|tornat|partit|uscit|entrat|rimast|nat|stat|mort|cadut|cresciut|diventat)"
    private const val DESCRIBED = "(?:stanc|malat|content|brav|simpatic|alt|bass|ricc|sposat|divorziat|preoccupat|arrabbiat|italian|american|nervos|gelos|generos|cattiv|occupat)"
    private const val HER = "(?:[Mm]ia|[Tt]ua|[Ss]ua) (?:madre|sorella|moglie|nonna|figlia|zia|cugina|amica|collega|mamma|ragazza)|[Mm]amma|Maria|Anna|Giulia|Lucia|Chiara|Laura|Francesca|Elena|Paola|Silvia|Elisa|Marta|Carla|Claudia"
    private const val HIM = "(?:[Mm]io|[Tt]uo|[Ss]uo) (?:padre|fratello|marito|nonno|figlio|zio|cugino|amico|papà|ragazzo)|[Pp]apà|Marco|Paolo|Luca|Giovanni|Giuseppe|Antonio|Mario|Francesco|Carlo|Pietro|Stefano|Davide|Roberto"

    private const val NAMES = "(?-i:Maria|Anna|Giulia|Lucia|Sara|Chiara|Laura|Francesca|Elena|Paola|Silvia|Elisa|Marta|Carla|Claudia|Marco|Paolo|Luca|Giovanni|Giuseppe|Antonio|Mario|Francesco|Carlo|Pietro|Stefano|Davide|Roberto|Tom|Mary|John)"
    private const val CITY = "(?-i:Roma|Milano|Napoli|Torino|Firenze|Venezia|Bologna|Genova|Palermo|Parigi|Londra|Madrid|Berlino|Dublino|Boston|Verona|Siena|Pisa|Perugia)"
    private const val INFINITIVE = "\\p{L}+(?:are|ere|ire)"
    private const val TIME = "(?:minuti|ore|giorni|settimane|mesi|anni)"
    private const val GO = "(?:vado|vai|va|andiamo|andate|vanno|andare|andato|andata|andati|andate)"

    /** The phrase inside the first group is what is shown; without a group, all of it. */
    private fun rule(pattern: String, message: String, topic: String? = null, written: Boolean = false, exact: Boolean = false) =
        Calque(if (exact) Regex(pattern) else Regex(pattern, RegexOption.IGNORE_CASE), message, topic, written)

    private val ALL: List<Calque> by lazy {
        listOf(
            // Verbs that want another word in Italian.
            rule("${OPEN}conosc(?:o|i|e|iamo|ete|ono) (?:dove|come (?=\\p{L}+(?:are|ere|ire|rsi)$SHUT)|quanto (?=costa$SHUT))\\p{L}*|${OPEN}conosco che (?:è|sei|hai|ha)$SHUT", "To know a fact, or how to do something, is “sapere”: so dove abita, so nuotare. “Conoscere” is for people and places."),
            rule("(?:$START(?:io |non |io non )?)(so (?-i:\\p{Lu}\\p{Ll}+|mia \\p{Ll}+|sua \\p{Ll}+|tua \\p{Ll}+)) (?:da|bene|molto bene|personalmente)$SHUT", "To know a person or a place is “conoscere”: conosco Marco da anni."),
            rule("${OPEN}(?:telefono|telefonino|cellulare|computer|macchina|auto|televisione|tv|lavatrice|lavastoviglie|stampante|orologio|internet|wi-?fi|ascensore|frigorifero|frigo|riscaldamento|connessione|radio|app) (?:non|ancora non|non mi) lavora$SHUT", "A machine that works “funziona”: il telefono non funziona. “Lavorare” is for people."),
            rule("${OPEN}appli(?:co|chi|ca|care|cato|cata|cando) per (?:un|una|il|la|lo|questo|questa|dei|un['’])(?: \\p{L}+)?$SHUT", "To apply for something is “fare domanda”: ho fatto domanda per un lavoro, or mi sono candidato."),
            rule("${OPEN}salv(?:o|i|a|iamo|are|ato|ando) (?:i |dei |molti |tanti |un po['’] di |abbastanza |più )?soldi$SHUT", "Money is saved with “risparmiare”: risparmio per il viaggio."),
            rule("${OPEN}spen(?:do|di|de|diamo|dete|dono|dere|devo|deva) (?:molto |tanto |più |troppo |il mio |il tuo |del |un po['’] di )?tempo (?:con|insieme|a casa|in famiglia)$SHUT", "Time is passed, not spent: passo molto tempo con gli amici."),
            rule("${OPEN}assist(?:o|i|e|iamo|ere|ito) (?:un|una|il|la|le) (?:corso|lezione|lezioni|scuola|classe|università)$SHUT", "You attend a course with “frequentare” or “seguire”: frequento un corso d’italiano."),
            rule("${OPEN}pres[oa] (?:un|l['’]|il mio) ?esam[ei]$SHUT|${OPEN}prend(?:o|ere|iamo) (?:un|l['’]) ?esame$SHUT", "An exam is “dato” or “fatto” in Italian: ho dato un esame, do l’esame domani."),
            rule("${OPEN}supporto (?:la mia|il mio|una|la) squadra$SHUT", "You support a team with “tifare per”: tifo per la mia squadra."),
            rule("${OPEN}un(?:a |['’]| )argomento con (?:mi[oa]|tu[oa]|su[oa]|il mio|la mia|lui|lei|un|una)$SHUT", "An argument between people is “una discussione” or “un litigio”: ho litigato con mia moglie. “Argomento” is a topic."),
            rule("${OPEN}libreria [^.!?]{0,40}prestito$SHUT", "Books are borrowed from “la biblioteca”. “La libreria” sells them."),
            rule("${OPEN}(?:la )?spesa (?:per|di) (?:vestiti|scarpe|abiti)$SHUT", "“Fare la spesa” is for food. For clothes: fare shopping, comprare vestiti."),
            rule("${OPEN}(?:suon\\p{L}+ e )?gioc(?:o|hi|a|hiamo|are|ato|avo) (?:al|alla|il|la|con la)? ?(?:chitarra|violino|pianoforte|batteria|flauto|sassofono)$SHUT", "An instrument is played with “suonare”: suono la chitarra."),
            rule("${OPEN}gioc(?:o|hi|a|hiamo|are) al piano$END", "An instrument is played with “suonare”: suono il piano."),
            // Phrases.
            rule("${OPEN}chiam(?:o|i|a|are|ato|ata|erò|ami) indietro$SHUT", "To call back is “richiamare”: ti richiamo."),
            rule("${OPEN}(?:vengo|vieni|viene|venire|venuto|venuta|verrò) indietro (?:alle|a casa|domani|presto|stasera|tra|fra)$SHUT", "To come back is “tornare”: torno alle otto."),
            rule("${OPEN}guard(?:o|iamo|ando) (?:in )?avanti (?:a|al|alla|per)$SHUT", "To look forward to something is “non vedere l’ora di”: non vedo l’ora di vederti."),
            rule("(?<!mi )(?<!me ne )${OPEN}prendo cura d[ie]\\p{L}*$SHUT|(?<!ci )(?<!ce ne )${OPEN}prendiamo cura d[ie]\\p{L}*$SHUT", "To take care of somebody is reflexive: mi prendo cura dei bambini."),
            rule("${OPEN}prend(?:o|i|e|iamo|ere|ono) vantaggio d[aie]\\p{L}*$SHUT", "To take advantage of something is “approfittare di”: approfitto del tempo."),
            rule("${OPEN}prendi il tuo tempo$END", "“Take your time” is “fai con calma” or “prenditi tutto il tempo che vuoi”."),
            rule("${OPEN}mi sento come (?:un|una|la|\\p{L}+(?:are|ere|ire)) ?(?:pizza|gelato|birra|caffè|tè|bicchiere)?(?<=pizza|gelato|birra|caffè|tè|bicchiere|are|ere|ire)$SHUT", "To feel like something is “avere voglia di”: ho voglia di una pizza."),
            rule("(?<!mi )(?<!mi ci )${OPEN}(?:io sento male$END|(?:io )?sento (?:malat|stanc|trist|felic)[oaei]$SHUT)", "How you feel is reflexive: mi sento male, mi sento stanco."),
            rule("${START}((?:io )?sono bene)(?:$END| grazie)", "How you are is “stare”: sto bene."),
            rule("${OPEN}sto buon[oa](?:$END| grazie)", "“Good” as an answer is “bene”: sto bene, grazie."),
            rule("${OPEN}(?:sono|sei|siamo|siete) accordo$SHUT|${OPEN}(?:io|non) accordo con$SHUT", "To agree is “essere d’accordo”: sono d’accordo con te."),
            rule("${OPEN}d['’]accordo a (?:te|lui|lei|voi|loro|me)$SHUT", "You agree “con” someone: sono d’accordo con te.", "usi-preposizioni"),
            rule("(?<!che )${OPEN}ho sono$SHUT", "“Ho sono” puts two verbs together: sono stanco. If you are sleepy: ho sonno."),
            rule("${OPEN}parl\\p{L}+ (?:l['’])?(?:italiano|inglese|francese|spagnolo|tedesco)(?: molto| così| abbastanza)? buono$SHUT", "How you speak is an adverb, “bene”: parla bene l’italiano."),
            // Questions.
            rule("$START(chi è (?:il|la) (?:tu[oa] |su[oa] |vostr[oa] )?(?:colore|nome|cibo|piatto|film|libro|problema|indirizzo|lavoro|canzone|sport|stagione|materia)) ?", "Which of several things is “qual è”: qual è il tuo colore preferito? “Chi” asks about people."),
            rule("$START((?:che|cosa|che cosa|cos['’]|che cos['’]) ?è (?:il tuo|il suo|la tua|la sua|la|il) (?:nome|numero|indirizzo|colore|cibo|capitale|differenza)) ?", "Here “what” is “qual è”: qual è la capitale? Che cos’è asks for an explanation."),
            rule("$START(cosa tempo) fa", "The weather is asked with “che”: che tempo fa?"),
            rule("${OPEN}quanto (?:anni|soldi|giorni|mesi|fratelli|figli|amici|minuti|libri|gatti|cani)$SHUT", "“Quanto” agrees with what it counts: quanti anni, quanti soldi."),
            rule("${OPEN}quanto (?:persone|volte|ore|settimane|sorelle|lingue|lezioni|parole|stanze|case)$SHUT", "“Quanto” agrees with what it counts: quante persone, quante volte."),
            rule("$START(come (?:lung[oa]|spesso|vecchi[oa]|lontan[oa]|alt[oa]|grande|molto|molti|molte)) (?=[^.!?]*\\?)", "“How long, how old, how often” start with “quanto”: quanto dura? quanti anni hai? ogni quanto vai?"),
            rule("${OPEN}che ora sono$END|${OPEN}che ore è$END", "Either all plural or all singular: che ore sono? or che ora è?"),
            rule("${OPEN}sono (?:la |l['’])una$SHUT|${OPEN}la una$END", "One o’clock is singular: è l’una."),
            rule("$START(dove (?:sei|sei tu|è lui|è lei|siete|vieni) da) ?\\?", "The preposition comes first: di dove sei? da dove vieni?", "usi-preposizioni"),
            // Who that is, what that is.
            rule("${OPEN}(?:persona|persone|ragazz[oaie]|uomo|donna|uomini|donne|amic[oa]|signor[ea]|bambin[oaie]|student[ei]|professor[ei]|gente) chi (?:è|hanno|sono|parla|parlano|lavora|abita|vive|viene|va|fa|mi|ti|ci|si)$SHUT", "“Who” after a noun is “che”: la persona che parla. “Chi” stands without a noun.", "pronomi-relativi"),
            rule("${OPEN}(?:persona|persone|ragazz[oaie]|uomo|donna|amic[oa]|libr[oi]|film|casa|cosa) cui $HAVE (?:visto|vista|comprato|letto|conosciuto|incontrato|mangiato|trovato|fatto|scritto)$SHUT", "Without a preposition the relative is “che”: il ragazzo che ho visto.", "pronomi-relativi"),
            rule("${OPEN}(?:il|la|l['’]|un|una|un['’]|lo|i|le|gli|quel|quella) ?(?:libr[oi]|film|persona|persone|ragazz[oaie]|uomo|donna|problema|amic[oa]|collega|progetto|viaggio|ristorante|articolo|argomento|professore|signor[ea]) che (?:ti |vi |le |gli )?(?:ho|hai|abbiamo|avevo) parlato$SHUT", "“Parlare” needs its preposition: il libro di cui ho parlato, la persona con cui ho parlato.", "pronomi-relativi"),
            // Prepositions.
            rule("$START((?:io |ci |noi )?(?:studio|vivo|abito|lavoro|imparo|conosco|viviamo|abitiamo|studiamo|lavoriamo|suono|insegno)(?: \\p{L}+){0,4}? per $MANY $PERIODS)$END", "Something that is still going on takes “da” and the present: studio italiano da due anni.", "usi-preposizioni"),
            rule("$START((?:io )?penso (?:sempre |spesso |molto )?di (?:te|lui|lei|voi|loro))$END", "You think “a” someone: penso a te. “Pensare di” gives an opinion.", "usi-preposizioni"),
            rule("${OPEN}(?:sono|sei|è|siamo|molto|anche|era|ero) interessat[oaie] (?:in|nella|nelle|nello|nel|nei|nell['’]|per)$SHUT ?(?!prima|modo)\\p{L}+", "“Interessato” takes “a”: sono interessato all’arte. Or simply: mi interessa l’arte.", "usi-preposizioni"),
            rule("${OPEN}guard(?:o|i|a|iamo|ate|ano|are|ato|avo) (?:alla|a la|alle) (?:televisione|tv|partita|foto)$SHUT", "“Guardare” takes its object directly: guardo la televisione.", "usi-preposizioni"),
            rule("${OPEN}(?:rispond(?:o|i|e|iamo|ere|ono)|$HAVE risposto) (?:la|le|questa|quella|il|i) (?:mi[ae] |tu[ae] |su[ae] )?(?:domand[ae]|telefono|messaggi[o]?|email|mail|lettera)$SHUT", "You answer “a” something: rispondo alla domanda.", "usi-preposizioni"),
            rule("${OPEN}ho telefonato (?:la mia|il mio|mia|mio|i miei|le mie|la|il) \\p{L}+", "You telephone “a” someone: ho telefonato alla mia amica.", "usi-preposizioni"),
            rule("${OPEN}(?:ho|hai|abbiamo) (?:chiesto|detto|dato|scritto|risposto|regalato|telefonato|mostrato|mandato) (?:lui|lei)$SHUT(?! stess)", "These verbs take “a”: ho chiesto a lui, or gli ho chiesto.", "pronomi-diretti-indiretti"),
            rule("${OPEN}ha (?:chiesto|detto|dato|scritto|risposto|regalato|telefonato) (?:me|te)$SHUT", "These verbs take “a”: ha detto a me, or mi ha detto.", "pronomi-diretti-indiretti"),
            rule("${OPEN}(?:(?:chiedo|ho chiesto|abbiamo chiesto) (?-i:\\p{Lu}\\p{Ll}+) (?:di|se|un|una)|(?:dico|ho detto|abbiamo detto) (?-i:\\p{Lu}\\p{Ll}+) (?:la|di|che|una))$SHUT", "You ask and tell “a” someone: chiedo a Marco di aiutarmi, dico a Marco la verità.", "usi-preposizioni"),
            rule("$START((?:gli|le) (?:ho|hai|ha|abbiamo) (?:detto|dato|scritto|telefonato|chiesto|risposto) a (?-i:\\p{Lu}\\p{Ll}+|mi[oa]|tu[oa]))$SHUT", "The pronoun already says to whom: gli ho detto, or ho detto a Marco, not both.", "pronomi-diretti-indiretti"),
            rule("${OPEN}(?:vad|va|and|venut|vengo|vieni|viene|torn)\\p{L}*(?: a (?:casa|scuola|lavorare|lavoro)| al lavoro)? (?:per|da|su|con i) piedi(?! di piombo| per terra| nudi)$SHUT", "On foot is “a piedi”: vado a piedi.", "usi-preposizioni"),
            rule("${OPEN}(?:vado|vai|andiamo|andato|andata|andati|andare|vengo|venuto|venuta|arrivato|arrivata|viaggio|viaggiare|viaggiato) in piedi (?:a|al|alla)$SHUT", "On foot is “a piedi”: vado a piedi. “In piedi” means standing.", "usi-preposizioni"),
            rule("${OPEN}(?:vado|vai|va|andiamo|andato|andata|andati|andare|vengo|venuto|venuta|arrivato|arrivata|viaggio|viaggiare|viaggiato|torno|tornato) (?:a \\p{L}+ )?con (?:treno|aereo|autobus|metro|bici|nave|macchina)$SHUT", "How you travel takes “in”: in treno, in macchina.", "usi-preposizioni"),
            rule("${OPEN}(?:nel|nell['’]) ?$MONTHS$END", "A month takes “a” or “in” without an article: a marzo, in agosto.", "usi-preposizioni"),
            rule("$START((?:io |noi )?(?:sono|siamo) (?:da|di) $COUNTRY)$SHUT", "Say your nationality (sono inglese) or where you come from (vengo dall’Inghilterra).", "usi-preposizioni"),
            rule("${OPEN}(?:vengo|vieni|viene|veniamo|vengono) (?:da|di) $COUNTRY$SHUT", "A country keeps its article after “da”: vengo dall’Italia, vengo dalla Francia.", "usi-preposizioni"),
            rule("${OPEN}innamorat[oaie] con$SHUT", "You fall in love “di” someone: mi sono innamorato di lei.", "usi-preposizioni"),
            rule("${OPEN}sposat[oa] a (?:lei|lui)$SHUT", "You are married “con” someone: sono sposato con lei.", "usi-preposizioni"),
            rule("${OPEN}rid(?:o|i|e|iamo|ono|ere) a (?:lui|lei|te|loro)$END", "You laugh “di” someone: rido di lui.", "usi-preposizioni"),
            rule("${OPEN}brav[oaie] (?:in|di) \\p{L}{2,}(?:are|ere|ire)$SHUT", "Good at doing something is “bravo a”: sono bravo a cucinare.", "usi-preposizioni"),
            rule("${OPEN}(?:sono|sei|siamo) (?:molto )?buon[oaie] a \\p{L}{2,}(?:are|ere|ire)$SHUT", "Good at something is “bravo”: sono bravo a cucinare."),
            rule("${OPEN}(?:parl(?:o|a|iamo|are|ato|ano)|sogno|penso|(?:libro|film) (?:è|era)) circa (?:il|la|l['’]|i|le|gli|lo) ?\\p{L}+", "“About” a subject is “di” or “su”: parliamo del lavoro, un libro sulla guerra. “Circa” is about a number.", "usi-preposizioni"),
            // Verbs and their helpers.
            rule("$START((?:io )?sono (?:finit|iniziat|cominciat)[oa] (?:il|la|l['’]|i|le|un|una|di))$SHUT", "With an object these verbs take “avere”: ho finito il lavoro.", "passato-prossimo"),
            rule("${OPEN}(?:abbiamo|avete|hanno) (?:andat|arrivat|venut|tornat|uscit|entrat|rimast|stat|nat|cadut)i$SHUT", "Verbs of movement and state take “essere”: siamo arrivati, sono andati.", "passato-prossimo"),
            rule("${OPEN}si (?:ha|hanno) (?:svegliat|alzat|lavat|vestit|sposat|divertit|addormentat|sedut|sentit|fatt|mess|ferit|perdut|pers|rott|arrabbiat|innamorat|incontrat|fermat|dimenticat)[oaie]$SHUT", "A reflexive verb takes “essere” in compound tenses: si è svegliato.", "verbi-riflessivi"),
            rule("(?<!\\p{L} )${OPEN}(?:loro (?:non )?sono|noi (?:non )?siamo) (?:$MOVED|$DESCRIBED)[oa]$END|(?<!\\p{L} )${OPEN}(?:loro (?:non )?sono|noi (?:non )?siamo) (?:$MOVED)[oa]$SHUT", "More than one person takes a plural ending: loro sono andati, noi siamo stanchi.", "passato-prossimo"),
            rule("(?:$START(?:ieri |oggi |ma |poi |anche )?)((?-i:$HER) (?:non )?(?:è|era) (?:già |sempre |appena |molto |troppo |mai )?(?:$MOVED|$DESCRIBED)o)$SHUT", "The ending agrees with her: è andata, è stanca."),
            rule("(?:$START(?:ieri |oggi |ma |poi |anche )?)((?-i:$HIM) (?:non )?(?:è|era) (?:già |sempre |appena |molto |troppo |mai )?(?:$MOVED|$DESCRIBED)a)$SHUT", "The ending agrees with him: è andato, è stanco."),
            rule("${OPEN}vivuto$SHUT", "“Vivere” has its own participle: ho vissuto.", "passato-prossimo"),
            rule("${OPEN}(?:lui|lei) vene$SHUT|${OPEN}loro (?:fano|vano|stano|dano|sano)$SHUT", "Check the spelling of the verb: lui viene, loro fanno, vanno, stanno, danno, sanno.", "presente", written = true),
            rule("${OPEN}voler(?:ei|esti|ebbe|emmo|este|ebbero|ò|à) \\p{L}{2,}(?:are|ere|ire)$SHUT", "“Volere” is vorrei, vorrebbe, vorrà. “Volerebbe” comes from volare, to fly.", "condizionale-presente"),
            rule("${OPEN}vorrei che (?:tu |lui |lei |voi |loro |noi )?(?!fra|tra)\\p{L}+(?:rai|rà|ranno|remo|rete)$SHUT", "After “vorrei che” comes the congiuntivo imperfetto: vorrei che tu venissi.", "congiuntivo-uso"),
            rule("${OPEN}prima che (?:io |tu |lui |lei |loro |il \\p{L}+ |la \\p{L}+ )?(?:parte|parti|arriva|torna|comincia|inizia|finisce|esce|chiude|piove|viene|va)$SHUT", "After “prima che” the verb is in the congiuntivo: prima che lui parta.", "congiuntivo-uso"),
            rule("(?<!ciò )${OPEN}(?:nonostante|sebbene|benché) (?:non )?(?:piove|nevica|sono|sei|ho|hai|fa|sto|stai|siamo|abbiamo)$SHUT", "After “nonostante”, “sebbene” and “benché” the verb is in the congiuntivo: nonostante piova.", "congiuntivo-uso"),
            rule("${OPEN}(?:quando ero|da) (?:bambin[oa]|giovane|piccol[oa]|ragazz[oa]),? (?:io )?((?:sono|ho) (?:sempre )?\\p{L}+(?:to|ta|sto|so))$SHUT(?=[^.!?]* (?:ogni|tutti i|tutte le|di solito|spesso)$SHUT)", "What you used to do again and again is in the imperfetto: da bambino andavo al mare ogni estate.", "imperfetto"),
            // Everybody, nobody, all.
            rule("(?:$START|${OPEN}che )(tutti (?:sa|ha|vuole|può|deve|parla|mangia|viene|pensa|dice))$SHUT", "“Tutti” is plural: tutti sanno, tutti vogliono.", "presente"),
            rule("(?<!\\p{L} )${OPEN}(?:ognuno|ciascuno|qualcuno|nessuno|chiunque) (?:hanno|sono|devono|vogliono|fanno|possono|sanno|vanno|vengono|dicono|pensano)$SHUT", "“Ognuno”, “qualcuno” and “nessuno” are singular: ognuno ha la sua opinione.", "presente"),
            rule("${OPEN}nessuno (?:problema|amico|dubbio|motivo|modo|posto|altro|libro|animale|errore|uomo|messaggio|lavoro|treno|autobus|ristorante)$SHUT", "Before a noun “nessuno” shortens like “uno”: nessun problema."),
            rule("$START((?:io )?(?:ho|abbiamo|vedo|conosco|voglio) (?:nessun[oa]?|niente|nulla))$SHUT", "After the verb these need “non” before it: non ho nessun amico, non ho niente."),
            rule("${OPEN}(?:non (?:ho|hai|ha|abbiamo|avete|hanno|c['’]è|ci sono)) niente (?:soldi|tempo|amici|problemi|problema|acqua|pane|latte|figli|fratelli|idea|lavoro|fame)$SHUT", "Before a noun “no” is “nessuno” or nothing at all: non ho soldi, non c’è nessun problema."),
            rule("${OPEN}tutt[ao] (?:settimana|giorno|notte|mattina|sera|anno|mese|famiglia|estate|inverno|mondo|città|vita)$SHUT", "“Tutto” keeps the article: tutta la settimana, tutto il giorno."),
            rule("$START((?:prossim|scors)[oa] (?:settimana|mese|anno|weekend|fine settimana|estate|inverno|lunedì|martedì|mercoledì|giovedì|venerdì|sabato|domenica))$SHUT", "These keep the article: la prossima settimana, l’anno scorso."),
            // The body.
            rule("${OPEN}(?:lav|asciug|pettin|spazzol)(?:o|i|a|ato|are|avo) (?:le mie|le tue|i miei|i tuoi|la mia|il mio) (?:mani|denti|capelli|faccia|viso|piedi)$SHUT", "What you do to your own body is reflexive, with the article: mi lavo le mani.", "verbi-riflessivi"),
            rule("${OPEN}(?:ho|hai|mi sono|ti sei) rott[oaei] (?:la mia|il mio|un mio|la tua|il tuo) (?:gamba|braccio|piede|naso|polso|dito|caviglia|mano|spalla)$SHUT", "What happens to your own body is reflexive, with the article: mi sono rotto la gamba.", "verbi-riflessivi"),
            // Pronouns.
            rule("${OPEN}(?:\\p{L}{2,}(?:are|ere|ire)|dammi|dimmi|portami|mandami) (?:lo|la|li|le|mi|ti|gli|ne)$END", "The pronoun joins the end of an infinitive or a command: comprarlo, dammelo.", "posizione-pronomi"),
            rule("${OPEN}(?:aiuta|scusa|chiama|scrivi|aspetta|ascolta) mi$END", "The pronoun joins the end of a command: aiutami, scusami.", "posizione-pronomi"),
            rule("${OPEN}ci è un['’a]?$SHUT", "There is: c’è un problema.", "ci-ne"),
            rule("${OPEN}l[oa] ho \\p{L}+t[oa]$SHUT", "Before “ho” the pronoun shortens: l’ho visto.", "pronomi-diretti-indiretti", written = true),
            // Comparing.
            rule("${OPEN}(?:è|sono|sei|era|ero) (?:più|meno) \\p{L}+[oaie] che (?:(?-i:\\p{Lu}\\p{Ll}+)|(?:mi|tu|su)[oa] \\p{L}+|l(?:ui|ei|oro)|noi|voi)$END", "Comparing two people or things takes “di”: più alto di Luca.", "comparativi-superlativi"),
            rule("${OPEN}preferisco $THE ?\\p{L}+ che $THE ?\\p{L}+$END", "You prefer one thing “a” another: preferisco il tè al caffè.", "usi-preposizioni"),
            // Opinions.
            rule("${OPEN}secondo di (?:me|te|lui|lei|noi|voi|loro)$SHUT|${START}secondo me che$SHUT", "“Secondo” stands by itself: secondo me è una buona idea."),
            rule("${OPEN}(?:nella|in) mia opinione$SHUT", "“In my opinion” is “secondo me” or “a mio parere”."),
            // Liking.
            rule("${OPEN}(?:mi|ti|gli|le|ci|vi) (?:è|sono) piaciut[oa] (?:i|gli|le|quei|quegli|quelle) \\p{L}+", "The verb agrees with the thing: mi sono piaciuti i film, mi sono piaciute le lasagne.", "piacere"),
            rule("$START((?:(?:gli|i|le) \\p{L}{4,}|mi[oa] \\p{L}+|$NAMES) piacciono) (?:$THE|quest\\p{L}+) ?\\p{L}+|$START((?:(?:gli|i) \\p{L}{4,}i|mi[oa] \\p{L}+|$NAMES) piace) (?:$THE ?\\p{L}+|\\p{L}{2,}(?:are|ere|ire)$SHUT)", "Whoever likes it takes “a”: a mia madre piace cucinare, agli italiani piace il calcio.", "piacere"),
            rule("${OPEN}(?:madre|sorella|moglie|nonna|figlia|amica|mamma|zia) gli piac(?:e|ciono)$SHUT", "“To her” is “le”, and after “a mia madre” no pronoun is needed: a mia madre piace cucinare.", "piacere"),
            // How long.
            rule("${OPEN}ci vuole (?:(?!un)$MANY) $TIME$SHUT", "More than one takes “ci vogliono”: ci vogliono due ore."),
            rule("${OPEN}ci vogliono (?:un|una|mezza|un['’]|mezz['’]) ?(?:ora|giorno|minuto|mese|anno|settimana)$SHUT(?! e)", "One takes “ci vuole”: ci vuole un’ora."),
            rule("(?<!ci )${OPEN}(?:mi )?(?:prende|vuole|ha preso|prenderà) (?:un['’]ora|$MANY $TIME)(?=$END| (?:per|a) $INFINITIVE)", "How long something takes: ci vogliono due ore, ci metto due ore, il treno ci mette due ore."),
            rule("${OPEN}(?:è|sono) stat[oi] $MANY $TIME che$SHUT", "Still going on: sono due anni che vivo qui, or vivo qui da due anni."),
            rule("${OPEN}(?:sono|sei|è|siamo|ho|ha) stat[oaie] (?!quando|stup|trem|orr|rever)\\p{L}+(?:ando|endo)$SHUT", "“I have been doing” is the present with “da”: studio da tre anni. In the past: stavo studiando.", "stare-gerundio"),
            // Exclamations and wishes.
            rule("${OPEN}(?:che )?bel (?:giornata|idea|casa|ragazza|donna|canzone|città|vacanza|storia|foto|macchina|festa)$SHUT|${OPEN}buon (?:fortuna|notte|sera|giornata|serata|idea|vacanza|settimana|pasqua|domenica)$SHUT", "These are feminine: che bella giornata, buona fortuna.", "aggettivi"),
            rule("${OPEN}buona (?:giorno|compleanno|natale|anno|viaggio|weekend|appetito|lavoro|pranzo)$SHUT", "These are masculine: buon giorno, buon viaggio.", "aggettivi"),
            rule("$START((?:quanto|come|quale) (?:un |una )?(?:bell[oa]|buon[oa]|interessante|carin[oa]|stran[oa]|gentile|divertente|bravo|brava))(?=\\s*!)|$START(che un[a]? (?:bel|bell[oa]|buon|buona|brutt[oa]))$SHUT", "“How nice!” is “che” and the adjective: che bello! che bella giornata!"),
            rule("(?<!non )${OPEN}(?:è|era|sono) così un[a]?$SHUT", "“Such a good film” is “un film così bello”."),
            rule("${OPEN}grazie (?:per|di) (?:aiutar|invitar|chiamar|risponder|scriver|ascoltar|incontrar)(?:mi|ci|e)$SHUT|${OPEN}grazie (?:per|di) venire$SHUT", "Thanking for something done: grazie per avermi aiutato, grazie di essere venuto."),
            rule("${OPEN}grazie per (?:tu[oa]|vostr[oa]|su[oa])$SHUT", "A possessive keeps the article: grazie per il tuo aiuto.", "possessivi"),
            // Quantities.
            rule("(?<!ne ho )(?<!ne ha )${OPEN}abbastanza di (?:soldi|tempo|cibo|acqua|pane|persone|posto|spazio|lavoro)$SHUT", "“Abbastanza” stands right before the noun: abbastanza soldi."),
            rule("${OPEN}un sacco (?:i |gli |le )?(?:soldi|amici|cose|gente|persone|tempo|libri|lavoro|volte)$SHUT", "“Un sacco” takes “di”: un sacco di amici."),
            rule("${OPEN}(?:qualche|ogni) volte$SHUT|${OPEN}alcune volta$SHUT", "Sometimes is “qualche volta” or “a volte”; every time is “ogni volta”."),
            rule("${OPEN}(?:bicchiere|bottiglia|tazza|chilo|litro|pezzo|fetta) (?:acqua|vino|latte|birra|caffè|tè|pasta|pane|torta|pizza|formaggio|farina|zucchero)$SHUT", "A quantity takes “di” before what it measures: un bicchiere d’acqua.", written = true),
            rule("${OPEN}quanto costa (?:quest[ie]|quell[ie]|quei|le|i|gli)$SHUT", "More than one thing: quanto costano?"),
            rule("${OPEN}quanto costano (?:quest[oa]|quell[oa]|quel|il|la|lo|l['’]|un|una)$SHUT", "One thing: quanto costa?"),
            // Asking and being asked.
            rule("$START(mi chiamo (?:è|sono)|mio nome è)$SHUT", "Your name: mi chiamo Anna, or il mio nome è Anna."),
            rule("$START(fai (?:tu )?(?:parli|abiti|hai|vivi|vuoi|conosci|sai|ti piace)|fai tu (?:lavori|studi)|fa (?:lui|lei) (?:parla|abita|lavora|vive|studia))$SHUT", "Italian asks without “do”: parli inglese?", "domande"),
            rule("${OPEN}(?:posso|puoi|può) (?:ho|hai|ha|dice|dici|prendo|parlo|parla|aiuta|aiuti|sono|faccio|vado|vengo|mangio)$SHUT", "After “potere” comes the infinitive: posso avere, può dire.", "irregolari-modali", written = true),
            rule("${OPEN}(?:posso|puoi|può|potete|voglio|vuoi|vorrei|devo|devi) $INFINITIVE (?:mi|ti|lo|gli) (?:dove|come|quando|cosa|che|se|il|la|un|una|per|con|a|di|domani|oggi)$SHUT", "The pronoun joins the end of the infinitive or goes before the first verb: puoi dirmi, mi puoi dire.", "posizione-pronomi"),
            rule("${OPEN}(?:ho|hai|ha|abbiamo) non \\p{L}{2,}(?:ato|uto|ito)$SHUT", "“Non” goes before the helping verb: non ho mangiato.", "negazione"),
            rule("${OPEN}(?:voglio|vuole|vuoi|vorrei|vogliono) (?:lui|lei|me|te|loro) (?:a |di )?(?:$INFINITIVE|\\p{L}{2,}(?:ar|er|ir)(?:mi|ti|lo|la|ci))$SHUT", "Wanting somebody else to do something takes “che” and the congiuntivo: voglio che lui venga.", "congiuntivo-uso"),
            // Going places.
            rule("${OPEN}$GO a (?:cinema|banca|supermercato|ristorante|bar|stazione|spiaggia|ospedale|ufficio|aeroporto|parco|mercato|museo|festa|università|farmacia)$SHUT", "Most places take the article after “a”: vado al cinema, alla stazione.", "usi-preposizioni"),
            rule("${OPEN}$GO in (?:supermercato|cinema|bar|mercato|parco|museo|ristorante)$SHUT", "These places take “al”: vado al supermercato, al mare.", "usi-preposizioni"),
            rule("${OPEN}$GO (?:al|in|nel) letto$SHUT(?! d)", "To bed is “a letto”, without an article: vado a letto.", "usi-preposizioni"),
            rule("${OPEN}(?:vado|vai|andiamo) (?:a|al|alla) $NAMES$SHUT", "Going to a person takes “da”: vado da Marco.", "usi-preposizioni"),
            rule("${OPEN}(?:part(?:o|i|iamo|ire)) a $CITY$SHUT|${OPEN}lasci(?:o|amo) per $CITY$SHUT", "Leaving for a place is “partire per”: parto per Roma.", "usi-preposizioni"),
            rule("${OPEN}entr(?:o|i|a|iamo|are|ato|ata|ati) (?:la|il|l['’]) ?(?:casa|stanza|negozio|cucina|ufficio|bar|scuola|camera|classe|ristorante)$SHUT", "You enter “in” a place: entro in casa, sono entrato nella stanza.", "usi-preposizioni"),
            rule("${OPEN}(?:esc[oi]|usciamo|uscire|uscit[oai]) (?:(?:la )?casa|la scuola|il negozio|l['’]ufficio|la stanza)$SHUT", "You go out “di” or “da” a place: esco di casa, esco dall’ufficio.", "usi-preposizioni"),
            rule("${OPEN}(?:arriv|torn)(?:o|i|iamo|are|ato|ata|ati) casa$SHUT|${OPEN}$GO casa$SHUT", "Home, as a direction, is “a casa”: torno a casa.", "usi-preposizioni"),
            rule("${OPEN}sal(?:go|i|ire|ito|ita) (?:su il treno|su l['’]autobus|l['’]autobus|il treno|l['’]aereo|la macchina|il tram|la metro)$SHUT", "You get on “su” or “in”: salgo sull’autobus, salgo in macchina.", "usi-preposizioni"),
            rule("${OPEN}(?:scend(?:o|i|ere)|sces[oa]) (?:l['’]autobus|il treno|l['’]aereo|la macchina|il tram|la metro)$SHUT", "You get off “da”: scendo dall’autobus.", "usi-preposizioni"),
            // Who it is done to.
            rule("${OPEN}(?:ho parlato|parlo|parlerò|parlavo) (?:mi[oa] \\p{L}+|$NAMES)$SHUT", "You speak “con” or “a” someone: parlo con mia madre.", "usi-preposizioni"),
            rule("${OPEN}(?:(?:ho|hai|ha|abbiamo) (?:visto|incontrato|chiamato|conosciuto|aiutato|baciato|sposato|salutato)|conosco|chiamo|amo) a (?:mi[oa] \\p{L}+|$NAMES)$SHUT", "Italian takes the person directly, without “a”: ho visto Marco, chiamo mia madre."),
            rule("${OPEN}(?:ho|hai|ha|abbiamo) (?:dato|mostrato|regalato|mandato|scritto) $NAMES (?:il|la|un|una|le|i|dei)$SHUT", "You give something “a” someone: ho dato il libro a Marco.", "usi-preposizioni"),
            rule("${OPEN}mi ricorda (?:a|di) (?:mi[oa] \\p{L}+|$NAMES)$SHUT", "To remind you of someone takes no preposition: mi ricorda mia nonna."),
            rule("${OPEN}mi sono (?:dimenticat|ricordat)[oa] $INFINITIVE$SHUT", "“Dimenticarsi” and “ricordarsi” take “di”: mi sono dimenticato di chiudere.", "verbi-preposizioni"),
            // -ing is not always -ndo.
            rule("${OPEN}(?:amo|odio|adoro|detesto|mi piace|preferisco) (?!quando|stupendo|tremendo|orrendo)\\p{L}{2,}(?:ando|endo)$SHUT", "After these the second verb is an infinitive: mi piace nuotare, odio aspettare.", "modi-indefiniti"),
            rule("$START((?!quando|essendo|avendo)\\p{L}{2,}(?:ando|endo)) (?:è|fa) (?:bene|male|divertente|bello|importante|difficile|facile|utile|noioso|rilassante|pericoloso)$SHUT", "An activity as a subject is the infinitive: nuotare è divertente.", "modi-indefiniti"),
            rule("${OPEN}senza (?:di $INFINITIVE|\\p{L}{2,}(?:ando|endo))$SHUT", "“Senza” takes the infinitive directly: senza dire niente.", "modi-indefiniti"),
            rule("$START(prima $INFINITIVE)$SHUT(?![^.!?]* poi)", "Before doing something is “prima di”: prima di mangiare.", "modi-indefiniti"),
            rule("${OPEN}invece (?:mangiare|andare|studiare|lavorare|dormire|bere|prendere|fare|uscire|guardare|comprare|parlare)$SHUT(?=[^.!?]*,)", "Instead of doing something is “invece di”: invece di mangiare.", "modi-indefiniti"),
            rule("$START(dopo (?:ho|abbiamo) \\p{L}+(?:ato|uto|ito)),", "After doing something: dopo aver mangiato, or dopo che ho mangiato.", "modi-indefiniti"),
            rule("$START(se (?:io |tu |lui |lei )?(?:ero|eri|era|avevo|avevi|aveva|potevo|sapevo) [^.!?,]{2,30},? (?:non |mi |ti |lo |la |ci )*\\p{L}{2,}(?:rei|resti|rebbe|remmo))$SHUT", "An unreal “if” takes the congiuntivo imperfetto: se fossi ricco, comprerei una casa.", "periodo-ipotetico"),
            // Endings that follow somebody or something.
            rule("${OPEN}(?:è|era|sarà) stata (?!subito)\\p{L}{2,}(?:ato|uto|ito)$SHUT|${OPEN}(?:è|era|sarà) stato \\p{L}{2,}(?:ata|uta)$SHUT", "Both participles agree with the subject: la casa è stata costruita.", "forma-passiva"),
            rule("$START((?:i|gli|le) (?:miei |mie |tuoi |tue |suoi |sue )?\\p{L}+ sono (?:molto |troppo |già )?(?:$MOVED|$DESCRIBED)[oa])$END|$START(le (?:mie |tue |sue )?(?:ragazze|amiche|donne|sorelle|figlie|studentesse|colleghe) sono (?:molto |troppo |già )?(?:$MOVED|$DESCRIBED)h?i)$SHUT", "The ending agrees with the subject: i ragazzi sono stanchi, le ragazze sono stanche."),
            rule("$START(gli stati uniti (?:è|ha|era|aveva))$SHUT", "The country is plural in Italian: gli Stati Uniti sono, hanno."),
            rule("$START((?:ogni|nessun|nessuna) (?:persona|studente|bambino|ragazzo|ragazza|famiglia|paese|città|italiano|lingua|cultura|uomo|donna) (?:non )?(?:hanno|sono|devono|vogliono|vanno|fanno|possono|parlano))$SHUT", "“Ogni” and “nessun” are followed by a singular verb: ogni persona ha un sogno.", "indefiniti"),
            rule("$START(quest[ie] è|quell[ie] è|quest[ie] \\p{L}+[ie] è|quest[oa] sono (?:i|gli|le|dei|delle) \\p{L}+)$SHUT", "“Questo” agrees with what it points at: questo è mio fratello, questi sono i miei amici.", "dimostrativi"),
            rule("(?<!\\p{L})(?:[Qq]uell|[Uu]n|[Dd]ell|[Aa]ll|[Nn]ell|[Ss]ull|[Dd]all|bell)['’](?=[bcdfgklmnpqrstvz][aeiourl])\\p{L}+", "The apostrophe stands only before a vowel: quella ragazza, una casa.", "articoli", written = true, exact = true),
            // Small letters.
            rule("(?<=[\\p{Ll},] )(?:Lunedì|Martedì|Mercoledì|Giovedì|Venerdì|Sabato|Gennaio|Febbraio|Marzo|Aprile|Maggio|Giugno|Luglio|Agosto|Settembre|Ottobre|Novembre|Dicembre)$SHUT(?! (?:Santo|\\p{Lu}))", "Days and months have a small letter in Italian: lunedì, marzo.", null, written = true, exact = true),
            rule("(?<=(?:parlo|parla|parli|studio|studia|imparo|capisco|sono|insegno) )(?:Italiano|Italiana|Inglese|Americano|Americana|Francese|Spagnolo|Spagnola|Tedesco|Tedesca|Irlandese|Australiano|Australiana)$SHUT", "Languages and nationalities have a small letter in Italian: parlo italiano, sono americano.", null, written = true, exact = true),
        )
    }

    fun find(text: String, spoken: Boolean): List<Hit> = ALL.mapNotNull { c ->
        if (spoken && c.written) return@mapNotNull null
        c.pattern.find(text)?.let { m ->
            val shown = m.groups.drop(1).firstOrNull { it != null }?.range ?: m.range
            Hit(shown, c)
        }
    }
}
