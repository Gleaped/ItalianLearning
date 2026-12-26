"""The sentence bank of "Come si dice…?": English sentences with their Italian, for finding a whole sentence offline.

Two sources: the app's own pairs (grammar examples, phrases, translations and lines written for it), which come
first, and Tatoeba (CC-BY 2.0 France, tatoeba.org), filtered to everyday words, sentences fit for everyone and
one or two good translations each. Download the three exports into a folder and run it:

    curl -O https://downloads.tatoeba.org/exports/per_language/ita/ita_sentences.tsv.bz2
    curl -O https://downloads.tatoeba.org/exports/per_language/eng/eng_sentences.tsv.bz2
    curl -O https://downloads.tatoeba.org/exports/per_language/ita/ita-eng_links.tsv.bz2
    python3 -B tools/dictionary/sentences.py <folder> [file for all the candidates]

Writes assets/life/sentences.bin (gzipped; Android unpacks a file called .gz by itself): English, Italian (two joined by " | "), and "a" for the app's own.
"""
import bz2
import gzip
import json
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from family_friendly import good_example  # noqa: E402

ASSETS = Path(__file__).resolve().parents[2] / "app/src/main/assets"
COMMON_WORDS = 5000
MAX_EN, MAX_IT = 13, 15
PAIR_TIMES = 2
MANY = 4
# Sentences about the collection's stock characters and about languages nobody asked for.
STOCK = re.compile(r"\b(Tom|Mary|Maria|Ziri|Yanni|Sami|Layla|Skura|Rima|Marie|John|Muiriel|Tatoeba|Esperanto|Berber|Kabyle|Algeria\w*|Boston|Kyoto|Japan\w*|Tokyo)\b", re.I)
WORD = re.compile(r"[a-z]+(?:'[a-z]+)?")
BAD_IT = re.compile(r"[\"“”«»()\[\]]|\b(egli|ella|esso|essa|codest\w+|cioccia\w*)\b", re.I)


def words(text):
    return WORD.findall(text.lower().replace("’", "'"))


def key(text):
    return " ".join(words(text))


def own_pairs():
    """(English, Italian) from the app's own content."""
    def clean(s):
        return re.sub(r"\*\*|==|\*", "", s or "").strip()

    out = []
    ref = json.loads((ASSETS / "grammar/reference.json").read_text(encoding="utf-8"))
    for section in ref["sections"]:
        for topic in section["topics"]:
            out += [(clean(e.get("en")), clean(e.get("it"))) for e in topic.get("examples", [])]
    for p in json.loads((ASSETS / "phrases/repertoire.json").read_text(encoding="utf-8"))["phrases"]:
        out.append((clean(p.get("en")), clean(p.get("it"))))
    for f in sorted((ASSETS / "conversations").glob("*.json")):
        out += [(clean(p["en"]), clean(p["it"])) for p in json.loads(f.read_text(encoding="utf-8")).get("phrases", [])]
    for c in json.loads((ASSETS / "life/moments.json").read_text(encoding="utf-8"))["chapters"]:
        for m in c["moments"]:
            out += [(p["en"], p["it"]) for p in m["phrases"]]
    for f in sorted((ASSETS / "course/units").glob("*.json")):
        for lesson in json.loads(f.read_text(encoding="utf-8"))["lessons"]:
            for e in lesson["exercises"]:
                t = e.get("type")
                if t == "translate":
                    pair = (e["answers"][0], e["source"]) if e["direction"] == "it_en" else (e["source"], e["answers"][0])
                    out.append((clean(pair[0]), clean(pair[1])))
                elif t in ("shadow", "speak_repeat") and e.get("translation"):
                    out.append((clean(e["translation"]), clean(e["text"])))
                elif t == "sentence_build" and e.get("translation"):
                    it = " ".join(e["tiles"]).replace("' ", "'").replace(" ,", ",").replace(" .", ".").replace(" ?", "?").replace(" !", "!")
                    out.append((clean(e["translation"]), clean(it)))
                elif t == "grammar_note":
                    out += [(clean(x.get("en")), clean(x.get("it"))) for x in e.get("examples", [])]
    # A pair is a sentence each way: no notes, slashes, gaps or names to fill in.
    odd = re.compile(r"[/{}_→|=\t\n]|\(|…")
    return [(en, it) for en, it in out if en and it and not odd.search(en + it) and len(words(en)) >= 2]


# "You" said to a friend.
TU = re.compile(r"\b(ti|t'|te|tu|tuo[i]?|tua|tue|hai|sei|puoi|vuoi|devi|sai|vai|stai|fai|\w+(rti|mmi))\b", re.I)
NOT_VERBS = set("i gli li mi ti ci vi si di ai dei dai sui oggi ieri poi noi voi lui lei chi quindi quasi altri tutti molti anni".split())


def penalty(it, to_you=False):
    """Lower is better: the plain way to say it before the ones that spell out the pronoun or speak to several people."""
    low = it.lower()
    p = len(it) / 40
    if re.match(r"(io|tu|lei|lui|noi|voi|loro) ", low):
        p += 2
    if re.search(r"\b(voi|vostr\w+|vi|\w+(ate|ete|ite))\b", low):
        p += 1.5
    if re.search(r"\b(Lei|Suo|Sua|La)\b", it[1:]):
        p += 0.7
    if to_you:
        if TU.search(it):
            p -= 1.5
        elif any(w.endswith("i") and w not in NOT_VERBS for w in re.findall(r"\w+", low)):
            p -= 0.7
    return p


# The past of novels: nobody says it at the baker's.
REMOTO = re.compile(
    r"\b((?!così|cosi|sì|lì|qui|lunedì|martedì|mercoledì|giovedì|venerdì|mezzodì|tassì)\w{2,}ì|si perse|disse(ro)?|fece(ro)?|fu|furono|ebbe(ro)?|vide(ro)?|venne(ro)?|prese(ro)?|mise(ro)?|diede(ro)?|mi persi|nacqu\w+|persero|scrissi|scrisse|lessi|lesse|chiesi|chiese(ro)?|risposi|rispose(ro)?|\w+(?<!r)(ammo|emmo|immo)|dissi|feci|vidi|presi|misi|diedi|venni"
    r"|(?!può|ciò|perciò|falò|comò|oblò)\w{2,}(?<!r)ò|\w{3,}(arono|erono|irono|ettero)"
    r"|(?!assai|ormai|guai|operai|notai|macellai|fornai|bagnai)\w{3,}(?<!r)ai|\w{4,}(?<![rnclp])ii)\b", re.I)
# "You" said to one stranger or to several people, where a friend would do.
POLITE = re.compile(r"(\w+([aei]rl[ae]|[aei]rvi)\b|^(Può|Ha|Vuole|È|Sa|Deve|Va|Dà|Potrebbe|Dovrebbe|Vorrebbe|Era|Aveva|Lasci|Prenda|Venga|Vada|Mi dica|Scusi)\b|\b(ha|può|vuole|le|Le|La)\b)")


# Sentences of the collection whose Italian our own checks (spelling and GrammarScan) or a reader found wrong.
WRONG_LIST = Path(__file__).with_name("sentences_wrong.txt")
# "So facendo" for "sto facendo".
SLIP = re.compile(r"\b(so|sa|stò|stà|fà|qual'è|pò|sò|perchè|poichè|benchè|nè|sè|un'altro|qual'era)\b(?<!so)(?<!sa)|\b(so|sa) \w+[ae]ndo(l[aoie]|mi|ti|ci|vi|si|ne|gli)?\b", re.I)

PERSON = {w: "P" for w in "i you he she we they it".split()}
OBJECT = {w: "O" for w in "me him her us them".split()}
OWN = {w: "O's" for w in "my your his our their its".split()}
FIRST = {"i": 0, "you": 1, "we": 2, "it": 2, "they": 3, "he": 3, "she": 3}


def frame(text):
    """The sentence without who it is about: "He lost his keys" and "I lost my keys" share one frame."""
    out = []
    for w in words(text):
        w, _, tail = w.partition("'")
        w = PERSON.get(w) or OBJECT.get(w) or OWN.get(w) or {"am": "be", "is": "be", "are": "be", "was": "were", "has": "have", "does": "do"}.get(w, w)
        out.append(re.sub(r"(?<=[a-z]{3})s$", "", w) + ("n't" if tail == "t" else ""))
    return " ".join(out)


def person(text):
    return next((FIRST[w.partition("'")[0]] for w in words(text) if w.partition("'")[0] in FIRST), 2)


def gendered(it):
    return re.sub(r"[oa]\b", "*", it.rstrip(".!"))


def forms(it):
    return set(re.findall(r"\w{3,}", it.lower()))


def main(folder):
    folder = Path(folder)

    def rows(name):
        with bz2.open(folder / name, "rt", encoding="utf-8") as fh:
            for line in fh:
                yield line.rstrip("\n").split("\t")

    eng, count = {}, Counter()
    for sid, _, text in rows("eng_sentences.tsv.bz2"):
        eng[sid] = text
        count.update(set(words(text)))
    common = {w for w, _ in count.most_common(COMMON_WORDS)}
    ita = {sid: text.replace("’", "'") for sid, _, text in rows("ita_sentences.tsv.bz2")}

    wrong = set(WRONG_LIST.read_text(encoding="utf-8").splitlines()) if WRONG_LIST.exists() else set()
    own = {}
    for en, it in own_pairs():
        own.setdefault(key(en), (en, it))
    pairs = defaultdict(list)
    shown = {}
    for i, e in rows("ita-eng_links.tsv.bz2"):
        it, en = ita.get(i), eng.get(e)
        if not it or not en or STOCK.search(en) or STOCK.search(it) or BAD_IT.search(it) or REMOTO.search(it) or SLIP.search(it) or it in wrong or '"' in en or "(" in en:
            continue
        w = words(en)
        if not 2 <= len(w) <= MAX_EN or len(it.split()) > MAX_IT or not set(w) <= common:
            continue
        if not good_example(it, en) or it[-1] not in ".!?" or not it[0].isupper():
            continue
        if sorted(re.findall(r"\d+", en)) != sorted(re.findall(r"\d+", it)):
            continue
        k = key(en)
        if k in own:
            continue
        shown.setdefault(k, en)
        pairs[k].append(it)
    if len(sys.argv) > 2:  # every sentence that could be chosen, for looking through them
        Path(sys.argv[2]).write_text("\n".join(sorted({it for its in pairs.values() for it in its})) + "\n", encoding="utf-8")
    # One sentence for each frame, the first person before the others; the learner changes the rest.
    kept = {}
    for k in pairs:
        f, rank = frame(k), (person(k), len(k))
        if f not in kept or rank < kept[f][0]:
            kept[f] = (rank, k)
    # Then only what adds something: a sentence stays when it holds a pair of words not yet seen twice.
    # What many people have translated is what people say: it stays as it is, whatever else is there.
    chosen, seen = {k for k, its in pairs.items() if len(set(its)) >= MANY}, Counter()
    for f, (_, k) in sorted(kept.items(), key=lambda x: (x[1][0][0], abs(len(x[1][1].split()) - 6), x[1][1])):
        w = ["^"] + f.split() + ["$"]
        two = set(zip(w, w[1:]))
        if any(seen[t] < PAIR_TIMES for t in two):
            chosen.add(k)
            seen.update(two)
    lines = [f"{en}\t{it}\ta" for en, it in own.values()]
    for k, its in pairs.items():
        if k not in chosen:
            continue
        to_you = "you" in k.split() or "your" in k.split()
        ranked = sorted(set(its), key=lambda s: (penalty(s, to_you), s))
        best = ranked[0]
        # A second way only when it really is another way, not the same with a pronoun more.
        other = next((s for s in ranked[1:] if penalty(s, to_you) < 2 and len(forms(s) & forms(best)) < 0.5 * max(1, len(forms(best)))), None)
        # "Sono fiero" and "sono fiera": whoever says it needs the one or the other.
        twin = next((s for s in ranked if s != best and k.startswith("i") and gendered(s) == gendered(best)), None)
        if twin:
            best, other = sorted((best, twin), key=lambda s: -len(re.findall(r"o\b", s)))
        lines.append(f"{shown[k]}\t{best}{' | ' + other if other else ''}\t")
    out = ASSETS / "life/sentences.bin"
    data = ("\n".join(lines) + "\n").encode("utf-8")
    with open(out, "wb") as fh, gzip.GzipFile(filename="", mode="wb", fileobj=fh, mtime=0, compresslevel=9) as gz:
        gz.write(data)
    print(len(own), "own,", len(chosen), "from Tatoeba,", len(data) // 1024, "KB,", out.stat().st_size // 1024, "KB packed")


if __name__ == "__main__":
    main(sys.argv[1])
