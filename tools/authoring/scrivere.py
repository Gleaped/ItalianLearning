#!/usr/bin/env python3
"""Writes the weekly writing tasks for CELI 3 part B: units celi-16 (B.1) and celi-17 (B.2).

Each task is one lesson: three useful phrases, then the text to write, with points to cover and a
model answer. The models never show the writer's gender, so they fit every learner.
Run from the repository root: python3 -B tools/authoring/scrivere.py
"""
import json
import re
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[2] / "app/src/main/assets/course"

# title, prompt, points to cover, phrases (it, en), model
B1 = [
    ("Un oggetto a cui tieni",
     "Descrivi un oggetto a cui tieni molto. Racconta come l'hai avuto, che cosa ti ricorda e perché non lo daresti via.",
     ["Descrivi l'oggetto", "Racconta come l'hai avuto", "Spiega che cosa ti ricorda", "Di' perché non lo daresti via"],
     [("Ci tengo molto.", "It means a lot to me."), ("Mi ricorda il periodo in cui…", "It reminds me of the time when…"), ("Non lo cambierei con nient'altro.", "I wouldn't swap it for anything else.")],
     "Sulla mia scrivania c'è una vecchia caffettiera di alluminio, piccola e un po' ammaccata. Non fa più il caffè da anni, ma è l'oggetto a cui tengo di più.\n\nMe l'ha regalata mia nonna quando ho lasciato la casa dei miei genitori. Diceva che in una casa nuova la prima cosa che deve entrare è il profumo del caffè. All'inizio la usavo ogni mattina, poi il manico si è rotto e ne ho comprata un'altra. Quella vecchia, però, non ho mai avuto il coraggio di buttarla.\n\nQuando la guardo, mi ricordo delle domeniche in cucina: la radio accesa, il pane sul tavolo, mia nonna che raccontava sempre le stesse storie. Credo che gli oggetti servano anche a questo, cioè a tenere vicino chi abita lontano o non c'è più.\n\nPotrei comprarne una nuova con pochi euro. Tuttavia, se qualcuno me ne offrisse mille per questa, direi di no: certe cose non hanno prezzo."),
    ("Il quartiere che cambia",
     "Come è cambiato negli ultimi anni il posto in cui vivi? Descrivi com'era prima, che cosa è migliorato e che cosa invece ti manca.",
     ["Descrivi com'era prima", "Di' che cosa è migliorato", "Di' che cosa ti manca", "Concludi con una tua opinione"],
     [("Fino a qualche anno fa…", "Until a few years ago…"), ("Rispetto a prima…", "Compared with before…"), ("Mi manca il fatto che…", "I miss the fact that…")],
     "Fino a dieci anni fa il mio quartiere era una zona tranquilla, quasi un paese dentro la città. C'erano una macelleria, due bar e un'edicola, e ci si conosceva tutti.\n\nPoi è arrivata la metropolitana e molte cose sono cambiate. Alcune in meglio, senza dubbio: adesso raggiungo il centro in quindici minuti, le strade sono più illuminate e al posto di un parcheggio abbandonato c'è un giardino dove i bambini giocano fino a tardi.\n\nD'altra parte, gli affitti sono aumentati e diverse famiglie si sono trasferite altrove. Anche l'edicola ha chiuso e al suo posto hanno aperto un locale che cambia nome ogni sei mesi. Mi manca il fatto che la mattina qualcuno mi chiedesse come stavo, prima ancora di vendermi il giornale.\n\nNel complesso penso che il quartiere sia migliorato. Sarebbe bello, però, che il comune aiutasse i piccoli negozi: sono loro che trasformano una strada in un posto in cui vivere."),
    ("Il telefono a tavola",
     "Molte persone usano il telefono anche a tavola o mentre parlano con gli amici. Che cosa ne pensi? Racconta un'esperienza e proponi una soluzione.",
     ["Presenta il problema", "Racconta un'esperienza", "Esprimi la tua opinione", "Proponi una soluzione"],
     [("Ormai è normale che…", "By now it's normal that…"), ("Mi dà fastidio quando…", "It bothers me when…"), ("Basterebbe…", "It would be enough to…")],
     "Ormai è normale vedere al ristorante quattro amici seduti allo stesso tavolo, ognuno con gli occhi sul proprio telefono. Non credo che il telefono sia un nemico, ma a tavola preferirei non vederlo.\n\nQualche mese fa ho cenato con una persona che non incontravo da molto tempo. Avevamo mille cose da dirci, eppure ogni due minuti arrivava un messaggio e lei rispondeva. Alla fine della serata avevo l'impressione di aver parlato con una persona che si trovava altrove.\n\nÈ vero che il telefono può anche aiutare una conversazione: si mostra una foto, si cerca il titolo di un film che nessuno ricorda. Tuttavia, chi ci sta davanti merita la nostra attenzione.\n\nSecondo me basterebbe una regola semplice. A casa mia abbiamo messo un cestino all'ingresso: prima di cena lasciamo lì i telefoni. All'inizio sembrava strano, adesso è il momento più piacevole della giornata."),
    ("Un errore utile",
     "Racconta un errore che hai fatto e che ti ha insegnato qualcosa. Che cosa è successo, come hai rimediato e che cosa faresti oggi?",
     ["Racconta che cosa è successo", "Spiega come hai rimediato", "Di' che cosa hai imparato", "Di' che cosa faresti oggi"],
     [("Ho dato per scontato che…", "I took it for granted that…"), ("Per fortuna…", "Luckily…"), ("Se potessi tornare indietro…", "If I could go back…")],
     "Alcuni anni fa ho organizzato una festa a sorpresa per il compleanno di una mia collega. Avevo pensato a tutto: la torta, la musica, il regalo. Avevo dimenticato soltanto una cosa, cioè di controllare la data.\n\nIl venerdì sera eravamo in venti, al buio, nel suo salotto. Quando la porta si è aperta abbiamo gridato «Auguri!», e lei ci ha guardato a lungo in silenzio. Il suo compleanno era il mese dopo: avevo letto male un messaggio e avevo dato per scontato che fosse giusto.\n\nPer fortuna è scoppiata a ridere e abbiamo festeggiato lo stesso. Il mese seguente le ho portato un'altra torta, questa volta nel giorno giusto.\n\nDa quella sera ho imparato a fare una domanda in più, anche quando mi sembra inutile. Se potessi tornare indietro, chiederei conferma a sua sorella; ma forse, in quel caso, oggi non avremmo una storia così bella da raccontare."),
    ("Lavorare meno, vivere meglio?",
     "In alcuni Paesi si prova la settimana lavorativa di quattro giorni. Quali sono, secondo te, i vantaggi e gli svantaggi? Come useresti il giorno libero?",
     ["Presenta il tema", "Indica almeno un vantaggio", "Indica almeno uno svantaggio", "Di' come useresti il giorno libero"],
     [("Da un lato… dall'altro…", "On the one hand… on the other…"), ("A patto che…", "Provided that…"), ("Ne approfitterei per…", "I'd use it to…")],
     "Negli ultimi anni si parla molto della settimana di quattro giorni. Alcune aziende l'hanno già provata e pare che i risultati siano buoni.\n\nDa un lato i vantaggi sono evidenti. Chi riposa di più lavora meglio, si ammala meno e ha tempo per la famiglia. Inoltre, con un giorno in meno di viaggi, diminuirebbero anche il traffico e l'inquinamento.\n\nDall'altro lato non tutti i mestieri sono uguali. In un ospedale o in un negozio qualcuno deve pur esserci anche il venerdì, e una piccola impresa potrebbe avere difficoltà ad assumere altre persone. C'è poi il rischio che si lavori lo stesso numero di ore in meno giorni, con più stress.\n\nPersonalmente sono a favore, a patto che lo stipendio resti lo stesso. Ne approfitterei per seguire un corso di ceramica e per fare la spesa con calma, quando i negozi sono vuoti. Il tempo, dopotutto, è l'unica cosa che non si può comprare."),
    ("Un viaggio senza aereo",
     "Hai mai fatto un viaggio lento, in treno, in bicicletta o a piedi? Raccontalo, oppure descrivi quello che ti piacerebbe fare. Che cosa si guadagna viaggiando lentamente?",
     ["Racconta o descrivi il viaggio", "Parla di un momento particolare", "Di' che cosa si guadagna", "Indica anche una difficoltà"],
     [("Ci abbiamo messo due giorni.", "It took us two days."), ("Ne è valsa la pena.", "It was worth it."), ("Il bello è che…", "The good thing is that…")],
     "Due estati fa ho deciso di andare in Sicilia in treno invece che in aereo. Tutti mi dicevano che era una follia: ci avrei messo quasi un giorno intero.\n\nÈ stato invece uno dei viaggi più belli che abbia mai fatto. Dal finestrino ho visto le colline diventare montagne e poi, all'improvviso, il mare. Il momento più sorprendente è stato lo Stretto di Messina, dove il treno sale sulla nave. Sul ponte ho conosciuto un signore che tornava a casa dopo trent'anni e che piangeva e rideva insieme.\n\nChi viaggia lentamente ha il tempo di accorgersi delle cose: come cambiano gli accenti, i colori, perfino il pane. In aereo si arriva; in treno si viaggia.\n\nCerto, bisogna avere pazienza. Il condizionatore non funzionava e abbiamo avuto due ore di ritardo. Ne è valsa comunque la pena, e la prossima volta vorrei arrivare fino a Palermo in bicicletta. O almeno provarci."),
    ("Imparare da grandi",
     "Si può imparare qualcosa di nuovo a qualsiasi età? Racconta che cosa hai imparato da adulto o da adulta, quali difficoltà hai avuto e che consiglio daresti a chi comincia.",
     ["Esprimi la tua opinione", "Racconta che cosa hai imparato", "Parla delle difficoltà", "Da' un consiglio"],
     [("Non è mai troppo tardi per…", "It's never too late to…"), ("All'inizio facevo fatica a…", "At first I struggled to…"), ("A chi comincia direi di…", "To anyone starting out I'd say…")],
     "Si dice spesso che i bambini imparino tutto più in fretta. Forse è vero, ma credo che non sia mai troppo tardi per cominciare.\n\nA quarant'anni ho iniziato a nuotare. Da piccoli, nella mia famiglia, nessuno andava al mare e l'acqua mi faceva paura. Nelle prime lezioni facevo fatica perfino a mettere la testa sotto, mentre nella corsia accanto bambini di sei anni si tuffavano ridendo. Più di una volta ho pensato di smettere.\n\nLa mia istruttrice, però, aveva una pazienza infinita. Mi ripeteva che gli adulti imparano peggio solo quando hanno paura di fare brutta figura. Aveva ragione: appena ho smesso di guardare gli altri, ho cominciato a galleggiare.\n\nOggi faccio venti vasche due volte alla settimana. A chi comincia direi di scegliere un obiettivo piccolo e di non confrontarsi con nessuno. E soprattutto di ridere dei propri errori, perché chi ride respira meglio, anche in acqua."),
    ("La cucina di casa",
     "Il cibo racconta chi siamo. Parla di un piatto importante per la tua famiglia o per il tuo Paese: quando si prepara, chi lo cucina e che valore ha per te.",
     ["Descrivi il piatto", "Di' quando si prepara e chi lo cucina", "Racconta un ricordo", "Spiega che valore ha per te"],
     [("Si prepara in occasione di…", "It's made for…"), ("La ricetta passa di mano in mano.", "The recipe is handed down."), ("Appena ne sento il profumo…", "As soon as I smell it…")],
     "Nella mia famiglia il piatto più importante è una semplice zuppa di verdure con il pane. Non è elegante e in un ristorante forse nessuno la ordinerebbe, ma per noi significa che siamo tutti a casa.\n\nSi prepara il primo giorno freddo dell'autunno. Un tempo la cucinava mio nonno, che non permetteva a nessuno di avvicinarsi alla pentola. Diceva che il segreto era non avere fretta: la zuppa deve bollire piano per almeno tre ore. Una volta l'ho aiutato di nascosto aggiungendo del sale; ne aveva già messo anche lui, e quella sera abbiamo bevuto molta acqua.\n\nAdesso tocca a me prepararla. Ho la sua ricetta, scritta a matita su un foglio macchiato, ma non viene mai uguale alla sua.\n\nAppena ne sento il profumo, torno in quella cucina. Per questo credo che una ricetta non sia solo un elenco di ingredienti: è un modo di volersi bene."),
    ("Comprare di meno",
     "Oggi compriamo molte cose che usiamo poco. Sei d'accordo? Spiega le cause del problema, racconta le tue abitudini e proponi qualche cambiamento.",
     ["Di' se sei d'accordo", "Spiega le cause", "Racconta le tue abitudini", "Proponi un cambiamento"],
     [("Il punto è che…", "The point is that…"), ("Cerco di fare a meno di…", "I try to do without…"), ("Invece di buttare…", "Instead of throwing away…")],
     "Basta aprire un armadio per rendersi conto che compriamo troppo. Sono d'accordo con chi lo dice, anche perché il primo armadio pieno è il mio.\n\nLe cause sono diverse. I prezzi bassi ci fanno credere di risparmiare, mentre la pubblicità ci convince che la cosa nuova sia sempre migliore. Il punto è che un vestito da dieci euro, messo una volta sola, costa più di uno buono che dura anni.\n\nDa qualche tempo provo a cambiare. Prima di comprare qualcosa aspetto una settimana: se dopo sette giorni la desidero ancora, la prendo. Il più delle volte me ne dimentico. Inoltre, porto a riparare le scarpe invece di buttarle.\n\nNon penso, però, che la responsabilità sia soltanto nostra. Le aziende dovrebbero produrre oggetti che si possano aggiustare, e nelle scuole si potrebbe insegnare a cucire un bottone. Sono piccole cose, eppure un armadio mezzo vuoto dà una sensazione sorprendente di libertà."),
    ("Chi aiuta gli altri",
     "Conosci qualcuno che fa volontariato, o lo hai fatto anche tu? Racconta questa esperienza e spiega perché, secondo te, aiutare gli altri è importante.",
     ["Presenta la persona o l'attività", "Racconta un episodio", "Spiega perché è importante", "Concludi con una riflessione"],
     [("Mettere a disposizione il proprio tempo", "To offer one's own time"), ("Mi ha colpito il fatto che…", "What struck me was that…"), ("Si riceve più di quanto si dia.", "You receive more than you give.")],
     "Una mia vicina di casa, Teresa, ha settantadue anni e ogni sabato mattina insegna italiano a chi è arrivato da poco nella nostra città. Non era insegnante: lavorava alle poste. Dice che per spiegare una lingua bastano la pazienza e una buona scorta di biscotti.\n\nUn sabato l'ho accompagnata. Nella sala c'erano una quindicina di persone di tutte le età. Mi ha colpito il fatto che nessuno avesse vergogna di sbagliare: quando un ragazzo ha detto «ho venti anni di fame», hanno riso tutti, lui per primo.\n\nSecondo me aiutare gli altri è importante per due motivi. Innanzitutto, risolve problemi concreti a cui le istituzioni non sempre arrivano. In secondo luogo, ci fa conoscere persone che altrimenti non incontreremmo mai.\n\nNon tutti hanno il tempo di Teresa, è vero. Se però ognuno offrisse anche solo un'ora al mese, le nostre città sarebbero molto diverse. E poi, come dice lei, si riceve più di quanto si dia."),
    ("Leggere sulla carta o sullo schermo",
     "Preferisci leggere sulla carta o su uno schermo? Confronta i due modi di leggere, racconta le tue abitudini e di' se pensi che i libri di carta scompariranno.",
     ["Confronta carta e schermo", "Racconta le tue abitudini", "Di' che cosa preferisci e perché", "Fai una previsione"],
     [("A seconda di…", "Depending on…"), ("Quanto a…", "As for…"), ("Dubito che…", "I doubt that…")],
     "Leggo molto, sia sulla carta sia sullo schermo, e a seconda del momento preferisco l'una o l'altro.\n\nLo schermo è comodo. In viaggio porto con me cento romanzi che non pesano nulla, posso ingrandire le lettere e cercare subito una parola che non conosco. Per le notizie del giorno, poi, è ormai la soluzione più naturale.\n\nQuanto ai romanzi, però, non c'è confronto. Sulla carta mi concentro meglio, forse perché un libro non riceve messaggi. Mi piace anche prestarlo: qualche mese fa un'amica me ne ha restituito uno pieno di note a matita, ed è stato come leggerlo una seconda volta insieme a lei.\n\nDubito che i libri di carta scompaiano. Anche quando è arrivata la televisione si diceva che la radio sarebbe morta, eppure la ascoltiamo ancora. Probabilmente impareremo a usare entrambi: lo schermo per sapere, la carta per ricordare."),
    ("Una persona che ammiri",
     "Parla di una persona che ammiri, famosa o no. Descrivila, racconta un episodio che la rappresenta e spiega che cosa hai imparato da lei.",
     ["Descrivi la persona", "Racconta un episodio", "Spiega perché la ammiri", "Di' che cosa hai imparato"],
     [("È una persona che…", "They're someone who…"), ("Non si è mai dato per vinto.", "He never gave up."), ("Grazie a lui ho capito che…", "Thanks to him I realised that…")],
     "La persona che ammiro di più non è famosa. Si chiama Osvaldo e per quarant'anni ha guidato l'autobus numero sette, quello che prendevo per andare a scuola.\n\nEra un uomo alto, con una voce profonda e un cappello blu che portava anche d'estate. Conosceva per nome quasi tutti i passeggeri e sapeva chi aveva un esame o chi cercava lavoro.\n\nRicordo soprattutto una mattina di neve. La strada era bloccata e l'autobus non poteva andare avanti. Osvaldo avrebbe potuto aspettare al caldo; invece è sceso, ha accompagnato a piedi una signora anziana fino all'ospedale e poi è tornato da noi con una borsa di cornetti.\n\nLo ammiro perché faceva un lavoro normale in modo straordinario. Grazie a lui ho capito che non serve un ruolo importante per essere importanti per qualcuno. Quando ho una giornata difficile, penso alla neve e ai cornetti, e cerco di fare anch'io un pezzo di strada in più."),
]

B2 = [
    ("Il corso annullato",
     "Ti sei iscritto o iscritta a un corso di fotografia, ma il giorno prima dell'inizio hai saputo che è stato annullato. Scrivi alla scuola: spiega la situazione, esprimi il tuo disappunto, chiedi il rimborso e informati su altri corsi.", "Lei",
     ["Spiega la situazione", "Esprimi il tuo disappunto", "Chiedi il rimborso", "Informati su altri corsi"],
     [("Con mia grande sorpresa…", "To my great surprise…"), ("Le chiedo pertanto…", "I therefore ask you…"), ("Resto in attesa di un Suo riscontro.", "I look forward to your reply.")],
     "Gentile direttrice,\n\navevo prenotato con entusiasmo un posto nel Suo corso di fotografia del giovedì. Con mia grande sorpresa, ieri sera ho ricevuto un messaggio in cui si comunicava che il corso era stato annullato.\n\nCapisco gli imprevisti; avrei tuttavia preferito saperlo con qualche giorno di anticipo, dato che avevo già chiesto un permesso al lavoro.\n\nLe chiedo pertanto il rimborso della quota di centoventi euro, versata il tre marzo. Vorrei inoltre sapere se in primavera sono previsti altri corsi serali, perché l'argomento continua a interessarmi molto.\n\nResto in attesa di un Suo riscontro.\n\nCordiali saluti"),
    ("Un invito da rifiutare",
     "Un amico italiano ti ha invitato al suo matrimonio, ma quel giorno non puoi andare. Scrivigli: ringrazialo, spiega perché non puoi, di' che ti dispiace e proponi un altro modo per festeggiare insieme.", "tu",
     ["Ringrazia e fai gli auguri", "Spiega perché non puoi", "Di' che ti dispiace", "Proponi un'alternativa"],
     [("Non sai quanto mi dispiace.", "You don't know how sorry I am."), ("Purtroppo proprio quel giorno…", "Unfortunately on that very day…"), ("Che ne dici se…?", "How about if…?")],
     "Caro Davide,\n\nche bella notizia! Ho letto il tuo invito tre volte, con un sorriso enorme, e faccio a te e a Irene i miei auguri più sinceri.\n\nPurtroppo proprio quel sabato devo sostenere un esame che aspetto da un anno e che non posso spostare. Non sai quanto mi dispiace: avrei voluto vederti ballare, visto che dici sempre di non saperlo fare!\n\nChe ne dici se venissi a trovarvi il mese dopo, quando tornate dal viaggio? Potrei cucinare io e voi mi mostrereste tutte le foto, anche quelle brutte.\n\nVi penserò tantissimo. Un abbraccio forte a tutti e due"),
    ("Il vicino e la musica",
     "Il tuo vicino suona la batteria fino a tardi. Scrivigli un messaggio cortese: presentati, spiega il problema, riconosci le sue ragioni e proponi un compromesso.", "Lei",
     ["Presentati", "Spiega il problema", "Riconosci le sue ragioni", "Proponi un compromesso"],
     [("Mi permetto di scriverLe…", "I'm taking the liberty of writing to you…"), ("Mi rendo conto che…", "I realise that…"), ("Potremmo metterci d'accordo su…", "We could agree on…")],
     "Gentile signor Neri,\n\nabito al secondo piano, proprio sotto di Lei, e mi permetto di scriverLe per una questione che spero di risolvere insieme.\n\nDa settimane sento la batteria fino a mezzanotte. Mi rendo conto che per chi suona è importante esercitarsi e, a dire la verità, Lei è anche molto bravo. Io però mi alzo alle cinque e arrivo al lavoro senza aver dormito.\n\nPotremmo metterci d'accordo su un orario? Se smettesse alle dieci, per me non ci sarebbe alcun problema.\n\nSe vuole, ne parliamo davanti a un caffè. La ringrazio per la comprensione.\n\nCordiali saluti"),
    ("Cercasi volontari",
     "Hai letto che il museo della tua città cerca volontari per le visite guidate. Scrivi al museo: presentati, spiega perché ti interessa, parla delle tue esperienze e chiedi informazioni sugli orari.", "Lei",
     ["Presentati", "Spiega perché ti interessa", "Parla delle tue esperienze", "Chiedi informazioni sugli orari"],
     [("Ho letto con interesse che…", "I read with interest that…"), ("Sarei disponibile…", "I would be available…"), ("Vorrei sapere se…", "I would like to know whether…")],
     "Gentile dottoressa Amato,\n\nho letto con interesse che il museo cerca volontari per le visite guidate e vorrei propormi.\n\nLavoro in una libreria e da sempre mi appassiona la storia della nostra città. L'anno scorso ho accompagnato alcuni gruppi di turisti durante la festa del quartiere: è stata un'esperienza faticosa ma bellissima, che ripeterei volentieri. Parlo inoltre inglese e un po' di lingua dei segni.\n\nSarei disponibile il sabato e, se necessario, anche la domenica mattina. Vorrei sapere quante ore al mese sono richieste e se è prevista una formazione iniziale.\n\nLa ringrazio per l'attenzione e Le porgo cordiali saluti"),
    ("Un consiglio a un'amica",
     "Un'amica ti scrive che vorrebbe lasciare un lavoro sicuro per aprire una pasticceria, ma ha paura. Rispondile: di' che la capisci, dalle la tua opinione, proponile un passo concreto e incoraggiala.", "tu",
     ["Di' che la capisci", "Da' la tua opinione", "Proponi un passo concreto", "Incoraggiala"],
     [("Al posto tuo…", "In your place…"), ("Capisco benissimo che…", "I understand perfectly that…"), ("In ogni caso, conta su di me.", "In any case, count on me.")],
     "Cara Silvia,\n\nho letto la tua mail e capisco benissimo che tu abbia paura: lasciare uno stipendio sicuro non è uno scherzo.\n\nSecondo me, però, sarebbe un peccato rinunciare. Le tue torte sono le migliori che abbia mai mangiato, e non lo dico solo perché ti voglio bene.\n\nAl posto tuo non lascerei subito l'ufficio. Potresti chiedere di lavorare a metà tempo per sei mesi e vendere i dolci al mercato del sabato. Così capiresti se l'idea funziona, senza rischiare troppo.\n\nIn ogni caso, conta su di me: assaggio tutto gratis! Fammi sapere che cosa decidi.\n\nUn bacio grande"),
    ("La valigia smarrita",
     "Durante un viaggio in treno hai dimenticato una valigia. Scrivi all'ufficio oggetti smarriti: spiega dove e quando è successo, descrivi la valigia e il contenuto, chiedi che cosa devi fare e lascia un recapito.", "Lei",
     ["Di' dove e quando è successo", "Descrivi la valigia e il contenuto", "Chiedi che cosa devi fare", "Lascia un recapito"],
     [("Ho notato troppo tardi che…", "I noticed too late that…"), ("Al suo interno si trovano…", "Inside there are…"), ("Mi può contattare al numero…", "You can contact me on…")],
     "Spettabile ufficio oggetti smarriti,\n\nieri, lunedì otto maggio, ho viaggiato sul treno delle diciotto e dieci da Firenze a Bologna e ho dimenticato una valigia sopra il posto quarantadue, nella carrozza sei.\n\nÈ una valigia media, verde scuro, con un nastro giallo sul manico. Al suo interno si trovano alcuni vestiti, un libro e una cartellina con documenti di lavoro che per me sono molto importanti.\n\nVorrei sapere se è stata ritrovata e che cosa devo fare per riaverla. Potete contattarmi a qualsiasi ora al numero indicato qui sotto.\n\nVi ringrazio in anticipo per l'aiuto.\n\nDistinti saluti"),
    ("Una casa per l'estate",
     "Cerchi una casa al mare per due settimane ad agosto e hai visto un annuncio. Scrivi alla proprietaria: di' che cosa cerchi e per quante persone, chiedi il prezzo e che cosa è compreso, chiedi se puoi portare un animale.", "Lei",
     ["Di' che cosa cerchi e per quante persone", "Chiedi il prezzo e che cosa è compreso", "Chiedi se puoi portare un animale", "Chiudi in modo adeguato"],
     [("Ho visto il Suo annuncio e…", "I've seen your advert and…"), ("Le spese sono comprese?", "Are bills included?"), ("Le sarei riconoscente se potesse…", "I'd be grateful if you could…")],
     "Gentile signora Conti,\n\nho visto il Suo annuncio e la casa vicino alla spiaggia mi sembra perfetta. Siamo in quattro, due adulti e due bambini, e vorremmo prenderla dal cinque al diciannove agosto.\n\nPotrebbe indicarmi il prezzo per le due settimane e dirmi se sono comprese le spese e la biancheria? Avremmo anche bisogno di un posto auto, qualora fosse possibile.\n\nInfine, una domanda per noi fondamentale: accetta gli animali? Abbiamo un cane anziano e tranquillissimo, che dorme quasi tutto il giorno.\n\nLa ringrazio e spero di ricevere presto una Sua risposta.\n\nCordiali saluti"),
    ("Scusa il ritardo",
     "Hai dimenticato di restituire un libro prezioso a un'amica, e ora si è rovinato. Scrivile: racconta che cosa è successo, chiedi scusa, proponi di rimediare e invitala a incontrarvi.", "tu",
     ["Racconta che cosa è successo", "Chiedi scusa", "Proponi di rimediare", "Invitala a incontrarvi"],
     [("Devo confessarti una cosa.", "I have to confess something."), ("È tutta colpa mia.", "It's all my fault."), ("Vorrei farmi perdonare.", "I'd like to make it up to you.")],
     "Cara Agnese,\n\ndevo confessarti una cosa. Ti ricordi il libro di poesie di tuo padre che mi avevi prestato a Natale? Domenica l'ho lasciato sul balcone e nella notte è piovuto. Le pagine sono ancora leggibili, ma la copertina è rovinata.\n\nÈ tutta colpa mia e mi vergogno moltissimo, anche perché so quanto ci tieni. Ho già parlato con una signora che restaura libri antichi: dice che può sistemarlo in due settimane. Naturalmente pago io.\n\nVorrei farmi perdonare, almeno un po'. Vieni a cena da me venerdì? Così te lo spiego guardandoti negli occhi.\n\nScusami ancora. Un abbraccio"),
    ("La pista ciclabile",
     "Il comune vuole eliminare la pista ciclabile della tua via per fare un parcheggio. Scrivi al sindaco: esprimi la tua opinione, porta due argomenti, riconosci il problema dei parcheggi e fai una proposta.", "Lei",
     ["Esprimi la tua opinione", "Porta due argomenti", "Riconosci il problema dei parcheggi", "Fai una proposta"],
     [("Ho appreso dal giornale che…", "I learnt from the paper that…"), ("Non nego che…", "I don't deny that…"), ("La invito a…", "I invite you to…")],
     "Egregio signor sindaco,\n\nho appreso dal giornale che il comune intende eliminare la pista ciclabile di via Garibaldi, e desidero esprimere il mio disaccordo.\n\nOgni mattina decine di studenti la usano per andare a scuola in sicurezza. Inoltre, chi va in bicicletta non occupa parcheggi e non inquina: togliere la pista significherebbe avere più auto, non meno.\n\nNon nego che trovare posto in centro sia difficile. Si potrebbe però aprire la sera il cortile della vecchia caserma, che oggi resta vuoto.\n\nLa invito a parlarne con i residenti prima di prendere una decisione definitiva.\n\nDistinti saluti"),
    ("Ospiti in arrivo",
     "Un amico italiano verrà per la prima volta nella tua città, ma tu sarai via per i primi due giorni. Scrivigli: spiega la situazione, digli come arrivare e dove trovare le chiavi, consigliagli che cosa fare e di' quando torni.", "tu",
     ["Spiega la situazione", "Di' come arrivare e dove sono le chiavi", "Consiglia che cosa fare", "Di' quando torni"],
     [("Fai come se fossi a casa tua.", "Make yourself at home."), ("Le chiavi le ha…", "… has the keys."), ("Non perderti…", "Don't miss…")],
     "Ciao Lorenzo,\n\nnon vedo l'ora di averti qui! C'è solo un piccolo problema: fino a sabato sera sarò via per lavoro, quindi i primi due giorni dovrai cavartela senza di me.\n\nDall'aeroporto prendi il treno e scendi alla stazione centrale; casa mia è a cinque minuti a piedi. Le chiavi le ha la signora Rosa, al bar sotto casa: basta che tu le dica il mio nome.\n\nVenerdì non perderti il mercato lungo il fiume, e se piove vai al museo della scienza.\n\nIl frigorifero è pieno: fai come se fossi a casa tua. Sabato si cena insieme!\n\nA prestissimo"),
    ("Un servizio eccellente",
     "Durante una vacanza in Italia hai avuto un problema e il personale dell'albergo ti ha aiutato moltissimo. Scrivi al direttore: racconta che cosa è successo, elogia una persona in particolare, ringrazia e fai un piccolo suggerimento.", "Lei",
     ["Racconta che cosa è successo", "Elogia una persona in particolare", "Ringrazia", "Fai un piccolo suggerimento"],
     [("Desidero ringraziarLa per…", "I wish to thank you for…"), ("Senza il suo aiuto…", "Without their help…"), ("Mi permetto un solo suggerimento:", "Allow me just one suggestion:")],
     "Gentile direttore,\n\nla settimana scorsa ho soggiornato nel Suo albergo e desidero raccontarLe un episodio.\n\nLa seconda notte mio figlio ha avuto la febbre alta. Il portiere di notte, il signor Marchetti, ha chiamato subito un medico, ci ha accompagnato in farmacia con la sua macchina e la mattina dopo ha perfino portato in camera una spremuta. Senza il suo aiuto non avremmo saputo che cosa fare.\n\nMi permetto un solo suggerimento: sarebbe utile lasciare in camera i numeri di emergenza, scritti anche in inglese.\n\nVi ringrazio di cuore. Torneremo senz'altro.\n\nCordiali saluti"),
    ("Cambiare turno",
     "Lavori in un ristorante e fra due settimane hai bisogno di tre giorni liberi. Scrivi alla responsabile: fai la richiesta, spiega il motivo, proponi chi può sostituirti e mostrati disponibile a recuperare.", "Lei",
     ["Fai la richiesta", "Spiega il motivo", "Proponi chi può sostituirti", "Mostrati disponibile a recuperare"],
     [("Avrei bisogno di…", "I would need…"), ("Ne ho già parlato con…", "I've already talked about it with…"), ("Qualora non fosse possibile…", "Should that not be possible…")],
     "Gentile signora Ferrante,\n\navrei bisogno di tre giorni liberi, da venerdì ventidue a domenica ventiquattro ottobre. Mia sorella si trasferisce all'estero e vorrei aiutarla con il trasloco e salutarla con calma.\n\nMi rendo conto che nel fine settimana c'è molto lavoro. Per questo ne ho già parlato con Tommaso, che potrebbe sostituirmi venerdì e sabato, mentre per la domenica si è offerta Giulia.\n\nNaturalmente recupererei volentieri i turni la settimana successiva, anche la sera. Qualora non fosse possibile avere tutti e tre i giorni, mi basterebbero il sabato e la domenica.\n\nLa ringrazio per la comprensione.\n\nCordiali saluti"),
]


def words(text):
    return len([t for t in text.split() if re.search(r"\w", t)])


def lesson(unit, n, title, prompt, points, phrases, model, task, low, high, how):
    lid = f"{unit}-l{n}"
    count = words(model)
    assert low <= count <= high, (lid, title, count)
    return {
        "id": lid,
        "title": title,
        "minutes": 20 if task == "B.1" else 15,
        "exercises": [
            {"type": "grammar_note", "topic": "", "id": f"{lid}-e01", "title": "Tre frasi utili",
             "body": "Prima di scrivere, fai una **scaletta** di due minuti. *Three phrases you can use:*",
             "examples": [{"it": it, "en": en} for it, en in phrases]},
            {"type": "free_write", "id": f"{lid}-e02", "instruction": f"Prova {task}. {how}", "prompt": prompt,
             "minWords": low, "checklist": points + [f"{low}–{high} parole"], "modelAnswer": model},
        ],
    }


def unit(uid, title, objective, focus, lessons, tips, vocabulary):
    data = {"id": uid, "level": "CELI3", "title": title, "objective": objective, "grammarFocus": focus,
            "remedialUnitIds": ["celi-04"], "vocabulary": vocabulary, "grammarTips": tips, "lessons": lessons}
    (ASSETS / "units" / f"{uid}.json").write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n")


def main():
    ones = [lesson("celi-16", i + 1, t, p, pts, ph, m, "B.1", 120, 180, "Scrivi la composizione (120–180 parole).") for i, (t, p, pts, ph, m) in enumerate(B1)]
    twos = [lesson("celi-17", i + 1, t, p + f" (Usa il {r}.)", pts, ph, m, "B.2", 80, 100, "Scrivi la lettera o l'e-mail (80–100 parole).") for i, (t, p, r, pts, ph, m) in enumerate(B2)]
    vocab = lambda rows: [{"it": it, "en": en, "example": ex} for it, en, ex in rows]
    unit("celi-16", "Una traccia a settimana: composizioni",
         "Alla fine dell'unità scrivi con sicurezza una composizione B.1 di 120–180 parole che svolge tutti i punti della traccia.",
         "Connettivi, tempi del racconto, congiuntivo dopo i verbi d'opinione.", ones,
         [{"id": "celi-16-t1", "rule": "Un paragrafo, un'idea", "tip": "Un paragrafo per ogni punto della traccia: chi legge li trova subito, e tu non ne dimentichi nessuno.",
           "example": {"it": "Da un lato… Dall'altro… Personalmente…", "en": "On the one hand… On the other… Personally…"},
           "challenge": {"type": "gap_fill", "sentence": "Sono a favore, a patto che lo stipendio ___ (restare) lo stesso.", "answers": ["resti", "restasse"]}}],
         vocab([("tenerci a qualcosa", "to care about something", "Ci tengo molto a questo libro."), ("dare per scontato", "to take for granted", "Ho dato per scontato che fosse aperto."),
                ("fare a meno di", "to do without", "Non posso fare a meno del caffè."), ("ne vale la pena", "it's worth it", "È lontano, ma ne vale la pena."),
                ("a patto che", "provided that", "Vengo, a patto che guidi tu."), ("darsi per vinti", "to give up", "Non si è mai dato per vinto.")]))
    unit("celi-17", "Una traccia a settimana: lettere ed e-mail",
         "Alla fine dell'unità scrivi con sicurezza una lettera o un'e-mail B.2 di 80–100 parole con il registro giusto.",
         "Registro formale e informale, richieste cortesi, formule di apertura e chiusura.", twos,
         [{"id": "celi-17-t1", "rule": "Tu o Lei, fino alla fine", "tip": "Scegli il registro dalla prima riga e controlla ogni pronome quando rileggi.",
           "example": {"it": "La ringrazio per la comprensione.", "en": "Thank you for your understanding. (formal)"},
           "challenge": {"type": "error_correction", "sentence": "Gentile signora, ti ringrazio per la risposta.", "answers": ["Gentile signora, La ringrazio per la risposta.", "Gentile signora, la ringrazio per la risposta."]}}],
         vocab([("il rimborso", "refund", "Vorrei chiedere il rimborso."), ("il recapito", "contact details", "Le lascio il mio recapito."),
                ("mettersi d'accordo", "to come to an agreement", "Ci siamo messi d'accordo sull'orario."), ("qualora", "should, if (formal)", "Qualora non fosse possibile, mi scriva."),
                ("il riscontro", "reply (formal)", "Attendo un Suo riscontro."), ("farsi perdonare", "to make up for something", "Vorrei farmi perdonare.")]))
    path = ASSETS / "course.json"
    raw = path.read_text()
    course = json.loads(raw)
    course["units"] = [u for u in course["units"] if u["id"] not in ("celi-16", "celi-17")]
    at = next(i for i, u in enumerate(course["units"]) if u["id"] == "celi-15") + 1
    course["units"][at:at] = [
        {"id": "celi-16", "level": "CELI3", "order": 16, "title": "Una traccia a settimana: composizioni", "summary": "Twelve B.1 compositions (120 to 180 words), each with useful phrases, points to cover and a model answer.", "available": True, "module": "celi-m1"},
        {"id": "celi-17", "level": "CELI3", "order": 17, "title": "Una traccia a settimana: lettere", "summary": "Twelve B.2 letters and emails (80 to 100 words), formal and informal, each with useful phrases and a model answer.", "available": True, "module": "celi-m1"},
    ]
    path.write_text(json.dumps(course, ensure_ascii=False, indent=INDENT(raw)) + ("\n" if raw.endswith("\n") else ""))


def INDENT(raw):
    """Keeps the file's own indentation, so a new unit is a small change."""
    found = re.search(r"\n( +)\"", raw)
    return len(found.group(1)) if found else None


if __name__ == "__main__":
    main()
