#!/usr/bin/env python3
"""The stories of "Al bivio": you are in them, and what happens next is your choice.

Told to the reader as tu, in the present, so that nothing shows whether they are a man or a woman: no "sei arrivato",
no adjective that would have to agree with them. Run it again after a change:

    python3 -B tools/authoring/bivi.py

A page: id: (text, [(choice, page it leads to), ...]); an ending: id: (text, "its name").
"""
import json
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "app/src/main/assets/life/bivi.json"

PACCO = {
    "inizio": ("""È sabato mattina. Suonano alla porta. Un ragazzo ti dà un pacco e va via di corsa. Il pacco è grande e leggero. Fa un piccolo rumore: tic, tic, tic.

Leggi il nome: «Signora Fanti, terzo piano». Tu abiti al secondo.""",
               [("Porto subito il pacco al terzo piano.", "scale"), ("Prima ascolto bene: che cosa fa tic tic?", "ascolta")]),
    "ascolta": ("""Metti l'orecchio sul pacco. Tic, tic, tic. È un orologio? E poi un altro rumore, molto piccolo: «Cu.»

Aspetti. Niente. Poi ancora: «Cu.»

Sulla scatola c'è una scritta piccola: «Fragile. Non aprire prima del 12.» Oggi è il 10.""",
                [("Vado al terzo piano. Non è il mio pacco!", "scale"), ("Apro un po' la scatola. Solo un po'.", "apri")]),
    "apri": ("""Apri la scatola piano piano. Dentro c'è un orologio a cucù, vecchio e molto bello. L'uccellino di legno esce, ti guarda e dice: «Cu.» Poi non torna più dentro.

Adesso l'orologio non fa più tic. Silenzio.

C'è anche un biglietto: «Per Lidia. Cinquant'anni insieme. Tuo Aldo.»""",
             [("Vado dalla signora Fanti e le dico tutto.", "verita"), ("Chiudo la scatola e cerco un orologiaio.", "orologiaio")]),
    "scale": ("""Sali al terzo piano e suoni. Apre un signore anziano, in pigiama. Vede il pacco e diventa tutto rosso.

«Shh!» dice. «Mia moglie è in cucina! È un regalo per lei. Lunedì sono cinquant'anni di matrimonio. In casa non c'è un posto segreto: lei trova sempre tutto.»

Dalla cucina, una voce: «Aldo, chi è?»""",
              [("«Buongiorno, signora! Cerco un po' di zucchero!»", "zucchero"), ("«Posso tenere io il pacco fino a lunedì.»", "segreto")]),
    "zucchero": ("""La signora Lidia arriva con lo zucchero, il caffè e tre biscotti. «Si sieda! Lei è del secondo piano, vero? Non parliamo mai!»

Parlate per un'ora: dei suoi figli, del suo giardino, di un viaggio in treno nel 1974. Il signor Aldo, intanto, sta in piedi davanti al pacco e non si muove.

«Aldo,» dice lei «che cosa c'è dietro di te?»""",
                 [("«È mio! È un orologio per la mia cucina.»", "bugia"), ("Guardo il signor Aldo e non dico niente.", "scoperto")]),
    "segreto": ("""Il signor Aldo ti stringe la mano forte. «Grazie! Lunedì alle otto, va bene?»

Per due giorni il pacco sta sotto il tuo letto. Tic, tic, tic. La notte dormi poco. Domenica sera pensi: e se l'orologio è rotto? Non fa cucù da ieri.""",
                [("Apro il pacco e guardo.", "apri"), ("Non lo tocco. Lunedì è domani.", "lunedi")]),
    "bugia": ("""«Un orologio!» dice la signora Lidia. «Che bello! Mio padre aveva un orologio a cucù. Io ero bambina e parlavo con l'uccellino.»

Il signor Aldo ti guarda. Ha gli occhi lucidi.

Porti il pacco a casa tua. La sera il signor Aldo suona alla tua porta: «Sa una cosa? Quell'orologio è proprio il suo. L'ho cercato per tre anni.»""",
              [("Teniamo il segreto fino a lunedì.", "lunedi"), ("«Allora non aspettiamo! Andiamo su adesso.»", "scoperto")]),
    "verita": ("""La signora Lidia apre la porta. Tu dici: «Mi scusi. Questo pacco è per Lei. L'ho aperto, e adesso l'orologio non funziona.»

Lei guarda l'uccellino. Lo prende con due dita, lo gira e lo spinge piano. «Cucù!» Tic, tic, tic.

«Bisogna fare così» dice. «Lo so da quando avevo sei anni. Era di mio padre.» Poi ride e piange insieme.

Il signor Aldo arriva in pigiama: «Ma era per lunedì!»""", "Il cucù torna a casa"),
    "orologiaio": ("""L'orologiaio ha un negozio piccolo e gli occhiali sul naso. Guarda l'orologio e sorride.

«Ma questo l'ho venduto io, a un signore molto simpatico! Non è rotto. L'uccellino vuole una mano.» Lo spinge piano: «Cucù!»

«Quant'è?» chiedi.

«Niente. Ma mi racconti com'è andata, lunedì.»

Lunedì alle otto lasci il pacco davanti alla porta del terzo piano, suoni e scappi. Dalle scale senti una risata, e poi: cucù, cucù, cucù.""", "Un amico segreto"),
    "lunedi": ("""Lunedì alle otto il signor Aldo prende il pacco. Alle nove suonano alla tua porta: è la signora Lidia, con un vestito blu e una torta.

«Lei ha dormito due notti con il mio orologio» dice. «Adesso viene a cena da noi.»

A tavola siete in dodici. Alle dieci l'uccellino esce e canta dieci volte. Tutti contano ad alta voce, anche tu.""", "Dodici a tavola"),
    "scoperto": ("""La signora Lidia apre il pacco sul tavolo della cucina. Vede l'orologio e non parla più.

«È quello di papà» dice alla fine. «Aldo, dove l'hai trovato?»

«In un mercato, a Modena. Ti ho sentito parlare di quest'orologio per cinquant'anni.»

L'uccellino esce: «Cucù!» Il caffè è freddo, ma nessuno se ne accorge. Tu ti alzi piano piano per andare via.

«E Lei dove va?» dice la signora. «La torta è per tre.»""", "Due giorni prima"),
}

TRENO = {
    "inizio": ("""Bologna, stazione centrale, 23:47. Corri sul binario con lo zaino che ti salta sulle spalle e vedi due luci rosse che si allontanano. Era l'ultimo treno per Firenze.

Domani mattina alle nove hai un colloquio di lavoro, quello che aspetti da mesi. Il prossimo treno parte alle 5:40. Il telefono è al quattro per cento.

Accanto a te c'è un'altra persona che ha perso lo stesso treno: una donna con una custodia da violoncello più alta di lei. Dice una parola che nei libri di italiano non si trova.""",
               [("Le chiedo se anche lei va a Firenze.", "violoncello"), ("Esco e cerco un albergo.", "piazza"), ("Mi siedo in sala d'attesa e aspetto.", "sala")]),
    "violoncello": ("""«Firenze, sì» risponde. «Mi chiamo Agnese. Domani alle dieci ho un'audizione, e quel treno era la mia unica idea.» Poi guarda il violoncello come si guarda un parente difficile.

«Ascolta,» dice «ho un amico che suona in un locale qui vicino. Chiude tardi, e lui ha la macchina. Oppure dividiamo un taxi, ma costerà un occhio della testa.»""",
                    [("Andiamo dal suo amico.", "locale"), ("Meglio il taxi: almeno è sicuro.", "taxi")]),
    "piazza": ("""La piazza davanti alla stazione è quasi vuota. Il primo albergo è pieno, il secondo costa quanto l'affitto di un mese. Nel terzo il portiere, un signore con i baffi, alza gli occhi da un cruciverba.

«Camere non ce ne sono» dice. «C'è una fiera. Però, se mi aiuta con questa, La lascio dormire sul divano. Sette lettere: chi lo perde, lo aspetta.»""",
               [("«Il treno! No… quello ne ha cinque.»", "cruciverba"), ("Lo ringrazio e torno in stazione.", "sala")]),
    "sala": ("""In sala d'attesa ci sono sei persone, una macchinetta del caffè e una luce che trema. Ti siedi accanto a un ragazzo in divisa da cuoco che dorme con la testa sullo zaino.

Verso l'una si sveglia di colpo. «Che ore sono?» Glielo dici. Lui si mette le mani nei capelli. «Il pane! Alle due devo essere al forno, e ho perso l'autobus.»

Ti guarda. «Sai guidare un furgone?»""",
             [("«Sì. Dove si va?»", "forno"), ("«No, ma so camminare in fretta. Ti accompagno.»", "camminata"), ("«Mi dispiace, io domani ho un colloquio.»", "alba")]),
    "locale": ("""Il locale è una cantina con otto tavoli e un pianoforte. L'amico di Agnese si chiama Ruggero e sta suonando. Quando vede il violoncello, fa un segno con la testa: vieni.

Agnese si siede e suona. Per venti minuti nessuno nella sala muove un bicchiere. Alla fine Ruggero dice: «Vi porto a Firenze. Ma a una condizione: la macchina è vecchia, e chi sta davanti deve tenermi sveglio parlando.»

Agnese dorme già, abbracciata al violoncello. Tocca a te.""",
               [("Gli racconto tutta la mia vita, dall'inizio.", "strada"), ("Gli faccio domande: parla lui, io ascolto.", "ruggero")]),
    "taxi": ("""Il tassista si chiama Oreste e appena sente «Firenze» spegne il tassametro. «Facciamo un prezzo» dice, e ne dice uno che vi fa male.

Agnese conta i soldi. Tu conti i tuoi. Mancano trenta euro.

«Il violoncello lo sa suonare davvero?» chiede Oreste. «Perché oggi è il compleanno di mia moglie, e io mi sono dimenticato il regalo.»""",
             [("«Un concerto a mezzanotte e mezza! Andiamo.»", "serenata"), ("Offro il mio orologio per i trenta euro.", "orologio")]),
    "cruciverba": ("""«Appunto» dice il portiere, deluso. Vi mettete a pensare insieme. Chi lo perde, lo aspetta. Sette lettere.

Passano le definizioni, una dopo l'altra: il fiume di Torino, un formaggio con i buchi, il contrario di «mai». All'una e un quarto ti alzi di colpo dal divano.

«Autobus!»

Il portiere scrive, conta le caselle e ti guarda con rispetto. «Sono ventidue anni che faccio questo lavoro» dice. «È la prima volta che finisco il cruciverba prima dell'alba. A che ora La sveglio?»""",
                   [("«Alle cinque, per favore. E con un caffè.»", "sveglia"), ("«Non dormo: ne facciamo un altro?»", "alba")]),
    "forno": ("""Il furgone fa più rumore che strada. Il ragazzo si chiama Dario, ha ventitré anni e parla solo di lievito. Arrivate alle due meno tre minuti.

Nel forno fa un caldo bellissimo. Il capo, un uomo enorme con la farina anche nelle sopracciglia, ti mette un grembiule in mano senza chiederti niente.

Alle quattro hai fatto duecento panini. Non sono tutti uguali, ma sono tutti panini. Il capo ne apre uno, ci mette la mortadella e te lo dà. Poi guarda l'orologio: «Ma tu non avevi un treno?»""",
              [("«Il treno! Corro!»", "treno_farina"), ("«Avete bisogno di qualcuno anche domani?»", "fornaio")]),
    "camminata": ("""Attraversate Bologna di notte, sotto i portici, quasi correndo. Dario ti insegna le scorciatoie, tu gli racconti del colloquio. «E che cosa rispondi, se ti chiedono qual è il tuo difetto?» domanda lui.

Ci pensi per due strade. «Che perdo i treni.»

Dario ride così forte che si apre una finestra. «Dilla, questa! Dilla davvero!»

Arrivate al forno alle due in punto. Lui ti dà un sacchetto caldo. «Per il viaggio.»""",
                  [("Torno in stazione e preparo il colloquio.", "sveglia"), ("Resto a guardare come si fa il pane.", "forno")]),
    "alba": ("""Il resto della notte passa piano. Bevi tre caffè, uno peggiore dell'altro. Verso le quattro prendi un foglio e scrivi le risposte per il colloquio, in italiano, con tutte le parole che ti servono. Poi lo rileggi, lo pieghi e lo butti: ormai le sai.

Alle 5:40 il treno parte con quattro minuti di anticipo, cosa che in Italia succede una volta ogni dieci anni. Tu, per fortuna, hai già trovato posto.

Alle nove entri in una stanza con tre persone sedute dietro un tavolo. «Ha fatto buon viaggio?» chiede una di loro.""",
             "Il treno delle 5:40"),
    "strada": ("""Cominci da quando avevi quattro anni e un cane di nome Biscotto. A Sasso Marconi hai già finito la scuola. A Barberino piove, e tu racconti un amore andato male con tutti i particolari, scegliendo i tempi verbali come si scelgono le scarpe.

Ruggero non ha più sonno. «E poi?» chiede ogni volta. «E poi?»

Arrivate a Firenze alle tre e mezza. Ti accorgi di aver parlato per un'ora e quaranta in italiano, senza cercare una parola. «Per il colloquio non ti preoccupare» dice Ruggero. «Io ti assumerei solo per sapere come va a finire.»""",
               "Un'ora e quaranta"),
    "ruggero": ("""«Io?» dice Ruggero. «Non me lo chiede mai nessuno.»

Aveva cominciato con il violino, a sei anni, perché il pianoforte non passava dalla porta di casa. A diciotto è scappato con un circo: suonava mentre gli altri cadevano. Ha avuto due mogli e un ristorante, e del ristorante ha nostalgia.

Quando vi fermate davanti alla stazione di Firenze sono le quattro. «Sai una cosa?» dice. «Erano anni che cercavo le parole per certe storie. Ascolti bene, tu.»

Ti scrive un numero su un biglietto del locale. «Il giovedì ci serve qualcuno che presenti i musicisti. Pensaci.»""",
                "Chi sa ascoltare"),
    "serenata": ("""Terzo piano, luci spente. Agnese si siede sul cofano del taxi, sistema il violoncello e comincia. Una finestra si apre, poi un'altra. Al quarto minuto esce sul balcone una signora in vestaglia.

«Oreste,» dice «sei tu che hai pagato questa ragazza?»

«Con un viaggio a Firenze, Teresa! Auguri!»

Silenzio. Poi la signora scompare e torna giù con una torta, quattro forchette e la giacca. «Vengo anch'io. Firenze di notte non l'ho mai vista.»

Partite in cinque, contando il violoncello. Alle nove meno dieci, davanti alla porta del colloquio, hai ancora lo zucchero a velo sulla manica.""",
                 "Teresa viene con noi"),
    "orologio": ("""Oreste prende l'orologio, lo guarda, lo avvicina all'orecchio. Poi te lo ridà. «È fermo» dice. «Da quanto?»

Lo guardi anche tu. Segna le 23:31. Allora il treno non era in anticipo: era il tuo orologio a essere in ritardo, da chissà quando.

Oreste scuote la testa e accende il motore. «Salite. I trenta euro me li portate quando passate da Bologna. La gente torna sempre, a Bologna.»

Un mese dopo, con il primo stipendio, compri un orologio nuovo. Poi prendi un treno, in perfetto orario, con trenta euro in una busta.""",
                 "Trenta euro in una busta"),
    "sveglia": ("""Alle cinque qualcuno ti tocca una spalla. Un caffè, un odore di pane, la luce che comincia appena. Il treno è puntuale, il posto è vicino al finestrino.

Al colloquio ti chiedono qual è il tuo peggior difetto. Ti viene in mente la notte appena passata. «Perdo i treni» rispondi. «Però poi trovo sempre qualcuno.»

La donna al centro del tavolo posa la penna. Gli altri due si guardano.

«Quando potrebbe cominciare?» chiede.""",
                "Il difetto giusto"),
    "treno_farina": ("""Corri per tutta via Indipendenza con il grembiule ancora addosso e salti sul treno mentre le porte si chiudono. La gente ti guarda. Hai la farina nei capelli, sulle scarpe, dappertutto.

Al colloquio provi a scusarti, ma una delle tre persone annusa l'aria. «È pane fresco?»

Apri lo zaino. Dario ci ha messo dodici panini, senza dirti niente.

Il colloquio dura un'ora e mezza. Della tua esperienza si parla negli ultimi cinque minuti, con la bocca piena.""",
                     "Dodici panini"),
    "fornaio": ("""Il capo ti guarda a lungo. «Si comincia alle due. Di notte. Anche a Natale.»

«Lo so.»

«La paga è quella che è.»

«Lo so.»

«Allora prendi quella scopa.»

Alle nove, a Firenze, tre persone aspettano davanti a una sedia vuota. Tu, a Bologna, dormi come non dormivi da anni. Hai scritto un messaggio breve e gentile: «Vi ringrazio, ma questa notte ho trovato un altro lavoro.»

Il telefono si è spento subito dopo. Aveva resistito abbastanza.""",
                "Si comincia alle due"),
}

ZIO = {
    "inizio": ("""La lettera del notaio arriva di martedì, tra una bolletta e la pubblicità di una pizzeria. Lo zio Elio, che hai visto tre volte in vita tua e che a tavola parlava soltanto con il cane, ti ha lasciato la sua casa a Pietrascura, trecentododici abitanti, in cima a una montagna del Molise.

C'è però una condizione, scritta di suo pugno: «La casa sarà tua se ci passi sette notti di fila, e se alla fine sai dirmi perché non me ne sono mai andato.»

Il notaio, al telefono, tossisce. «La risposta va consegnata a me, per iscritto. Suo zio mi ha lasciato la soluzione in una busta chiusa.»

La prima sera arrivi con il buio. La chiave è sotto il vaso, come in tutte le case del mondo.""",
               [("Entro e comincio a cercare tra le sue carte.", "carte"), ("Prima vado al bar: in un paese così sanno tutto.", "bar")]),
    "carte": ("""La casa odora di legna e di mele. Non c'è polvere: qualcuno continua a pulire. Nello studio trovi quaranta quaderni uguali, uno per anno, pieni di numeri. Date, orari, gradi, millimetri. Nessuna parola.

Solo nell'ultimo, all'ultima pagina, una frase: «Oggi R. non è passata. Forse domani.»

Mentre leggi, al piano di sotto qualcuno gira una chiave nella porta.""",
              [("Scendo e chiedo chi è.", "rosa"), ("Resto in silenzio e ascolto.", "passi")]),
    "bar": ("""Nel bar ci sono quattro uomini, un mazzo di carte e un silenzio che cade appena apri la porta. Ordini un amaro. Lo bevi. Nessuno parla.

«Lei è qui per la casa di Elio» dice finalmente uno. Non è una domanda.

«Che tipo era?» chiedi.

Si guardano. «Uno che contava la pioggia» dice il più vecchio. «E che aveva ragione sulla frana, quando nessuno gli credeva» aggiunge un altro. Il terzo gli dà un calcio sotto il tavolo.""",
            [("«Quale frana?»", "frana"), ("Faccio finta di niente e chiedo di giocare a carte.", "scopa")]),
    "rosa": ("""È una donna di una settantina d'anni, con una cesta di uova e nessuna intenzione di spaventarsi. «Ah, l'erede» dice. «Io sono Rosaria. Le lenzuola le ho cambiate ieri.»

R., dunque.

Appoggia le uova, guarda il quaderno che hai ancora in mano e per un attimo si siede. «Quarant'anni gli ho portato le uova, il lunedì» dice. «E per quarant'anni mi ha detto che piove, o che non piove.»""",
             [("«E Lei che cosa avrebbe voluto sentirsi dire?»", "domanda"), ("Le mostro l'ultima pagina, senza dire niente.", "pagina")]),
    "passi": ("""I passi vanno sicuri fino alla cucina: chiunque sia, conosce la casa. Senti aprire uno sportello, versare dell'acqua, e poi una voce di donna che parla piano.

«Sono venuta lo stesso,» dice «anche se oggi non è lunedì. Hanno mandato qualcuno, sai. Speriamo che non la vendano a quelli dell'albergo.»

Parla con una fotografia. Se scendessi adesso, la spaventeresti. Se aspettassi, ascolteresti qualcosa che non è per te.""",
              [("Faccio rumore apposta, poi scendo.", "rosa"), ("Aspetto che esca, e il giorno dopo la cerco in paese.", "bar")]),
    "frana": ("""Nel novembre del 1994, raccontano, lo zio Elio bussò a tutte le porte alle due di notte. Aveva i suoi quaderni sotto il braccio. Diceva che la terra non poteva bere altra acqua, che i numeri parlavano chiaro. Lo mandarono al diavolo in parecchi.

«Mia madre no» dice il più vecchio. «Mia madre gli credette, e con lei metà della via di sotto. Alle cinque la via di sotto non c'era più.»

Nel bar non si sente volare una mosca.

«Non morì nessuno» dice alla fine. «E nessuno lo ringraziò. Di certe cose, qui, ci si vergogna in silenzio.»""",
              [("«Allora ringraziamolo adesso.»", "targa"), ("Torno a casa a cercare il quaderno del 1994.", "quaderno")]),
    "scopa": ("""Perdi quattro partite di fila, con dignità. Alla quinta il vecchio ti guarda le carte senza farsi problemi e sospira. «Tuo zio giocava peggio» dice, ed è passato al tu.

Da quel momento la conversazione prende il largo. Parlano dello zio come di un cattivo tempo passato: si alzava alle cinque, saliva sulla collina, leggeva i suoi strumenti, scendeva. Tutti i giorni, anche a Natale, anche con la febbre.

«E per chi lo faceva?» chiedi.

Uno ride. «Questo lo sa Rosaria. O forse non lo sa nemmeno lei, che è peggio.»""",
              [("«E dove la trovo, Rosaria?»", "rosa"), ("La mattina dopo salgo anch'io sulla collina.", "collina")]),
    "domanda": ("""Rosaria sistema le uova nel piatto, una per una, e impiega più tempo del necessario.

«Una volta, nell'ottantasei, me lo chiese quasi» dice. «Disse: Rosaria, domani sarà una bella giornata. E io, stupida, risposi: speriamo, che ho il bucato da stendere.» Ride, ma non del tutto. «Lui prese le uova e disse che forse sul tardi si annuvolava.»

Fuori comincia a piovere. Lei alza la testa, per abitudine, verso le scale: aspetta che qualcuno, da sopra, dica quanti millimetri.""",
                [("Le chiedo di accompagnarmi sulla collina, domani.", "collina_due"), ("Scrivo al notaio: credo di aver capito.", "risposta_amore")]),
    "pagina": ("""Rosaria legge la frase, e la rilegge. Poi chiude il quaderno e ci posa sopra la mano aperta, come per tenerlo fermo.

«Quel lunedì avevo l'influenza» dice.

Restate così, senza parlare, finché il gatto non decide che è ora di cena. Sulla porta si volta. «Negli altri quaderni non c'è niente, li ho spolverati tutti. Numeri. Però il lunedì…» Si ferma. «Guardi i lunedì.»""",
               [("Passo la notte a guardare i lunedì.", "lunedi"), ("La lascio andare: sono cose sue.", "collina")]),
    "targa": ("""La mattina dopo il più vecchio, che si chiama Donato, bussa alla tua porta con una piastrella bianca e un pennellino. «Io scrivo male» dice. «Lei che ha studiato, che cosa ci mettiamo?»

Ci pensate un giorno intero, in sei. Qualcuno vuole una poesia, qualcun altro la data. Alla fine sulla piastrella c'è una riga sola:

«Qui abitava Elio, che bussò.»

La settima sera, davanti al muro, c'è tutto il paese. Nessuno fa discorsi. Donato bussa due volte sulla porta, piano, e poi si va a mangiare.""",
              [("Scrivo al notaio che cosa ho capito.", "risposta_paese")]),
    "quaderno": ("""Il quaderno del 1994 è più gonfio degli altri: si è bagnato e poi asciugato. Alla data della frana i numeri si fermano, e per undici giorni non c'è niente.

Poi, con un'altra penna: «Vogliono che me ne vada. Dicono che porto male. Se resto, dovranno vedermi ogni giorno e ricordarsi. Se me ne vado, la prossima volta nessuno conterà la pioggia.»

Sotto, la riga del giorno dopo: «Ore 5:10. Tre gradi. Sereno.»

Era tornato sulla collina.""",
                 [("Leggo quella pagina ad alta voce, al bar.", "targa"), ("Domattina alle cinque ci salgo anch'io.", "collina")]),
    "collina": ("""Sali alle cinque, con la torcia tra i denti. In cima ci sono una casetta di legno bianca, un imbuto di metallo, un termometro. E una panchina, voltata non verso la valle, come ti aspetteresti, ma verso il paese.

Ti siedi. Da lì si vede ogni finestra. Una alla volta si accendono: il forno, Donato, la maestra, una cucina con le tende gialle. Alle sei e dieci Pietrascura è tutta sveglia, e tu hai la sensazione, assurda, di averla svegliata tu.

L'imbuto contiene quattro millimetri d'acqua. Nessuno li ha ancora scritti.""",
                [("Apro un quaderno nuovo e li scrivo.", "quarantuno"), ("Scendo e scrivo la mia risposta al notaio.", "risposta_paese")]),
    "collina_due": ("""Salite insieme, piano, perché Rosaria ha un ginocchio che prevede la pioggia meglio degli strumenti. In cima si ferma davanti alla panchina.

«È voltata dalla parte sbagliata» dici. «La vista è di là.»

Rosaria non risponde. Guarda verso il paese, e tu segui il suo sguardo: tetti, il campanile, e, esattamente in mezzo, una finestra con le tende gialle.

«Sono le mie» dice.

Poi si siede, dalla parte sinistra, lasciando libera l'altra. «Bella giornata, sì» dice a nessuno. «Avevi ragione tu.»""",
                    [("Scrivo al notaio: adesso lo so.", "risposta_amore"), ("Non scrivo niente. Certe risposte non sono mie.", "silenzio")]),
    "lunedi": ("""Alle tre di notte hai davanti quaranta quaderni aperti. I numeri del lunedì sono come gli altri: gradi, vento, pioggia. Ti fanno male gli occhi. Poi te ne accorgi.

Ogni lunedì, da quarant'anni, c'è scritto «sereno».

Anche il lunedì della nevicata del 2005. Anche quello del terremoto. Anche quello, novembre 1994, in cui diluviava da tre giorni e lui stava per bussare a tutte le porte. Un uomo che non ha mai sbagliato un millimetro in vita sua, un giorno alla settimana mentiva.

O forse no.""",
               [("Porto i quaderni a Rosaria.", "collina_due"), ("Scrivo al notaio una parola sola: «Sereno».", "risposta_amore")]),
    "risposta_amore": ("""Il notaio legge il tuo foglio, si toglie gli occhiali e apre la busta dello zio. Dentro c'è un cartoncino, con la stessa scrittura dei quaderni.

«Perché il lunedì arrivavano le uova.»

Restate zitti tutti e due. Fuori, nella piazza del capoluogo, passa un autobus.

«Devo dire» mormora il notaio, piegando il cartoncino con una cura che non gli avresti attribuito «che in trentun anni di professione è la prima eredità che mi fa venire voglia di telefonare a qualcuno.»

La casa è tua. Il lunedì dopo, alle otto, sul tavolo c'è una cesta. Vai alla finestra, guardi le nuvole nere sopra la valle e dici: «Sereno.»""",
                       "Il lunedì"),
    "risposta_paese": ("""«Perché qualcuno doveva contare la pioggia», hai scritto. Il notaio confronta il tuo foglio con il cartoncino dello zio. Sospira.

«Non è quello che c'è scritto qui.»

Ti si ferma il cuore. Lui gira il cartoncino. Dietro, più in piccolo, c'è un'altra riga: «Se la risposta è diversa dalla mia, ma è buona, vale lo stesso. Sulle ragioni degli altri mi sono sbagliato spesso.»

La casa è tua. Quello che c'era scritto davanti il notaio non te lo dice, e tu non glielo chiedi. Però, uscendo, lo vedi sorridere.

In paese ti aspettano per la rivincita a carte.""",
                       "Una risposta buona"),
    "quarantuno": ("""«Ore 5:20. Due gradi. Pioggia, quattro millimetri.» La tua scrittura, sotto quarant'anni della sua, sembra uscita dalla scuola elementare.

Il giorno dopo ci torni. E quello dopo ancora. La settima mattina trovi Donato seduto sulla panchina, con un termos. Non dice perché è venuto; ti versa il caffè nel tappo e guarda le finestre accendersi.

Al notaio non scrivi che cosa hai capito: gli mandi la fotografia del quaderno numero quarantuno, aperto alla prima pagina.

Risponde in giornata, lui che non risponde mai. «Va bene così. Mi dica soltanto: domani, ombrello?»""",
                   "Quaderno quarantuno"),
    "silenzio": ("""Al notaio mandi due righe: «Ho capito perché è rimasto. Non sta a me dirlo.» Sai benissimo che cosa stai rischiando.

La risposta arriva dopo una settimana, e non è del notaio. È una busta vecchia, ingiallita, con la scrittura dello zio: «Da consegnare a chi saprà tacere.»

Dentro ci sono la chiave della casa e un biglietto. «Bravo, brava, chiunque tu sia. Parlare, prima o poi, ci riescono tutti. Io ho taciuto troppo, tu il giusto. Dille che nell'ottantasei la giornata, poi, fu bellissima.»

Glielo dici un lunedì. Rosaria sta stendendo il bucato. Non si volta, ma smette di piovere: o almeno così scrivi, quella sera, nel quaderno.""",
                 "Chi sa tacere"),
}

STORIES = [
    ("pacco", "Il pacco del terzo piano", "A parcel that isn't yours, and it ticks", "A2", PACCO),
    ("treno", "L'ultimo treno", "A night in Bologna, and an interview at nine in Florence", "B1", TRENO),
    ("zio", "La casa dello zio Elio", "Seven nights in a village on a mountain, and one question", "B2", ZIO),
]


def main():
    out = []
    for sid, title, english, level, pages in STORIES:
        out.append({"id": sid, "title": title, "english": english, "level": level, "pages": [
            {"id": pid, "text": text, **({"ending": rest} if isinstance(rest, str) else {"choices": [{"it": c, "to": to} for c, to in rest]})}
            for pid, (text, rest) in pages.items()]})
    OUT.write_text(json.dumps({"stories": out}, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(", ".join(f"{s['title']}: {len(s['pages'])} pages, {sum('ending' in p for p in s['pages'])} endings" for s in out))


if __name__ == "__main__":
    main()
