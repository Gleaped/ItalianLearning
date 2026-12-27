"""The prompts of "Le tue storie": what everybody is asked about themselves, sooner or later.

Prompt: id, level, title, question, English, points to touch on (Italian, English), an example told by somebody.
The example shows the size and shape, and is spoken in the recorded voices. Run it again after a change:

    python3 -B tools/authoring/storie.py
"""
import json
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[2] / "app/src/main/assets"

STORIES = [
    ("chi-sono", "A1", "Chi sono", "Chi sei? Presentati.", "Who are you? Introduce yourself.",
     [("Nome e città", "Name and town"), ("Che cosa fai", "What you do"), ("Che cosa ti piace", "What you like"), ("Perché studi l'italiano", "Why you are learning Italian")],
     "Mi chiamo Elena, ho trentadue anni e abito a Verona. Sono infermiera e lavoro in un ospedale grande. Mi piacciono i gatti, il caffè e i film vecchi. Nel tempo libero cammino molto. Studio il tedesco perché mia sorella abita a Berlino."),
    ("la-mia-gente", "A1", "Le persone della mia vita", "Chi sono le persone importanti per te?", "Who are the important people in your life?",
     [("Due o tre persone", "Two or three people"), ("Come si chiamano, quanti anni hanno", "Their names and ages"), ("Come sono", "What they are like"), ("Che cosa fate insieme", "What you do together")],
     "La mia famiglia è piccola. Mia madre si chiama Rita e ha settant'anni: è simpatica e parla con tutti. Mio fratello Luca abita a Torino e fa il cuoco. Poi c'è Paolo, il mio migliore amico. La domenica mangiamo insieme e guardiamo la partita."),
    ("la-mia-giornata", "A1", "Una mia giornata", "Com'è una tua giornata normale?", "What is a normal day like for you?",
     [("La mattina", "The morning"), ("Il lavoro o lo studio", "Work or study"), ("La sera", "The evening"), ("Il momento che preferisci", "Your favourite moment")],
     "Mi alzo alle sette e faccio colazione in piedi. Alle otto prendo l'autobus. Lavoro fino alle cinque e a pranzo mangio un panino con i colleghi. La sera cucino, leggo un po' e telefono a mia sorella. Il momento che preferisco è il primo caffè, quando la casa è ancora in silenzio."),
    ("dove-vivo", "A2", "Il posto dove vivo", "Com'è il posto dove vivi?", "What is the place where you live like?",
     [("Dov'è e com'è", "Where it is and what it's like"), ("Che cosa c'è vicino", "What is nearby"), ("Che cosa ti piace e che cosa no", "What you like and what you don't"), ("Com'era prima", "What it used to be like")],
     "Vivo in un quartiere tranquillo, a venti minuti dal centro. Sotto casa ci sono un panificio, un parco e una fermata del tram. Mi piace perché la gente si saluta ancora. Però la sera non c'è molto da fare. Quando ero piccola, qui c'erano solo campi: mio nonno ci coltivava i pomodori. Oggi al posto dei pomodori c'è un supermercato, ma il fico di mio nonno c'è ancora."),
    ("il-mio-lavoro", "A2", "Che cosa faccio", "Che lavoro fai? O che cosa studi?", "What work do you do? Or what do you study?",
     [("Che cosa fai, in parole semplici", "What you do, in simple words"), ("Con chi", "Who with"), ("Come hai cominciato", "How you started"), ("La parte più bella e la più noiosa", "The best part and the most boring one")],
     "Lavoro in un negozio di biciclette. Le vendo, ma soprattutto le riparo. Ho cominciato sei anni fa, quando ho aggiustato la bici di un vicino e lui mi ha pagato con una torta. Lavoro con altre due persone e ridiamo molto. La parte più bella è quando un bambino prova la sua prima bici. La più noiosa sono le fatture."),
    ("perche-italiano", "A2", "Perché l'italiano", "Perché impari l'italiano?", "Why are you learning Italian?",
     [("Com'è cominciato", "How it began"), ("Che cosa ti piace della lingua", "What you like about the language"), ("Che cosa è difficile", "What is hard"), ("Che cosa vuoi fare con l'italiano", "What you want to do with it")],
     "Tutto è cominciato con una canzone. L'ho sentita alla radio, non capivo niente, ma volevo sapere le parole. Così ho comprato un libro e ho imparato la prima strofa. Mi piace come suona la lingua, e gli italiani parlano anche con le mani! I verbi sono difficili, i pronomi di più. Un giorno vorrei stare a tavola con dieci persone e capire tutte le battute."),
    ("che-figura", "B1", "Che figura!", "Raccontami una volta che hai fatto una brutta figura.", "Tell me about a time you embarrassed yourself.",
     [("Dov'eri e con chi", "Where you were and who with"), ("Che cosa credevi", "What you thought was going on"), ("Che cosa è successo", "What happened"), ("Come è finita", "How it ended")],
     "Ero al matrimonio di un collega e non conoscevo quasi nessuno. A tavola una signora mi ha chiesto come trovavo il cibo. Volevo sembrare simpatico e ho detto che la pasta era scotta e che il cuoco doveva cambiare mestiere. Lei ha sorriso. Dopo un po' si è alzata, ha preso il microfono e ha ringraziato tutti: era la madre della sposa, e aveva cucinato lei. Per fortuna sapeva ridere. Da allora mi manda un messaggio ogni Natale: «Quest'anno la pasta è al dente.»"),
    ("il-viaggio", "B1", "Il viaggio che racconto sempre", "Qual è il viaggio che non dimentichi?", "Which trip will you never forget?",
     [("Dove, quando, con chi", "Where, when, who with"), ("Com'era il posto", "What the place was like"), ("L'imprevisto", "What went differently from the plan"), ("Che cosa ti è rimasto", "What has stayed with you")],
     "Tre anni fa siamo partiti per la Sardegna con una tenda e nessun programma. Il secondo giorno pioveva così forte che la strada era diventata un fiume. Ci siamo fermati davanti a una casa, l'unica con la luce accesa, e una signora ci ha fatto entrare senza chiederci niente. Ci ha dato degli asciugamani e un piatto di minestra. Abbiamo dormito in cucina, vicino al camino. Il mare l'abbiamo visto solo l'ultimo giorno. Eppure, quando mi chiedono com'è la Sardegna, io penso a quella minestra."),
    ("come-ci-siamo-conosciuti", "B1", "Come ci siamo conosciuti", "Come hai conosciuto una persona importante?", "How did you meet someone important to you?",
     [("Il primo incontro", "The first meeting"), ("Che cosa hai pensato", "What you thought"), ("Che cosa è cambiato", "What changed"), ("Com'è adesso", "What it's like now")],
     "Io e Carla ci siamo conosciute perché avevamo la stessa valigia. All'aeroporto ho preso la sua, e me ne sono accorta solo a casa, quando ho trovato dentro dodici libri di chimica. L'ho chiamata per scusarmi e lei era arrabbiatissima. Ci siamo viste in un bar per lo scambio, dovevamo restarci cinque minuti e siamo rimaste tre ore. Pensavo che fosse una persona fredda, invece è la più divertente che conosco. Oggi viaggiamo spesso insieme, con due valigie molto diverse."),
    ("il-mio-posto", "B1", "Un posto a cui tengo", "C'è un posto a cui sei legato o legata?", "Is there a place you are attached to?",
     [("Dov'è e com'è", "Where it is and what it's like"), ("Quando ci andavi o ci vai", "When you went or go there"), ("Un ricordo", "One memory"), ("Perché conta", "Why it matters")],
     "Dietro la stazione del mio paese c'è un muretto. Non ha niente di speciale: si vedono i binari, due alberi e un campo. Da ragazzi ci andavamo ogni sera, d'estate, con un gelato. Ci siamo innamorati, ci siamo lasciati, abbiamo deciso che cosa fare nella vita, tutto seduti lì. L'anno scorso ci sono tornato da solo e l'ho trovato più basso. Spero che non lo tolgano mai, perché è l'unico posto dove mi ricordo esattamente chi ero."),
    ("ci-credo", "B2", "Una cosa in cui credo", "In che cosa credi davvero?", "What do you really believe in?",
     [("La cosa, in una frase", "The thing, in one sentence"), ("Da dove viene", "Where it comes from"), ("Un esempio", "An example"), ("Che cosa direbbe chi non è d'accordo", "What someone who disagrees would say")],
     "Credo che si debba salutare chi si incontra sulle scale. Sembra una sciocchezza, e per anni lo è stata anche per me. Poi mi sono rotto una gamba, e chi mi ha portato la spesa per due mesi è stato il vicino del quarto piano, quello a cui dicevo solo buongiorno. Se non ci fossimo mai salutati, non avrebbe nemmeno saputo che esistevo. Qualcuno mi dirà che la gentilezza di facciata non serve a niente. Può darsi, ma io ho visto che la facciata, ogni tanto, ha una porta."),
    ("un-errore", "B2", "Un errore che mi è servito", "Quale errore ti ha insegnato qualcosa?", "Which mistake taught you something?",
     [("Che cosa hai fatto", "What you did"), ("Perché sembrava giusto", "Why it seemed right"), ("Le conseguenze", "What came of it"), ("Che cosa faresti oggi", "What you would do today")],
     "A venticinque anni ho rifiutato un lavoro all'estero perché avevo paura di non essere all'altezza. Mi sono detta che non era il momento, che i miei avevano bisogno di me, che ce ne sarebbero stati altri. Erano tutte scuse, e in fondo lo sapevo. Per un anno ho guardato le foto della collega che era partita al posto mio. Se potessi tornare indietro, partirei tremando, ma partirei. Da allora ho una regola: se l'unica ragione per dire di no è la paura, dico di sì e poi si vede."),
    ("spiegalo-a-me", "B2", "Spiegalo a chi non ne sa niente", "Spiegami una cosa che conosci bene.", "Explain something you know well.",
     [("Che cos'è, con un paragone", "What it is, with a comparison"), ("Come funziona, passo per passo", "How it works, step by step"), ("L'errore che fanno tutti", "The mistake everyone makes"), ("Perché ti appassiona", "Why you love it")],
     "Il lievito madre è come un animale domestico che vive in un barattolo. È fatto solo di acqua e farina, ma va nutrito: ogni settimana se ne butta via metà e si aggiunge farina fresca. Dopo qualche ora si gonfia, e a quel punto è pronto per il pane. L'errore che fanno tutti è avere fretta: vogliono una pagnotta in due ore, mentre il lievito ne chiede dodici. A me piace proprio questo. In una giornata in cui tutto deve essere fatto subito, c'è una cosa in cucina che se ne infischia."),
    ("da-non-perdere", "B2", "Lo devi vedere", "Che film o libro mi consigli, e perché?", "Which film or book do you recommend, and why?",
     [("Di che cosa parla, senza il finale", "What it's about, without the ending"), ("La scena che ti è rimasta", "The scene that stayed with you"), ("Un difetto", "One flaw"), ("A chi piacerebbe", "Who would like it")],
     "È la storia di un uomo che ripara orologi e di una ragazza che arriva sempre in ritardo. Detto così sembra una commedia leggera, e per la prima mezz'ora lo è. Poi lui smette di sentire il ticchettio, e il film cambia passo. C'è una scena in cui lei gli tiene la mano sul polso perché possa contare i secondi: al cinema non respirava nessuno. Il finale, secondo me, è un po' troppo spiegato. Te lo consiglio lo stesso, soprattutto se hai qualcuno che aspetti da tanto."),
    ("la-mia-idea", "C1", "L'idea che difendo", "Su che cosa non sei d'accordo con quasi nessuno?", "What do you disagree about with almost everyone?",
     [("La tesi, senza giri di parole", "The claim, plainly"), ("L'obiezione più forte", "The strongest objection"), ("Perché non ti convince del tutto", "Why it doesn't quite convince you"), ("Che cosa concedi", "What you concede")],
     "Sono convinta che la puntualità sia sopravvalutata. Non parlo dei treni, ci mancherebbe: parlo delle cene, delle visite, di tutto ciò che non ha un binario. Mi si obietta che arrivare in ritardo significa mancare di rispetto, ed è un argomento serio. Eppure le serate che ricordo sono quelle in cui qualcuno è arrivato tardi perché aveva aiutato uno sconosciuto, o perché non riusciva a staccarsi da un libro. Il rispetto, per come la vedo io, sta in quello che si porta, non nell'ora in cui si suona. Detto questo, se cucino io il risotto, siate puntuali."),
    ("la-mia-vita", "C1", "La mia vita in due minuti", "Raccontami come sei arrivato o arrivata fin qui.", "Tell me how you got to where you are.",
     [("Da dove parti", "Where you start from"), ("Il bivio", "The turning point"), ("Chi ti ha cambiato", "Who changed you"), ("Che cosa cerchi adesso", "What you are looking for now")],
     "Sono nato in un paese in cui tutti sapevano già che cosa avrei fatto: il negozio di mio padre, come mio padre e come suo padre. Fino a vent'anni l'ho creduto anch'io. Poi è arrivata una supplente di storia, tre mesi in tutto, che un giorno mi ha chiesto: «E a te, che cosa piacerebbe?» Non me l'aveva mai chiesto nessuno. Ci ho messo due anni a rispondere, e la risposta mi ha portato in tre città e in altrettanti mestieri. Mio padre ha chiuso il negozio l'anno in cui ho aperto il mio studio, e il primo tavolo me l'ha costruito lui. Se oggi cerco qualcosa, è di fare la stessa domanda a chi se l'aspetta meno."),
]


def main():
    data = {"prompts": [
        {"id": i, "level": lv, "title": t, "question": q, "english": en, "points": [{"it": a, "en": b} for a, b in pts], "example": ex}
        for i, lv, t, q, en, pts, ex in STORIES]}
    out = ASSETS / "life/stories.json"
    out.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(len(STORIES), "prompts")


if __name__ == "__main__":
    main()
