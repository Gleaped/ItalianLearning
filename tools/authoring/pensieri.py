"""The prompts of "Tra te e te": thinking in Italian where the learner happens to be.

A place has questions; each question has two thoughts somebody might have, a short one that a beginner can form
and a fuller one. Nothing may show whether the learner is a man or a woman. Run it again after a change:

    python3 -B tools/authoring/pensieri.py

Question: (Italian, English, short thought, its English, fuller thought, its English).
"""
import json
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "app/src/main/assets/life/pensieri.json"

PLACES = [
    ("cucina", "In cucina", "Cooking, or waiting for the coffee", [
        ("Che cosa stai preparando?", "What are you making?", "Preparo la pasta.", "I'm making pasta.",
         "Faccio la pasta con quello che c'è: due pomodori, un po' di tonno e tanta fantasia.", "I'm making pasta with what there is: two tomatoes, a bit of tuna and a lot of imagination."),
        ("Che cosa c'è sul tavolo?", "What's on the table?", "C'è un bicchiere e c'è il pane.", "There's a glass and there's the bread.",
         "Sul tavolo ci sono le chiavi, che cercavo da stamattina.", "On the table are the keys, which I've been looking for since this morning."),
        ("Che cosa manca in frigo?", "What's missing in the fridge?", "Manca il latte.", "There's no milk.",
         "Mancano le uova, e senza uova la torta non si fa. Devo ricordarmi di comprarle.", "There are no eggs, and without eggs there's no cake. I must remember to buy them."),
        ("Quanto tempo ci vuole ancora?", "How much longer will it take?", "Ancora cinque minuti.", "Five more minutes.",
         "Ci vogliono altri cinque minuti: faccio in tempo ad apparecchiare.", "It needs another five minutes: I've got time to lay the table."),
        ("Com'è venuto?", "How did it turn out?", "È buono, ma manca il sale.", "It's good, but it needs salt.",
         "Non è venuto male. La prossima volta ci metto meno aglio e lo tolgo prima dal fuoco.", "It hasn't turned out badly. Next time I'll put in less garlic and take it off the heat sooner."),
        ("Che profumo senti? Che cosa ti ricorda?", "What can you smell? What does it remind you of?", "Sento il caffè. Mi piace!", "I can smell coffee. I like it!",
         "Questo profumo mi ricorda le domeniche a casa dei nonni, quando qualcun altro lavava i piatti.", "This smell reminds me of Sundays at my grandparents', when somebody else did the dishes."),
    ]),
    ("strada", "Per strada", "Walking somewhere", [
        ("Che cosa vedi davanti a te?", "What can you see in front of you?", "Vedo una chiesa e un cane nero.", "I can see a church and a black dog.",
         "C'è una signora che parla al telefono con le mani, come se dall'altra parte la vedessero.", "There's a lady talking on the phone with her hands, as if they could see her at the other end."),
        ("Dove stai andando, e perché?", "Where are you going, and why?", "Vado in centro. Devo comprare un libro.", "I'm going into town. I have to buy a book.",
         "Sto andando a piedi perché l'autobus l'ho perso per un pelo.", "I'm walking because I missed the bus by a whisker."),
        ("Che tempo fa?", "What's the weather like?", "C'è il sole, ma fa freddo.", "It's sunny, but it's cold.",
         "Sembra che voglia piovere, e naturalmente l'ombrello è a casa.", "It looks like rain, and of course the umbrella is at home."),
        ("Come diresti a qualcuno la strada fin qui?", "How would you tell somebody the way here?", "Vai dritto e poi gira a sinistra.", "Go straight on and then turn left.",
         "Esci dalla stazione, attraversi la piazza e dopo il semaforo mi vedi.", "Come out of the station, cross the square, and after the traffic lights you'll see me."),
        ("Scegli una persona che passa. Chi è, secondo te?", "Pick somebody passing by. Who are they, do you think?", "È un medico. Ha molta fretta.", "He's a doctor. He's in a great hurry.",
         "Secondo me insegna musica, è in ritardo e ha appena litigato con qualcuno a cui vuole bene.", "I think they teach music, they're late, and they've just had a row with somebody they love."),
        ("Che cosa è cambiato in questa strada?", "What has changed in this street?", "Qui c'era un bar. Adesso c'è una banca.", "There used to be a bar here. Now there's a bank.",
         "Una volta qui si trovava posto per la macchina. Adesso hanno messo gli alberi, e in fondo è meglio così.", "You used to find somewhere to park here. Now they've planted trees, and really it's better that way."),
    ]),
    ("fila", "In fila", "Queuing, waiting, on hold", [
        ("Quante persone ci sono prima di te?", "How many people are there before you?", "Ci sono quattro persone prima di me.", "There are four people before me.",
         "Ne ho quattro davanti, e la prima sta pagando in monetine.", "There are four in front of me, and the first is paying in small coins."),
        ("Che cosa farai appena finisci qui?", "What will you do as soon as you've finished here?", "Dopo prendo un caffè.", "Then I'll have a coffee.",
         "Appena esco, mi siedo da qualche parte e non faccio niente per dieci minuti.", "As soon as I get out, I'll sit down somewhere and do nothing for ten minutes."),
        ("Che cosa dici se qualcuno ti passa davanti?", "What do you say if somebody jumps the queue?", "Scusi, c'ero prima io.", "Excuse me, I was here first.",
         "Mi scusi, forse non se n'è accorto, ma la fila comincia laggiù.", "Excuse me, perhaps you didn't notice, but the queue starts back there."),
        ("Quale notizia ti ha colpito in questi giorni?", "What news has struck you these days?", "Ho letto una notizia sul mare.", "I read some news about the sea.",
         "Pare che vogliano chiudere il cinema del quartiere. Se succede davvero, stavolta scrivo al giornale.", "Apparently they want to close the local cinema. If it really happens, this time I'm writing to the paper."),
        ("A che cosa serve la cosa che hai in mano?", "What is the thing in your hand for?", "È il telefono. Serve per tutto!", "It's the phone. It's for everything!",
         "È una ricevuta: serve se devo cambiare la giacca, e infatti di solito la perdo.", "It's a receipt: I need it if I have to exchange the jacket, which is why I usually lose it."),
        ("Come va la pazienza, da uno a dieci?", "How is your patience, from one to ten?", "Sei. Sono qui da venti minuti.", "Six. I've been here for twenty minutes.",
         "Stamattina era nove. Adesso è quattro, e quello davanti ha appena detto «un'ultima cosa».", "This morning it was nine. Now it's four, and the one in front has just said “one last thing”."),
    ]),
    ("viaggio", "In viaggio", "On a train, a bus, in the passenger seat", [
        ("Che cosa vedi dal finestrino?", "What can you see from the window?", "Vedo le montagne e un fiume.", "I can see the mountains and a river.",
         "Passano case, orti, panni stesi. Mi piacerebbe sapere chi abita in quella con le persiane blu.", "Houses, vegetable gardens and washing go by. I'd love to know who lives in the one with the blue shutters."),
        ("A che ora arrivi? Chi ti aspetta?", "What time do you arrive? Who's waiting for you?", "Arrivo alle sette. Non mi aspetta nessuno.", "I arrive at seven. Nobody's waiting for me.",
         "Dovrei arrivare alle sette, ma conoscendo questa linea ho detto alle otto.", "I should arrive at seven, but knowing this line I told them eight."),
        ("Che cosa hai nella borsa?", "What have you got in your bag?", "Ho l'acqua, un libro e le chiavi.", "I've got water, a book and my keys.",
         "Mi porto sempre dietro un libro che non leggo: mi fa compagnia.", "I always carry a book that I don't read: it keeps me company."),
        ("Qual è stato il tuo viaggio più lungo?", "What was your longest journey?", "Quattordici ore di aereo. Che fatica!", "Fourteen hours on a plane. So tiring!",
         "Una notte intera in pullman, accanto a un signore che russava in due lingue.", "A whole night on a coach, next to a man who snored in two languages."),
        ("Dove vorresti andare, se potessi scendere dove vuoi?", "Where would you like to go, if you could get off anywhere?", "Vorrei andare in Sicilia.", "I'd like to go to Sicily.",
         "Se potessi, scenderei alla prossima stazione, senza guardare neanche il nome.", "If I could, I'd get off at the next station, without even looking at its name."),
        ("Che cosa stanno dicendo quelli vicino a te?", "What are the people near you saying?", "Parlano del lavoro.", "They're talking about work.",
         "Stanno decidendo chi deve dirlo alla mamma. Che cosa, non l'ho ancora capito.", "They're deciding who has to tell Mum. Tell her what, I haven't worked out yet."),
    ]),
    ("lavoro", "Al lavoro", "Between one thing and the next", [
        ("Che cosa devi fare adesso?", "What do you have to do now?", "Devo scrivere tre e-mail.", "I have to write three emails.",
         "Prima finisco questa cosa, poi rispondo a tutti, e poi forse mangio.", "First I'll finish this, then I'll answer everybody, and then maybe I'll eat."),
        ("Che cosa hai già fatto oggi?", "What have you done so far today?", "Ho già fatto due telefonate.", "I've already made two phone calls.",
         "Ho risolto un problema che ieri mi sembrava enorme. Ne sono spuntati altri due.", "I've solved a problem that seemed huge yesterday. Two more have popped up."),
        ("Come spiegheresti il tuo lavoro a un bambino?", "How would you explain your job to a child?", "Lavoro con i numeri e con le persone.", "I work with numbers and with people.",
         "Hai presente quando un gioco non funziona e nessuno sa perché? Ecco, a me chiedono perché.", "You know when a toy doesn't work and nobody knows why? Well, I'm the one they ask why."),
        ("Chi ti ha aiutato oggi?", "Who has helped you today?", "Una collega mi ha aiutato molto.", "A colleague helped me a lot.",
         "Mi ha dato una mano una collega, e non le ho nemmeno detto grazie. Rimedio subito.", "A colleague gave me a hand, and I didn't even say thank you. I'll put that right now."),
        ("Che cosa puoi rimandare a domani?", "What can you put off until tomorrow?", "La riunione può aspettare.", "The meeting can wait.",
         "Il rapporto può aspettare: tanto, prima di lunedì non lo legge nessuno.", "The report can wait: nobody's going to read it before Monday anyway."),
        ("Che cosa cambieresti, se decidessi tu?", "What would you change if it were up to you?", "Vorrei una stanza più grande.", "I'd like a bigger room.",
         "Se decidessi io, abolirei le riunioni in cui si decide quando fare la prossima riunione.", "If it were up to me, I'd abolish the meetings that decide when to have the next meeting."),
    ]),
    ("spesa", "A fare la spesa", "In a shop or a supermarket", [
        ("Che cosa ti serve?", "What do you need?", "Mi servono il pane e la frutta.", "I need bread and fruit.",
         "Mi serve solo il pane, ma so già che uscirò con due borse.", "I only need bread, but I already know I'll come out with two bags."),
        ("Quanto costa? È caro?", "How much is it? Is it expensive?", "Tre euro. Non è caro.", "Three euros. It's not expensive.",
         "Quattro euro per un'insalata già lavata? La lavo io, grazie.", "Four euros for a salad that's already washed? I'll wash it myself, thanks."),
        ("Meglio questo o quello? Perché?", "This one or that one? Why?", "Prendo questo: è più buono.", "I'll take this one: it's nicer.",
         "Quello costa meno, ma questo dura di più. Alla fine conviene questo.", "That one's cheaper, but this one lasts longer. In the end this one's better value."),
        ("Che cosa cucini stasera?", "What are you cooking tonight?", "Stasera faccio il riso.", "Tonight I'm making rice.",
         "Stasera viene gente, quindi niente esperimenti: lasagne, e nessuno si lamenta.", "People are coming tonight, so no experiments: lasagne, and nobody complains."),
        ("Che cosa hai dimenticato?", "What have you forgotten?", "Ho dimenticato la lista!", "I've forgotten the list!",
         "Ho dimenticato la lista, che era molto bella e sta benissimo sul tavolo della cucina.", "I've forgotten the list, which was lovely and looks very nice on the kitchen table."),
        ("Come chiedi una cosa che non trovi?", "How do you ask for something you can't find?", "Scusi, dov'è lo zucchero?", "Excuse me, where's the sugar?",
         "Scusi, cercavo il lievito, quello per le torte: lo tenete qui o l'avete spostato?", "Excuse me, I was looking for baking powder, the kind for cakes: do you keep it here, or have you moved it?"),
    ]),
    ("casa", "Mentre riordini", "Tidying up, the washing, the dishes", [
        ("Che cosa stai facendo, passo per passo?", "What are you doing, step by step?", "Lavo i piatti. Poi pulisco il tavolo.", "I'm washing the dishes. Then I'll wipe the table.",
         "Prima raccolgo i vestiti, poi li piego, e poi li rimetto sulla sedia, dove stavano benissimo.", "First I pick up the clothes, then I fold them, and then I put them back on the chair, where they were perfectly fine."),
        ("Di chi è questa cosa?", "Whose is this?", "È la giacca di mio fratello.", "It's my brother's jacket.",
         "Questa sciarpa non è mia. Chissà chi l'ha lasciata qui, e quando torna a prenderla.", "This scarf isn't mine. I wonder who left it here, and when they'll come back for it."),
        ("Che cosa potresti buttare via?", "What could you throw away?", "Butto via questi giornali.", "I'll throw away these newspapers.",
         "Questo non lo uso da tre anni. Se lo butto, mi servirà domani.", "I haven't used this for three years. If I throw it out, I'll need it tomorrow."),
        ("Da dove viene un oggetto che ti piace?", "Where does something you like come from?", "Questa tazza viene da Roma.", "This cup comes from Rome.",
         "Questa lampada me l'ha regalata un'amica quando ho cambiato casa. Fa poca luce, ma è quella giusta.", "A friend gave me this lamp when I moved house. It doesn't give much light, but it's the right light."),
        ("Che cosa sta ascoltando il tuo vicino?", "What is your neighbour listening to?", "Ascolta la radio. È forte!", "He's listening to the radio. It's loud!",
         "Il vicino ha rimesso la stessa canzone. Ormai la so a memoria anch'io.", "The neighbour has put the same song on again. By now I know it by heart too."),
        ("Come vorresti la tua casa ideale?", "What would your ideal home be like?", "Vorrei una casa con un balcone.", "I'd like a home with a balcony.",
         "Mi basterebbe un balcone su cui bere il caffè e nessuno che trapani il sabato mattina.", "A balcony to drink my coffee on would do, and nobody drilling on Saturday mornings."),
    ]),
    ("sport", "Mentre ti muovi", "Running, at the gym, stretching", [
        ("Come sta il tuo corpo?", "How is your body?", "Mi fanno male le gambe.", "My legs hurt.",
         "Il ginocchio si lamenta, la schiena tace: poteva andare peggio.", "My knee is complaining, my back is silent: it could have been worse."),
        ("Quanto manca?", "How much longer?", "Ancora dieci minuti.", "Ten more minutes.",
         "Mancano dieci minuti, che in palestra sono molto più lunghi.", "There are ten minutes left, which are much longer at the gym."),
        ("Conta fino a venti, poi all'indietro.", "Count to twenty, then backwards.", "Diciotto, diciannove, venti!", "Eighteen, nineteen, twenty!",
         "Venti, diciannove, diciotto… all'indietro è tutta un'altra cosa.", "Twenty, nineteen, eighteen… backwards is another matter altogether."),
        ("Perché lo fai?", "Why do you do it?", "Perché dopo sto bene.", "Because I feel good afterwards.",
         "Lo faccio perché dopo sto bene, e perché dopo mangio senza pensarci.", "I do it because I feel good afterwards, and because afterwards I eat without thinking about it."),
        ("Che cosa diresti a chi non ha voglia?", "What would you say to somebody who can't be bothered?", "Dai, vieni! Solo mezz'ora.", "Come on! Just half an hour.",
         "Non aspettare di averne voglia: la voglia arriva dopo i primi cinque minuti.", "Don't wait until you feel like it: that comes after the first five minutes."),
        ("Che cosa farai quando torni a casa?", "What will you do when you get home?", "Faccio la doccia e mangio.", "I'll have a shower and eat.",
         "Appena torno mi butto sotto la doccia, e poi guai a chi mi chiama.", "As soon as I'm back I'll jump in the shower, and then nobody had better call me."),
    ]),
    ("finestra", "Alla finestra", "Two minutes of nothing", [
        ("Che cosa succede qui fuori?", "What's going on outside?", "Due bambini giocano a pallone.", "Two children are playing football.",
         "Un gatto aspetta che si apra una porta. Conosco la sensazione.", "A cat is waiting for a door to open. I know the feeling."),
        ("Di che colore è il cielo?", "What colour is the sky?", "È grigio e un po' giallo.", "It's grey and a bit yellow.",
         "Il cielo ha quel colore che nelle foto non viene mai.", "The sky is that colour that never comes out in photos."),
        ("Che rumori senti?", "What sounds can you hear?", "Sento le macchine e un uccello.", "I can hear the cars and a bird.",
         "Se ci faccio caso, sento il frigorifero, una moto lontana e qualcuno che ride.", "If I pay attention, I can hear the fridge, a motorbike far away and somebody laughing."),
        ("A chi stai pensando?", "Who are you thinking about?", "Penso a mia sorella.", "I'm thinking about my sister.",
         "Penso a una persona che non sento da mesi. Invece di pensarci, potrei chiamarla.", "I'm thinking about somebody I haven't heard from in months. Instead of thinking, I could ring them."),
        ("Come passerai il prossimo fine settimana?", "How will you spend next weekend?", "Sabato vado al mare.", "On Saturday I'm going to the seaside.",
         "Se il tempo regge, vado a camminare; se non regge, ho una scusa perfetta.", "If the weather holds, I'll go walking; if it doesn't, I have a perfect excuse."),
        ("Che cosa non hai ancora detto a nessuno?", "What haven't you told anybody yet?", "Voglio cambiare lavoro.", "I want to change jobs.",
         "C'è una cosa che vorrei fare da anni. A dirla ad alta voce, in un'altra lingua, fa meno paura.", "There's something I've wanted to do for years. Said out loud, in another language, it's less frightening."),
    ]),
    ("sera", "Prima di dormire", "The day, told to yourself", [
        ("Com'è andata oggi, in una frase?", "How did today go, in one sentence?", "È andata bene.", "It went well.",
         "È cominciata male ed è finita con una risata: non mi lamento.", "It started badly and ended with a laugh: I'm not complaining."),
        ("Qual è stato il momento migliore?", "What was the best moment?", "Il pranzo con Marco.", "Lunch with Marco.",
         "Il momento migliore: dieci minuti in cui non è successo assolutamente niente.", "The best moment: ten minutes in which absolutely nothing happened."),
        ("Che cosa hai imparato oggi?", "What did you learn today?", "Ho imparato una parola nuova.", "I learnt a new word.",
         "Ho imparato che prima di rispondere conviene bere un bicchiere d'acqua.", "I've learnt that before answering it's a good idea to drink a glass of water."),
        ("Che cosa rifaresti in un altro modo?", "What would you do differently?", "Vorrei arrivare prima.", "I'd like to arrive earlier.",
         "Avrei dovuto telefonare invece di scrivere: in due minuti ci saremmo capiti.", "I should have phoned instead of writing: we'd have understood each other in two minutes."),
        ("Chi vuoi ringraziare?", "Who do you want to thank?", "Grazie al signore dell'autobus.", "Thanks to the man on the bus.",
         "Vorrei ringraziare chi mi ha tenuto la porta: ne avevo più bisogno di quanto sembrasse.", "I'd like to thank whoever held the door for me: I needed it more than it looked."),
        ("Che cosa succede domani?", "What's happening tomorrow?", "Domani mi alzo alle sette.", "Tomorrow I get up at seven.",
         "Domani mi aspetta una giornata lunga, ma ci penso domani. Buonanotte.", "There's a long day ahead of me tomorrow, but I'll think about that tomorrow. Good night."),
    ]),
]


def main():
    places = [{
        "id": pid, "title": title, "english": english,
        "questions": [{"ask": {"it": a, "en": ae}, "short": {"it": s, "en": se}, "full": {"it": f, "en": fe}} for a, ae, s, se, f, fe in questions],
    } for pid, title, english, questions in PLACES]
    OUT.write_text(json.dumps({"places": places}, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(len(places), "places,", sum(len(p["questions"]) for p in places), "questions")


if __name__ == "__main__":
    main()
