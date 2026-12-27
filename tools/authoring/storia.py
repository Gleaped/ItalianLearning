"""The serial story of the reading library, "La chiave di ottone": sixteen episodes in four units.

The language climbs with the plot: the present tense (A1), the past tenses (A2), then the congiuntivo,
the condizionale and the trapassato (B1), and the passato remoto of novels (B2). Run it again after changing an episode:

    python3 -B tools/authoring/storia.py

Episode: (title, what happened so far, text, questions, cards, spoken task)
Card: (Italian, English) with the example taken from the text, or (Italian, English, example)
Spoken task: (prompt, keywords, model answer)
"""
import json

from library import COURSE, _write, reading_lesson

A1 = [
    ("Il cappotto", None, """È sabato mattina. Nina è al mercato di Pietrachiara, un piccolo paese vicino al mare. Nina ha ventisei anni e lavora in una libreria. Oggi fa freddo e lei cerca un cappotto. Su un tavolo vede un cappotto rosso. È vecchio, ma è molto bello.

«Quanto costa?» chiede Nina.

«Dieci euro, signorina.»

Nina paga e torna a casa contenta. A casa prova il cappotto e si guarda allo specchio. Poi mette una mano in tasca. C'è qualcosa! È una chiave piccola, di ottone. E c'è anche un biglietto. Sul biglietto c'è una frase: «La porta è azzurra».""",
     [("Dove lavora Nina?", "In una libreria", "Al mercato", "In un ristorante"),
      ("Com'è il cappotto?", "Rosso e vecchio", "Azzurro e nuovo", "Rosso e nuovo"),
      ("Che cosa trova Nina nella tasca?", "Una chiave e un biglietto", "Una fotografia e dieci euro", "Un biglietto e dieci euro")],
     [("il cappotto", "coat"), ("la chiave", "key"), ("la tasca", "pocket"), ("azzurro", "light blue", "La porta è azzurra.")],
     ("Racconta: che cosa compra Nina? Che cosa trova?", ["cappotto", "chiave"],
      "Nina compra un cappotto rosso al mercato. Nella tasca trova una chiave e un biglietto.")),
    ("Il vicino", "Nina compra un vecchio cappotto rosso. Nella tasca c'è una chiave.", """Nina abita al secondo piano. Al primo piano abita Tommaso. Tommaso ha trent'anni, fa il panettiere e ha un gatto grigio, Briciola. Nina suona alla porta.

«Ciao, Tommaso. Guarda: questa chiave è nel mio cappotto nuovo!»

Tommaso prende la chiave e la guarda bene. «È una chiave vecchia. Non è di una casa moderna.»

«E leggi qui: la porta è azzurra. Conosci una porta azzurra in paese?»

Tommaso pensa un momento. «In piazza le porte sono verdi. In via Roma sono marroni. Una porta azzurra… no, non lo so.»

«Domani è domenica. Cerchiamo insieme?» chiede Nina.

«Va bene. Ma prima facciamo colazione: porto io i cornetti!»""",
     [("Che lavoro fa Tommaso?", "Il panettiere", "Il barista", "Il professore"),
      ("Di che colore sono le porte in piazza?", "Verdi", "Marroni", "Azzurre"),
      ("Che cosa fanno domani Nina e Tommaso?", "Cercano la porta", "Tornano al mercato", "Vanno al mare")],
     [("il panettiere", "baker"), ("il vicino", "neighbour", "Tommaso è il vicino di Nina."), ("il paese", "small town; country"), ("insieme", "together")],
     ("Chi è Tommaso? Di' due o tre cose.", ["panettiere|vicino|gatto|trent'anni"],
      "Tommaso è il vicino di Nina. Ha trent'anni, fa il panettiere e ha un gatto grigio.")),
    ("La porta azzurra", "Nina e il suo vicino Tommaso cercano una porta azzurra.", """È domenica. Nina e Tommaso camminano per il paese. Guardano tutte le porte: una porta rossa, due porte gialle, molte porte verdi. Ma una porta azzurra non c'è.

Alle undici arrivano vicino al porto. Qui le strade sono strette e silenziose. Briciola, il gatto di Tommaso, cammina davanti a loro. Poi entra in una strada piccola.

«Briciola, vieni qui!» dice Tommaso. Ma il gatto non torna.

Nina e Tommaso vanno a vedere. Il gatto è davanti a un vecchio negozio. Le finestre sono chiuse. Sopra la porta c'è una parola: «FORNO». E la porta è azzurra!

Nina prende la chiave. Il suo cuore batte forte.""",
     [("Dove arrivano alle undici?", "Vicino al porto", "In piazza", "Alla stazione"),
      ("Chi trova la porta azzurra?", "Il gatto", "Tommaso", "Una signora"),
      ("Com'è il negozio?", "Vecchio e chiuso", "Nuovo e chiuso", "Vecchio e aperto")],
     [("il porto", "harbour"), ("stretto", "narrow", "Vicino al porto le strade sono strette."), ("il forno", "oven; bakery", "Il vecchio forno ha la porta azzurra."), ("il cuore", "heart")],
     ("Secondo te, che cosa c'è dietro la porta?", ["c'è|ci sono|penso|secondo me|forse"],
      "Secondo me c'è un vecchio forno. Forse ci sono anche dei soldi!")),
    ("Dentro il forno", "Davanti al porto c'è un vecchio forno con la porta azzurra.", """Nina mette la chiave nella porta e gira. La porta si apre!

Dentro è buio. Tommaso accende la luce del telefono. Vedono un forno grande, un tavolo lungo e molte sedie. C'è polvere dappertutto.

«È una vecchia panetteria!» dice Tommaso. «È bellissima.»

Sul tavolo c'è una scatola di legno. Nina apre la scatola. Dentro ci sono due cose: un quaderno di ricette e una fotografia in bianco e nero. Nella foto ci sono due ragazze. Ridono e hanno in mano un pane grande. Una delle ragazze porta un cappotto.

«Tommaso, guarda bene» dice Nina. «Questo è il mio cappotto!»""",
     [("Che cosa c'è sul tavolo?", "Una scatola", "Un pane", "Una lampada"),
      ("Che cosa c'è nel quaderno?", "Delle ricette", "Delle fotografie", "Dei disegni"),
      ("Chi c'è nella fotografia?", "Due ragazze", "Due ragazzi", "Una famiglia")],
     [("buio", "dark"), ("la polvere", "dust"), ("la scatola di legno", "wooden box"), ("la ricetta", "recipe; prescription", "Nel quaderno ci sono molte ricette.")],
     ("Descrivi la fotografia: chi c'è? Che cosa fanno?", ["ragazze", "ridono|pane|cappotto|foto"],
      "Nella foto ci sono due ragazze. Ridono e hanno in mano un pane grande. Una porta il cappotto di Nina.")),
]

A2 = [
    ("La fotografia", "Nel vecchio forno Nina e Tommaso trovano un quaderno di ricette e la foto di due ragazze.", """Nina ha portato la fotografia a casa e l'ha guardata tutta la sera. Dietro c'erano due nomi e una data: «Ada e Lucia, dicembre 1958».

Il giorno dopo è andata al bar della piazza con Tommaso. Il barista, il signor Piero, ha settantacinque anni e conosce tutti. Nina gli ha mostrato la foto.

«Ma certo!» ha detto lui. «Questa è Ada Ferri. Quando ero bambino, andavo ogni mattina al forno del porto. Il suo pane era il più buono del paese.»

«E l'altra ragazza?»

Il signor Piero ha smesso di sorridere. «Quella è Lucia. Lavoravano insieme, erano come sorelle. Poi un giorno Lucia è partita e il forno ha chiuso. Nessuno ha mai saputo perché.»

«E Ada? Abita ancora qui?»

«Sì, sulla collina, nella casa con il giardino. Ma non parla volentieri di quei tempi.»""",
     [("Che cosa c'era dietro la fotografia?", "Due nomi e una data", "Un indirizzo", "Una ricetta del pane"),
      ("Perché il signor Piero conosce Ada?", "Comprava il pane nel suo forno", "Lavorava nel suo forno", "Era suo fratello"),
      ("Che cosa è successo quando Lucia è partita?", "Il forno ha chiuso", "Ada è andata con lei", "Il forno ha cambiato nome"),
      ("Dove abita Ada?", "Sulla collina", "Vicino al porto", "In piazza")],
     [("smettere", "to stop (doing something)", "Il signor Piero ha smesso di sorridere."), ("la collina", "hill"), ("volentieri", "gladly"), ("nessuno", "nobody")],
     ("Che cosa hanno scoperto Nina e Tommaso al bar? Raccontalo al passato.", ["ada|lucia", "forno|insieme|partita|chiuso"],
      "Al bar hanno parlato con il signor Piero. Lui ha riconosciuto Ada e Lucia. Lavoravano insieme nel forno, ma un giorno Lucia è partita.")),
    ("La casa sulla collina", "Le ragazze della foto sono Ada e Lucia. Ada abita ancora in paese.", """Il pomeriggio seguente Nina si è messa il cappotto rosso ed è salita sulla collina. Tommaso è andato con lei e ha portato una torta di mele.

Ha aperto la porta una signora piccola, con i capelli bianchi. Aveva ottantasette anni, ma i suoi occhi erano giovani. All'inizio ha sorriso. Poi ha visto il cappotto ed è diventata pallida.

«Dove l'ha trovato?» ha chiesto piano.

«Al mercato, signora. Nella tasca c'era una chiave.»

Ada non ha detto niente per un minuto. Poi ha aperto di più la porta. «Entrate. Faccio un caffè.»

In cucina c'era un buon profumo di pane. Ada si è seduta e ha toccato la manica del cappotto. «Era di Lucia. L'abbiamo comprato insieme, con i primi soldi del forno. Non lo vedevo da più di sessant'anni.»""",
     [("Che cosa ha portato Tommaso?", "Una torta", "Del pane", "Dei fiori"),
      ("Perché Ada è diventata pallida?", "Ha riconosciuto il cappotto", "Stava male da giorni", "Aveva paura del gatto"),
      ("Di chi era il cappotto?", "Di Lucia", "Di Ada", "Della madre di Ada"),
      ("Quando hanno comprato il cappotto?", "Con i primi soldi del forno", "Prima di aprire il forno", "Quando il forno ha chiuso")],
     [("pallido", "pale", "Ada ha visto il cappotto ed è diventata pallida."), ("il profumo", "nice smell; perfume"), ("la manica", "sleeve"), ("sedersi", "to sit down", "Ada si è seduta in cucina.")],
     ("Descrivi Ada: quanti anni ha, com'è, e che cosa ha fatto quando ha visto il cappotto.", ["ottantasette|bianchi|piccola|pallida|anziana|occhi"],
      "Ada ha ottantasette anni, è piccola e ha i capelli bianchi. Quando ha visto il cappotto è diventata pallida. Poi ha invitato Nina e Tommaso a entrare.")),
    ("La storia di Ada", "Il cappotto era di Lucia. Ada comincia a raccontare.", """«Io e Lucia ci siamo conosciute a scuola» ha raccontato Ada. «Eravamo povere, ma avevamo un sogno: aprire un forno. Nel 1958 l'abbiamo aperto davvero. Ci alzavamo alle tre di notte e lavoravamo fino a mezzogiorno. Eravamo stanche, però cantavamo sempre.

Dopo tre anni è arrivata una lettera dall'Argentina. Lo zio di Lucia aveva una panetteria a Rosario e cercava aiuto. Lucia voleva partire con me. Io invece non volevo lasciare mia madre, che era malata. Abbiamo litigato e le ho detto delle cose brutte. La mattina dopo lei è partita, senza salutarmi.»

«E non vi siete mai scritte?» ha chiesto Tommaso.

«No. Aspettavo una sua lettera, ma non è mai arrivata. Così ho chiuso il forno. Ho pensato: mi ha dimenticata.»

Nina ha guardato il cappotto. Vicino alla tasca la stoffa era più dura. Dentro c'era qualcosa.""",
     [("Come lavoravano Ada e Lucia?", "Di notte e cantando", "Solo il pomeriggio", "In silenzio"),
      ("Perché Lucia voleva andare in Argentina?", "Lo zio cercava aiuto", "La madre era malata", "Il forno andava male"),
      ("Perché Ada non è partita?", "Sua madre era malata", "Non aveva i soldi", "Aveva paura del viaggio"),
      ("Che cosa aspettava Ada?", "Una lettera di Lucia", "Una visita dello zio", "Un aiuto dal paese")],
     [("litigare", "to argue", "Ada e Lucia hanno litigato."), ("il sogno", "dream"), ("la stoffa", "fabric"), ("dimenticare", "to forget", "Ho pensato: mi ha dimenticata.")],
     ("Racconta perché Ada e Lucia hanno litigato.", ["argentina|partire|zio", "madre|litigato|lasciare"],
      "Lucia voleva partire per l'Argentina con Ada. Ma la madre di Ada era malata e Ada non voleva lasciarla. Così hanno litigato.")),
    ("Dentro il cappotto", "Lucia è partita per l'Argentina senza salutare. Nel cappotto c'è qualcosa.", """Ada ha preso le forbici e, con molta attenzione, ha aperto la stoffa. Dentro c'era una busta gialla. Sulla busta c'era scritto: «Per Ada».

«È la scrittura di Lucia» ha detto Ada. Le tremavano le mani.

«Allora Le ha scritto!» ha detto Nina. «Ma perché la lettera era nel cappotto?»

«Teresa…» ha detto Ada. «Era la sorella di Lucia e abitava in un altro paese. Non conosceva il forno: il biglietto con la porta azzurra era per lei. Doveva portarmi il cappotto, ma non è mai venuta. Era arrabbiata con me.»

«E adesso dov'è?»

«È morta l'anno scorso. Hanno venduto la casa e tutte le sue cose. Ecco perché il cappotto era al mercato.»

Ada ha guardato la busta a lungo. Poi l'ha data a Nina. «Non ho gli occhiali. E ho un po' paura. La legga Lei, per favore.»""",
     [("Che cosa c'era dentro il cappotto?", "Una lettera per Ada", "Una lettera per Teresa", "I soldi del forno"),
      ("Chi era Teresa?", "La sorella di Lucia", "La sorella di Ada", "La zia di Nina"),
      ("Perché Teresa non ha portato il cappotto?", "Era arrabbiata con Ada", "Non trovava il forno", "L'ha dimenticato"),
      ("Che cosa chiede Ada a Nina?", "Di leggere la lettera", "Di trovare gli occhiali", "Di chiudere la busta")],
     [("le forbici", "scissors"), ("la busta", "envelope; bag"), ("tremare", "to shake, to tremble", "Le tremavano le mani."), ("arrabbiato", "angry", "Teresa era arrabbiata con Ada.")],
     ("Secondo te, che cosa ha scritto Lucia nella lettera?", ["scusa|dispiace|scritto|vuole|voleva|forse|secondo me|penso|lettera"],
      "Secondo me Lucia ha chiesto scusa. Forse ha scritto che le dispiaceva partire e che voleva una risposta.")),
]

B1 = [
    ("La lettera", "Nel cappotto c'era una lettera di Lucia per Ada, mai consegnata.", """Nina ha aperto la busta e ha cominciato a leggere ad alta voce.

«Cara Ada, domani parto e non so come dirtelo. Ieri abbiamo litigato, ma penso che tu abbia ragione: non potevo chiederti di lasciare tua madre. Vorrei tanto che tu venissi con me, ma so che non è possibile.

Ti lascio il mio cappotto, perché l'inverno a Pietrachiara è freddo e tu non ne hai uno. Nella tasca c'è la mia chiave del forno. Spero che tu continui a fare il nostro pane. Se un giorno mi perdonerai, scrivimi all'indirizzo che trovi qui sotto. Io aspetterò.

Non conosco nessuno che canti male come te alle tre di notte, e nessuno mi mancherà di più. La tua Lucia.»

Per un po' nessuno ha parlato. Ada piangeva e rideva nello stesso momento.

«Ha aspettato una mia lettera per tutta la vita» ha detto alla fine. «E io ho aspettato la sua.»

«Forse non è troppo tardi» ha detto Nina. «L'indirizzo c'è: panetteria La Estrella, Rosario.»

«Cara mia, sono passati più di sessant'anni. Credi davvero che qualcuno risponda?»

«Se non proviamo, non lo sapremo mai.»""",
     [("Che cosa pensa Lucia del litigio?", "Che Ada avesse ragione", "Che la colpa fosse di Teresa", "Che Ada fosse egoista"),
      ("Perché Lucia ha lasciato il cappotto?", "Perché Ada non ne aveva uno", "Perché in Argentina fa caldo", "Perché era vecchio e rotto"),
      ("Che cosa sperava Lucia?", "Che Ada continuasse a fare il pane", "Che Ada vendesse il forno", "Che Teresa partisse con lei"),
      ("Perché le due amiche non si sono più scritte?", "Ognuna aspettava la lettera dell'altra", "Avevano perso l'indirizzo", "Non volevano perdonarsi")],
     [("perdonare", "to forgive", "Se un giorno mi perdonerai, scrivimi."), ("mi manca", "I miss him / her", "Mi manca molto la mia amica."), ("ad alta voce", "aloud"), ("provare", "to try; to feel", "Se non proviamo, non lo sapremo mai.")],
     ("Riassumi la lettera di Lucia in tre o quattro frasi.", ["lucia|ada", "cappotto|chiave|perdon|scriv|madre|pane"],
      "Lucia scrive che Ada aveva ragione, perché non poteva lasciare sua madre. Le lascia il cappotto e la chiave del forno. Spera che Ada continui a fare il pane e che un giorno le scriva.")),
    ("Dall'altra parte del mondo", "Nella lettera c'è l'indirizzo di una panetteria in Argentina.", """Quella sera Nina e Tommaso hanno cercato la panetteria su internet. Con loro grande sorpresa, La Estrella esisteva ancora: aveva perfino una pagina piena di fotografie di pane e di torte. Nina ha scritto un messaggio in italiano e, con l'aiuto di un dizionario, l'ha tradotto in spagnolo.

Sono passati due giorni, poi tre, poi una settimana. Ada diceva che non le importava, ma telefonava a Nina ogni mattina. «Nessuna novità?» chiedeva. «Così, per sapere.»

L'ottavo giorno, mentre Nina metteva in ordine i libri, il telefono ha vibrato.

«Buongiorno, mi chiamo Martín e sono il nipote di Lucia Moretti. Ho letto il Suo messaggio tre volte, perché non ci credevo. Mia nonna ha ottantasei anni, sta bene e fa ancora il pane ogni domenica. Quando le ho mostrato la foto, è rimasta in silenzio. Poi ha detto una sola frase, in italiano: ma Ada canta ancora così male?»

Nina è uscita dalla libreria senza giacca, ha corso fino alla collina e ha suonato il campanello come se ci fosse un incendio.""",
     [("In che lingua ha scritto Nina?", "In italiano e in spagnolo", "Solo in spagnolo", "In italiano e in inglese"),
      ("Come si capisce che Ada è impaziente?", "Telefona ogni mattina", "Scrive lei il messaggio", "Va in libreria ogni giorno"),
      ("Chi ha risposto al messaggio?", "Il nipote di Lucia", "Lucia stessa", "Il figlio dello zio"),
      ("Perché Nina ha corso fino alla collina?", "Per dare la notizia ad Ada", "Perché c'era un incendio", "Perché Ada stava male")],
     [("la sorpresa", "surprise", "Con loro grande sorpresa, la panetteria esisteva ancora."), ("non mi importa", "I don't care", "Non mi importa se piove."), ("il nipote", "grandson; nephew"), ("come se", "as if (+ congiuntivo)", "Ha suonato il campanello come se ci fosse un incendio.")],
     ("Racconta come Nina ha ritrovato Lucia.", ["messaggio|internet|scritto|panetteria", "nipote|risposto|lucia"],
      "Nina ha cercato la panetteria su internet e ha scritto un messaggio in spagnolo. Dopo otto giorni ha risposto Martín, il nipote di Lucia. Ha detto che sua nonna sta bene e fa ancora il pane.")),
    ("Il forno in vendita", "Lucia è viva e sta bene: ha risposto suo nipote.", """Le due amiche si sono parlate in videochiamata per due ore. Hanno riso, hanno pianto e hanno litigato di nuovo, questa volta sulla quantità di sale nel pane. Lucia ha promesso che sarebbe venuta in primavera.

Qualche giorno dopo, però, Tommaso è arrivato in libreria con una brutta notizia. Sulla porta azzurra c'era un cartello: «Vendesi». Il Comune, che era diventato proprietario del forno, voleva venderlo a una società che ci avrebbe fatto un garage.

«Bisogna che facciamo qualcosa» ha detto Nina.

«Che cosa? Io faccio il pane in un supermercato, non sono milionario.»

«Appunto: tu fai il pane. E quello è un forno.»

Tommaso l'ha guardata come se fosse matta. Poi ha cominciato a sorridere.

Nelle settimane seguenti hanno raccolto firme, hanno scritto al sindaco e hanno organizzato una cena in piazza. Il signor Piero ha offerto il vino, gli studenti hanno suonato e Ada ha preparato trenta pani con le ricette del quaderno. Il sindaco ne ha mangiato quasi uno intero.

«Se riuscite a pagare l'affitto» ha detto con la bocca piena «il forno è vostro.»""",
     [("Di che cosa hanno discusso Ada e Lucia?", "Del sale nel pane", "Della data del viaggio", "Della vecchia lettera"),
      ("Che cosa voleva fare la società?", "Un garage", "Un supermercato", "Una nuova panetteria"),
      ("Qual è l'idea di Nina?", "Che Tommaso riapra il forno", "Che Ada compri il forno", "Che il Comune faccia un museo"),
      ("Che cosa ha deciso il sindaco?", "Di dare il forno in affitto", "Di vendere subito il forno", "Di chiudere la piazza")],
     [("il cartello", "sign"), ("la firma", "signature", "Hanno raccolto molte firme."), ("il sindaco", "mayor", "Hanno scritto al sindaco."), ("l'affitto", "rent", "Se riuscite a pagare l'affitto, il forno è vostro.")],
     ("Che cosa hanno fatto Nina e Tommaso per salvare il forno?", ["firme|sindaco|cena|scritto|organizzato"],
      "Hanno raccolto delle firme e hanno scritto al sindaco. Poi hanno organizzato una cena in piazza, e Ada ha preparato trenta pani. Alla fine il sindaco ha deciso di dare loro il forno.")),
    ("Il pane delle tre di notte", "Nina e Tommaso possono riaprire il forno, e Lucia arriva in primavera.", """Erano le tre di una notte d'aprile e a Pietrachiara una sola finestra era illuminata: quella del vecchio forno.

Dentro, Tommaso preparava il pane, Nina puliva i tavoli e Briciola dormiva su un sacco di farina, benché fosse vietato. Avevano lavorato tutto l'inverno: avevano riparato il tetto, cambiato le finestre e ridipinto la porta. Azzurra, naturalmente.

Ada era seduta all'ingresso, con il cappotto rosso sulle ginocchia. Faceva finta di essere tranquilla.

Alle quattro si è fermato un taxi. È scesa una signora con i capelli corti e una valigia piccolissima. Ha guardato la porta, la luce, le finestre. Poi ha visto Ada. Per qualche secondo nessuna delle due ha parlato.

«Sei in ritardo» ha detto infine Ada.

«Di sessantacinque anni» ha risposto Lucia. «C'era traffico.»

Si sono abbracciate a lungo. Poi Ada le ha messo il cappotto sulle spalle. «È tuo. Qui la notte fa ancora freddo.»

«E tu, che cosa metterai?»

«Io sto vicino al forno.»

Alle sette, quando il paese si è svegliato, nell'aria c'era un profumo che molti avevano dimenticato. La gente è uscita di casa e l'ha seguito fino al porto. Davanti alla porta azzurra c'era già la fila. E da dentro arrivavano due voci che cantavano, tutte e due malissimo.""",
     [("Che cosa avevano fatto durante l'inverno?", "Avevano riparato il forno", "Erano andati in Argentina", "Avevano cercato un altro locale"),
      ("Perché Lucia dice «C'era traffico»?", "Scherza sul lungo ritardo", "Il taxi ha avuto un incidente", "Vuole tornare a casa"),
      ("Che cosa fa Ada con il cappotto?", "Lo restituisce a Lucia", "Lo regala a Nina", "Lo vende al mercato"),
      ("Come finisce la storia?", "Le due amiche cantano di nuovo insieme", "Lucia riparte la mattina dopo", "Il forno chiude per sempre")],
     [("riparare", "to repair", "Avevano riparato il tetto."), ("fare finta di", "to pretend to", "Ada faceva finta di essere tranquilla."), ("la fila", "queue, line"), ("il ritardo", "delay", "Sei in ritardo!")],
     ("Ti è piaciuta la storia? Racconta il finale e di' che cosa ne pensi.", ["piaciut|penso|secondo me|finale|bell", "ada|lucia|forno|amiche"],
      "La storia mi è piaciuta molto. Alla fine Lucia torna in paese e incontra Ada davanti al forno. Penso che il finale sia bello, perché le due amiche cantano di nuovo insieme.")),
]

B2 = [
    ("La pagina strappata", "Il forno ha riaperto e Lucia è tornata. È passato un anno.", """Da un anno il forno del porto non chiudeva mai. La gente veniva anche dai paesi vicini, e Ada e Lucia, che avrebbero dovuto riposarsi, erano dietro il banco ogni mattina a dare ordini a tutti.

Un lunedì di marzo entrò una signora elegante con una borsa di pelle. Assaggiò un pezzo di pane, chiuse gli occhi e rimase immobile per qualche secondo.

«Mi chiamo Valli e lavoro per una grande azienda alimentare» disse. «Vorremmo comprare la ricetta del vostro pane. Vi pagheremmo molto bene. Se foste d'accordo, potremmo firmare già venerdì.»

Lucia scoppiò a ridere. Ada, invece, diventò seria. Nina pensò al tetto, che perdeva di nuovo, e al forno nuovo che non potevano permettersi.

«Prima di rispondere, vorrei rileggere la ricetta» disse Tommaso, e andò a prendere il quaderno.

Lo sfogliò una volta, poi una seconda, più lentamente. C'erano il pane con le olive, la focaccia, i biscotti di Natale. Ma tra la pagina ventidue e la pagina venticinque non c'era niente. Rimaneva soltanto un bordo di carta irregolare.

«Qualcuno l'ha strappata» mormorò Nina.

Nessuno parlò. La signora Valli posò il suo biglietto da visita sul banco. «Tornerò venerdì» disse. «Spero che per allora la ritroviate.»""",
     [("Perché la signora Valli torna venerdì?", "Vuole comprare la ricetta", "Vuole comprare il forno", "Deve riparare il tetto", "Ha ordinato molto pane"),
      ("Perché Nina è tentata dalla proposta?", "Servono soldi per il tetto e il forno", "Vuole cambiare lavoro", "Il pane non si vende più", "Ada e Lucia vogliono riposarsi"),
      ("Che cosa scopre Tommaso?", "Che nel quaderno manca una pagina", "Che il quaderno è sparito", "Che la ricetta è sbagliata", "Che qualcuno ha copiato il quaderno"),
      ("Come reagisce Ada alla proposta?", "Si fa seria", "Scoppia a ridere", "Accetta subito", "Esce dal forno")],
     [("strappare", "to tear, to tear out", "Qualcuno ha strappato una pagina."), ("sfogliare", "to leaf through", "Tommaso sfogliò il quaderno due volte."), ("il banco", "counter"), ("permettersi", "to afford", "Non potevano permettersi un forno nuovo.")],
     ("Tu venderesti la ricetta? Spiega perché.", ["vender|accetter|ricetta|soldi|secondo me|penso", "perché|se|così"],
      "Io non la venderei. Se la vendessi, il pane del forno si troverebbe in tutti i supermercati e nessuno verrebbe più a Pietrachiara. Cercherei piuttosto i soldi per il tetto in un altro modo.")),
    ("Tutti sospettano di tutti", "Una grande azienda vuole comprare la ricetta del pane, ma la pagina è stata strappata dal quaderno.", """Il giorno dopo, in paese non si parlava d'altro. Il signor Piero sosteneva che fosse stata la signora Valli, sebbene lei non avesse mai toccato il quaderno. La farmacista era convinta che la colpa fosse del gatto.

Nina decise di fare le cose con ordine. Chiese a Piero dove fosse stato domenica sera. Lui rispose, un po' offeso, che aveva giocato a carte fino a mezzanotte e che, se avesse voluto rubare qualcosa, avrebbe rubato i biscotti.

Restava una persona a cui Nina non aveva il coraggio di fare domande. Da settimane Tommaso si comportava in modo strano. Spariva dopo pranzo, tornava con le mani sporche e, quando squillava il telefono, usciva in strada a parlare.

Quel pomeriggio lo sentì per caso, dietro la porta azzurra.

«No, Nina non sa niente» diceva a bassa voce. «Mi raccomando, non glielo dica. Sarà tutto pronto venerdì.»

Venerdì. Lo stesso giorno in cui sarebbe tornata la signora Valli.

Quando lui rientrò, Nina gli chiese con chi stesse parlando. «Con nessuno» rispose Tommaso, e diventò rosso come il cappotto di Lucia.

«Pensavo che tra noi non ci fossero segreti» disse lei. Prese la giacca e se ne andò senza aspettare la risposta.""",
     [("Che cosa pensa il signor Piero?", "Che la colpevole sia la signora Valli", "Che il colpevole sia Tommaso", "Che la colpa sia del gatto", "Che la pagina non sia mai esistita"),
      ("Che cosa risponde Piero a Nina?", "Che domenica sera giocava a carte", "Che domenica sera era al forno", "Che ha preso dei biscotti", "Che non vuole rispondere"),
      ("Perché Nina sospetta di Tommaso?", "Ha un segreto e parla di venerdì", "Ha chiesto soldi alla signora Valli", "Ha nascosto il quaderno", "Ha litigato con Ada"),
      ("Come finisce la conversazione tra i due?", "Nina va via delusa", "Tommaso confessa tutto", "Decidono di cercare insieme", "Tommaso se ne va arrabbiato")],
     [("sospettare", "to suspect", "In paese tutti sospettano di tutti."), ("sostenere", "to claim, to maintain", "Piero sosteneva che fosse stata la signora Valli."), ("rubare", "to steal", "Se avesse voluto rubare qualcosa, avrebbe rubato i biscotti."), ("offeso", "offended", "Piero rispose, un po' offeso, che aveva giocato a carte.")],
     ("Secondo te, qual è il segreto di Tommaso? Fai un'ipotesi.", ["penso|credo|secondo me|forse|potrebbe|può darsi|sembra"],
      "Secondo me Tommaso non ha strappato la pagina. Credo che stia preparando una sorpresa per Nina, perché torna sempre con le mani sporche, come se avesse lavorato.")),
    ("Il bordo ingiallito", "Nina ha litigato con Tommaso: crede che le nasconda qualcosa.", """Quella notte Nina non riuscì a dormire. Alle quattro si alzò, andò al forno e chiese ad Ada di poter guardare il quaderno ancora una volta. Lo mise sotto la lampada e osservò il bordo strappato.

Era giallo. Giallo e fragile, come tutte le altre pagine.

«Se qualcuno l'avesse strappata domenica» disse piano «qui la carta sarebbe più chiara. Questa pagina manca da moltissimo tempo.»

Ada smise di impastare. Per un po' si sentì soltanto il rumore del mare.

«Da sessantasei anni» disse infine. «Sono stata io.»

Lucia, che stava entrando con la farina, si fermò sulla porta.

«La mattina in cui sei partita ero così arrabbiata che ho strappato la pagina e l'ho buttata nel fuoco. Me ne sono pentita dopo un minuto, ma ormai era tardi. Quando il forno ha riaperto, non ho avuto il coraggio di dirvelo. Ho fatto il pane a memoria, sperando che nessuno se ne accorgesse.»

Nina si aspettava che Lucia si offendesse. Lucia, invece, posò il sacco e si sedette, perché rideva troppo per stare in piedi.

«Ecco perché c'era troppo sale!» gridò. «Ti ho detto per un anno che la ricetta non era quella, e tu giuravi di averla sotto gli occhi!»

«Troppo sale? Sei tu che a Rosario hai imparato a farlo senza sapore!»""",
     [("Che cosa capisce Nina guardando il bordo?", "Che la pagina manca da molti anni", "Che la pagina è stata tagliata bene", "Che il quaderno è una copia", "Che la carta si è bagnata"),
      ("Che cosa fece Ada con la pagina?", "La bruciò", "La spedì a Lucia", "La nascose nel cappotto", "La diede a sua madre"),
      ("Perché Ada non ha detto la verità?", "Le è mancato il coraggio", "Se n'era dimenticata", "Voleva proteggere Tommaso", "Aveva paura della signora Valli"),
      ("Come reagisce Lucia?", "Ride di gusto", "Si offende", "Torna in Argentina", "Si mette a piangere")],
     [("il bordo", "edge"), ("impastare", "to knead"), ("pentirsi", "to regret", "Me ne sono pentita dopo un minuto."), ("accorgersi", "to notice", "Speravo che nessuno se ne accorgesse.")],
     ("Racconta che cosa è successo davvero alla pagina.", ["ada", "strappat|bruciat|fuoco|arrabbiata"],
      "La pagina è stata strappata da Ada la mattina in cui Lucia è partita. Era molto arrabbiata e l'ha buttata nel fuoco. Poi se n'è pentita, ma non ha mai avuto il coraggio di dirlo.")),
    ("Due pani e una porta", "È stata Ada a bruciare la ricetta, tanti anni fa. Ormai è venerdì.", """Venerdì mattina la signora Valli trovò due pani sul banco: quello di Ada e quello di Lucia. Davanti alla porta azzurra c'era mezzo paese.

«Prima di firmare bisogna che scegliate la ricetta giusta» annunciò Lucia. «Noi due non ci siamo mai messe d'accordo.»

La signora Valli assaggiò il primo, poi il secondo, poi di nuovo il primo. Il sindaco li assaggiò più volte, affinché il giudizio fosse serio. Il paese si divise in due metà esatte, e Piero propose di ripetere la prova ogni domenica.

«Ho l'impressione che non vogliate vendere» disse la signora Valli sorridendo.

«Se la vendessimo,» rispose Ada «di che cosa litigheremmo?»

La signora comprò quattro pani, due per tipo, e promise di tornare: come cliente. La fila arrivava fino al porto. Per il tetto, disse Lucia, sarebbe bastata una buona estate.

Quando tutti se ne furono andati, Tommaso si avvicinò a Nina. Aveva ancora le mani sporche, e questa volta lei vide di che cosa: era vernice azzurra.

«Metti una mano in tasca» le disse.

Nella tasca della giacca c'erano una chiave piccola, di ottone, e un biglietto: «La porta è azzurra».

«È la casa sopra il forno» spiegò Tommaso. «L'ho presa in affitto un mese fa e l'ho sistemata di nascosto. È piccola, e alle tre di notte si sente cantare. Ma se tu volessi…»

Nina non lo lasciò finire. Salì le scale di corsa, con la chiave in mano. Briciola, naturalmente, era già davanti alla porta.""",
     [("Perché ci sono due pani sul banco?", "Ada e Lucia hanno due ricette diverse", "Uno è per il sindaco", "Uno è del giorno prima", "La signora Valli ne ha portato uno"),
      ("Come va a finire con la signora Valli?", "Tornerà come cliente", "Compra le due ricette", "Se ne va offesa", "Affitta la casa sopra il forno"),
      ("Perché Tommaso aveva le mani sporche?", "Aveva dipinto una porta", "Aveva riparato il tetto", "Aveva bruciato la carta", "Aveva preparato la focaccia"),
      ("Che cosa propone Tommaso a Nina?", "Di abitare nella casa sopra il forno", "Di aprire un altro forno", "Di partire per l'Argentina", "Di vendere la ricetta")],
     [("mettersi d'accordo", "to come to an agreement", "Noi due non ci siamo mai messe d'accordo."), ("la vernice", "paint", "Aveva le mani sporche di vernice azzurra."), ("di nascosto", "in secret", "Tommaso ha sistemato la casa di nascosto."), ("il giudizio", "judgement")],
     ("Se fossi Nina, che cosa risponderesti a Tommaso?", ["fossi|risponderei|direi|accetterei|andrei|sì|no"],
      "Se fossi Nina, direi subito di sì. Gli chiederei però di non avere più segreti, e vorrei che ogni mattina mi portasse un pane caldo.")),
]

MODULE = "storia"


def unit(uid, cefr, number, title, episodes, first):
    lessons = []
    for i, (name, so_far, text, questions, cards, (prompt, keywords, model)) in enumerate(episodes, 1):
        lesson = reading_lesson(uid, i, f"{first + i - 1}. {name}", text, questions, cards)
        lesson["goal"] = f"Finora: {so_far}" if so_far else "Comincia qui: una storia in sedici puntate."
        lesson["takeaway"] = ("Leggi per sapere come va a finire: le parole nuove si ricordano meglio in una storia."
                              if i < len(episodes) else "Hai finito questa parte della storia. Prova a raccontarla a qualcuno.")
        lesson["exercises"].append({
            "type": "speak_respond", "id": f"{lesson['id']}-s1", "stage": "use", "instruction": "Rispondi ad alta voce.",
            "prompt": prompt, "keywords": keywords, "modelAnswer": model,
        })
        lessons.append(lesson)
    _write(uid, "LET", MODULE, "Racconto a puntate", title,
           f"Alla fine dell'unità hai letto quattro puntate della storia «La chiave di ottone» (livello {cefr}).",
           "Lettura estensiva: seguire una storia, i personaggi e i fatti.",
           f"Part {number} of a story in sixteen episodes, at {cefr}. Start with part 1.", lessons, cefr)


if __name__ == "__main__":
    unit("lib-r-storia-a1", "A1", 1, "La chiave di ottone, prima parte", A1, 1)
    unit("lib-r-storia-a2", "A2", 2, "La chiave di ottone, seconda parte", A2, 5)
    unit("lib-r-storia-b1", "B1", 3, "La chiave di ottone, terza parte", B1, 9)
    unit("lib-r-storia-b2", "B2", 4, "La chiave di ottone, quarta parte", B2, 13)
    # One heading for the whole story, above the single texts.
    path = COURSE / "course.json"
    course = json.loads(path.read_text(encoding="utf-8"))
    story = next(m for m in course["modules"] if m["id"] == MODULE)
    # mossa.py adds a second story to the module and says so in this line: run it after this one.
    story["description"] = "Una storia in sedici puntate, da A1 a B2. Comincia dalla prima: ogni parte è un po' più ricca."
    course["modules"].remove(story)
    course["modules"].insert(next(i for i, m in enumerate(course["modules"]) if m["level"] == "LET"), story)
    path.write_text(json.dumps(course, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
