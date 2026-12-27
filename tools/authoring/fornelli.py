#!/usr/bin/env python3
"""The recipes of "Ai fornelli": real Italian dishes, cooked from Italian instructions read aloud step by step.

Each cook has a voice; the recipes are half women's, half men's. The learner is addressed as tu, and nothing shows
whether they are a man or a woman. Run it again after a change:

    python3 -B tools/authoring/fornelli.py

Shopping line: (Italian, English). Step: (Italian, English) or (Italian, English, minutes on the timer).
"""
import json
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "app/src/main/assets/life/fornelli.json"


def recipe(rid, title, english, level, minutes, people, cook, voice, hello, shopping, steps, table, tell):
    return {
        "id": rid, "title": title, "english": english, "level": level, "minutes": minutes, "people": people, "cook": cook, "voice": voice,
        "hello": line(hello), "shopping": [line(x) for x in shopping],
        "steps": [{**line(s), **({"timer": s[2]} if len(s) > 2 else {})} for s in steps],
        "table": line(table), "tell": line(tell),
    }


def line(pair):
    return {"it": pair[0], "en": pair[1]}


RECIPES = [
    recipe("bruschetta", "La bruschetta", "Toasted bread with tomatoes", "A1", 10, 2, "Rosa", "woman",
           ("Ciao! Oggi facciamo la bruschetta. È facile e buona.", "Hi! Today we're making bruschetta. It's easy and good."),
           [("quattro fette di pane", "four slices of bread"), ("due pomodori", "two tomatoes"), ("uno spicchio d'aglio", "a clove of garlic"),
            ("l'olio d'oliva", "olive oil"), ("il sale", "salt"), ("il basilico", "basil")],
           [("Lava i pomodori.", "Wash the tomatoes."),
            ("Taglia i pomodori a pezzi piccoli e mettili in una ciotola.", "Cut the tomatoes into small pieces and put them in a bowl."),
            ("Aggiungi l'olio, un po' di sale e il basilico. Mescola.", "Add the oil, a little salt and the basil. Stir."),
            ("Adesso il pane: metti le fette in una padella calda, senza olio.", "Now the bread: put the slices in a hot pan, without oil.", 2),
            ("Gira il pane. Ancora due minuti.", "Turn the bread. Two more minutes.", 2),
            ("Prendi l'aglio e passalo sul pane caldo. Piano, una volta sola!", "Take the garlic and rub it on the hot bread. Gently, just once!"),
            ("Metti i pomodori sul pane. È pronto!", "Put the tomatoes on the bread. It's ready!")],
           ("Si mangia subito, con le mani.", "You eat it straight away, with your hands."),
           ("Prima ho tagliato i pomodori, poi ho scaldato il pane. È buonissima!", "First I cut the tomatoes, then I toasted the bread. It's delicious!")),
    recipe("pomodoro", "Gli spaghetti al pomodoro", "Spaghetti with tomato sauce", "A1", 30, 2, "Enzo", "man",
           ("Buongiorno! Hai fame? Bene: oggi spaghetti al pomodoro.", "Good morning! Are you hungry? Good: spaghetti with tomato sauce today."),
           [("duecento grammi di spaghetti", "two hundred grams of spaghetti"), ("una scatola di pomodori pelati", "a tin of peeled tomatoes"),
            ("uno spicchio d'aglio", "a clove of garlic"), ("l'olio d'oliva", "olive oil"), ("il sale grosso", "coarse salt"), ("il basilico", "basil"),
            ("il parmigiano", "Parmesan")],
           [("Metti una pentola grande d'acqua sul fuoco.", "Put a big pan of water on the heat."),
            ("In una padella metti tre cucchiai d'olio e l'aglio intero. Il fuoco è basso.", "In a frying pan put three spoonfuls of oil and the whole garlic clove. The heat is low.", 2),
            ("Aggiungi i pomodori e schiacciali con una forchetta. Metti un po' di sale.", "Add the tomatoes and squash them with a fork. Put in a little salt."),
            ("Il sugo cuoce piano piano. Ogni tanto mescola.", "The sauce cooks very slowly. Stir now and then.", 15),
            ("L'acqua bolle? Metti il sale, e poi gli spaghetti. Non spezzarli, per favore!", "Is the water boiling? Put in the salt, then the spaghetti. Don't break them, please!"),
            ("Guarda i minuti sul pacco. Un minuto prima, assaggia.", "Look at the minutes on the packet. One minute before, taste."),
            ("Togli l'aglio dal sugo.", "Take the garlic out of the sauce."),
            ("Scola la pasta e mettila nella padella con il sugo. Mescola bene.", "Drain the pasta and put it in the pan with the sauce. Stir well.", 1),
            ("Il basilico alla fine, sempre alla fine. A tavola!", "The basil at the end, always at the end. Dinner's ready!")],
           ("La pasta non aspetta: chiama tutti e siediti.", "Pasta doesn't wait: call everybody and sit down."),
           ("Ho fatto il sugo con i pelati, l'olio e l'aglio. La pasta è al dente e il basilico è fresco.", "I made the sauce with tinned tomatoes, oil and garlic. The pasta is al dente and the basil is fresh.")),
    recipe("frittata", "La frittata di zucchine", "Courgette omelette", "A2", 25, 3, "Lina", "woman",
           ("Oggi svuotiamo il frigo: con le uova e due zucchine si fa una cena.", "Today we're emptying the fridge: with eggs and two courgettes you can make dinner."),
           [("sei uova", "six eggs"), ("due zucchine", "two courgettes"), ("mezza cipolla", "half an onion"), ("tre cucchiai di parmigiano", "three spoonfuls of Parmesan"),
            ("l'olio d'oliva", "olive oil"), ("il sale e il pepe", "salt and pepper")],
           [("Taglia la cipolla sottile. Se piangi, è normale.", "Slice the onion thinly. If you cry, that's normal."),
            ("Lava le zucchine, togli le punte e tagliale a rondelle.", "Wash the courgettes, take off the ends and cut them into rounds."),
            ("Scalda due cucchiai d'olio in una padella e fai cuocere la cipolla e le zucchine.", "Heat two spoonfuls of oil in a pan and cook the onion and the courgettes.", 10),
            ("Intanto rompi le uova in una ciotola. Aggiungi il parmigiano, il sale e il pepe, e sbatti tutto con una forchetta.", "In the meantime break the eggs into a bowl. Add the Parmesan, salt and pepper, and beat it all with a fork."),
            ("Versa le uova nella padella, sopra le zucchine. Abbassa il fuoco e metti il coperchio.", "Pour the eggs into the pan, over the courgettes. Turn the heat down and put the lid on.", 6),
            ("Adesso viene il bello: metti un piatto sopra la padella, tieni forte e gira tutto. Coraggio!", "Now comes the fun part: put a plate over the pan, hold tight and turn it all over. Be brave!"),
            ("Fai scivolare la frittata nella padella, dall'altra parte.", "Slide the omelette back into the pan, on the other side.", 3),
            ("Spegni e lasciala riposare. È buona calda, ma fredda, nel panino, è ancora meglio.", "Turn it off and let it rest. It's good hot, but cold, in a sandwich, it's even better.")],
           ("E se si è rotta, racconta che è una ricetta di famiglia.", "And if it broke, tell them it's a family recipe."),
           ("Ho cotto le zucchine con la cipolla, poi ho versato le uova. Quando l'ho girata avevo paura, ma non è caduta.", "I cooked the courgettes with the onion, then I poured in the eggs. When I turned it over I was scared, but it didn't fall.")),
    recipe("tiramisu", "Il tiramisù", "Tiramisù", "A2", 30, 6, "Gianni", "man",
           ("Il dolce più facile del mondo: non serve neanche il forno. Però bisogna farlo il giorno prima.", "The easiest dessert in the world: you don't even need the oven. But you have to make it the day before."),
           [("quattro uova freschissime", "four very fresh eggs"), ("cento grammi di zucchero", "a hundred grams of sugar"), ("mezzo chilo di mascarpone", "half a kilo of mascarpone"),
            ("trecento grammi di savoiardi", "three hundred grams of sponge fingers"), ("sei tazzine di caffè", "six small cups of coffee"), ("il cacao amaro", "unsweetened cocoa")],
           [("Prepara il caffè e lascialo raffreddare in un piatto fondo.", "Make the coffee and let it cool in a deep plate."),
            ("Dividi le uova: i tuorli in una ciotola, gli albumi in un'altra.", "Separate the eggs: the yolks in one bowl, the whites in another."),
            ("Lavora i tuorli con lo zucchero, finché diventano chiari e gonfi.", "Beat the yolks with the sugar until they turn pale and fluffy.", 5),
            ("Aggiungi il mascarpone, un cucchiaio alla volta, e mescola piano.", "Add the mascarpone, one spoonful at a time, and stir gently."),
            ("Monta gli albumi a neve. Se giri la ciotola e non cade niente, sono pronti.", "Whisk the egg whites until stiff. If you turn the bowl over and nothing falls out, they're ready."),
            ("Unisci gli albumi alla crema, dal basso verso l'alto, senza fretta.", "Fold the whites into the cream, from the bottom up, without hurrying."),
            ("Bagna i savoiardi nel caffè: un secondo per parte, non di più, altrimenti si rompono.", "Dip the sponge fingers in the coffee: one second each side, no more, otherwise they break."),
            ("Fai uno strato di savoiardi, uno di crema, e poi ricomincia.", "Make a layer of sponge fingers, one of cream, and then start again."),
            ("Copri e metti in frigo fino a domani. Il cacao si mette all'ultimo momento.", "Cover it and put it in the fridge until tomorrow. The cocoa goes on at the last moment.")],
           ("Domani, quando lo porti in tavola, non dire quanto era facile.", "Tomorrow, when you bring it to the table, don't say how easy it was."),
           ("L'ho fatto ieri sera, perché deve riposare in frigo. La parte più difficile è stata non assaggiarlo.", "I made it last night, because it has to rest in the fridge. The hardest part was not tasting it.")),
    recipe("carbonara", "La carbonara", "Spaghetti alla carbonara", "B1", 25, 2, "Sandro", "man",
           ("Prima di cominciare, un patto: niente panna. Mai. Se sei d'accordo, andiamo avanti.", "Before we start, a deal: no cream. Ever. If you agree, let's go on."),
           [("duecento grammi di spaghetti", "two hundred grams of spaghetti"), ("cento grammi di guanciale", "a hundred grams of cured pork cheek (or pancetta)"),
            ("tre tuorli e un uovo intero", "three yolks and one whole egg"), ("cinquanta grammi di pecorino romano", "fifty grams of pecorino romano"), ("il pepe nero", "black pepper"),
            ("il sale grosso", "coarse salt")],
           [("Metti l'acqua sul fuoco. Il sale mettilo quando bolle, e meno del solito: il pecorino è già salato.", "Put the water on. Add the salt when it boils, and less than usual: the pecorino is already salty."),
            ("Taglia il guanciale a listarelle e mettilo in una padella fredda, senza olio. Deve sciogliersi piano, nel suo grasso.", "Cut the guanciale into strips and put it in a cold pan, without oil. It has to melt slowly, in its own fat.", 10),
            ("Intanto sbatti le uova con il pecorino e tanto pepe. Deve venirti una crema densa.", "In the meantime beat the eggs with the pecorino and plenty of pepper. You should get a thick cream."),
            ("Quando il guanciale è croccante, spegni il fuoco. Se lo assaggi, assaggiane un pezzo solo.", "When the guanciale is crisp, turn off the heat. If you taste it, taste one piece only."),
            ("Butta la pasta. Prima di scolarla, metti da parte una tazza dell'acqua di cottura: ti servirà.", "Put the pasta in. Before draining it, set aside a cup of the cooking water: you'll need it."),
            ("Scola la pasta al dente e girala nella padella con il guanciale, a fuoco spento.", "Drain the pasta al dente and toss it in the pan with the guanciale, with the heat off."),
            ("Adesso il momento delicato. Aspetta mezzo minuto, versa le uova e mescola in fretta: se la padella è troppo calda, ti ritrovi una frittata.", "Now the delicate moment. Wait half a minute, pour in the eggs and stir quickly: if the pan is too hot, you'll end up with an omelette."),
            ("Se la crema è troppo densa, aggiungi un po' dell'acqua che hai messo da parte.", "If the cream is too thick, add a little of the water you set aside."),
            ("Ancora pecorino, ancora pepe, e in tavola prima che si raffreddi.", "More pecorino, more pepper, and to the table before it gets cold.")],
           ("Se un amico ti chiede dov'è la panna, cambia amico.", "If a friend asks you where the cream is, change friends."),
           ("Ho fatto sciogliere il guanciale a fuoco basso e ho unito le uova a fuoco spento, così non si sono cotte troppo.", "I let the guanciale melt over a low heat and added the eggs with the heat off, so they didn't overcook.")),
    recipe("polpette", "Le polpette al sugo", "Meatballs in tomato sauce", "B1", 60, 4, "Nonna Pina", "woman",
           ("Vieni, vieni, che oggi ti insegno le polpette. Lavati le mani, perché qui si lavora con quelle.", "Come in, come in, today I'll teach you meatballs. Wash your hands, because here we work with those."),
           [("mezzo chilo di carne macinata", "half a kilo of minced meat"), ("due fette di pane vecchio", "two slices of stale bread"), ("un bicchiere di latte", "a glass of milk"),
            ("un uovo", "an egg"), ("cinquanta grammi di parmigiano", "fifty grams of Parmesan"), ("il prezzemolo", "parsley"), ("una bottiglia di passata di pomodoro", "a bottle of tomato passata"),
            ("mezza cipolla", "half an onion"), ("l'olio, il sale e il pepe", "oil, salt and pepper")],
           [("Bagna il pane nel latte e lascialo lì, finché non diventa morbido.", "Soak the bread in the milk and leave it there until it goes soft.", 10),
            ("Strizzalo bene e mettilo in una ciotola con la carne, l'uovo, il parmigiano e il prezzemolo tritato.", "Squeeze it out well and put it in a bowl with the meat, the egg, the Parmesan and the chopped parsley."),
            ("Un pizzico di sale, un po' di pepe, e impasta con le mani. Se l'impasto si attacca, bagnati le dita.", "A pinch of salt, a little pepper, and mix it with your hands. If the mixture sticks, wet your fingers."),
            ("Fai delle palline grandi come una noce. Non serve che siano perfette: si vede che le hai fatte tu.", "Make little balls the size of a walnut. They don't need to be perfect: it shows that you made them."),
            ("In una pentola larga fai appassire la cipolla nell'olio, a fuoco basso.", "In a wide pan soften the onion in the oil, over a low heat.", 5),
            ("Versa la passata, un mezzo bicchiere d'acqua e un po' di sale, e aspetta che cominci a bollire.", "Pour in the passata, half a glass of water and a little salt, and wait for it to start boiling."),
            ("Adesso metti le polpette nel sugo, una accanto all'altra. Non toccarle subito, altrimenti si rompono.", "Now put the meatballs in the sauce, side by side. Don't touch them straight away, otherwise they'll break."),
            ("Coperchio, fuoco basso e pazienza. A metà cottura girale con delicatezza.", "Lid on, low heat and patience. Halfway through, turn them gently.", 30),
            ("Assaggia il sugo: se è acido, un pizzico di zucchero. E lascia riposare cinque minuti, che ustionarsi non è una tradizione.", "Taste the sauce: if it's sour, a pinch of sugar. And let it rest for five minutes, burning yourself isn't a tradition.", 5)],
           ("Il pane per il sugo deve stare già in tavola. E chi non fa la scarpetta non ha capito niente.", "The bread for the sauce must already be on the table. And whoever doesn't mop the plate has understood nothing."),
           ("Le ho cotte direttamente nel sugo, senza friggerle prima, e sono venute morbidissime. Con il pane abbiamo pulito anche la pentola.", "I cooked them straight in the sauce, without frying them first, and they came out really soft. We even cleaned the pan with the bread.")),
    recipe("risotto", "Il risotto alla milanese", "Saffron risotto", "B2", 35, 4, "Ambrogio", "man",
           ("Ti avverto: per venti minuti non puoi rispondere al telefono. Il risotto è geloso.", "I'm warning you: for twenty minutes you can't answer the phone. Risotto is jealous."),
           [("trecentoventi grammi di riso Carnaroli", "three hundred and twenty grams of Carnaroli rice"), ("un litro e mezzo di brodo", "a litre and a half of stock"), ("una bustina di zafferano", "a sachet of saffron"),
            ("mezza cipolla", "half an onion"), ("mezzo bicchiere di vino bianco", "half a glass of white wine"), ("ottanta grammi di burro", "eighty grams of butter"), ("ottanta grammi di parmigiano", "eighty grams of Parmesan")],
           [("Tieni il brodo in caldo, a fuoco basso: se lo aggiungessi freddo, bloccheresti la cottura.", "Keep the stock hot, over a low heat: if you added it cold, you'd stop the cooking."),
            ("Trita la cipolla finissima, in modo che alla fine non si senta sotto i denti.", "Chop the onion very finely, so that at the end you don't feel it between your teeth."),
            ("Falla appassire in metà del burro senza che prenda colore.", "Soften it in half of the butter without letting it brown.", 4),
            ("Versa il riso e fallo tostare, mescolando, finché i chicchi non diventano lucidi e scottano.", "Pour in the rice and toast it, stirring, until the grains become shiny and very hot.", 2),
            ("Sfuma con il vino e aspetta che evapori del tutto. Quando non pizzica più il naso, ci siamo.", "Add the wine and wait until it has evaporated completely. When it no longer stings your nose, we're there."),
            ("Copri il riso con un mestolo o due di brodo. Man mano che lo assorbe, aggiungine altro, poco per volta.", "Cover the rice with a ladle or two of stock. As it absorbs it, add more, a little at a time.", 12),
            ("Sciogli lo zafferano in mezzo mestolo di brodo e uniscilo al riso. Guarda che colore!", "Dissolve the saffron in half a ladle of stock and add it to the rice. Look at that colour!", 4),
            ("Assaggia: il chicco dev'essere morbido fuori e ancora un po' resistente al centro.", "Taste: the grain must be soft outside and still a little firm in the middle."),
            ("Adesso la parte che tutti sbagliano: togli la pentola dal fuoco, aggiungi il resto del burro, freddo, e il parmigiano, e mescola con energia.", "Now the part that everybody gets wrong: take the pan off the heat, add the rest of the butter, cold, and the Parmesan, and stir energetically."),
            ("Coperchio, e lascialo riposare. Se inclini il piatto e il riso scivola come un'onda, hai vinto.", "Lid on, and let it rest. If you tilt the plate and the rice slides like a wave, you've won.", 2)],
           ("Sono le persone che aspettano il risotto, e mai il contrario.", "It's people who wait for the risotto, and never the other way round."),
           ("Ho tostato il riso prima di bagnarlo, ho aggiunto il brodo poco alla volta e l'ho mantecato fuori dal fuoco. Mantecare: è questa la parola che mi mancava.", "I toasted the rice before wetting it, added the stock little by little and stirred in the butter off the heat. Mantecare: that's the word I was missing.")),
    recipe("torta", "La torta di mele", "Apple cake", "B2", 75, 8, "Ornella", "woman",
           ("Questa è la torta che si fa quando piove, o quando qualcuno ha avuto una brutta giornata. O tutte e due le cose.", "This is the cake you make when it rains, or when somebody has had a bad day. Or both."),
           [("tre mele", "three apples"), ("un limone", "a lemon"), ("tre uova", "three eggs"), ("centocinquanta grammi di zucchero", "a hundred and fifty grams of sugar"), ("duecento grammi di farina", "two hundred grams of flour"),
            ("cento grammi di burro", "a hundred grams of butter"), ("mezzo bicchiere di latte", "half a glass of milk"), ("una bustina di lievito per dolci", "a sachet of baking powder")],
           [("Accendi il forno a centottanta gradi, così sarà pronto quando lo sarai anche tu.", "Turn the oven on to a hundred and eighty degrees, so it will be ready when you are."),
            ("Sbuccia le mele, tagliane due a fettine e una a cubetti. Bagnale con il limone, altrimenti diventano scure.", "Peel the apples, slice two of them and dice one. Wet them with the lemon, otherwise they go brown."),
            ("Fai sciogliere il burro e lascialo intiepidire: se fosse bollente, cuocerebbe le uova.", "Melt the butter and let it cool a little: if it were boiling, it would cook the eggs."),
            ("Monta le uova con lo zucchero finché non raddoppiano di volume. Qui non bisogna avere fretta.", "Whisk the eggs with the sugar until they double in volume. There must be no hurry here.", 6),
            ("Unisci il burro e il latte, poi la farina e il lievito, setacciati insieme perché non si formino grumi.", "Add the butter and the milk, then the flour and the baking powder, sifted together so that no lumps form."),
            ("Aggiungi le mele a cubetti all'impasto e versa tutto in una teglia imburrata.", "Add the diced apples to the mixture and pour it all into a buttered tin."),
            ("Disponi le fettine a cerchio, come i petali di un fiore, e spolverale di zucchero.", "Arrange the slices in a circle, like the petals of a flower, and dust them with sugar."),
            ("In forno. E non aprirlo prima di mezz'ora, per quanto il profumo ti tenti.", "Into the oven. And don't open it for the first half hour, however much the smell tempts you.", 45),
            ("Infila uno stuzzicadenti al centro: se esce asciutto, la torta è cotta. Se esce bagnato, dalle altri cinque minuti.", "Stick a toothpick in the middle: if it comes out dry, the cake is done. If it comes out wet, give it another five minutes."),
            ("Lasciala raffreddare nella teglia. Lo so, è la parte più dura.", "Let it cool in the tin. I know, it's the hardest part.", 15)],
           ("Portane una fetta a un vicino. È così che si comincia ad abitare in un posto.", "Take a slice to a neighbour. That's how you start living in a place."),
           ("Se avessi aperto il forno prima, si sarebbe sgonfiata. Invece ho aspettato, e una fetta è già finita dalla vicina del secondo piano.", "If I'd opened the oven earlier, it would have sunk. Instead I waited, and a slice has already ended up with the neighbour on the second floor.")),
]


def main():
    OUT.write_text(json.dumps({"recipes": RECIPES}, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(len(RECIPES), "recipes,", sum(len(r["steps"]) for r in RECIPES), "steps")


if __name__ == "__main__":
    main()
