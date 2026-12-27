"""The second serial story of the reading library, "Mossa in busta": twelve episodes in three units, B1 to C1.

It comes after "La chiave di ottone" (storia.py, which has to have been run before) in the same module, so the
app offers its episodes when the first story is over. Same shape of episode as there. Run it again after a change:

    python3 -B tools/authoring/mossa.py
"""
import json

from library import COURSE, _write, reading_lesson

B1 = [
    ("La busta", None, """Irene guida l'ultimo autobus della notte. Ha trentadue anni, abita a Genova da sempre e questo lavoro le piace, soprattutto dopo mezzanotte: la città è vuota, il mare è una riga nera e nessuno le chiede se si è fermata allo stop.

Giovedì sera, al capolinea, ha spento il motore e ha fatto il giro dei sedili, come tutte le notti. La gente dimentica di tutto. In sei anni ha trovato ombrelli, una dentiera, un violino e perfino una tartaruga, che adesso abita a casa sua e si chiama Multa.

Questa volta, sull'ultimo sedile in fondo, c'era una busta bianca. Sopra non c'era scritto nessun nome, solo un numero: 36, la linea dell'autobus.

Irene l'ha girata due volte tra le mani. Non era chiusa bene. «Se la porto all'ufficio oggetti smarriti,» ha pensato «la buttano via domani.» Così l'ha aperta.

Dentro c'era un foglio con un disegno: un quadrato con sessantaquattro caselle, e sulle caselle dei piccoli segni a matita, re, regine, cavalli. Era una partita a scacchi, a metà. E sotto, in una scrittura elegante e un po' tremante, c'erano tre parole:

«Riprendiamo? Tocca a te.»

Irene si è seduta. Suo nonno le aveva insegnato a giocare quando aveva sette anni, e da quando lui era morto non aveva più toccato una scacchiera. Ha guardato il disegno a lungo. Il bianco era nei guai, ma non era ancora perduto.

Poi ha guardato l'autobus vuoto. Chi giocava a scacchi con un autobus?""",
     [("Perché a Irene piace il suo lavoro?", "Di notte la città è tranquilla", "Conosce molti passeggeri", "Finisce presto", "Guadagna molto bene"),
      ("Che cosa è Multa?", "Una tartaruga", "Una collega", "Un autobus", "Una busta"),
      ("Che cosa c'era nella busta?", "Una partita non finita", "Una lettera d'amore", "Dei soldi", "Un biglietto dell'autobus"),
      ("Chi ha insegnato gli scacchi a Irene?", "Il nonno", "Un collega", "Un passeggero", "Nessuno")],
     [("il capolinea", "last stop, terminus"), ("la busta", "envelope"), ("la scacchiera", "chessboard", "Da anni non toccava una scacchiera."), ("essere nei guai", "to be in trouble", "Il bianco era nei guai.")],
     ("Che cosa faresti tu con la busta? Perché?", ["la busta|la lascerei|la porterei|risponderei|aprirei|farei", "perché|così"],
      "Io farei come Irene: la aprirei. Poi risponderei alla mossa e lascerei la busta sullo stesso sedile, perché sono troppo curiosa.")),
    ("La risposta", "Irene guida l'ultimo autobus della notte. Su un sedile ha trovato una partita a scacchi e tre parole: «Riprendiamo? Tocca a te.»", """Per una settimana Irene ha pensato solo a quella partita. Ha tirato fuori la vecchia scacchiera del nonno e l'ha messa sul tavolo della cucina. Multa ha mangiato un pedone, che per fortuna era di legno buono e ha resistito.

Mercoledì ne ha parlato con Walter, il meccanico del deposito, che ha cinquantotto anni e un'opinione su tutto.

«È uno scherzo» ha detto lui, pulendosi le mani. «Oppure è una setta.»

«Una setta che gioca a scacchi sul 36?»

«Le peggiori.»

Ma la sera stessa Irene ha deciso. Ha preso un foglio, ha disegnato la scacchiera e ha spostato il cavallo bianco: una mossa prudente, che difendeva il re. Sotto ha scritto: «Ecco. Ma tu chi sei?» Poi ha messo tutto in una busta uguale all'altra e, giovedì, prima dell'ultima corsa, l'ha lasciata in fondo, sullo stesso sedile.

Durante il viaggio guardava lo specchio più della strada. Sono salite undici persone. Sono scese undici persone. Le è sembrato che nessuno andasse in fondo.

Al capolinea ha spento il motore e ha camminato piano tra i sedili. La sua busta non c'era più. Al suo posto ce n'era un'altra.

«Mossa curiosa» diceva il foglio. «Una volta avresti attaccato. Stai invecchiando anche tu.»

Il nero aveva risposto con un alfiere, veloce e cattivo. Alla domanda di Irene, invece, non aveva risposto nessuno.

Irene ha letto la frase tre volte. «Una volta.» Chi scriveva era sicuro di conoscerla. O meglio: era sicuro di conoscere la persona che, secondo lui, guidava quell'autobus.""",
     [("Che cosa pensa Walter?", "Che è uno scherzo", "Che è pericoloso", "Che è una lettera d'amore", "Che Irene ha torto"),
      ("Che tipo di mossa fa Irene?", "Prudente", "Coraggiosa", "Sbagliata", "Veloce"),
      ("Che cosa succede durante il viaggio?", "Qualcuno cambia la busta", "Irene vede chi scrive", "L'autobus si ferma", "Nessuno sale"),
      ("Che cosa capisce Irene alla fine?", "L'altro la prende per un'altra persona", "L'altro la conosce bene", "L'altro non vuole più giocare", "L'altro è Walter")],
     [("il deposito", "depot", "Walter lavora al deposito degli autobus."), ("spostare", "to move (something)", "Irene ha spostato il cavallo bianco."), ("prudente", "cautious", "È stata una mossa prudente."), ("invecchiare", "to grow old", "Stai invecchiando anche tu.")],
     ("Racconta che cosa ha fatto Irene questa settimana.", ["ha|è", "mossa|busta|scacchiera|cavallo|sedile"],
      "Irene ha preso la scacchiera del nonno e ha studiato la partita. Poi ha scritto la sua mossa e giovedì ha lasciato la busta in fondo all'autobus. Al capolinea ha trovato la risposta.")),
    ("Undici passeggeri", "Irene ha risposto alla mossa. Chi scrive è convinto di conoscerla: «Una volta avresti attaccato.»", """La partita andava avanti da cinque settimane, una mossa ogni giovedì. Irene aveva comprato un quaderno e ci scriveva tutto, come un detective: chi saliva, dove si sedeva, dove scendeva.

C'era la signora con il violoncello, che occupava due posti e chiedeva scusa allo strumento quando l'autobus frenava. C'erano due infermieri che dormivano in piedi. C'era un uomo con un ombrello anche quando non pioveva. C'era una coppia che litigava fino a piazza Manin e faceva pace subito dopo. E c'era un ragazzo con le cuffie, sui sedici anni, sempre con lo zaino sulle ginocchia.

Nessuno sembrava una persona che scrive «Stai invecchiando anche tu».

Le lettere, intanto, diventavano più lunghe. «Ti ricordi il bar di Oreste?» c'era scritto una volta. «Tu ordinavi sempre il chinotto e poi bevevi il mio.» E un'altra: «Hai cambiato modo di giocare. È come se muovesse un'altra mano.»

Quella frase le ha fatto venire i brividi.

«Diglielo» le ha consigliato Walter. «Scrivi: scusi, ha sbagliato persona.»

«E se poi smette?»

«Appunto. Così torniamo a parlare di calcio.»

Ma Irene non voleva che smettesse. Il giovedì era diventato il giorno più bello della settimana. Così ha avuto un'altra idea. Se la partita era cominciata prima di lei, da qualche parte qualcuno se la ricordava. A Genova c'era un solo posto in cui la gente si ricorda una partita a scacchi per tutta la vita: il vecchio circolo, nei caruggi, sopra il negozio delle corde.

Il lunedì, che era il suo giorno libero, Irene ha messo in borsa il disegno della prima busta ed è andata a bussare.""",
     [("Che cosa scrive Irene nel quaderno?", "Informazioni sui passeggeri", "Le mosse di suo nonno", "I consigli di Walter", "Una storia inventata"),
      ("Come sono le nuove lettere?", "Parlano di ricordi", "Sono sempre più brevi", "Contengono minacce", "Chiedono dei soldi"),
      ("Perché Irene non dice la verità?", "Ha paura che la partita finisca", "Walter glielo ha vietato", "Non conosce l'indirizzo", "Vuole vincere"),
      ("Dove va Irene lunedì?", "In un circolo di scacchi", "Al bar di Oreste", "Al deposito", "Dalla signora con il violoncello")],
     [("le cuffie", "headphones", "In fondo c'era un ragazzo con le cuffie."), ("frenare", "to brake", "L'autobus ha frenato all'improvviso."), ("i brividi", "shivers", "Quella frase le ha fatto venire i brividi."), ("il circolo", "club", "Il circolo è sopra il negozio delle corde.")],
     ("Chi scrive le lettere, secondo te? Descrivi un passeggero e di' perché sospetti di lui o di lei.", ["secondo me|penso|credo|potrebbe", "perché|siccome|sempre|ombrello|violoncello|cuffie|zaino"],
      "Secondo me è l'uomo con l'ombrello. Lo porta anche quando non piove, quindi forse è un segnale. E poi chi gioca a scacchi pensa sempre al futuro, anche alla pioggia.")),
    ("Il circolo", "Irene gioca da settimane con qualcuno che la scambia per un'altra persona. Per capire, va al vecchio circolo degli scacchi.", """Il circolo era una stanza lunga, con otto tavoli e un orologio che andava indietro. A quell'ora c'era solo una signora di circa ottant'anni che giocava contro sé stessa, e perdeva.

«Siamo chiusi» ha detto senza alzare gli occhi. «Da quarant'anni, si può dire.»

Irene ha messo il disegno sul tavolo. La signora l'ha guardato un attimo, poi si è tolta gli occhiali, li ha puliti e l'ha guardato di nuovo.

«Dove l'ha preso?»

«Sul 36.»

La signora si chiamava Ines e aveva insegnato matematica a mezza Genova. Si è alzata, ha aperto un armadio e ha tirato fuori un registro grande e pieno di polvere. Ha trovato la pagina senza cercarla.

«Finale del torneo, 14 maggio 1987. Bianco: Ettore Parodi. Nero: Lidia Costa. Partita sospesa alla ventitreesima mossa, ore 23 e 40.»

Era la stessa posizione, casella per casella.

«Sospesa perché?»

«Si faceva così, quando era tardi. Chi doveva muovere scriveva la mossa di nascosto, la chiudeva in una busta e la partita riprendeva il giorno dopo. Si chiama mossa in busta.» Ines ha girato la pagina. Dopo, era bianca. «Solo che il giorno dopo Lidia non è venuta. Era partita nella notte, con una nave. Non ha lasciato nemmeno un biglietto.»

«E lui?»

«Ettore l'ha aspettata qui fino a sera, con la giacca buona. Poi è andato a lavorare.» Ines ha chiuso il registro piano, come si chiude la porta di una camera dove qualcuno dorme. «Faceva l'autista. Per trent'anni ha guidato l'ultimo 36.»""",
     [("Chi è Ines?", "Una ex insegnante che gioca al circolo", "La donna che è partita", "La madre di Ettore", "Una passeggera del 36"),
      ("Perché la partita è stata sospesa?", "Era tardi", "Ettore stava male", "Hanno litigato", "Mancava un pezzo"),
      ("Che cosa è una mossa in busta?", "Una mossa scritta in segreto", "Una mossa vietata", "Una mossa spedita per posta", "L'ultima mossa della partita"),
      ("Che lavoro faceva Ettore?", "L'autista", "Il marinaio", "Il professore", "Il barista")],
     [("il registro", "register, record book"), ("la polvere", "dust", "Il registro era pieno di polvere."), ("sospeso", "suspended, adjourned", "La partita è stata sospesa alle 23 e 40."), ("tirare fuori", "to take out", "Ha tirato fuori un registro.")],
     ("Racconta che cosa è successo il 14 maggio 1987 e il giorno dopo.", ["ettore|lidia", "sospesa|partita|nave|aspettato|aspettata"],
      "Ettore e Lidia giocavano la finale del torneo. Alle 23 e 40 la partita è stata sospesa. Il giorno dopo Ettore ha aspettato Lidia fino a sera, ma lei era partita con una nave.")),
]

B2 = [
    ("La giacca buona", "La partita è cominciata nel 1987 tra Ettore, un autista, e Lidia, che partì nella notte. Qualcuno la sta continuando.", """«E dov'è adesso, Ettore?» chiese Irene, benché dalla faccia di Ines avesse già capito.

«È morto a gennaio. Eravamo in nove al funerale, contando il prete e un cane che era entrato per il freddo.»

Irene tornò a casa a piedi, scendendo per i vicoli. Pioveva appena, quella pioggia di Genova che non cade: sta lì. Ormai le era chiaro chi scriveva. Se dall'altra parte ci fosse stato un amico di Ettore, avrebbe saputo del funerale. Poteva essere soltanto qualcuno che era stato via a lungo, e che tornando aveva cercato l'unica cosa rimasta al suo posto: l'ultimo autobus del giovedì.

Lidia Costa era tornata. E credeva che al volante del 36 ci fosse ancora lui.

Quella notte Irene non riuscì a dormire. Si chiese perché una donna di quasi settant'anni non salisse semplicemente davanti, a salutarlo. Poi pensò che, da dove si sedeva, Lidia vedeva solo una nuca, un berretto e due mani sul volante; e che, dopo trentanove anni, forse una nuca è già abbastanza, forse è perfino troppo.

La mattina dopo andò al deposito prima del turno. Walter ascoltò tutta la storia senza fare battute, cosa che non gli succedeva dal 2006.

«Ettore lo conoscevo» disse alla fine. «Mi ha insegnato lui a cambiare le cinghie. Non parlava mai, però ogni 15 di maggio veniva a lavorare con la giacca buona. Noi credevamo che fosse il suo compleanno.»

Irene guardò la fila di autobus spenti. «Come faccio a dirglielo, Walter? Le ho già rubato cinque mosse.»

Lui ci pensò, strofinando una chiave inglese che era già pulita.

«Prima trovala» disse. «Le brutte notizie si danno in faccia, non sul sedile.»""",
     [("Che cosa ha saputo Irene da Ines?", "Che Ettore è morto", "Che Ettore si è sposato", "Che Lidia vive a Genova", "Che la partita era truccata"),
      ("Perché Irene pensa che scriva Lidia?", "Solo chi è stato via non sa del funerale", "Ha riconosciuto la scrittura", "L'ha vista salire", "Glielo ha detto Walter"),
      ("Che cosa faceva Ettore ogni 15 maggio?", "Si vestiva bene", "Festeggiava il compleanno", "Restava a casa", "Andava al circolo"),
      ("Che consiglio dà Walter?", "Di parlarle di persona", "Di scriverle la verità", "Di finire la partita", "Di dimenticare tutto")],
     [("il funerale", "funeral"), ("il volante", "steering wheel"), ("la nuca", "nape, back of the neck", "Il sole mi scaldava la nuca."), ("fare battute", "to crack jokes", "Walter ascoltò senza fare battute.")],
     ("Ha ragione Walter? Come daresti tu una brutta notizia?", ["di persona|in faccia|telefono|lettera|direi|parlerei|scriverei", "perché|se|prima"],
      "Credo che Walter abbia ragione: una brutta notizia si dà di persona, perché così chi la riceve non resta solo. Prima chiederei se ha un momento per sedersi, e poi parlerei senza girarci intorno.")),
    ("Il ragazzo con le cuffie", "Chi scrive è Lidia, tornata dopo trentanove anni. Non sa che Ettore è morto. Irene deve trovarla.", """Il giovedì seguente Irene contò i passeggeri uno per uno. Di donne sui settant'anni non ne salì nemmeno mezza. Eppure al capolinea la busta era lì.

Allora ricontrollò il quaderno e notò una cosa che avrebbe dovuto vedere subito: c'era una sola persona presente ogni giovedì, senza eccezioni. Il ragazzo con le cuffie.

La settimana dopo, invece di spegnere il motore al capolinea, chiuse le porte.

«Scusa» disse forte, senza girarsi. «Tu. Quello con lo zaino.»

Il ragazzo si tolse le cuffie. Si capì subito che non stava ascoltando niente. «Io non ho fatto niente» disse, come dicono tutti quelli che hanno fatto qualcosa.

Si chiamava Samir, aveva sedici anni e studiava, quando capitava, all'istituto nautico. Raccontò che in ottobre, in biblioteca, una signora l'aveva battuto a scacchi in undici mosse e poi gli aveva offerto una focaccia. Da allora giocavano insieme tutti i pomeriggi. Lei aveva una gamba malata e non poteva prendere l'autobus di notte, perciò gli aveva chiesto un favore: portare una busta il giovedì, ritirarne un'altra, non fare domande.

«E tu non ne hai fatte?»

«Una. Le ho chiesto perché non gli telefonava. Ha detto che certe persone, se le chiami, rispondono; se invece le aspetti, vengono.» Samir alzò le spalle. «A me sembrava una cosa da matti. Però da quando arrivano le risposte cammina meglio.»

Irene sentì un peso nello stomaco. «Le hai mai detto chi guida?»

Il ragazzo la guardò, e per la prima volta sembrò molto più giovane di sedici anni.

«Le ho detto che c'è un autista con il berretto» mormorò. «Non mi ha chiesto altro. E io ho visto che era contenta, e non ho detto altro.»

Restarono così, in due, sull'autobus acceso, ciascuno con la sua metà della stessa bugia.""",
     [("Come scopre Irene chi porta le buste?", "Controlla i suoi appunti", "Lo vede nello specchio", "Glielo dice un passeggero", "Segue il ragazzo a casa"),
      ("Come ha conosciuto Lidia, Samir?", "Giocando in biblioteca", "Viaggiando sul 36", "Studiando al nautico", "Lavorando in un forno"),
      ("Perché Lidia non viene di persona?", "Ha problemi a una gamba", "Ha paura del buio", "Abita in un'altra città", "Non sa la strada"),
      ("Che cosa ha nascosto Samir a Lidia?", "Che non guida un uomo", "Che ha letto le lettere", "Che non sa giocare", "Che Ettore è morto")],
     [("battere", "to beat", "Una signora l'aveva battuto in undici mosse."), ("ritirare", "to collect, to pick up", "Devo ritirare un pacco alla posta."), ("alzare le spalle", "to shrug", "Samir alzò le spalle."), ("mormorare", "to murmur", "«Non mi ha chiesto altro» mormorò.")],
     ("Samir ha fatto bene a non dire niente a Lidia? Perché?", ["secondo me|penso|credo|fatto bene|fatto male|avrebbe", "perché|ma|però|se"],
      "Secondo me ha fatto male, ma lo capisco. Se avesse detto subito che guidava una donna, Lidia avrebbe scoperto tutto. Lui però vedeva che era felice, e a sedici anni è difficile spegnere la felicità di qualcuno.")),
    ("Focaccia e tè nero", "A portare le buste è Samir, un ragazzo che gioca a scacchi con Lidia. Anche lui le ha nascosto qualcosa.", """Lidia Costa abitava al quinto piano, in una casa che guardava il porto. Aveva i capelli bianchi, corti, e uno sguardo che ti metteva subito in svantaggio di un pedone.

Samir l'aveva presentata come «una mia amica che gioca». Non era una bugia, ma nemmeno la verità, e Irene salì gli ultimi gradini sentendo il cuore nelle orecchie.

«Un'amica che gioca» ripeté Lidia versando il tè. «Vediamo.»

Giocarono. Irene perse in venti minuti. Mentre rimettevano a posto i pezzi, chiese, come se niente fosse, dove avesse imparato.

«Al circolo dei caruggi. Ero l'unica donna, a parte Ines, che ci guardava tutti come compiti sbagliati.» Lidia sorrise alla scacchiera. «C'era un ragazzo che guidava gli autobus. Giocava male quando vinceva e benissimo quando perdeva. Per tre anni non mi disse niente. Io aspettavo, lui aspettava. Due stupidi con due tazze di caffè.»

«E poi?»

«Poi mi offrirono un posto da interprete a Rotterdam, su una nave che partiva quella notte. Pensai: se durante la partita mi chiede di restare, resto. Giocammo quattro ore. Alla ventitreesima mossa sospesero, lui scrisse qualcosa su un foglio, lo chiuse nella busta e mi diede la buonanotte.» Alzò la tazza. «La buonanotte, capisce? Così andai al porto.»

Samir aveva smesso di masticare.

«E adesso gioca di nuovo con lui» disse piano Irene.

«Adesso sì. È diventato prudente, sa? Difende. Da giovane si buttava addosso alla gente come un temporale.» Lidia guardò fuori, verso le luci delle navi. «Mi chiedo che cosa gli sia successo.»

Era il momento. Irene aprì la bocca. Lidia in quell'istante si voltò, con gli occhi lucidi e felici, e disse: «Ne prenda ancora, di focaccia. È quella buona.»

E Irene ne prese ancora.""",
     [("Come presenta Samir Irene a Lidia?", "Come un'amica", "Come l'autista del 36", "Come sua sorella", "Come un'insegnante"),
      ("Perché Lidia partì nel 1987?", "Ettore non le chiese di restare", "Aveva perso la partita", "Ettore amava un'altra", "La sua famiglia era a Rotterdam"),
      ("Che cosa nota Lidia del gioco di «Ettore»?", "È diventato più cauto", "È peggiorato molto", "È rimasto identico", "È diventato più veloce"),
      ("Che cosa fa Irene alla fine?", "Non trova il coraggio di parlare", "Racconta tutto a Lidia", "Esce senza salutare", "Vince la partita")],
     [("il gradino", "step, stair", "Salì gli ultimi gradini."), ("come se niente fosse", "as if nothing had happened, casually"), ("buttarsi addosso", "to throw oneself on", "Si buttava addosso alla gente come un temporale."), ("gli occhi lucidi", "eyes bright with tears", "Si voltò con gli occhi lucidi.")],
     ("Se Ettore avesse parlato quella sera, che cosa sarebbe successo?", ["se avesse|avesse", "sarebbe|avrebbe|sarebbero|avrebbero"],
      "Se Ettore le avesse chiesto di restare, Lidia non sarebbe partita. Forse avrebbero finito la partita il giorno dopo, e forse si sarebbero sposati. Oppure avrebbero litigato per chi aveva vinto.")),
    ("L'armadietto 41", "Lidia crede di giocare con Ettore. Irene l'ha conosciuta, ma non ha avuto il coraggio di dirle la verità.", """«Sei andata per dirglielo e hai mangiato la focaccia» riassunse Walter.

«Era quella buona.»

Walter la guardò a lungo. Poi, senza dire una parola, prese un mazzo di chiavi dal chiodo e le fece segno di seguirlo.

In fondo al deposito, dietro le gomme vecchie, c'era una fila di armadietti che nessuno usava più. Il numero 41 aveva ancora l'etichetta: PARODI E.

«Quando è andato in pensione non l'ha svuotato» spiegò Walter. «Diceva che sarebbe passato. Poi, sai com'è. A gennaio avrei dovuto aprirlo io, ma non me la sono sentita.»

La chiave girò a fatica. Dentro c'erano un berretto, un ombrello, un pettine, una scacchiera da viaggio con i pezzi incollati dal tempo. Sull'interno dello sportello, attaccati con lo scotch, trentanove biglietti dell'autobus, uno per anno, tutti con la stessa data: 15 maggio.

E in fondo, dentro una busta di plastica perché non prendesse umidità, un'altra busta, piccola, giallina, chiusa con la cera. Sopra, a macchina: «Circolo Scacchistico. Mossa in busta. Bianco: Parodi. Da aprire alla ripresa.»

«Non l'ha mai aperta nessuno» disse Irene, a voce bassissima.

«Nessuno ha mai ripreso.»

Irene la tenne contro la luce. Si vedeva l'ombra di una scritta, ma non si riusciva a leggere. Le sarebbe bastato un dito. Per cinque settimane aveva fatto le mosse di quell'uomo; la mossa vera, l'unica che contava, era lì da trentanove anni.

«Non è mia» disse alla fine.

«No» confermò Walter. Si mise le mani in tasca e guardò il soffitto, che perdeva. «Però sai guidare. E quella signora, se non mi sbaglio, ha una gamba malata e un autobus che non passa mai sotto casa.»

Irene ci mise qualche secondo.

«Walter. È vietato.»

«Vietatissimo» disse lui, felice.""",
     [("Che cosa contiene l'armadietto?", "Gli oggetti di Ettore", "Gomme vecchie", "I registri del circolo", "Le lettere di Lidia"),
      ("Che cosa dimostrano i trentanove biglietti?", "Che Ettore non ha dimenticato", "Che Ettore viaggiava molto", "Che Ettore era ordinato", "Che Ettore non pagava"),
      ("Perché Irene non apre la busta?", "Pensa che spetti a Lidia", "Ha paura di Walter", "Non riesce a romperla", "Sa già che cosa c'è scritto"),
      ("Che cosa propone Walter?", "Di andare a prendere Lidia con l'autobus", "Di spedire la busta", "Di rubare un autobus", "Di telefonare al circolo")],
     [("l'armadietto", "locker", "L'armadietto numero 41 era di Ettore."), ("andare in pensione", "to retire", "Quando è andato in pensione non l'ha svuotato."), ("non sentirsela", "not to feel up to it", "Non me la sono sentita."), ("a fatica", "with difficulty", "La chiave girò a fatica.")],
     ("Che cosa c'è scritto nella busta, secondo te?", ["secondo me|penso|credo|forse|potrebbe|immagino"],
      "Secondo me non c'è una mossa. Penso che Ettore abbia scritto quello che non riusciva a dire a voce, per esempio «Resta qui». E Lidia non l'ha mai saputo.")),
]

C1 = [
    ("Corsa speciale", "Nell'armadietto di Ettore c'è la busta del 1987, ancora chiusa. Irene decide di portarla a Lidia, a modo suo.", """Giovedì, a mezzanotte e quaranta, il 36 fece una cosa che in settantun anni di servizio non aveva mai fatto: svoltò a sinistra.

I passeggeri della notte se ne accorsero uno alla volta. La signora con il violoncello alzò un sopracciglio. I due infermieri si svegliarono, videro sfilare una strada sconosciuta e, con la calma di chi ne ha viste di peggio, si riaddormentarono. La coppia smise di litigare, il che, considerato che non erano ancora a piazza Manin, fu il segno più evidente che qualcosa non andava.

«Deviazione» annunciò Irene al microfono. E poiché mentire non le era mai riuscito bene: «Cioè, no. È una faccenda privata. Chi ha fretta può scendere, chi non ce l'ha mi fa un favore.»

Non scese nessuno. L'uomo con l'ombrello, anzi, si spostò due file più avanti.

L'autobus si fermò sotto la casa che guardava il porto, occupando metà della via e, per intero, la pazienza di un tassista. Samir scese di corsa. Ci mise undici minuti, durante i quali nessuno guardò l'orologio e tutti guardarono il portone.

Lidia comparve al braccio del ragazzo, con un cappotto blu e un bastone che portava come si porta un'arma da cerimonia. Si fermò davanti alla porta aperta. Dal marciapiede, per la prima volta, vedeva il posto di guida di fronte e non di spalle.

Vide una giovane donna con un berretto troppo grande.

Irene si era preparata un discorso. Lo aveva provato a Multa, che si era ritirata nel guscio. Adesso, di quel discorso, non le restava nemmeno il verbo.

«Buonasera, signora Costa» disse. «Sono io quella che difende.»

Ci fu un silenzio in cui si sentì soltanto il motore. Lidia guardò il berretto, le mani sul volante, di nuovo il berretto. Poi appoggiò il bastone sul primo gradino e salì.

«Lo sapevo» disse, passandole accanto. «Lui la regina non l'avrebbe mossa così presto neanche sotto tortura.»""",
     [("Come reagiscono i passeggeri alla deviazione?", "Restano tutti a bordo", "Protestano con forza", "Scendono quasi tutti", "Chiamano la polizia"),
      ("Perché Irene confessa che la faccenda è privata?", "Non è capace di mentire", "Teme il tassista", "Glielo chiede Samir", "Vuole farsi pubblicità"),
      ("Che cosa rivela la battuta finale di Lidia?", "Aveva già capito tutto", "È furiosa con Irene", "Non ha riconosciuto Irene", "Credeva ancora che giocasse Ettore"),
      ("Che effetto ha il tono con cui è raccontata la scena?", "Alleggerisce la tensione", "Mette in ridicolo Lidia", "Rende tutto minaccioso", "Accusa l'azienda dei trasporti")],
     [("svoltare", "to turn (a vehicle)", "L'autobus svoltò a sinistra."), ("la faccenda", "matter, business", "È una faccenda privata."), ("comparire", "to appear", "Lidia comparve al braccio del ragazzo."), ("il guscio", "shell", "La tartaruga si era ritirata nel guscio.")],
     ("Prova a dire tu a Lidia quello che Irene non riesce a dire: chi sei, che cosa hai fatto e perché.", ["mi dispiace|scusi|perdoni|mi scusi", "ettore|busta|lettere|mossa|mosse|partita", "perché|credevo|avrei|non sapevo|volevo"],
      "Signora, Le devo delle scuse. Le mosse che ha ricevuto le ho fatte io. All'inizio non sapevo di chi fosse la partita; quando l'ho capito, avrei dovuto fermarmi. Non l'ho fatto perché aspettavo il giovedì quanto Lei. Ettore è morto a gennaio. Mi dispiace che debba saperlo da me, e così tardi.")),
    ("Alla ripresa", "Irene ha portato l'autobus sotto casa di Lidia, che aveva già capito di non giocare con Ettore.", """«Da quando lo sa?» chiese Irene.

«Dalla seconda busta.» Lidia si era seduta in fondo, al suo posto: quello su cui per sette settimane si erano seduti, al posto suo, i fogli. «Ettore avrebbe attaccato e avrebbe perso. Lei si è difesa. Mi sono detta: o è diventato saggio, o è morto. E un uomo così non diventa saggio.»

Nessuno, sull'autobus, finse di non ascoltare. La signora con il violoncello si era addirittura tolta il cappello.

«E perché ha continuato?»

Lidia ci pensò con la stessa serietà che metteva nelle aperture. «Perché finché arrivava una risposta, non ero costretta a chiedere. Alla mia età si impara che le domande hanno questo difetto: che dopo si sa.» Passò il pollice sul manico del bastone. «Quando?»

«A gennaio.»

«Io sono tornata a ottobre dell'anno scorso.» Lo disse senza alzare la voce. «Per tre mesi ho rimandato. Mi pareva scortese piombargli in casa. Volevo prima perdere un po' di peso.»

Fu l'uomo con l'ombrello a porgerle un fazzoletto. Lei lo guardò come se le avesse offerto un pesce, poi lo prese.

Irene andò al posto di guida e tornò con la busta giallina. Gliela mise in mano senza spiegazioni, perché non ce n'era bisogno: la data era scritta sopra, e così la grafia, e trentanove anni.

«Era nel suo armadietto. Non l'ha mai aperta nessuno.»

Lidia la pesò sul palmo. Ci sono oggetti che, a guardarli, sembrano aver aspettato apposta. «C'è scritto: da aprire alla ripresa» osservò. «Ettore era un disastro in tutto, ma il regolamento lo rispettava.» Alzò gli occhi verso Samir. «Ce l'hai, la scacchiera?»

Il ragazzo l'aveva. La tirò fuori dallo zaino, la aprì sul sedile e, senza sbagliare una casella, dispose i pezzi come stavano alle ore 23 e 40 del 14 maggio 1987.

Allora Lidia Costa, davanti a undici testimoni e a un tassista che nel frattempo era salito a protestare ed era rimasto, ruppe la cera.""",
     [("Perché Lidia ha continuato a giocare?", "Per rimandare una brutta notizia", "Per smascherare Irene", "Per vincere il torneo", "Per non deludere Samir"),
      ("Che cosa rimpiange Lidia, senza dirlo apertamente?", "Di aver aspettato troppo a cercarlo", "Di aver lasciato gli scacchi", "Di essere tornata a Genova", "Di aver letto le lettere"),
      ("Che cosa intende con «le domande hanno questo difetto: che dopo si sa»?", "A volte si preferisce restare nel dubbio", "Fare domande è maleducato", "Le risposte sono spesso false", "I vecchi sanno già tutto"),
      ("Che cosa mostra il gesto di Samir con i pezzi?", "Conosce la posizione a memoria", "Vuole giocare lui", "Non ha capito la situazione", "Ha fretta di andarsene")],
     [("rimandare", "to put off", "Per tre mesi ho rimandato."), ("piombare", "to turn up unannounced; to plunge", "Mi pareva scortese piombargli in casa."), ("porgere", "to hand, to hold out", "L'uomo le porse un fazzoletto."), ("il regolamento", "rules, regulations", "Ettore rispettava il regolamento.")],
     ("«Finché arrivava una risposta, non ero costretta a chiedere.» Ti è mai capitato di rimandare una domanda per paura della risposta?", ["risposta|domanda|sapere|chiedere|chiesto", "paura|rimandato|rimandavo|preferivo|temevo|aspettato", "quando|una volta|alla fine|poi"],
      "Sì, e per una sciocchezza, o almeno così mi dicevo. Avevo fatto un esame medico e per due settimane non ho ritirato il risultato. Finché la busta era all'ospedale, stavo bene. Alla fine ci è andata mia sorella. Non era niente, ma ricordo ancora il sollievo e, subito dopo, la vergogna: avevo passato due settimane ad avere paura di un foglio.")),
    ("Ventiquattresima", "Lidia ha tra le mani la mossa che Ettore chiuse in una busta trentanove anni fa. La cera è rotta.", """Dentro c'era un foglietto piegato in quattro. Lidia lo aprì, lo lesse, lo richiuse. Poi lo riaprì, come si torna indietro a controllare di aver spento il gas.

Nessuno osò chiedere. Fu lei a porgerlo a Irene. «Legga Lei. Ad alta voce. Io non ho gli occhiali», e li aveva sul naso.

La scrittura era quella di uno che al deposito firmava i turni: diritta, spigolosa, con le maiuscole troppo grandi.

«Ventiquattresima mossa del bianco» lesse Irene. «Offro la patta. Ho guardato bene, potrei vincere in nove mosse, ma non mi interessa. Quello che vorrei è che domani sera, invece di riprendere, venissi a cena. So che di solito in una busta si mette altro. Se accetti, non dire niente: muovi un pezzo qualsiasi. Se non accetti, muovi un pezzo qualsiasi e faccio finta di niente anch'io. E.»

Il motore era spento. Da qualche parte, giù al porto, una nave suonò due volte.

«Nove mosse» disse infine Lidia. Le tremava la voce, ma non per quello che credevano tutti. «Nove! Samir, fammi vedere quella torre.»

Si chinarono tutti e tre sulla scacchiera. Provarono. Ettore aveva torto: le mosse erano undici, e alla settima il nero avrebbe avuto una via d'uscita. Lidia la trovò in meno di un minuto e scoppiò a ridere, una risata bassa e lunghissima, che a un certo punto divenne un'altra cosa e poi tornò a essere una risata.

«Avrei vinto io» annunciò all'autobus, asciugandosi gli occhi con il fazzoletto dello sconosciuto. «Che restasse agli atti.»

Poi guardò la scacchiera ancora un momento. Con due dita prese un pezzo, il più piccolo, un pedone di quelli a cui nessuno bada, e lo spinse avanti di una casella.

«Un pezzo qualsiasi» disse.""",
     [("Che cosa conteneva la busta?", "Un invito a cena", "Una mossa geniale", "Una lettera d'addio", "La rinuncia al torneo"),
      ("Perché Lidia dice di non avere gli occhiali?", "È troppo commossa per leggere", "Li ha persi salendo", "Non riconosce la scrittura", "Vuole mettere alla prova Irene"),
      ("Che cosa la fa ridere?", "Ettore aveva calcolato male", "Samir sbaglia la mossa", "Il tassista protesta", "La cena era già pagata"),
      ("Che cosa significa la mossa del pedone?", "Accetta l'invito", "Vuole ricominciare da capo", "Rinuncia alla partita", "Dimostra di avere ragione")],
     [("la patta", "draw (in chess)", "Offro la patta."), ("una via d'uscita", "a way out", "Il nero avrebbe avuto una via d'uscita."), ("badare a", "to pay attention to", "Un pedone a cui nessuno bada."), ("agli atti", "on the record", "Che resti agli atti: avrei vinto io.")],
     ("Spiega il gesto finale di Lidia a chi non ha letto la storia.", ["pedone|pezzo|mossa", "accetta|accettare|invito|cena|sì", "ettore|busta|trentanove|anni"],
      "Trentanove anni prima Ettore l'aveva invitata a cena, ma l'aveva fatto dentro una busta che lei non ha mai aperto. Le chiedeva di rispondere muovendo un pezzo qualsiasi. Quando Lidia spinge avanti il pedone, non sta giocando: sta dicendo di sì, a un uomo che non può più saperlo, davanti a persone che lo sapranno per lui.")),
    ("Capolinea", "Nella busta c'era un invito a cena. Lidia, dopo trentanove anni, ha accettato.", """Della deviazione l'azienda venne a sapere tutto, grazie a un reclamo del tassista scritto, per la verità, in termini così commossi che il direttore non riuscì a capire di che cosa si lamentasse. Irene ebbe due giorni di sospensione, che trascorse al circolo. Ines aveva fatto riparare l'orologio, e da allora il circolo risultò aperto.

La cena si fece il 15 maggio. Il tavolo era per due, ma si presentarono in quattordici, chi con una sedia, chi con una teglia. Walter arrivò con la giacca buona. A capotavola misero il berretto, e nessuno ne parlò, né ce ne fu bisogno. Lidia ordinò un chinotto e lo bevve tutto lei.

Samir quell'estate vinse il torneo dei ragazzi, perse quello degli adulti e fu promosso con un debito in matematica, circostanza che Ines prese come un'offesa personale. Quanto a Multa, mangiò un secondo pedone, stavolta di plastica, con conseguenze che è meglio non raccontare.

Irene continuò a guidare l'ultimo 36. Certe notti Lidia si sedeva in fondo, scendeva al capolinea, guardava le luci e risaliva. Non parlavano quasi. C'è un modo di stare zitti che si impara solo avendo detto prima tutto.

Un giovedì di novembre, facendo il giro dei sedili, Irene trovò un guanto, un biglietto della lotteria e un uomo addormentato, che accompagnò alla porta. L'ultimo posto era vuoto. Rimase a guardarlo.

Poi andò a prendere la borsa. Tirò fuori un foglio, disegnò sessantaquattro caselle, ci mise i pezzi al loro posto, tutti, dal primo all'ultimo, come all'inizio di qualsiasi cosa, e mosse un cavallo.

Sotto scrisse tre parole. Chiuse la busta, non troppo bene, perché chi l'avesse trovata potesse aprirla senza sentirsi in colpa, e la appoggiò sul sedile.

Spense le luci. Fuori, il mare era una riga nera.

«Cominciamo?» diceva il foglio. «Tocca a te.»""",
     [("Come punisce l'azienda Irene?", "Con una breve sospensione", "Con una multa", "Con il licenziamento", "Con un cambio di linea"),
      ("Che cosa rappresenta il berretto a capotavola?", "L'assenza di Ettore", "Lo scherzo di Walter", "Il premio del torneo", "La nuova divisa di Irene"),
      ("Perché Irene non chiude bene la busta?", "Vuole che qualcuno la apra", "Ha finito la colla", "Ha fretta di tornare a casa", "Teme che sia vietato"),
      ("Che rapporto c'è tra il finale e l'inizio della storia?", "Irene prende il posto di chi scrive", "La prima busta era di Irene", "La partita di Ettore ricomincia", "Irene vuole ritrovare Lidia")],
     [("il reclamo", "complaint", "Ho fatto reclamo alla compagnia aerea."), ("a capotavola", "at the head of the table", "A capotavola misero il berretto."), ("la teglia", "baking tin", "Qualcuno arrivò con una teglia di lasagne."), ("sentirsi in colpa", "to feel guilty", "Poteva aprirla senza sentirsi in colpa.")],
     ("Hai trovato tu la busta sull'ultimo sedile. Racconta che cosa succede dopo.", ["busta|foglio|mossa|sedile|autobus", "ho|sono|avevo|era|decisi|risposi|scrissi|presi", "poi|dopo|il giorno dopo|la settimana dopo|giovedì|alla fine"],
      "Avevo sbagliato autobus, come al solito, e mi ero seduta in fondo per non farmi notare. La busta era lì, mezza aperta. A scacchi non so giocare, perciò la portai a mia figlia, che ha nove anni e non perde mai. «È facile» disse, e mosse un pedone. Il giovedì dopo tornammo insieme. Non so ancora chi scriva, ma siamo alla dodicesima mossa, e da un mese a cena non guarda più il telefono.")),
]

MODULE = "storia"


def unit(uid, cefr, number, title, episodes, first):
    lessons = []
    for i, (name, so_far, text, questions, cards, (prompt, keywords, model)) in enumerate(episodes, 1):
        lesson = reading_lesson(uid, i, f"{first + i - 1}. {name}", text, questions, cards)
        lesson["goal"] = f"Finora: {so_far}" if so_far else "Comincia qui: una storia in dodici puntate."
        lesson["takeaway"] = ("Leggi per sapere come va a finire: le parole nuove si ricordano meglio in una storia."
                              if i < len(episodes) else "Hai finito questa parte della storia. Prova a raccontarla a qualcuno.")
        lesson["exercises"].append({
            "type": "speak_respond", "id": f"{lesson['id']}-s1", "stage": "use", "instruction": "Rispondi ad alta voce.",
            "prompt": prompt, "keywords": keywords, "modelAnswer": model,
        })
        lessons.append(lesson)
    words = sum(len(e[2].split()) for e in episodes) // len(episodes)
    _write(uid, "LET", MODULE, "Racconti a puntate", title,
           f"Alla fine dell'unità hai letto quattro puntate della storia «Mossa in busta» (livello {cefr}).",
           "Lettura estensiva: seguire una storia, i personaggi e quello che non dicono.",
           f"Part {number} of a story in twelve episodes, at {cefr} (about {words} words each). A night bus, a chess game and an envelope nobody opened.", lessons, cefr)


if __name__ == "__main__":
    unit("lib-r-mossa-b1", "B1", 1, "Mossa in busta, prima parte", B1, 1)
    unit("lib-r-mossa-b2", "B2", 2, "Mossa in busta, seconda parte", B2, 5)
    unit("lib-r-mossa-c1", "C1", 3, "Mossa in busta, terza parte", C1, 9)
    # Both stories stand under one heading, the first one first.
    path = COURSE / "course.json"
    course = json.loads(path.read_text(encoding="utf-8"))
    story = next(m for m in course["modules"] if m["id"] == MODULE)
    story["title"] = "Racconti a puntate"
    story["description"] = "Due storie a puntate. «La chiave di ottone» va da A1 a B2, «Mossa in busta» da B1 a C1. Comincia ogni storia dalla prima parte."
    path.write_text(json.dumps(course, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
