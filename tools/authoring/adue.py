#!/usr/bin/env python3
"""Writes assets/life/adue.json: "A due", games for the learner and an Italian beside them, one phone.

    python3 -B tools/authoring/adue.py

The Italian reads everything too, so all of it is natural Italian and nobody's gender shows. A card has a
level (the learner's), a text, and for "senza dirlo" the words that may not be said.
"""
import json
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "app/src/main/assets/life/adue.json"

QUESTIONS = {
    "A1": ["Dove abiti?", "Che cosa mangi a colazione?", "A che ora ti alzi?", "Hai fratelli o sorelle?", "Qual è il tuo colore preferito?", "Che cosa fai la domenica?",
           "Ti piace il caffè?", "Com'è la tua casa?", "Che lavoro fai?", "Quante lingue parli?", "Che cosa c'è nella tua borsa?", "Come si chiama la persona che ti sta più simpatica?"],
    "A2": ["Che cosa hai fatto ieri sera?", "Qual è il piatto che cucini meglio?", "Com'eri da piccolo o da piccola?", "Qual è stato il tuo ultimo viaggio?", "Che cosa farai l'estate prossima?",
           "Che cosa ti piaceva a scuola, e che cosa no?", "Preferisci il mare o la montagna? Perché?", "Qual è il regalo più bello che hai ricevuto?", "Che cosa fai quando non riesci a dormire?",
           "Qual è il tuo posto preferito in questa città?", "Che musica ascoltavi a quindici anni?", "Che cosa hai comprato di inutile quest'anno?"],
    "B1": ["Qual è la cosa più strana che hai mangiato?", "Quando ti sei perso o persa l'ultima volta?", "Che cosa cambieresti della tua giornata tipo?", "Chi ti ha insegnato qualcosa di importante?",
           "Che cosa faresti con un giorno libero in più ogni settimana?", "Qual è un'abitudine italiana che non capirai mai?", "Hai mai cambiato idea su una persona? Com'è andata?",
           "Che cosa ti fa arrabbiare anche se è una sciocchezza?", "Di quale tuo oggetto non ti libereresti mai?", "Che consiglio daresti a te a diciotto anni?", "Qual è il lavoro peggiore che hai fatto?", "Che cosa speri che succeda quest'anno?"],
    "B2": ["In che cosa sei diverso o diversa dai tuoi genitori?", "Qual è una regola che non sopporti, ma rispetti?", "Se potessi rivivere un giorno, quale sceglieresti?", "Di che cosa ti sei pentito o pentita per poi ricrederti?",
           "Quale tua opinione fa litigare gli amici?", "Che cosa penserebbe di te chi ti ha conosciuto dieci anni fa?", "Meglio una verità scomoda o una bugia gentile?", "Quando hai avuto più coraggio di quanto credessi?",
           "Che cosa si perde, vivendo lontano da casa?", "Qual è la cosa più utile che nessuno ti ha mai insegnato?", "Che cosa rende qualcuno una persona adulta?", "Quale abitudine di oggi farà ridere i nostri nipoti?"],
    "C1": ["C'è una parola della tua lingua che in italiano ti manca?", "Si può essere amici di qualcuno di cui non si condivide nulla?", "Che cosa hai smesso di voler dimostrare?", "Sei la stessa persona quando parli un'altra lingua?",
           "Che cosa si dovrebbe insegnare a scuola e non si insegna?", "Quale complimento ti mette a disagio?", "Che cosa ti ha tolto la fretta?", "Esiste una nostalgia per cose mai vissute?",
           "Qual è la forma di egoismo che perdoni più facilmente?", "Che cosa diresti a chi vuole imparare l'italiano e ha poco tempo?", "Quando è giusto non rispondere?", "Che cosa vorresti che si dicesse di te a una cena in cui non ci sei?"],
}

TABOO = {
    "A1": ["caffè: bere, bar, nero", "gatto: animale, casa, miao", "domenica: giorno, sabato, settimana", "madre: mamma, padre, figlio", "pane: mangiare, forno, bianco", "pioggia: acqua, ombrello, tempo",
           "letto: dormire, notte, camera", "scuola: studiare, insegnante, bambini", "pizza: mangiare, pomodoro, Napoli", "treno: stazione, viaggio, biglietto", "sole: caldo, giallo, estate", "scarpe: piedi, camminare, due"],
    "A2": ["compleanno: anni, festa, torta", "farmacia: medicine, malato, comprare", "valigia: viaggio, vestiti, partire", "chiave: porta, aprire, casa", "frigorifero: freddo, cucina, latte", "ascensore: salire, scale, piano",
           "occhiali: vedere, naso, leggere", "neve: bianca, freddo, inverno", "cameriere: ristorante, portare, piatti", "nonna: madre, vecchia, nipote", "spiaggia: mare, sabbia, estate", "sveglia: mattina, alzarsi, suonare"],
    "B1": ["trasloco: casa, scatole, cambiare", "vicino: casa, abitare, accanto", "segreto: dire, nessuno, sapere", "sciopero: lavoro, treni, protestare", "bugia: vero, dire, Pinocchio", "ricetta: cucinare, ingredienti, medico",
           "traffico: macchina, strada, fermo", "vacanza: lavoro, estate, partire", "invidia: volere, altri, geloso", "mancia: soldi, cameriere, ristorante", "russare: dormire, rumore, notte", "coda: aspettare, fila, animale"],
    "B2": ["nostalgia: passato, mancare, triste", "pettegolezzo: parlare, altri, segreto", "scaramanzia: fortuna, gatto, credere", "pazienza: aspettare, calma, perdere", "compromesso: accordo, due, rinunciare", "abitudine: sempre, fare, giorno",
           "ricatto: minaccia, soldi, segreto", "pigrizia: fare, divano, voglia", "imbarazzo: rosso, vergogna, figura", "pendolare: treno, lavoro, giorno", "malinteso: capire, sbagliare, parole", "caparra: soldi, affitto, casa"],
    "C1": ["ironia: contrario, ridere, dire", "sprezzatura: facile, eleganza, sforzo", "campanilismo: città, orgoglio, vicini", "burocrazia: moduli, uffici, Stato", "ipocrisia: falso, pensare, dire", "malinconia: triste, dolce, passato",
           "diplomazia: ambasciatore, tatto, Paesi", "snobismo: ricchi, superiore, guardare", "omertà: silenzio, mafia, parlare", "dietrologia: complotto, dietro, verità", "buonsenso: ragione, comune, saggio", "arrangiarsi: solo, cavarsela, problema"],
}

DILEMMAS = {
    "A2": ["Vivere senza telefono o senza caffè?", "Una casa piccola in centro o una grande in campagna?", "Mangiare solo pasta o non mangiarla mai più?", "Sempre estate o sempre inverno?", "Una vacanza lunga vicino o una breve lontano?", "Arrivare sempre un'ora prima o sempre dieci minuti dopo?", "Cucinare o lavare i piatti, per tutta la vita?", "Un cane che parla o un gatto che cucina?"],
    "B1": ["Trovi un portafoglio con mille euro e nessun documento. Che cosa fai?", "Il tuo migliore amico canta malissimo e vuole fare un concerto. Glielo dici?", "Al ristorante dimenticano un piatto sul conto. Lo dici?", "Ti offrono il lavoro dei sogni in un posto dove piove sempre. Accetti?",
           "Un'amica ti regala un quadro orribile e viene spesso a trovarti. Dove lo metti?", "Vedi il compagno di un'amica con un'altra persona. Che cosa fai?", "Puoi sapere la data della tua morte. La vuoi sapere?", "Hai promesso di aiutare in un trasloco, ma ti offrono un biglietto per la finale. Che cosa fai?"],
    "B2": ["Se tutti sapessero che cosa pensi, quanti amici ti resterebbero?", "Un collega si prende il merito di un tuo lavoro. Lo fai notare davanti a tutti?", "Potresti leggere il diario di tua madre da giovane. Lo faresti?", "Una pillola cancella un ricordo doloroso, ma anche quello che ti ha insegnato. La prendi?",
           "Tuo figlio vuole lasciare l'università per aprire una gelateria. Che cosa gli dici?", "Il paese dei tuoi nonni ti dà una casa gratis, ma devi viverci cinque anni. Parti?", "Meglio essere bravi in una cosa sola o discreti in tutte?", "Scopri che un tuo eroe era una persona orribile. Butti via i suoi libri?"],
    "C1": ["Un romanzo scritto da una macchina ti commuove. Cambia qualcosa, quando lo scopri?", "È giusto perdonare chi non ha chiesto scusa?", "Meglio un'ingiustizia che un disordine, diceva Goethe. Sei d'accordo?", "Se la tua lingua madre sparisse domani, che cosa sparirebbe con lei?",
           "Si può criticare un Paese in cui si è ospiti?", "Preferiresti essere capito da pochi o frainteso da molti?", "Un'opera rubata due secoli fa va restituita, anche se là nessuno potrà vederla?", "Quanto deve costare la verità perché sia lecito tacerla?"],
}

WORDS = {
    "A1": ["gatto · treno · pizza", "nonna · mare · telefono", "bar · pioggia · amico", "chiave · notte · cane", "domenica · torta · bicicletta", "scuola · neve · panino"],
    "A2": ["valigia · matrimonio · errore", "ascensore · medico · chitarra", "mercato · vicino · uovo", "vacanza · scarpe · polizia", "museo · nonno · segreto", "ristorante · zanzara · lettera"],
    "B1": ["trasloco · pappagallo · scommessa", "sciopero · amore · ombrello", "fantasma · condominio · lasagne", "bugia · traghetto · anello", "eredità · capra · notaio", "sonno · direttore · cassetto"],
    "B2": ["malinteso · statua · debito", "tradimento · gelato · tribunale", "nebbia · promessa · violino", "ricatto · nonna · ricetta", "rivale · ascensore · poesia", "testamento · melone · gemelli"],
    "C1": ["nostalgia · semaforo · impostore", "eredità · silenzio · mandarino", "diplomatico · pigiama · rancore", "faro · contrabbando · rimorso", "orologiaio · eclissi · bugia", "sindaco · miracolo · scontrino"],
}

GAMES = [
    {"id": "domande", "title": "Una domanda a testa", "english": "Take turns: one reads the question, the other answers",
     "rules": "Chi legge la domanda ascolta la risposta e ne fa subito un'altra, sua. Poi si cambia.", "cards": QUESTIONS},
    {"id": "tabu", "title": "Senza dirlo", "english": "Explain the word without saying it, or the three below it",
     "rules": "Guarda la parola senza mostrarla. Falla indovinare senza dire né lei né le tre parole sotto. Poi si cambia.", "hidden": True, "cards": TABOO},
    {"id": "dilemmi", "title": "Tu che cosa faresti?", "english": "Each says what they would do. Then try to change the other's mind",
     "rules": "Rispondete tutti e due e dite perché. Poi provate a far cambiare idea all'altro, per un minuto.", "cards": DILEMMAS},
    {"id": "storia", "title": "Tre parole, una storia", "english": "Tell a story together with the three words in it, a sentence each",
     "rules": "Raccontate una storia insieme, una frase a testa. Le tre parole devono esserci tutte. Chi dice la terza la finisce.", "cards": WORDS},
    {"id": "bugia", "title": "Due verità e una bugia", "english": "Say three things about yourself: one is made up",
     "rules": "Di' tre cose su di te: due vere e una inventata. L'altro fa tre domande e poi dice qual è la bugia.", "cards": {
         "A1": ["Tre cose che ti piacciono o non ti piacciono", "Tre cose sulla tua famiglia", "Tre cose che fai ogni giorno"],
         "A2": ["Tre cose che hai fatto da piccolo o da piccola", "Tre posti dove sei stato o stata", "Tre cose che sai fare"],
         "B1": ["Tre cose che ti sono successe in viaggio", "Tre lavori che hai fatto o che volevi fare", "Tre persone che hai conosciuto"],
         "B2": ["Tre cose che faresti se non dovessi lavorare", "Tre brutte figure", "Tre cose che nessuno, qui, sa di te"],
         "C1": ["Tre convinzioni che hai abbandonato", "Tre episodi che ti hanno cambiato", "Tre coincidenze incredibili"]}},
]


def main():
    games = []
    for g in GAMES:
        cards = []
        for level, texts in g["cards"].items():
            for t in texts:
                word, _, never = t.partition(": ") if g["id"] == "tabu" else (t, "", "")
                cards.append({"level": level, "text": word, **({"never": never.split(", ")} if never else {})})
        games.append({**{k: v for k, v in g.items() if k != "cards"}, "cards": cards})
    data = {
        "guest": "Ciao, e grazie! La persona che ti ha dato questo telefono sta imparando l'italiano, e tu le stai facendo un regalo. "
                 "Parla come parli sempre, solo un po' più piano. Se non trova una parola, aspetta: ci arriva. "
                 "Non correggere tutto, soltanto quello che non si capisce. Alla fine potrai lasciarle una frase da ricordare.",
        "games": games,
    }
    OUT.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print({g["id"]: len(g["cards"]) for g in games})


if __name__ == "__main__":
    main()
