#!/usr/bin/env python3
"""Apply corrections to the committed dictionary.db.gz without a full rebuild.

After a change to the irregular-verb table (italian_morph.py), data/aux_essere.tsv or
data/noun_gender.tsv, data/noun_plural.tsv, data/plural_only.tsv, data/adj_invariable.tsv or
data/extra_forms.tsv, this rewrites the charts, notes and lookup forms of the words concerned, in
place. Everything else, ids included, stays as it was, so nothing needs downloading and the change
can be read word by word.

A verb is recomputed when its auxiliary is listed in aux_essere.tsv or its irregular base is in
italian_morph.IRR; a noun when noun_gender.tsv gives it another gender than the stored one, or when plural_only.tsv
or noun_plural.tsv lists it. Example sentences are checked against family_friendly.py.

    python3 tools/dictionary/refresh.py --version 4 [--dry-run]
"""
import argparse
import gzip
import json
import os
import re
import shutil
import sqlite3
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import italian_morph as M  # noqa: E402
from family_friendly import good_example  # noqa: E402
import build as B  # noqa: E402

ASSET = os.path.join(HERE, "..", "..", "app", "src", "main", "assets", "dictionary", "dictionary.db.gz")
CODES = {"E": ("essere", None), "EA": ("essere", "avere"), "AE": ("avere", "essere"), "A": ("avere", None)}
SIMPLE = {"Indicativo presente": "pres", "Indicativo imperfetto": "impf", "Indicativo passato remoto": "pr",
          "Indicativo futuro semplice": "fut", "Condizionale presente": "cond", "Congiuntivo presente": "cong",
          "Congiuntivo imperfetto": "cimpf"}


def stored_aux(tables):
    """The auxiliary code a stored chart was made with."""
    main = tables["Indicativo passato prossimo"][0][1]
    alt = any(t.startswith("Indicativo passato prossimo (con ") for t in tables)
    essere = re.search(r"\bsono\b", main) is not None
    return ("EA" if alt else "E") if essere else ("AE" if alt else "A")


def conjugation(base, stored, bare):
    """The conjugation to use: an exact or prefixed irregular if there is one, else the candidate closest to the stored chart."""
    best, score = None, -1.0
    for i, cand in enumerate(M.candidates_for(base)):
        try:
            c = M.conjugate(base, **cand)
        except ValueError:
            continue
        if cand.get("base") == base:
            return c, cand
        hits = sum(c[k] == stored.get(t) for t, k in SIMPLE.items()) if bare else 0
        # The participle is where the old table went wrong (*esistuto), so a known irregular wins a tie.
        s = hits + (0.5 if cand.get("base") in FIXED and cand["prefix"] in M.PREFIXES + ["sus"] else 0) - i * 1e-3
        if s > score:
            best, score = (c, cand), s
    return best


# Prefix-only bases whose stored charts may still carry a regular (wrong) participle or remoto.
FIXED = {"sistere", "manere", "cuotere", "trudere", "tergere", "flettere"}


def write_forms(db, lid, tagmap, old_tables, keep_orphans=False):
    """Replace the lookup forms the old chart produced. Forms from elsewhere (spelling variants, clitic compounds) are kept,
    and with keep_orphans so is a form that would lead nowhere: people do write i posaceneri, and tapping it should find the word."""
    old = dict(db.execute("SELECT form, tags FROM form WHERE lemma_id = ?", (lid,)))
    shown = {w for rows in old_tables.values() for r in rows for cell in r[1:] for w in re.split(r"[ ,/]+|(?<=l')", cell) if w}
    tags = {w: B.compact_tags(ts) for w, ts in tagmap.items()}
    gone = [f for f in old if f not in tags and f in shown]
    if keep_orphans:
        gone = [f for f in gone if db.execute("SELECT 1 FROM form WHERE form_norm = ? AND lemma_id != ? LIMIT 1", (M.norm(f), lid)).fetchone()]
    db.executemany("DELETE FROM form WHERE lemma_id = ? AND form = ?", [(lid, f) for f in gone])
    db.executemany("UPDATE form SET tags = ? WHERE lemma_id = ? AND form = ?",
                   [(t, lid, w) for w, t in tags.items() if w in old and w in shown and old[w] != t])
    db.executemany("INSERT INTO form VALUES (?,?,?,?)", [(w, M.norm(w), lid, t) for w, t in tags.items() if w not in old])


def refresh_nouns(db):
    genders = {r[0]: r[1] for r in B.load_tsv("noun_gender.tsv")}
    plural_only = {r[0] for r in B.load_tsv("plural_only.tsv")}
    plurals = {r[0] for r in B.load_tsv("noun_plural.tsv")}
    nouns = db.execute("SELECT id, lemma, gender, notes, forms_json FROM lemma WHERE pos = 'noun'").fetchall()
    B.NOUN_HEADWORDS.update(n[1] for n in nouns)
    changed = []
    for lid, lemma, gender, notes, fj in nouns:
        if lemma in plural_only:
            if "plural only" in (notes or ""):
                continue
        elif lemma not in plurals and genders.get(lemma, gender) == gender:
            continue
        tables = {t["title"]: t["rows"] for t in json.loads(fj).get("tables", [])}
        if set(tables) != {"Forme"}:
            continue
        # The plurals stored came from Wiktionary, so they serve as its list here.
        listed = {r[0] for r in db.execute("SELECT form_norm FROM form WHERE lemma_id = ?", (lid,))}
        new, pairs, fresh, g = B.noun_entry(lemma, listed, dict(genders, **{lemma: genders.get(lemma, gender)}))
        if lemma not in plurals and any(t.startswith("plurale") and M.norm(w) not in listed for w, t in pairs):
            # A guessed plural for the new gender (*i portalampadi): such compounds do not change.
            new, pairs, fresh, g = B.noun_entry(lemma, {M.norm(lemma)}, genders)
        if new[0]["rows"] != tables["Forme"] or g != gender:
            changed.append(store_word(db, lid, lemma, g, notes, json.loads(fj)["tables"], new, pairs, fresh))
    return changed


def store_word(db, lid, lemma, gender, notes, tables, new, pairs, fresh):
    kept = [n for n in (notes or "").split("; ") if n and n != "invariable" and not n.startswith("plural:") and n not in fresh]
    db.execute("UPDATE lemma SET gender = ?, forms_json = ?, notes = ? WHERE id = ?",
               (gender, json.dumps(dict(tables=new), ensure_ascii=False, separators=(",", ":")), "; ".join(fresh + kept) or None, lid))
    tagmap = {}
    for w, t in pairs + [(lemma, "lemma")]:
        tagmap.setdefault(w, []).append(t)
    write_forms(db, lid, tagmap, {t["title"]: t["rows"] for t in tables}, keep_orphans=True)
    return f"{lemma} | {'; '.join(' - '.join(r[1:]) for r in tables[0]['rows'])} > {'; '.join(' - '.join(r[1:]) for r in new[0]['rows'])}"


def refresh_adjectives(db):
    """-tore adjectives (conservatore, conservatrice), belga, and the ones listed as invariable."""
    invariable = {r[0] for r in B.load_tsv("adj_invariable.tsv")}
    changed = []
    for lid, lemma, gender, notes, fj in db.execute(
            "SELECT id, lemma, gender, notes, forms_json FROM lemma WHERE pos = 'adj'").fetchall():
        tables = json.loads(fj).get("tables", [])
        if not tables or not (lemma in invariable or lemma.endswith("tore") or lemma == "belga"):
            continue
        listed = {r[0] for r in db.execute("SELECT form_norm FROM form WHERE lemma_id = ?", (lid,))}
        new, pairs, fresh = B.adj_entry(lemma, listed)
        if new[0]["rows"] != tables[0]["rows"]:
            changed.append(store_word(db, lid, lemma, gender, notes, tables, new, pairs, fresh))
    return changed


def add_extra_forms(db):
    """The second forms in extra_forms.tsv (ricevette, popolari, casetta), for words that do not list them yet."""
    added = 0
    for form, lemma, tags in B.load_tsv("extra_forms.tsv"):
        row = db.execute("SELECT id FROM lemma WHERE lemma = ?", (lemma,)).fetchone()
        if row and not db.execute("SELECT 1 FROM form WHERE lemma_id = ? AND form = ?", (row[0], form)).fetchone():
            db.execute("INSERT INTO form VALUES (?,?,?,?)", (form, M.norm(form), row[0], tags))
            added += 1
    return added


def refresh_examples(db):
    """Drop example sentences that are not fit for everyone (family_friendly.py); the words themselves stay."""
    dropped = 0
    for lid, senses, examples, it, en in db.execute(
            "SELECT l.id, d.senses_json, d.examples_json, l.example_it, l.example_en "
            "FROM lemma l LEFT JOIN lemma_detail d ON d.lemma_id = l.id").fetchall():
        kept = [x for x in json.loads(examples or "[]") if good_example(*x[:2])]
        meanings = json.loads(senses or "[]")
        n = len(json.loads(examples or "[]")) - len(kept)
        for m in meanings:
            fine = [x for x in m.get("ex", []) if good_example(*x[:2])]
            n += len(m.get("ex", [])) - len(fine)
            if fine:
                m["ex"] = fine
            else:
                m.pop("ex", None)
        lead_out = it is not None and not good_example(it, en)
        if not n and not lead_out:
            continue
        dropped += n
        dump = lambda v: json.dumps(v, ensure_ascii=False, separators=(",", ":")) if v else None  # noqa: E731
        db.execute("UPDATE lemma_detail SET senses_json = ?, examples_json = ? WHERE lemma_id = ?", (dump(meanings), dump(kept), lid))
        if lead_out:
            pair = next((x for x in kept if len(x) == 2), (None, None))
            db.execute("UPDATE lemma SET example_it = ?, example_en = ? WHERE id = ?", (pair[0], pair[1], lid))
    return dropped


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--version", required=True, help="new DB_VERSION; keep it equal to the one in build.py")
    ap.add_argument("--enclitic-top", type=int, default=800)
    ap.add_argument("--dry-run", action="store_true")
    args = ap.parse_args()
    aux_map = {r[0]: r[1] for r in B.load_tsv("aux_essere.tsv")}
    fd, path = tempfile.mkstemp(suffix=".db")
    with gzip.open(ASSET, "rb") as src, os.fdopen(fd, "wb") as dst:
        shutil.copyfileobj(src, dst)
    db = sqlite3.connect(path)
    db.execute("CREATE INDEX by_lemma ON form(lemma_id)")   # for this run only
    verbs = db.execute("SELECT id, lemma, freq_rank, notes, forms_json FROM lemma WHERE pos = 'verb'").fetchall()
    known = {v[1] for v in verbs}
    changed = []
    for lid, lemma, rank, notes, fj in verbs:
        tables = {t["title"]: t["rows"] for t in json.loads(fj).get("tables", [])}
        if "Indicativo passato prossimo" not in tables or " " in lemma:
            continue
        split = None if lemma.endswith(("are", "ere", "ire", "rre")) else M.split_pronominal(lemma, known)
        base, clitic = split or (lemma, None)
        exact = base in M.IRR and not M.IRR[base].get("prefix_only")
        fixed = any(base.endswith(b) for b in FIXED) or base in M.ISC_ONLY
        listed = aux_map.get(lemma) or (aux_map.get(base) if not clitic else None)
        if not (exact or fixed or listed):
            continue
        stored = {t: [r[1] for r in rows] for t, rows in tables.items()}
        found = conjugation(base, stored, clitic is None)
        if not found:
            continue
        c, cand = found
        if clitic and M.CLITIC_SUFFIXES[clitic][5]:
            aux, alt = "essere", None
        else:
            aux, alt = CODES[listed or stored_aux(tables)]
        new, pairs = M.verb_tables(c, aux, alt, clitic)
        # A verb that is a noun too (il piacere) carries the noun's table at the end.
        new += [t for t in json.loads(fj)["tables"] if t["title"] == "Sostantivo"]
        if {t["title"]: t["rows"] for t in new} == tables:
            continue
        kept = [n for n in (notes or "").split("; ") if n and not n.startswith("aux:") and n not in ("irregular", "-isc- verb")]
        head = (["irregular"] if c["irregular"] else []) + (["-isc- verb"] if cand.get("isc") else [])
        head.append("aux: avere (transitive) / essere (intransitive)" if alt == "essere"
                    else "aux: essere; avere when transitive" if alt == "avere" else f"aux: {aux}")
        if not clitic:
            pairs += M.enclitic_pairs(c)
            pairs.append((c["inf"][:-1], "infinito, forma tronca"))
        tagmap = {}
        top = rank is not None and rank <= args.enclitic_top
        for w, t in pairs:
            w = w.strip()
            if not w or (not top and " + " in t and t.startswith(("infinito +", "gerundio +", "imperativo"))):
                continue
            tagmap.setdefault(w, [])
            if t not in tagmap[w]:
                tagmap[w].append(t)
        diffs = [f"{t['title']}: {tables.get(t['title'], [['', '-']])[0][1]} > {t['rows'][0][1]}"
                 for t in new if tables.get(t["title"]) != t["rows"]]
        gone = [t for t in tables if t not in {x["title"] for x in new}]
        changed.append((rank, lemma, diffs, gone))
        db.execute("UPDATE lemma SET forms_json = ?, notes = ? WHERE id = ?",
                   (json.dumps(dict(tables=new), ensure_ascii=False, separators=(",", ":")), "; ".join(head + kept), lid))
        write_forms(db, lid, tagmap, tables)
    for rank, lemma, diffs, gone in sorted(changed, key=lambda x: (x[0] is None, x[0] or 0, x[1])):
        print(rank or "-", lemma, "|", "; ".join(diffs[:3]), f"(+{len(diffs) - 3})" if len(diffs) > 3 else "", "removed: " + ", ".join(gone) if gone else "")
    nouns = refresh_nouns(db)
    adjectives = refresh_adjectives(db)
    added = add_extra_forms(db)
    dropped = refresh_examples(db)
    print("\n".join(nouns + adjectives))
    print(f"{len(changed)} verbs, {len(nouns)} nouns and {len(adjectives)} adjectives changed, {added} forms added, {dropped} example sentences left out", file=sys.stderr)
    db.execute("UPDATE meta SET value = ? WHERE key = 'version'", (args.version,))
    db.execute("UPDATE meta SET value = (SELECT COUNT(*) FROM form) WHERE key = 'form_count'")
    db.execute("DROP INDEX by_lemma")
    db.commit()
    db.execute("VACUUM")
    db.close()
    if not args.dry_run:
        with open(path, "rb") as src, open(ASSET, "wb") as raw:
            with gzip.GzipFile(filename="", mode="wb", fileobj=raw, compresslevel=9, mtime=0) as dst:
                shutil.copyfileobj(src, dst)
        with open(os.path.join(os.path.dirname(ASSET), "dictionary.version"), "w", encoding="utf-8") as fh:
            fh.write(args.version + "\n")
    os.remove(path)


if __name__ == "__main__":
    main()
