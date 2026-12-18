"""Readers for the full Wiktionary extracts (kaikki.org / wiktextract JSONL) and Tatoeba.

These inputs are third-party data: they are parsed as JSON/TSV text and never executed.

* English Wiktionary, Italian section: ``kaikki.org-dictionary-Italian.jsonl.gz``. Every Italian
  entry with all of its senses, usage labels, examples, IPA, synonyms, antonyms and etymology.
* Italian Wiktionary: ``it-extract.jsonl.gz`` (all languages; only ``lang_code == "it"`` is read).
  Italian definitions, extra synonyms/antonyms, and Italian words the English edition lacks.
* Tatoeba: ``ita_sentences.tsv.bz2``, ``ita-eng_links.tsv.bz2``, ``eng_sentences.tsv.bz2``.

Both Wiktionary readers return the same shape, so ``build.py`` can treat them alike:

    lex[word] = [ {pos, senses: [{g, labels, ex}], ipa, etym, syn, ant, forms, gender, aux, en} ... ]
    formsof[lemma] = {inflected or variant forms (lowercase)}
    variants[lemma] = {(variant spelling, label)}   # "alternative form of", archaic spellings...
    compounds[verb] = {(clitic compound, tag)}      # "dimmi" -> ("imperativo + mi")
"""
from __future__ import annotations

import bz2
import gzip
import json
import re
from collections import defaultdict

# kaikki/wiktextract POS -> dictionary.db POS. Anything else is skipped.
POS_EN = {
    "noun": "noun", "verb": "verb", "adj": "adj", "adv": "adv", "pron": "pron", "prep": "prep",
    "conj": "conj", "det": "det", "article": "det", "intj": "interj", "num": "num",
    "name": "name", "phrase": "phrase", "prep_phrase": "phrase", "adv_phrase": "phrase",
    "proverb": "proverb", "prefix": "affix", "suffix": "affix", "interfix": "affix", "affix": "affix",
    "contraction": "other", "particle": "other", "abbrev": "abbr",
}

# Usage labels worth showing next to a sense. Wiktextract tags are lowercase-hyphenated.
LABELS = {
    "archaic", "obsolete", "dated", "literary", "poetic", "rare", "regional", "dialectal", "colloquial",
    "informal", "slang", "vulgar", "derogatory", "offensive", "formal", "figuratively", "humorous",
    "euphemistic", "pejorative", "endearing", "childish", "uncommon", "historical", "idiomatic",
    "transitive", "intransitive", "reflexive", "pronominal", "impersonal", "uncountable", "invariable",
    "abbreviation", "acronym", "initialism", "ironic", "familiar", "neologism", "nonstandard", "proscribed",
    "Tuscany", "Rome", "Naples", "Sicily", "Milan", "Venice", "Northern-Italy", "Southern-Italy",
    "Central-Italy", "Switzerland", "Ticino", "Sardinia", "Liguria", "Lombardy", "Piedmont", "Emilia-Romagna",
    "Veneto", "Apulia", "Calabria", "Campania", "Tuscan", "Roman", "Neapolitan", "Sicilian",
}
# Labels that make a word marginal for a learner when every sense carries one of them.
MARGINAL = {"archaic", "obsolete", "dated", "literary", "poetic", "rare", "regional", "dialectal", "historical",
            "uncommon"}
# Italian Wiktionary raw labels -> English label
IT_LABELS = {
    "letterario": "literary", "raro": "rare", "antico": "archaic", "obsoleto": "obsolete", "popolare": "colloquial",
    "familiare": "familiar", "scherzoso": "humorous", "spregiativo": "derogatory", "volgare": "vulgar",
    "gergale": "slang", "regionale": "regional", "dialettale": "dialectal", "poetico": "poetic",
    "figurato": "figuratively", "per estensione": "by extension", "colloquiale": "colloquial",
}

# "compound of the infinitive fare with gli", "compound of avvertendo, the gerund of avvertire, with mi"
COMPOUND_RE = re.compile(r"^compound of (?:(?P<inf>the infinitive )(?P<base>\S+)|(?P<form>\S+), the (?P<kind>[\w\- ]+?) of "
                         r"(?P<base2>[^\s,]+)),? with (?P<clitic>[\w' ]+?)\.?$")
WORD_OK = re.compile(r"^[\w'’ .\-]+$")
NO_DEF = re.compile(r"definizione mancante|approfondimento|citazioni|^vedi\b|^v\. |^nome proprio di persona|"
                    r"^(abbreviazione|plurale|femminile|maschile|forma|variante|grafia|participio|gerundio)\b",
                    re.I)


def _open(path):
    if path.endswith(".gz"):
        return gzip.open(path, "rt", encoding="utf-8")
    if path.endswith(".bz2"):
        return bz2.open(path, "rt", encoding="utf-8")
    return open(path, encoding="utf-8")


def _labels(tags, raw=(), topics=()):
    out = []
    for t in list(tags or []) + list(raw or []):
        t = IT_LABELS.get(t, t)
        if t in LABELS and t not in out:
            out.append(t.replace("-", " "))
    for t in topics or []:
        t = t.replace("-", " ")
        if len(t) < 25 and t not in out and len(out) < 4:
            out.append(t)
    return out


def _gender(tags):
    tags = set(tags or [])
    if "masculine" in tags and "feminine" in tags:
        return "mf"
    if "masculine" in tags:
        return "m"
    if "feminine" in tags:
        return "f"
    return None


def _words(items, limit=40):
    out = []
    for it in items or []:
        w = (it.get("word") or "").strip()
        if w and len(w) < 50 and w not in out and WORD_OK.match(w):
            out.append(w)
        if len(out) >= limit:
            break
    return out


def _clean_gloss(g):
    g = re.sub(r"\s+", " ", g or "").strip()
    g = re.sub(r"[;,]?\s*See Category:[^.;]*[.;]?", "", g)
    g = re.sub(r"\s+([,.;:)])", r"\1", g).replace("( ", "(")
    return g.strip(" ;")


def _ipa(sounds):
    for s in sounds or []:
        ipa = (s.get("ipa") or "").strip()
        if ipa and len(ipa) < 60:
            if not ipa.startswith(("/", "[")):
                ipa = f"/{ipa}/"
            return ipa.replace(" /", "/")
    return None


def _formof_targets(sense):
    out = []
    for key in ("form_of", "alt_of"):
        for t in sense.get(key) or []:
            w = (t.get("word") or "").strip()
            if w:
                out.append((key, w))
    return out


def load_wiktextract(path, edition):
    """edition: "en" (kaikki English-Wiktionary Italian dump) or "it" (Italian Wiktionary extract)."""
    lex = defaultdict(list)
    formsof = defaultdict(set)
    variants = defaultdict(set)
    compounds = defaultdict(set)
    with _open(path) as fh:
        for line in fh:
            if edition == "it" and '"lang_code": "it"' not in line[:400]:
                continue
            d = json.loads(line)
            if d.get("lang_code") != "it":
                continue
            word = (d.get("word") or "").strip()
            P = POS_EN.get(d.get("pos"))
            if not word or not P or len(word) > 60 or not WORD_OK.match(word):
                continue
            senses = []
            all_formof = True
            for s in d.get("senses") or []:
                targets = _formof_targets(s)
                stags = set(s.get("tags") or [])
                if "compound-of" in stags:
                    m = COMPOUND_RE.match(" ".join(s.get("glosses") or []))
                    if m:
                        base = m.group("base") or m.group("base2")
                        form, clitic = m.group("form") or base, m.group("clitic")
                        kind = "infinito" if m.group("inf") else "gerundio" if "gerund" in (m.group("kind") or "") \
                            else "imperativo" if "imperative" in (m.group("kind") or "") else form
                        compounds[base].add((word, f"{kind} con {clitic}"))
                    continue
                if targets or "form-of" in stags or "alt-of" in stags:
                    for key, t in targets:
                        if key == "alt_of" or "alternative" in " ".join(s.get("glosses") or []).lower():
                            lab = next((x for x in ("archaic", "obsolete", "dated", "literary", "poetic",
                                                    "regional", "dialectal", "rare") if x in stags), "")
                            variants[t].add((word, lab))
                        else:
                            formsof[t].add(word.lower())
                    continue
                gl = s.get("glosses") or []
                if not gl:
                    continue
                g = _clean_gloss(gl[-1])
                if not g or (edition == "it" and NO_DEF.search(g)):
                    continue
                all_formof = False
                ex = []
                for e in s.get("examples") or []:
                    t = _clean_gloss(e.get("text"))
                    tr = _clean_gloss(e.get("translation") or e.get("english"))
                    if t and len(t) < 200 and e.get("type", "example") != "quotation":
                        ex.append([t, tr] if tr else [t])
                    if len(ex) >= 2:
                        break
                senses.append(dict(g=g, labels=_labels(s.get("tags"), s.get("raw_tags"), s.get("topics")), ex=ex,
                                   syn=_words(s.get("synonyms")), ant=_words(s.get("antonyms"))))
            if all_formof or not senses:
                continue
            tags = list(d.get("tags") or [])
            for s in d.get("senses") or []:
                tags += s.get("tags") or []
            aux = set()
            for c in [x.get("name", "") if isinstance(x, dict) else x for x in
                      (d.get("categories") or []) + [c for s in d.get("senses") or [] for c in (s.get("categories") or [])]]:
                if "taking essere" in c:
                    aux.add("essere")
                elif "taking avere" in c:
                    aux.add("avere")
            forms = []
            for f in d.get("forms") or []:
                fw = (f.get("form") or "").strip()
                ft = f.get("tags") or []
                if fw and "canonical" not in ft and "table-tags" not in ft and "auxiliary" not in ft \
                        and fw not in ("no-table-tags",) and len(fw) < 60 and WORD_OK.match(fw):
                    forms.append((fw, ft))
                    formsof[word].add(fw.lower())
            en = []
            if edition == "it":
                for t in d.get("translations") or []:
                    if t.get("lang_code") == "en" and t.get("word") and t["word"] not in en and len(en) < 6:
                        en.append(t["word"])
            etym = d.get("etymology_text") or " ".join(d.get("etymology_texts") or [])
            lex[word].append(dict(
                pos=P, senses=senses, ipa=_ipa(d.get("sounds")), etym=_clean_gloss(etym) or None,
                syn=_words(d.get("synonyms")), ant=_words(d.get("antonyms")),
                derived=_words(d.get("derived"), 80), forms=forms, gender=_gender(tags), aux=sorted(aux), en=en,
                raw_pos=d.get("pos"),
            ))
    return dict(lex), {k: v for k, v in formsof.items()}, {k: v for k, v in variants.items()}, \
        {k: v for k, v in compounds.items()}


# ---------------------------------------------------------------------------------------------
# Tatoeba
# ---------------------------------------------------------------------------------------------

def load_tatoeba(ita_path, links_path, eng_path):
    """Italian sentences that have an English translation: list of (ita_id, italian, english)."""
    ita = {}
    with _open(ita_path) as fh:
        for line in fh:
            p = line.rstrip("\n").split("\t")
            if len(p) >= 3 and p[1] == "ita":
                ita[p[0]] = p[2]
    links = {}
    with _open(links_path) as fh:
        for line in fh:
            p = line.rstrip("\n").split("\t")
            if len(p) >= 2 and p[0] in ita and p[0] not in links:
                links[p[0]] = p[1]
    want = set(links.values())
    eng = {}
    with _open(eng_path) as fh:
        for line in fh:
            p = line.rstrip("\n").split("\t")
            if len(p) >= 3 and p[0] in want:
                eng[p[0]] = p[2]
    out = []
    for i, e in links.items():
        if e in eng:
            out.append((int(i), ita[i].strip(), eng[e].strip()))
    out.sort()
    return out
