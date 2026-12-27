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

GATTO = {
    "inizio": ("""È sera. Sei a casa. Senti un rumore alla finestra. Apri. C'è un gatto nero con gli occhi verdi.

Il gatto entra e va in cucina. Ha un collare rosso. Sul collare c'è un nome: «Napoleone».""",
               [("Do al gatto un po' di latte.", "latte"), ("Chiedo al vicino: «È Suo?»", "vicino"), ("Apro la porta: «Ciao, Napoleone!»", "strada")]),
    "latte": ("""Il gatto guarda il latte. Poi guarda te. Non beve.

Va davanti al frigorifero e dice: «Miao.» Apri il frigorifero. Ci sono del formaggio, due uova e un po' di pesce.""",
              [("Gli do il pesce.", "pesce"), ("Gli do il formaggio.", "formaggio")]),
    "vicino": ("""Il vicino si chiama Bruno. Apre la porta. Ha in mano una fotografia.

«Un gatto nero? No, io ho un cane.» Poi guarda bene. «Ma questo è il gatto della pizzeria! Si chiama Napoleone. La signora Carmela lo cerca da ieri!»""",
               [("Vado in pizzeria con il gatto.", "pizzeria"), ("Prima gli do da mangiare.", "latte")]),
    "strada": ("""Il gatto esce, ma non va via. Si siede sulle scale e ti guarda. «Miao.» Scende due scale e ti guarda ancora. «Miao!»

Vuole andare in un posto. E vuole andare con te.""",
               [("Prendo la giacca e vado con lui.", "segui"), ("Fa freddo. Torno in casa.", "casa")]),
    "pesce": ("""Napoleone mangia tutto il pesce. È molto contento. Poi va sul tuo letto e dorme.

Alle undici suona il telefono. È Bruno, il vicino: «Hai un gatto nero in casa? È della pizzeria! La signora Carmela piange da ieri!»""",
              [("Vado in pizzeria adesso, con il gatto.", "pizzeria"), ("«Domani. Adesso il gatto dorme.»", "domani")]),
    "formaggio": ("""Il gatto mangia il formaggio. Tutto. Poi mangia anche il tuo pane.

Adesso tu non hai la cena. Napoleone va alla porta e ti guarda: «Miao.» Forse conosce un ristorante?""",
                  [("Vado con lui.", "segui"), ("Mangio due uova e vado a letto.", "domani")]),
    "segui": ("""Il gatto cammina davanti a te. A destra, poi a sinistra, poi sempre dritto. Conosce bene la città!

Arrivate in una piazza piccola. C'è una pizzeria con una luce gialla. Il gatto va alla porta e aspetta.""",
              [("Entro con il gatto.", "pizzeria"), ("Guardo dalla finestra.", "finestra")]),
    "finestra": ("""Dentro ci sono dieci tavoli, ma non c'è nessuno. Una signora è seduta da sola. Ha una fotografia di un gatto nero. Piange.

Il gatto guarda la signora. Poi guarda te.""",
                 [("Apro la porta e dico: «Signora! È qui!»", "pizzeria")]),
    "casa": ("""Chiudi la porta. Il gatto resta fuori. Guardi la TV, ma pensi al gatto.

Dopo dieci minuti apri la porta. Il gatto non c'è più. Sulle scale c'è il collare rosso. Dentro c'è un numero di telefono.""",
             [("Telefono.", "telefono")]),
    "pizzeria": ("""«Napoleone!» La signora Carmela prende il gatto e lo bacia. Poi bacia anche te.

«Che cosa mangi? Una margherita? Due? Per te è gratis. Sempre!»

Mangi una pizza buonissima. Napoleone dorme sotto il tuo tavolo.""", "Pizza gratis"),
    "domani": ("""La mattina il gatto non c'è. La finestra è aperta. Sul tavolo c'è una cosa: un pesce! Un pesce piccolo e fresco. Per te.

La sera, alla stessa ora, senti un rumore alla finestra. «Miao.»

Adesso Napoleone ha due case.""", "Due case"),
    "telefono": ("""«Pronto? Qui è la pizzeria Da Carmela.»

«Buonasera, signora. Ho il collare del Suo gatto.»

«Napoleone? È qui! È arrivato adesso! Ma chi è Lei?»

Parlate per mezz'ora. Al telefono! In italiano! Alla fine la signora dice: «Domani sera vieni a mangiare da noi. Napoleone ti aspetta.»""", "Mezz'ora al telefono"),
}

INTERPRETE = {
    "inizio": ("""Il telefono squilla alle sette di mattina: l'interprete ufficiale ha la febbre, e fra due ore, in una cascina della Bassa, il signor Ermete Boldrini dovrebbe vendere il suo formaggio a una catena di negozi inglese. Boldrini l'inglese non lo parla e se ne vanta. La signora Whitlock, che rappresenta la catena, dell'italiano conosce soltanto «grazie» e «purtroppo».

Vi sedete intorno a un tavolo lungo quanto una barca. La signora assaggia, annuisce e dice, in inglese, che il formaggio è «interessante».

Boldrini si volta verso di te. «Allora? Che ha detto?»

Sai benissimo che cosa significa «interesting» in bocca a un'inglese.""",
               [("«Dice che è interessante.» Alla lettera, e pazienza.", "lettera"), ("«Dice che non è sicura che faccia al caso suo.»", "senso"), ("«Dice che non ha mai assaggiato niente di simile.»", "miele")]),
    "lettera": ("""«Interessante» ripete Boldrini, e la parola gli resta in bocca come un sasso. «Interessante è un documentario. Interessante è un cugino che ha studiato. Un formaggio o è buono o non lo è.»

Si alza, taglia un altro pezzo, più vecchio, più scuro, e lo spinge attraverso il tavolo. «Le dica che questo ha trentasei mesi e che l'altro era per i turisti.»

La signora Whitlock aspetta, con la penna a mezz'aria. Ha visto benissimo che qualcosa non è andato.""",
                [("Traduco tutto, turisti compresi.", "turisti"), ("«Il signor Boldrini vorrebbe farLe assaggiare la sua riserva.»", "riserva")]),
    "senso": ("""Boldrini non si offende. Anzi, sembra quasi sollevato. «Meno male» dice. «Una che dice quello che pensa.»

In realtà è quello che pensi tu che lei pensi, ma ormai la frase è sul tavolo, accanto al coltello.

«Le chieda che cosa non va» continua lui. «Senza giri di parole.»

La signora Whitlock, alla domanda, ti guarda sorpresa. Poi posa la penna. Il sapore è straordinario, dice; è la crosta che la preoccupa. I suoi clienti la butterebbero via, e con la crosta butterebbero via il prezzo.""",
              [("Riferisco parola per parola.", "crosta"), ("Aggiungo di mio che forse si può vendere già tagliato.", "consiglio")]),
    "miele": ("""Boldrini si illumina. Manda a chiamare la moglie, il figlio, una bottiglia. In cinque minuti la signora Whitlock si ritrova con un bicchiere in mano e otto persone che la guardano con affetto.

«Che cosa ha detto loro, esattamente?» ti chiede a bassa voce, in un inglese che potrebbe tagliare il vetro.

Non hai mentito, tecnicamente. Ma fra «tecnicamente» e la verità c'è una distanza che i presenti stanno riempiendo di lambrusco.""",
              [("Le confesso che ho abbellito la frase.", "confessione"), ("«È l'ospitalità di qui: fanno così con tutti.»", "festa")]),
    "turisti": ("""Traduci tutto. Alla parola «turisti» la signora Whitlock alza un sopracciglio, uno solo, e tu pensi che la giornata finisca lì.

Invece scoppia a ridere: una risata enorme, inattesa, che fa abbaiare il cane in cortile. «Gli dica» risponde, asciugandosi gli occhi «che sono vent'anni che aspetto un fornitore che mi insulti prima di pranzo. Di solito lo fanno dopo la firma.»

Lo dici. Boldrini, che ha riso senza capire soltanto perché rideva lei, adesso ride perché ha capito.""",
                [("Propongo di parlare di prezzi, finché l'aria è buona.", "prezzo"), ("Taccio: il momento è loro.", "silenzio")]),
    "riserva": ("""La tua versione scivola via liscia. La signora assaggia il trentasei mesi, chiude gli occhi e per un po' non dice niente in nessuna lingua.

«Che faccia ha fatto?» sussurra Boldrini. «Quella non me la deve tradurre.»

Poi, più piano: «Lei però non ha detto «turisti». L'ho sentito, che non l'ha detto. In inglese si dice quasi uguale.»""",
                [("«Ho preferito tenerlo per me. Ho sbagliato?»", "fiducia"), ("«Non esiste una parola esatta, in questo contesto.»", "bugia")]),
    "crosta": ("""«La crosta?» Boldrini è incredulo. «La crosta è la parte migliore! Mia madre la metteva nel minestrone. Noi da bambini ce la contendevamo.»

Lo traduci così com'è, minestrone e bambini compresi, e mentre parli ti accorgi che la signora Whitlock ha ripreso la penna. Scrive in fretta.

«Mi racconti ancora di sua madre» dice.

Non sta più comprando un formaggio. Sta comprando la storia da stampare sulla carta.""",
               [("Racconto a Boldrini che cosa ho appena capito.", "alleanza"), ("Traduco e basta: è il mio mestiere.", "silenzio")]),
    "consiglio": ("""Lo dici in inglese alla signora e in italiano a Boldrini, con lo stesso tono con cui si propone di aprire una finestra.

Cala il gelo da entrambe le parti. «Tagliato?» fa Boldrini. «E questo l'ha detto lei, o l'ha detto Lei?» La maiuscola si sente.

La signora Whitlock, intanto, ti osserva con una curiosità nuova. «Non sapevo che l'interprete avesse un'opinione» dice. Non è un rimprovero. Non del tutto, almeno.""",
                  [("«Ha ragione, mi scusi. L'idea era mia.»", "fiducia"), ("«L'ha detto la signora, più o meno.»", "bugia")]),
    "confessione": ("""La signora Whitlock ti ascolta fino in fondo. Poi beve un sorso di lambrusco, che a giudicare dalla faccia trova, anche quello, interessante.

«La prossima volta» dice «lasci che siano loro a decidere se offendersi. È un lusso che spetta anche a chi non sa l'inglese.»

È la cosa più giusta che ti abbiano mai detto sul tuo lavoro, e te l'ha detta una persona a cui hai appena complicato la mattinata.

«E adesso» aggiunge «gli dica che cosa penso davvero. Con le Sue parole, ma che siano le mie.»""",
                    [("«Il sapore La commuove; la crosta La spaventa.»", "crosta"), ("Le chiedo di dirlo lei, in italiano, con il mio aiuto.", "grazie")]),
    "festa": ("""La spiegazione regge per un'ora. Si mangia, si brinda, si canta persino. Poi il figlio di Boldrini, che ha fatto sei mesi a Leeds e nessuno te l'aveva detto, si china verso il padre e gli mormora qualcosa.

La musica si spegne. Non era neppure accesa, ma si spegne.

«Mio figlio» dice Boldrini, scandendo «sostiene che la signora aveva detto un'altra cosa.»""",
              [("«È vero. Volevo che cominciaste bene.»", "fiducia"), ("«Dipende da come si traduce.»", "bugia")]),
    "prezzo": ("""Boldrini scrive una cifra su un tovagliolo e lo fa scivolare verso il centro del tavolo. La signora Whitlock lo gira, ne scrive un'altra e lo rimanda indietro. Il tovagliolo va avanti e indietro quattro volte senza che nessuno pronunci una parola.

Ti rendi conto, con una punta di malinconia, che per la prima volta in tutta la mattina non servi a niente.

Alla quinta il tovagliolo resta fermo. Si stringono la mano. «E Lei» dice Boldrini «che cosa fa lì in piedi? Si sieda. Questo lo capiamo tutti» e ti versa da bere.""", "Il tovagliolo"),
    "silenzio": ("""Il silenzio dura più di quanto un interprete dovrebbe permettere. Ti costa uno sforzo fisico non riempirlo.

Ed è lì, in quel vuoto, che la signora Whitlock allunga la mano, prende la crosta dal piatto di Boldrini e la morde. Mastica a lungo. Ha gli occhi lucidi, forse per la durezza, forse no.

«Purtroppo» dice, in italiano, cercando la parola «purtroppo… è buonissimo.»

Non lo traduci. Non ce n'è bisogno, e poi non sapresti fare di meglio.""", "Purtroppo, buonissimo"),
    "fiducia": ("""Boldrini ti guarda a lungo, come guarderebbe una forma da battere con il martelletto per sentire se suona vuota.

«Chi traduce» dice infine «sta in casa di due persone e ha le chiavi di tutte e due. Oggi Lei me le ha fatte vedere, le chiavi. Va bene così.»

L'accordo si firma nel pomeriggio. In fondo al contratto Boldrini fa aggiungere una riga, a penna: per ogni incontro futuro, l'interprete sarà la stessa persona. La signora Whitlock la legge, la fa tradurre e, prima di firmare, ti chiede con un mezzo sorriso: «Me l'ha tradotta giusta, questa?»""", "Le chiavi di due case"),
    "bugia": ("""Lo dici con sicurezza, ed è proprio la sicurezza a tradirti. Boldrini non replica. Chiude il coltello, lo ripone in tasca e da quel momento risponde a monosillabi.

L'accordo si fa lo stesso, per una cifra che non entusiasma nessuno. Ti pagano, ti ringraziano, ti accompagnano al cancello.

Solo in treno, aprendo la borsa, trovi un pezzo di formaggio avvolto nella carta e un biglietto: «Trentasei mesi. Per chi traduce. Le parole che mancano si sentono come il sale.»

Non sapresti dire se sia un rimprovero o un regalo. In nessuna delle due lingue.""", "Come il sale"),
    "alleanza": ("""«Vuole la storia?» Boldrini si gratta il mento. «Mia madre, il minestrone, la guerra, la stalla? Gliela do. Ma non sulla carta di un formaggio già grattugiato.»

Lo riferisci. Lei ribatte. Lui controbatte. Senza accorgertene hai smesso di dire «il signore dice» e «la signora dice»: dici «io», ora per l'uno, ora per l'altra, e nessuno si confonde.

Alle due del pomeriggio c'è un accordo, una zuppa in tavola e, nella zuppa, una crosta.

La trovi tu, nel tuo piatto. «È la tradizione» spiega la moglie di Boldrini. «Tocca a chi ha parlato di più.»""", "La crosta nel piatto"),
    "grazie": ("""Ci vogliono dieci minuti. Le suggerisci le parole una alla volta, lei se le appunta come si sentono, storpiandole con impegno. Boldrini aspetta a braccia conserte.

Poi la signora Whitlock si alza in piedi, si schiarisce la voce e legge dal foglietto: «Signor Boldrini. Il suo formaggio mi piace molto. La crosta mi fa paura. Mi insegna?»

Il silenzio che segue, per un interprete, è il più bello del mondo.

«Venga» dice Boldrini, e le porge il braccio. «Andiamo in cucina.» Poi, a te, da sopra la spalla: «Lei no. Lei si riposi.»""", "Lei si riposi"),
}

TELEFONO = {
    "inizio": ("""È domenica. C'è il sole. Sei al parco con un gelato. Su una panchina c'è un telefono, ma non c'è nessuno.

Il telefono suona. Sullo schermo leggi: «Mamma».""",
               [("Rispondo: «Pronto?»", "mamma"), ("Non rispondo. Guardo chi c'è nel parco.", "parco"), ("Porto il telefono al bar del parco.", "bar")]),
    "mamma": ("""«Pronto, Matteo? Dove sei? Il pranzo è pronto! Siamo tutti a tavola!»

La signora parla molto veloce. Poi dice: «Ma tu non sei Matteo. Chi sei?»""",
              [("«Ho trovato il telefono al parco.»", "indirizzo"), ("«Conosco Matteo!»", "amico")]),
    "parco": ("""Vicino alla fontana c'è un ragazzo. Cerca una cosa sotto le panchine. Poi guarda in una borsa. Poi guarda nella fontana!

Il telefono suona ancora. «Mamma». Tre, quattro, cinque volte.""",
              [("Vado dal ragazzo: «È tuo, questo?»", "ragazzo"), ("Rispondo alla mamma.", "mamma")]),
    "bar": ("""La barista si chiama Teresa. Guarda il telefono e ride. «È di Matteo! Viene qui ogni domenica. Prende un caffè e dimentica sempre una cosa. Il cappello, le chiavi, una volta il cane!»

«E adesso dov'è?» chiedi.

«Alla fontana, forse. O dalla mamma: abita qui vicino, al numero sette.»""",
            [("Vado alla fontana.", "ragazzo"), ("Vado al numero sette.", "casa")]),
    "indirizzo": ("""«Al parco? Ah, quel ragazzo! Perde sempre tutto!» La signora ride. «Senti, noi abitiamo qui vicino, in via Verdi, al numero sette. Vieni! Hai già mangiato?»

Hai mangiato solo un gelato.""",
                  [("«Grazie, vengo subito!»", "casa"), ("«Prima cerco Matteo.»", "ragazzo")]),
    "amico": ("""«Conosci Matteo? Bene! E come ti chiami? Lui non mi racconta mai niente. Che lavoro fai? Hai fame? Ti piacciono le lasagne?»

Quattro domande! Senti anche una voce di bambina: «Nonna, chi è?»""",
              [("«Sì, mi piacciono molto le lasagne.»", "casa"), ("«Scusi, non è vero. Non conosco Matteo.»", "indirizzo")]),
    "ragazzo": ("""«Il mio telefono! Grazie! Grazie mille!» Matteo guarda lo schermo e diventa bianco. «Nove telefonate di mia madre. È l'una e mezza. Il pranzo è all'una!»

Poi ti guarda. «Hai fame? Con te a tavola, mia madre non mi dice niente.»""",
                [("«Va bene, andiamo!»", "corsa"), ("«No, grazie. Ma prendiamo un caffè, un giorno?»", "caffe")]),
    "corsa": ("""Camminate veloci. Matteo parla tutto il tempo: di sua madre, di sua sorella, del suo lavoro in una scuola.

Davanti alla porta si ferma. «Aspetta. Oggi è il compleanno di mia madre. E io non ho i fiori!»

Nel parco ci sono molti fiori. C'è anche un cartello: «Non toccare i fiori».""",
              [("Compriamo un gelato grande per tutti.", "gelato"), ("Diciamo la verità alla mamma.", "verita")]),
    "casa": ("""Al numero sette apre una signora con un vestito rosso. Dietro di lei ci sono sette persone, due bambini e un cane.

«Ecco il telefono» dici. «E Matteo?» chiede lei. «Matteo non c'è.»

La signora prende il telefono e poi prende la tua giacca. «Siediti. Quello è il posto di Matteo. Chi arriva tardi mangia in cucina!»""",
             [("Mi siedo e mangio le lasagne.", "lasagne"), ("Aspetto Matteo alla porta.", "porta")]),
    "gelato": ("""Entrate con un gelato enorme: cioccolato, limone e fragola. I bambini gridano. La mamma guarda l'orologio, guarda Matteo, guarda il gelato.

«Sei in ritardo» dice. Poi prende un cucchiaio. «Però al limone è il mio preferito.»

Mangiate prima il gelato e poi le lasagne. La nonna dice che va bene così: è domenica.""", "Prima il dolce"),
    "verita": ("""«Mamma, ho perso il telefono, ho dimenticato i fiori e sono in ritardo» dice Matteo. «Ma a pranzo siamo in due.»

La mamma ti guarda. Poi guarda Matteo e ride. «Trentadue anni, e ogni domenica è uguale!»

A tavola c'è già un piatto in più. «C'è sempre» ti dice la bambina. «La nonna dice che qualcuno arriva.»""", "Il piatto in più"),
    "lasagne": ("""Le lasagne sono buonissime. Ne mangi due piatti. La signora è molto contenta.

Alle due Matteo apre la porta. «Mamma, scusa, ho perso il telefono e…» Vede il telefono sul tavolo. Vede te al suo posto, con il suo bicchiere.

«Ma chi è?» chiede.

«È di famiglia» dice la mamma. «Il tuo piatto è in cucina.»""", "Il posto di Matteo"),
    "porta": ("""Dopo dieci minuti arriva un ragazzo. Corre. Non ha il telefono, non ha il cappello e ha una scarpa aperta.

«Tu sei Matteo» dici. «Il telefono è dentro. Tua madre è arrabbiata. Le lasagne sono calde.»

Lui ti guarda e ride. «Tu sai tutto di me, e io non so il tuo nome!»

Dalla cucina una voce grida: «Allora? Entrate, tutti e due!»""", "Tutti e due"),
    "caffe": ("""La domenica dopo torni al parco. Matteo è al bar, con due caffè sul tavolo. Uno è per te.

Parlate per due ore. Lui parla piano, perché tu impari l'italiano, e quando non capisci fa un disegno.

Poi guarda l'orologio. «L'una! Il pranzo!» E corre via.

Sul tavolo c'è il suo telefono. Suona. «Mamma».""", "Ogni domenica"),
}

STORIES = [
    ("gatto", "Il gatto alla finestra", "A black cat with a red collar comes in", "A1", GATTO),
    ("telefono", "Il telefono sulla panchina", "A phone rings on a bench in the park, and it says Mamma", "A1", TELEFONO),
    ("pacco", "Il pacco del terzo piano", "A parcel that isn't yours, and it ticks", "A2", PACCO),
    ("treno", "L'ultimo treno", "A night in Bologna, and an interview at nine in Florence", "B1", TRENO),
    ("zio", "La casa dello zio Elio", "Seven nights in a village on a mountain, and one question", "B2", ZIO),
    ("interprete", "L'interprete", "You translate for two people who want to like each other", "C1", INTERPRETE),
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
