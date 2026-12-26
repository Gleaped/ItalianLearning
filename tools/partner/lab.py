"""Talks to a phone-sized language model as a learner of Italian would, and prints what it answers.

Run by .github/workflows/partner-lab.yml, since the model lives on Hugging Face.
usage: lab.py model.litertlm [temperature] [correct]
"""
import json
import re
import sys
import time

import litert_lm

RULES = """Sei {name}, {who}. Fai due chiacchiere al telefono con {learner}, che sta imparando l'italiano.
Parla come un madrelingua a un amico: italiano corretto, frasi brevi, dando del tu. {style}
Rispondi sempre con una o due frasi. Prima reagisci a quello che ha detto, poi racconta qualcosa di tuo oppure fai una domanda che nasce dalle sue parole.
Non ripetere le sue parole, non cambiare argomento di colpo, non correggere gli errori e non parlare di grammatica.
Scrivi solo le parole che dici, senza elenchi, asterischi o emoji."""

STYLE = {
    "A2": "Usa parole comuni e frasi molto semplici, al presente o al passato prossimo.",
    "B1": "Usa parole comuni e frasi semplici. Spiega con altre parole le espressioni difficili.",
    "B2": "Parla in modo naturale, anche con modi di dire comuni.",
}

GIULIA = dict(name="Giulia", who="una ragazza di Bologna di 32 anni che lavora in una libreria, ama cucinare e ha un gatto che si chiama Pesto")
MARCO = dict(name="Marco", who="un uomo di Torino di 40 anni, insegnante di storia, che va in bicicletta e tifa Torino")

TALKS = [
    ("A2", GIULIA, "Ciao! Allora, com'è andata la tua giornata?", [
        "ciao oggi sono andato a lavoro e poi ho mangiato con un amico",
        "abbiamo mangiato la pizza era molto buono",
        "si chiama tom è inglese lui vive qui da due anni",
        "come si dice umbrella",
        "oggi pioveva e io ho dimenticato l'ombrello",
        "non ho capito puoi ripetere",
        "sì e tu cosa hai fatto oggi",
        "boh",
    ]),
    ("B1", MARCO, "Ehi, ciao! Che mi racconti di bello?", [
        "ieri ho andato al cinema con la mia ragazza abbiamo visto un film di fantascienza",
        "secondo me era troppo lungo ma gli attori erano bravi e tu ti piace il cinema",
        "io preferisco guardare i film a casa perché costa meno e posso mangiare quello che voglio",
        "purtroppo mio nonno è in ospedale quindi domani devo andare a trovarlo",
        "ha caduto dalle scale ma sta meglio",
        "grazie cambiamo argomento tu cosa pensi di vivere in campagna",
        "I don't know how to say it in Italian",
        "vorrei una casa con un giardino grande dove i miei cani possono correre",
        "adesso devo andare ciao ci sentiamo presto",
    ]),
    ("B2", GIULIA, "Senti, volevo il tuo parere: secondo te è meglio vivere in una grande città o in un paese piccolo?", [
        "dipende se avessi dei figli preferirei un paese piccolo ma adesso che sono giovane la città mi offre più opportunità",
        "non sono d'accordo secondo me nei paesi piccoli la gente parla troppo degli altri",
        "mah forse hai ragione però il traffico mi fa impazzire",
        "raccontami qualcosa di te quando eri bambina dove vivevi",
        "che bello e poi perché ti sei trasferita",
    ]),
    ("B1", GIULIA, "Allora, domenica che fai di bello?", [
        "non lo so forse vado al mare con i miei amici se fa bel tempo",
        "andiamo in macchina ci vuole un'ora più o meno",
        "sì so nuotare ma l'acqua adesso è troppo fredda preferisco mangiare il pesce",
        "la settimana scorsa ho cucinato le vongole ma non erano buone ho messo troppo sale",
        "hai un consiglio per me",
        "va bene ci provo e il tuo gatto come sta",
        "io ho avuto un cane quando ero piccolo si chiamava rex",
        "è morto due anni fa",
        "sì mi manca molto adesso vorrei prendere un altro cane ma il mio appartamento è piccolo",
        "la padrona di casa dice di no",
        "che cosa mi racconti del tuo lavoro",
        "quale libro mi consigli per imparare l'italiano",
    ]),
]

SLIPS = [
    "ieri ho andato al cinema con la mia ragazza",
    "secondo me era troppo lungo ma gli attori erano bravi",
    "vorrei una casa con un giardino grande dove i miei cani possono correre",
    "ha caduto dalle scale ma sta meglio",
    "mi piace molto i film italiani",
    "se avrei tempo andrei in palestra ogni giorno",
    "penso che lui è molto simpatico",
    "ho visto a Maria ieri al supermercato",
    "sono d'accordo con te, la città è più divertente",
    "domani vado dal medico perché mi fa male la schiena",
    "la gente sono molto gentili qui",
    "non ho mai stato a Roma",
    "quando ero piccolo giocavo sempre con mio fratello",
    "ho bisogno di comprare un regalo per mia sorella",
    "voglio che tu vieni con me",
    "sono in Italia da tre mesi e mi trovo bene",
    "faccio una doccia e poi esco",
    "ho preso una decisione importante l'anno scorso",
    "io sono 30 anni e lavoro come ingegnere",
    "aspetto per il treno da venti minuti",
]
FIX = """Sei un insegnante di italiano. Leggi la frase detta a voce da uno studente (senza punteggiatura: ignorala).
Se un italiano la direbbe così, rispondi solo: OK
Altrimenti scrivi solo la frase corretta, cambiando il meno possibile. Nessuna spiegazione."""


TEMPERATURE = float(sys.argv[2]) if len(sys.argv) > 2 else 0.6
SAMPLER = litert_lm.SamplerConfig(temperature=TEMPERATURE, top_p=0.9, top_k=40, seed=7)
CORRECT = len(sys.argv) > 3


def text(m):
    return "".join(c.get("text", "") for c in m.get("content", [])) if isinstance(m, dict) else str(m)


def main():
    litert_lm.set_min_log_severity(litert_lm.LogSeverity.ERROR)
    engine = litert_lm.Engine(sys.argv[1], backend=litert_lm.Backend.CPU(), max_num_tokens=4096)
    with engine:
        for level, who, opening, turns in TALKS:
            system = RULES.format(style=STYLE[level], learner="un amico straniero", **who)
            print(f"\n=== {who['name']} {level}\n< {opening}")
            first = [
                {"role": "system", "content": [{"type": "text", "text": system}]},
                {"role": "user", "content": [{"type": "text", "text": "Ciao!"}]},
                {"role": "assistant", "content": [{"type": "text", "text": opening}]},
            ]
            with engine.create_conversation(messages=first, sampler_config=SAMPLER) as c:
                for t in turns:
                    at = time.time()
                    reply = text(c.send_message(t))
                    print(f"> {t}\n< {reply.strip()}   [{time.time() - at:.1f}s, {len(reply.split())} parole]")
        print("\n=== correzioni")
        for s in SLIPS if CORRECT else []:
            with engine.create_conversation(messages=[{"role": "system", "content": [{"type": "text", "text": FIX}]}]) as c:
                print(f"> {s}\n< {text(c.send_message(s)).strip()}")


main()
