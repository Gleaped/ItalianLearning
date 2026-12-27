#!/usr/bin/env python3
"""Write the dictionary rows that WritingCorpusTest needs: every word of the course's longer Italian texts
and of the test's own sentences. Run it again after a change to either or to the dictionary.

    python3 tools/dictionary/test_fixture.py
"""
import glob
import gzip
import json
import os
import re
import shutil
import sqlite3
import tempfile
import unicodedata

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "app", "src")
OUT = os.path.join(ROOT, "test", "resources", "writing")
KEYS = {"modelAnswer", "passage", "audioText", "material", "example", "imageText", "say", "again", "it", "story", "model", "after"}  # the same as in WritingCorpusTest


def texts(node, key="", in_life=False):
    if isinstance(node, dict):
        for k, v in node.items():
            yield from texts(v, k, in_life)
    elif isinstance(node, list):
        for v in node:
            yield from texts(v, key, in_life)
    elif isinstance(node, str) and (key in KEYS or (in_life and key == "text")):
        yield node


def norm(word):
    return "".join(c for c in unicodedata.normalize("NFD", word.lower()) if unicodedata.category(c) != "Mn")


def main():
    words = {"ricevette", "popolari", "salutarti", "accorga", "accorgerci", "trasferirmi", "penti", "pentirsi", "inginocchio", "inginocchiarsi", "sbatte", "sbattere"}
    sources = [t for f in glob.glob(os.path.join(ROOT, "main", "assets", "**", "*.json"), recursive=True) for t in texts(json.load(open(f, encoding="utf-8")), in_life=os.path.basename(os.path.dirname(f)) == "life")]
    sources += open(os.path.join(OUT, "slips.txt"), encoding="utf-8").read().split("\n")[1:]
    sources += open(os.path.join(OUT, "right.txt"), encoding="utf-8").read().split("\n")[1:]
    for text in sources:
        words.update(norm(w) for w in re.findall(r"[^\W\d_]+", text))
    # What the look-up tries for a word it does not have (Enclitics.kt, DictionaryLookup.forms).
    tries = set(words)
    for w in words:
        tries.update(f"{p} {w}" for p in ("mi", "ti", "si", "ci", "vi"))
        for p in ("mi", "ti", "ci", "vi", "si", "lo", "la", "li", "le", "ne", "gli", "elo", "ela", "eli", "ele", "ene"):
            if w.endswith(p):
                stem = w[: -len(p)]
                for s in {stem, stem.removesuffix("m"), stem.removesuffix("t"), stem.removesuffix("c"), stem.removesuffix("gli")}:
                    tries.update((s, s + "e", s + "re", s + "si"))
    fd, path = tempfile.mkstemp(suffix=".db")
    with gzip.open(os.path.join(ROOT, "main", "assets", "dictionary", "dictionary.db.gz"), "rb") as src, os.fdopen(fd, "wb") as dst:
        shutil.copyfileobj(src, dst)
    db = sqlite3.connect(path)
    lines = []
    for w in sorted(tries):
        for row in db.execute("SELECT f.form_norm, f.form, f.tags, l.id, l.lemma, l.pos, l.gender, l.freq_rank, l.notes FROM form f JOIN lemma l ON l.id = f.lemma_id "
                              "WHERE f.form_norm = ? ORDER BY l.freq_rank IS NULL, l.freq_rank, l.id LIMIT 24", (w,)):
            lines.append("\t".join("" if x is None else str(x) for x in row))
    with open(os.path.join(OUT, "forms.tsv.gz"), "wb") as raw, gzip.GzipFile(filename="", mode="wb", fileobj=raw, compresslevel=9, mtime=0) as out:
        out.write(("\n".join(lines) + "\n").encode())
    print(len(words), "words,", len(lines), "forms")
    db.close()
    os.remove(path)


if __name__ == "__main__":
    main()
