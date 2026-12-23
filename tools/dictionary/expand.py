"""Full-language expansion of dictionary.db (version 3).

build.py ranks the ~43,000 Wiktionary headwords that a frequency list attests. This module adds
everything else the two Wiktionary editions know about Italian, and the detail behind every entry:

* every other Italian headword: rare, technical, literary, regional and archaic words, idioms and set
  phrases ("in bocca al lupo"), proverbs, proper nouns, abbreviations, prefixes and suffixes. They
  have no frequency rank (freq_rank NULL), so they sort after ranked words everywhere.
* variant spellings ("alternative form of") as lookup forms of the main entry.
* lemma_detail: IPA, usage labels, every English sense with its labels and Wiktionary examples,
  synonyms, antonyms and etymology; gloss_it from the Italian Wiktionary.
* up to three Tatoeba example sentences with translation per entry (example_it/example_en hold the
  best one).
* phrase: which idioms and set phrases contain each word ("lupo" -> "in bocca al lupo").

Called from build.py's main(); ``B`` is the build module (morphology helpers and tables).
"""
from __future__ import annotations

import re
from collections import defaultdict

from italian_morph import norm

from family_friendly import fit_for_everyone

# pos labels for gloss lines of secondary parts of speech ("(n.) …")
POS_ABBR_EXTRA = {"name": "prop.", "phrase": "phr.", "proverb": "prov.", "affix": "affix", "abbr": "abbr.",
                  "num": "num."}
# a sense label that is shown in gloss_en: register and region, not grammar
GLOSS_LABELS = {"archaic", "obsolete", "dated", "literary", "poetic", "rare", "regional", "dialectal",
                "colloquial", "informal", "slang", "vulgar", "derogatory", "offensive", "formal", "figuratively",
                "humorous", "historical", "uncommon", "Tuscany", "Rome", "Naples", "Sicily", "Northern Italy",
                "Southern Italy", "Central Italy", "Switzerland", "Venice", "Milan"}
WORD_RE = re.compile(r"^[a-zàáèéìíòóùú]+$")
TOKEN_RE = re.compile(r"[^\W\d_]+", re.U)
MAX_SENSES = 12


def _cap(s, n):
    if not s or len(s) <= n:
        return s
    cut = s[:n]
    for sep in (". ", "; ", ", ", " "):
        i = cut.rfind(sep)
        if i > n * 0.6:
            return cut[:i].rstrip(" ,;") + "…"
    return cut + "…"


def _sense_line(s):
    labs = [x for x in s["labels"] if x in GLOSS_LABELS]
    g = _cap(s["g"], 110)
    return f"({', '.join(labs[:2])}) {g}" if labs else g


def _ordered_entries(lex_entries, pos):
    """Entries of the given POS first, others after, source order kept."""
    return [e for e in lex_entries if e["pos"] == pos] + [e for e in lex_entries if e["pos"] != pos]


def primary_pos(en, it):
    src = en or it
    order = ["verb", "noun", "adj", "adv", "pron", "prep", "conj", "det", "interj", "num", "phrase", "proverb",
             "name", "abbr", "affix", "other"]
    # the first entry on the page is usually the main one; a pure name/phrase page keeps its POS
    first = src[0]["pos"]
    if first in ("name", "affix", "abbr"):
        for e in src:
            if e["pos"] not in ("name", "affix", "abbr"):
                return e["pos"] if e["pos"] in order else first
    return first


# ---------------------------------------------------------------------------------------------
# Extra headwords
# ---------------------------------------------------------------------------------------------

def build_extras(B, selected, entries, en, it, aux_map, gender_map, known_verbs):
    en_lex, en_formsof = en[0], en[1]
    it_lex, it_formsof = it[0], it[1]
    have = {b["lemma"] for b in selected}
    words = sorted((set(en_lex) | set(it_lex)) - have)
    extras = []
    n_morph = 0
    for w in words:
        e_en, e_it = en_lex.get(w, []), it_lex.get(w, [])
        if not e_en and not e_it:
            continue
        pos = primary_pos(e_en, e_it)
        if pos == "verb" and " " not in w and not (
                w.endswith(("are", "ere", "ire", "rre")) or B.M.split_pronominal(w, known_verbs)):
            continue    # an inflected or clitic form that the source lists without a form-of tag
        # gloss_en from the English edition; for words only the Italian edition has, its English
        # translations (an entry with none shows its Italian definition instead)
        blocks = defaultdict(list)
        for e in e_en:
            for s in e["senses"]:
                line = _sense_line(s)
                if line not in blocks[e["pos"]]:
                    blocks[e["pos"]].append(line)
        if not blocks and e_it:
            for e in e_it:
                if e["en"]:
                    blocks[e["pos"]].append(", ".join(e["en"][:5]))
        blk = sorted(blocks.items(), key=lambda kv: kv[0] != pos)
        gender = next((e["gender"] for e in _ordered_entries(e_en, pos) + _ordered_entries(e_it, pos)
                       if e["pos"] == pos and e["gender"]), None)
        wl = w.lower()
        wiki = {norm(x) for x in en_formsof.get(w, set()) | it_formsof.get(w, set())} | {norm(w)}
        if w in entries:
            wiki |= entries[w]["forms"]
        tables, pairs, notes = [], [], []
        try:
            if w == wl and WORD_RE.match(w) and pos == "verb" and (
                    w.endswith(("are", "ere", "ire", "rre")) or B.M.split_pronominal(w, known_verbs)):
                ent = entries.setdefault(w, dict(forms=set(), raw_forms=set(), blocks=[], aux=set()))
                ent["forms"] |= wiki
                for e in e_en + e_it:
                    ent["aux"] |= set(e["aux"])
                if len(ent["aux"]) == 2:
                    ent["aux"] = {"both"}
                tables, pairs, notes, _, _ = B.verb_entry(w, entries, aux_map, known_verbs)
                split = B.M.split_pronominal(w, known_verbs) if not w.endswith(("are", "ere", "ire", "rre")) else None
                if split:
                    # a rare pronominal verb: its chart is the base verb's with pronouns, which the
                    # entry points to; keep its one-word forms (abbagliarsi, abbagliandosi) for lookup
                    tables = []
                    pairs = [(f, t) for f, t in pairs if " " not in f]
                n_morph += 1
            elif w == wl and WORD_RE.match(w) and pos == "noun":
                gm = gender_map if w in gender_map or not gender else {w: gender}
                tables, pairs, notes, gender = B.noun_entry(w, wiki, gm)
                n_morph += 1
            elif w == wl and WORD_RE.match(w) and pos == "adj":
                tables, pairs, notes = B.adj_entry(w, wiki)
                n_morph += 1
            else:
                # multi-word, capitalised and other entries: the forms Wiktionary lists
                pl = [f for e in e_en + e_it if e["pos"] == pos for f, t in e["forms"] if "plural" in t]
                for f, t in [x for e in e_en + e_it if e["pos"] == pos for x in e["forms"]]:
                    tag = "plurale" if "plural" in t else "femminile" if "feminine" in t else "forma"
                    if (f, tag) not in pairs and f != w:
                        pairs.append((f, tag))
                if pos == "noun" and pl:
                    rows = [[{"m": "maschile", "f": "femminile"}.get(gender, ""), w, pl[0]]]
                    tables = [dict(title="Forme", columns=["", "singolare", "plurale"], rows=rows)]
        except Exception as ex:  # pragma: no cover - reported, the entry keeps no tables
            print(f"extra {w}: {ex}")
            tables, pairs, notes = [], [], []
        pairs.append((w, "lemma"))
        if not blk:
            blk = [(pos, [])]
        extras.append(dict(lemma=w, pos=pos, blocks=blk, gender=gender if pos in ("noun", "name") else None,
                           tables=tables, pairs=pairs, notes=notes, cov=None, score=0.0))
    print(f"extra headwords: {len(extras)} ({n_morph} with generated forms)")
    return extras


def add_variants(lemmas, en, it):
    """Variant spellings ("alternative form of") become lookup forms of the entry they point to."""
    by_word = {b["lemma"] for b in lemmas}
    n = 0
    for b in lemmas:
        for src in (en[2], it[2]):
            for v, lab in sorted(src.get(b["lemma"], ())):
                if v in by_word or v == b["lemma"]:
                    continue
                b["pairs"].append((v, f"variante{' (' + lab + ')' if lab else ''}"))
                n += 1
    c = 0
    for b in lemmas:
        if b["pos"] != "verb":
            continue
        have = {w for w, _ in b["pairs"]}
        for src in (en[3], it[3]):
            for w, tag in sorted(src.get(b["lemma"], ())):
                if w not in have and w not in by_word:
                    b["pairs"].append((w, tag))
                    have.add(w)
                    c += 1
    print(f"variant spellings: {n}, clitic compounds: {c}")


# ---------------------------------------------------------------------------------------------
# Detail
# ---------------------------------------------------------------------------------------------

def _trusted(words, known):
    """The Italian Wiktionary's synonym lists are sometimes prose split at commas ("persona|e|crudele"):
    a list is kept only when every item is a dictionary headword and none is a function word."""
    for x in words:
        r = known.get(x, "missing")
        if r == "missing" or (r is not None and r <= 300):
            return []
    return words


def detail_for(b, en, it, known):
    w, pos = b["lemma"], b["pos"]
    e_en = _ordered_entries(en[0].get(w, []), pos)
    e_it = _ordered_entries(it[0].get(w, []), pos)
    senses = []
    for e in e_en:
        for s in e["senses"]:
            if len(senses) >= MAX_SENSES:
                break
            senses.append(dict(p=e["pos"], g=_cap(s["g"], 300), l=s["labels"][:4],
                               ex=[x for x in s["ex"][:2] if fit_for_everyone(*x[:2])]))
    syn, ant = [], []
    for e in e_en + e_it:
        for s in [e] + e["senses"]:
            if e in e_it:
                s = dict(syn=_trusted(s.get("syn", []), known), ant=_trusted(s.get("ant", []), known))
            for x in s.get("syn", []):
                if x != w and x not in syn:
                    syn.append(x)
            for x in s.get("ant", []):
                if x != w and x not in ant:
                    ant.append(x)
    ipa = next((e["ipa"] for e in e_en + e_it if e["ipa"]), None)
    etym = next((e["etym"] for e in e_en if e["etym"]), None)
    gloss_it = []
    it_ex = []
    for e in e_it:
        if e["pos"] != pos and gloss_it:
            break
        for s in e["senses"]:
            if len(gloss_it) < 3:
                # "buona fortuna. Ammette una risposta. Esempi comuni sono:" -> drop the lead-in
                g = _cap(re.sub(r"(?:\.\s+)?[^.]*:\s*$", "", s["g"]).strip() or s["g"], 200)
                if g not in gloss_it:
                    gloss_it.append(g)
            it_ex += [x[0] for x in s["ex"] if len(x[0]) < 120 and fit_for_everyone(*x[:2])]
    # word-level labels: a register label every sense of the main POS carries
    main = [s for s in senses if s["p"] == pos] or senses
    common = None
    for s in main:
        ls = {x for x in s["l"] if x in GLOSS_LABELS}
        common = ls if common is None else common & ls
    labels = sorted(common or [])
    return dict(ipa=ipa, labels=labels, senses=senses, syn=syn[:15], ant=ant[:10],
                etym=_cap(etym, 350) if etym else None, gloss_it=" ; ".join(gloss_it) or None, it_ex=it_ex[:2])


# ---------------------------------------------------------------------------------------------
# Tatoeba examples and phrase index
# ---------------------------------------------------------------------------------------------

def tokens(s):
    return [norm(t) for t in TOKEN_RE.findall(s.replace("’", "'"))]


class FormIndex:
    """form_norm -> lemma ids, with the rule that decides which lemma a running-text token belongs to."""

    def __init__(self, lemma_rows):
        self.rank = {}
        self.by_form = defaultdict(list)
        for lid, b, rank, form_norms in lemma_rows:
            self.rank[lid] = rank
            for f in form_norms:
                self.by_form[f].append(lid)
        for f, ids in self.by_form.items():
            ids.sort(key=lambda i: (self.rank[i] is None, self.rank[i] or 0, i))

    def owner(self, tok):
        """The lemma a token belongs to, or None when it is too ambiguous to tell."""
        ids = self.by_form.get(tok)
        if not ids:
            return None
        if len(ids) == 1:
            return ids[0]
        a, b = ids[0], ids[1]
        ra, rb = self.rank[a], self.rank[b]
        if ra is not None and (rb is None or rb > 5 * ra):
            return a
        return None

    def best_rank(self, tok):
        ids = self.by_form.get(tok)
        return self.rank[ids[0]] if ids else None


def assign_examples(sentences, index, phrases, per_lemma=3):
    """Choose up to ``per_lemma`` Tatoeba sentences for each lemma: short, made of common words."""
    best = defaultdict(list)          # lid -> [(cost, sid, it, en)]
    max_len = max((len(k) for k in phrases), default=1)
    for sid, it_s, en_s in sentences:
        if len(it_s) > 110 or len(en_s) > 140 or "\n" in it_s or not fit_for_everyone(it_s, en_s):
            continue
        toks = tokens(it_s)
        if len(toks) < 3:
            continue
        hard = 0
        for t in toks:
            r = index.best_rank(t)
            if r is None or r > 8000:
                hard += 1
        cost = hard * 3 + abs(len(toks) - 8) * 0.5
        owners = set()
        for t in toks:
            o = index.owner(t)
            if o is not None:
                owners.add(o)
        for i in range(len(toks)):
            for n in range(2, min(max_len, len(toks) - i) + 1):
                p = phrases.get(tuple(toks[i:i + n]))
                if p is not None:
                    owners.add(p)
        for o in owners:
            lst = best[o]
            item = (cost, sid, it_s, en_s)
            if len(lst) < per_lemma * 3:
                lst.append(item)
            elif item < max(lst):
                lst.remove(max(lst))
                lst.append(item)
    out = {}
    for lid, lst in best.items():
        lst.sort()
        chosen, seen = [], set()
        for _, _, a, b in lst:
            k = a.lower().strip(" .!?")
            if k not in seen:
                seen.add(k)
                chosen.append([a, b])
            if len(chosen) >= per_lemma:
                break
        out[lid] = chosen
    return out


def phrase_links(lemmas, index, function_rank=150):
    """(word lemma id, phrase lemma id) for every content word of every multi-word entry."""
    links = set()
    for lid, b in lemmas:
        if " " not in b["lemma"]:
            continue
        for t in tokens(b["lemma"]):
            if len(t) < 3:
                continue
            o = index.owner(t)
            if o is None or o == lid:
                continue
            r = index.rank.get(o)
            if r is not None and r <= function_rank:
                continue
            links.add((o, lid))
    return sorted(links)
