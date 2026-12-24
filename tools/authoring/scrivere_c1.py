#!/usr/bin/env python3
"""Writes the C1 writing workshop: unit scr-c1-01, ten tasks of different kinds, one a week.

Each task is one lesson: three useful phrases, then the text to write, with points to cover and a
model answer. The models never show the writer's gender, so they fit every learner.
Run from the repository root: python3 -B tools/authoring/scrivere_c1.py
"""
import json
import re
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[2] / "app/src/main/assets/course"
UNIT = "scr-c1-01"
LOW, HIGH = 150, 200

# title, prompt, points to cover, phrases (it, en), model
TASKS = [
    ("Ho cambiato idea",
     "Racconta di una volta in cui hai cambiato idea su una persona, un luogo o una questione. Che cosa pensavi prima, che cosa è successo, che cosa pensi adesso?",
     ["L'idea di prima è presentata con serietà, senza prenderla in giro", "Si vede il momento della svolta", "È chiaro che cosa penso adesso", "Resta almeno un dubbio"],
     [("Avrei giurato che…", "I could have sworn that…"), ("A farmi cambiare idea è stato…", "What changed my mind was…"), ("Non che adesso…, ma…", "Not that now…, but…")],
     "Per anni ho detto che gli audiolibri non erano libri. Lo dicevo con una certa solennità, di solito a tavola, a persone che non me l'avevano chiesto. Leggere, per me, voleva dire carta, silenzio e una poltrona. Ascoltare era un'altra cosa: come guardare la fotografia di un pranzo.\n\nA farmi cambiare idea è stato mio nonno. Aveva sempre letto due romanzi a settimana, finché gli occhi non lo avevano abbandonato. Un pomeriggio l'ho trovato in cucina con le cuffie enormi di mia cugina, immobile, davanti a un caffè ormai freddo. Gli ho chiesto che cosa stesse facendo. «Silenzio,» mi ha risposto «stanno per scoprirlo.»\n\nHo capito in quel momento che la mia teoria era stata costruita da qualcuno che ci vedeva benissimo.\n\nNon che adesso io abbia rinunciato alla carta. Continuo a pensare che una frase difficile vada guardata due volte, e che la voce di un attore, per quanto brava, decida un po' troppo al posto mio. Ma ho smesso di dirlo a tavola. E la sera, mentre lavo i piatti, ascolto il terzo volume di una storia che non avrei mai avuto il tempo di leggere."),
    ("Lettera aperta",
     "Il cinema del tuo quartiere, l'ultimo, sta per diventare un garage. Scrivi una lettera aperta al proprietario: riconosci le sue ragioni, spiega che cosa si perderebbe e fai una proposta che anche lui possa accettare.",
     ["Mi rivolgo a una persona, ma scrivo perché leggano tutti", "Riconosco le ragioni economiche", "Mostro con un esempio che cosa si perde", "La proposta conviene anche al proprietario"],
     [("Non Le scrivo per farLe la morale.", "I'm not writing to lecture you."), ("Mi rendo conto che i conti…", "I realise that the figures…"), ("Le propongo una cosa semplice:", "I have a simple proposal:")],
     "Gentile signor Fabbri,\n\nnon Le scrivo per farLe la morale. Un cinema con centoventi poltrone e nove spettatori non è un'attività: è un atto di generosità, e Lei è stato generoso per molti anni. Mi rendo conto che un garage, invece, si riempie ogni sera.\n\nVorrei solo raccontarLe che cosa si vede dalla mia finestra. Il giovedì, verso le undici, la gente esce dall'ultimo spettacolo e resta sul marciapiede a litigare sul finale. Dura dieci minuti. Poi si spengono le luci, ma intanto la strada è stata viva, e chi rientra da un turno di notte la attraversa senza paura. Questo, un garage, non potrà offrirlo a nessun prezzo.\n\nLe propongo una cosa semplice. Ci conceda sei mesi. Siamo già in ottanta, disposti a comprare un abbonamento in anticipo e a occuparci della biglietteria due sere a settimana. Il locale del bar, che oggi è chiuso, potrebbe essere affittato subito. Se a giugno i conti non tornassero, saremmo i primi ad ammetterlo.\n\nLe auto, in fondo, possono dormire ovunque. Noi, per litigare su un finale, abbiamo soltanto quel marciapiede.\n\nCon stima"),
    ("Istruzioni per l'uso",
     "Scrivi delle istruzioni ironiche per affrontare una situazione comune: una cena di famiglia, una riunione inutile, una vacanza con gli amici. Il tono dev'essere serio: a far ridere devono essere i fatti.",
     ["Il tono è quello di un vero manuale", "Le situazioni sono riconoscibili", "Uso forme impersonali o l'infinito", "Non spiego mai la battuta"],
     [("Si consiglia di…", "It is advisable to…"), ("In nessun caso…", "Under no circumstances…"), ("Qualora la domanda si ripresentasse…", "Should the question come up again…")],
     "Pranzo di famiglia: istruzioni per l'uso\n\nPrima dell'arrivo. Si consiglia di digiunare dal giorno precedente. Vestirsi in modo da non suscitare commenti; poiché ciò è impossibile, vestirsi comodi.\n\nI posti a tavola. Evitare la sedia vicino alla cucina, che obbliga ad alzarsi, e quella accanto allo zio, che obbliga ad ascoltare. Il posto migliore è tra due bambini: nessuno dei due vi chiederà quanto guadagnate.\n\nIl cibo. Rifiutare una seconda porzione è consentito, ma inutile. In nessun caso pronunciare le parole «sono a dieta»: provocano un silenzio, uno sguardo e una terza porzione.\n\nLe domande. Tra il primo e il secondo qualcuno chiederà notizie della vostra vita sentimentale. Rispondere con un sorriso e domandare la ricetta dell'arrosto. Qualora la domanda si ripresentasse al momento del caffè, lasciar cadere un cucchiaino.\n\nLa partenza. Annunciarla con almeno quaranta minuti di anticipo. I saluti si svolgono in tre fasi: a tavola, sulla porta e vicino all'auto, dove si affrontano gli argomenti importanti.\n\nConservazione. Gli avanzi si mantengono tre giorni in frigorifero. Il senso di colpa, se non siete rimasti fino a sera, molto più a lungo."),
    ("Un posto che non c'è più",
     "Descrivi un luogo che hai conosciuto e che oggi non esiste più, o non è più lo stesso. Fallo vedere attraverso i particolari: suoni, odori, oggetti. La nostalgia deve sentirla chi legge, senza che tu la nomini.",
     ["Il luogo si vede, si sente e si annusa", "Uso l'imperfetto per ciò che si ripeteva", "Racconto almeno un episodio", "La parola nostalgia non compare"],
     [("Si entrava da…", "You went in through…"), ("Sapeva di…", "It smelled of…"), ("Oggi, al suo posto, c'è…", "Today, in its place, there is…")],
     "Si entrava dal cortile, perché la porta sulla strada era bloccata da un armadio che nessuno aveva mai avuto la forza di spostare. La sartoria di mia zia era una stanza sola, lunga e stretta, e sapeva di vapore e di gesso. Per terra c'erano sempre degli spilli. Noi bambini avevamo il compito di raccoglierli con una calamita, un centesimo ogni dieci, e credo che la sera lei li ributtasse giù.\n\nLe clienti parlavano in piedi, con le braccia un po' aperte, come persone che si arrendono. In quella posizione raccontavano tutto. Mia zia, con gli spilli tra le labbra, non poteva rispondere, e forse era proprio per questo che tornavano.\n\nUna volta una signora si provò un abito da sposa e scoppiò a piangere. Mia zia si tolse gli spilli dalla bocca, uno a uno, poi disse soltanto: «Lo facciamo blu?». Lo fecero blu. La signora lo mise per anni, ai matrimoni degli altri.\n\nOggi, al suo posto, c'è un negozio che ripara telefoni. L'armadio l'hanno tolto. Ogni tanto ci passo davanti e guardo per terra."),
    ("Rispondere a una critica",
     "Gestisci una piccola pensione al mare. Un cliente ha scritto in rete: «Camera minuscola, rumore fino a tardi, colazione triste. Mai più.» Rispondi in pubblico: ammetti ciò che è vero, correggi ciò che non lo è, senza offendere né umiliarti.",
     ["Ringrazio senza essere servile", "Ammetto almeno un errore", "Correggo con un fatto, non con un'accusa", "Penso a chi leggerà dopo"],
     [("Su un punto ha pienamente ragione:", "On one point you're absolutely right:"), ("Quanto al rumore…", "As for the noise…"), ("Mi permetta solo di precisare che…", "Allow me just to point out that…")],
     "Gentile signor Mauri,\n\ngrazie di aver scritto: preferisco una critica chiara a un sorriso alla partenza e un silenzio dopo.\n\nSu un punto ha pienamente ragione. Quella settimana il forno del paese era chiuso e, invece di cercare un'altra soluzione, abbiamo servito fette biscottate per tre mattine. Triste è la parola giusta. Da allora la torta la facciamo noi, e chi è passato dopo di Lei ne ha avuto la prova.\n\nQuanto alla camera, la numero quattro è davvero piccola: undici metri quadrati, come indicato sul sito, ed è per questo che costa meno delle altre. Capisco però che un numero letto in fretta non renda l'idea. Abbiamo aggiunto una fotografia con il letto e una valigia aperta, così nessuno avrà più la stessa sorpresa.\n\nSul rumore, mi permetta soltanto di precisare che in quei giorni c'era la festa del patrono, che dura fino a mezzanotte e che tanti ospiti vengono apposta a vedere. Avremmo dovuto dirglielo al momento della prenotazione. Adesso lo facciamo.\n\nMi dispiace che il mare non sia bastato. Se un giorno volesse riprovarci, a settembre qui si sentono soltanto le onde.\n\nUn cordiale saluto"),
    ("Spiegalo a un dodicenne",
     "Scegli qualcosa che conosci bene, del tuo lavoro o di una tua passione, e spiegalo a un ragazzino curioso di dodici anni. Niente parole difficili, oppure spiegate subito. Usa almeno un paragone.",
     ["Comincio da una domanda o da una cosa che si può vedere", "Ogni parola tecnica è spiegata", "C'è un paragone preso dalla vita di tutti i giorni", "Chi legge può provare qualcosa da solo"],
     [("Prova a immaginare…", "Try to imagine…"), ("È un po' come quando…", "It's a bit like when…"), ("Si chiama…, che vuol dire…", "It's called…, which means…")],
     "Perché il pane ha i buchi?\n\nPrendi una fetta e guardala contro luce: è piena di stanzette vuote. Qualcuno le ha costruite, e quel qualcuno era vivo.\n\nSi chiama lievito. È un essere così piccolo che in un cucchiaino ce ne stanno miliardi, più delle persone che abitano la Terra. Finché è al freddo, dorme. Quando lo mescoli con acqua tiepida e farina, si sveglia e ha fame. Mangia gli zuccheri che trova nella farina e, come succede dopo una bibita bevuta troppo in fretta, produce gas.\n\nIl gas vorrebbe scappare, ma non ci riesce. Lavorando l'impasto, infatti, abbiamo creato una rete elastica che si chiama glutine. È un po' come la gomma di un palloncino: si allarga senza rompersi. Così, minuto dopo minuto, l'impasto si gonfia di migliaia di palloncini invisibili.\n\nPoi arriva il forno. Il calore uccide il lievito, che a quel punto ha finito il suo lavoro, e indurisce le pareti. I palloncini spariscono, le stanze restano.\n\nVuoi una prova? Metti un po' di lievito, acqua tiepida e zucchero in una bottiglia e infila un palloncino sul collo. Aspetta un'ora. Vedrai chi respira, là dentro."),
    ("La stessa scena, due voci",
     "Due persone hanno litigato per un parcheggio, un ombrellone, un posto in treno. Racconta l'episodio due volte, in prima persona, una per ciascuno. I fatti sono gli stessi: cambia soltanto chi li racconta.",
     ["I fatti coincidono nelle due versioni", "Le due voci si riconoscono dallo stile", "Ognuno tace qualcosa che l'altro dice", "Chi legge non sa subito chi ha ragione"],
     [("Fatto sta che…", "The fact is that…"), ("E lei, come se niente fosse…", "And she, as if nothing had happened…"), ("Per carità, io non dico niente, però…", "Heaven forbid, I'm not saying a word, but…")],
     "La signora del 12\n\nPer carità, io non dico niente, però l'educazione è un'altra cosa. Salgo a Bologna, con due borse e il ginocchio che mi fa male, e al mio posto c'è una ragazza. Dorme. Le tocco appena la spalla, le faccio vedere il biglietto, e lei che cosa fa? Sospira. Raccoglie le sue cose come se la stessi cacciando di casa. Neanche una parola. Poi, siccome mi dispiaceva, le ho offerto una caramella. L'ha presa senza guardarmi.\n\nLa ragazza\n\nMi ero seduta lì perché il mio posto, il 14, era bagnato: qualcuno ci aveva rovesciato una bibita. Avevo finito il turno alle sei e volevo dormire fino a Firenze. A Bologna una signora mi sveglia scuotendomi, mi agita il biglietto davanti al naso e dice, a voce alta, che i giovani si credono padroni del mondo. Tutta la carrozza ci guardava. Se avessi aperto bocca, mi sarei messa a piangere, quindi ho preso lo zaino e sono andata sul sedile bagnato. Dopo un po' mi ha allungato una caramella. Alla menta. Le odio, ma l'ho mangiata lo stesso."),
    ("Tra due colleghi",
     "Due colleghi, Livia e Bruno, non si parlano più: lei lo accusa di consegnare tutto in ritardo, lui di essere sempre corretto davanti agli altri. Scrivi a tutti e due la stessa email: riconosci le ragioni di ognuno e proponi un accordo concreto.",
     ["Le ragioni di ciascuno sono riportate in modo che si riconosca", "Descrivo comportamenti e non caratteri", "La proposta è concreta e reciproca", "Il tono è caldo, non da giudice"],
     [("Vi scrivo insieme perché…", "I'm writing to you both because…"), ("Se ho capito bene…", "If I've understood correctly…"), ("Proviamo così:", "Let's try this:")],
     "Cara Livia, caro Bruno,\n\nvi scrivo insieme perché nessuno dei due debba chiedersi che cosa ho detto all'altro.\n\nIn questi giorni vi ho ascoltati entrambi, e mi sembra che stiate parlando di due problemi diversi. Livia, se ho capito bene, per te il punto sono i tempi: quando i testi arrivano la sera prima, sei tu a restare in ufficio fino alle nove. Bruno, tu invece non contesti le correzioni, ma il modo: sentirsele fare in riunione, davanti ai clienti, è pesante per chiunque.\n\nAvete ragione tutti e due, e purtroppo una cosa alimenta l'altra. Chi teme le critiche consegna tardi, e chi riceve tardi critica di fretta.\n\nProviamo così, per un mese. Bruno manda una bozza, anche incompleta, due giorni prima della scadenza. Livia fa le sue osservazioni in privato, per iscritto, entro la mattina dopo. In riunione si presenta il lavoro finito, a nome di entrambi.\n\nVenerdì alle dieci offro il caffè e ne parliamo dieci minuti, senza computer. Insieme lavorate bene. Il progetto di marzo l'avete fatto voi due: possibile che me lo ricordi soltanto io?\n\nA venerdì"),
    ("Un'idea da difendere",
     "«A scuola gli errori non dovrebbero ricevere un voto.» Scrivi un testo argomentativo: scegli da che parte stare, porta due ragioni solide, affronta l'obiezione più forte e concludi senza ripeterti.",
     ["La tesi è chiara entro le prime righe", "Le due ragioni sono diverse tra loro", "Ho scelto l'obiezione più forte, non la più comoda", "La conclusione aggiunge qualcosa"],
     [("Prima di rispondere, conviene distinguere.", "Before answering, it's worth making a distinction."), ("Si potrebbe obiettare che…", "One might object that…"), ("Ne consegue che…", "It follows that…")],
     "Nessuno dà un voto a un bambino che cade mentre impara a camminare. Qualche anno più tardi, a scuola, ogni caduta diventa un numero. Credo che sia uno sbaglio, purché ci si intenda su che cosa significa.\n\nPrima di tutto, chi teme il voto smette di rischiare. Un ragazzo che sa di essere giudicato su ogni frase scriverà frasi brevi e sicure, cioè proprio quelle da cui non impara niente. In secondo luogo, il voto chiude il discorso. Un compito con un cinque si infila nello zaino; un compito con tre domande a margine si riapre, se non altro per curiosità.\n\nSi potrebbe obiettare che la vita, fuori, i voti li dà eccome, e che abituarsi presto è un favore. È l'argomento più serio, e contiene una parte di verità. Nessuno però chiede a un chirurgo di imparare durante l'operazione: ci sono momenti per provare e momenti per dimostrare. La scuola li confonde troppo spesso.\n\nNe consegue una proposta modesta: valutare meno volte, e meglio, avvisando prima. In tutte le altre ore l'errore dovrebbe essere quello che è, cioè la traccia di qualcuno che ci stava provando."),
    ("Ritratto di un mestiere",
     "Fai il ritratto di una persona attraverso il suo lavoro: un gesto che ripete, una frase che dice sempre, un'abitudine. Non dire che è brava, paziente o simpatica: fallo capire.",
     ["C'è un gesto preciso, descritto bene", "Si sente la sua voce, almeno una volta", "Non ho usato aggettivi che giudicano", "L'ultima immagine riassume la persona"],
     [("Ha un modo tutto suo di…", "They have their own way of…"), ("Non c'è verso di…", "There's no way of…"), ("Come se niente fosse", "As if it were nothing")],
     "Il signor Amedeo consegna la posta nel nostro quartiere e ha un modo tutto suo di suonare: due colpi brevi per le bollette, uno lungo per tutto il resto. Con gli anni abbiamo imparato ad aprire più volentieri a quello lungo.\n\nNon guarda mai gli indirizzi. Prende le buste, le tiene un attimo in mano, come si fa con un frutto, e le infila nella cassetta giusta. Quando è arrivata una lettera per «la signora con il cane bianco, terzo piano», l'ha portata alla persona giusta, che nel frattempo aveva cambiato casa e cane.\n\nSe gli si chiede come sta, risponde sempre: «In ritardo». Poi si ferma dieci minuti. Non c'è verso di fargli accettare un caffè, perché dice che, se cominciasse, dovrebbe accettarli tutti; in compenso sa chi ha il figlio lontano, e a dicembre passa due volte.\n\nIl mese scorso la signora del quinto piano aspettava l'esito di un esame. Amedeo non ha suonato. Ha salito a piedi cinque piani con la busta in mano, ha bussato e si è seduto sulle scale. «Faccia con calma,» le ha detto «tanto sono in ritardo.»"),
]

VOCAB = [
    ("a margine", "in the margin", "Ha lasciato due domande a margine."),
    ("fare la morale", "to preach", "Non voglio farti la morale."),
    ("i conti non tornano", "the figures don't add up", "Ho ricontrollato, ma i conti non tornano."),
    ("fatto sta che", "the fact is that", "Fatto sta che nessuno ci ha avvisati."),
    ("come se niente fosse", "as if nothing had happened", "È tornato al lavoro come se niente fosse."),
    ("non c'è verso di", "there's no way of", "Non c'è verso di convincerla."),
    ("suscitare", "to arouse, to provoke", "La proposta ha suscitato molte critiche."),
    ("obiettare", "to object", "Qualcuno potrebbe obiettare che costa troppo."),
    ("precisare", "to make clear, to specify", "Vorrei precisare una cosa."),
    ("reciproco", "mutual", "Tra loro c'è un rispetto reciproco."),
]


def words(text):
    return len([t for t in text.split() if re.search(r"\w", t)])


def lesson(n, title, prompt, points, phrases, model):
    lid = f"{UNIT}-l{n}"
    count = words(model)
    assert LOW <= count <= HIGH, (lid, title, count)
    return {
        "id": lid,
        "title": title,
        "minutes": 20,
        "goal": "Scrivere un testo che qualcuno avrebbe voglia di leggere fino in fondo.",
        "takeaway": "Lascia riposare il testo un giorno, poi rileggilo ad alta voce e taglia.",
        "exercises": [
            {"type": "grammar_note", "topic": "", "id": f"{lid}-e01", "title": "Tre frasi utili",
             "body": "Prima di scrivere, decidi **chi legge** e che cosa deve restargli. *Three phrases you can use:*",
             "examples": [{"it": it, "en": en} for it, en in phrases]},
            {"type": "free_write", "id": f"{lid}-e02", "instruction": f"Scrivi il testo ({LOW}–{HIGH} parole).", "prompt": prompt,
             "minWords": LOW, "checklist": points + [f"{LOW}–{HIGH} parole"], "modelAnswer": model},
        ],
    }


def main():
    lessons = [lesson(i + 1, *task) for i, task in enumerate(TASKS)]
    title = "Una traccia a settimana: C1"
    data = {
        "id": UNIT, "level": "SCR", "title": title,
        "objective": "Alla fine dell'unità hai scritto dieci testi di genere diverso, ognuno con una voce e un lettore preciso.",
        "grammarFocus": "Tono, punto di vista, ironia, concessione e obiezione, descrizione per particolari.",
        "remedialUnitIds": ["c1-14"],
        "vocabulary": [{"it": it, "en": en, "example": ex} for it, en, ex in VOCAB],
        "grammarTips": [],
        "lessons": lessons,
    }
    (ASSETS / "units" / f"{UNIT}.json").write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    path = ASSETS / "course.json"
    course = json.loads(path.read_text(encoding="utf-8"))
    if not any(l["id"] == "SCR" for l in course["levels"]):
        course["levels"].append({"id": "SCR", "title": "Laboratorio di scrittura", "foundation": True,
                                 "description": "Writing tasks for C1, one a week: a different kind of text each time, with useful phrases and a model. Always open."})
    if not any(m["id"] == "scr-c1" for m in course["modules"]):
        course["modules"].append({"id": "scr-c1", "level": "SCR", "title": "Scrittura C1", "description": "Livello C1."})
    course["units"] = [u for u in course["units"] if u["id"] != UNIT]
    course["units"].append({"id": UNIT, "level": "SCR", "order": 1, "title": title,
                            "summary": "Ten writing tasks (150 to 200 words): an open letter, a portrait, ironic instructions, two sides of a quarrel and more, each with a model.",
                            "available": True, "module": "scr-c1"})
    path.write_text(json.dumps(course, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
