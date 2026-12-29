#!/usr/bin/env python3
"""Checks that the recorded voices stress words on the right syllable: "sàbato", never "sabàto".

Most Italian words are stressed on the second-last syllable, and a synthetic voice sometimes gives that
melody to a word stressed earlier. Spelling does not show it and a speech recogniser does not notice, so
the sound itself is measured: the Montreal Forced Aligner finds each vowel in the recording, and its
length, loudness and pitch are compared with those of its neighbours. `weights` in stress.json say how
much each of these counts; they were learned from the app's own recordings.

stress.json also lists every word of the course stressed before the second-last syllable, spelled with
its accent. The stress comes from Wiktionary (kaikki.org), plus a few words checked by hand.

  python3 tools/audio/stress.py words kaikki-Italian.jsonl.gz      # new words in the course: list them again
  python3 tools/audio/stress.py check pack.zip [--retake]          # which recordings are wrong; --retake lists them for the next run

`check` needs numpy, ffmpeg and the aligner (setup_aligner.sh puts it in $MFA_HOME). render_pack.py uses this module
to hear its own work and to record a line again when it went wrong.
"""
import argparse
import collections
import functools
import gzip
import json
import os
import re
import subprocess
import sys
import tempfile
import wave
import unicodedata
import zipfile
import zlib
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

HERE = Path(__file__).resolve().parent
DATA = HERE / "stress.json"
RETAKE = HERE / "retake.json"
RATE = 16_000
WORD = re.compile(r"[a-zàèéìíòóùúçêïüö']+")
VOWELS = "aeiou"
SOUNDS = "aeiouɛɔ"
# Below this a word counts as wrong: a neighbour sounds more stressed than the right vowel.
WRONG = 0.0
# Above this it is certainly right; in between, another take is worth the time.
SURE = 1.0


def mfa_home() -> Path:
    return Path(os.environ.get("MFA_HOME", "build/mfa"))


def available() -> bool:
    return (mfa_home() / "env/bin/mfa").exists()


# ---------------------------------------------------------------- spelling


def plain(word: str) -> str:
    return "".join(c for c in unicodedata.normalize("NFD", word.lower()) if not unicodedata.combining(c))


def nuclei(word: str):
    """The letters of [word], written without accents, that carry a syllable."""
    out = []
    for i, c in enumerate(word):
        if c not in VOWELS:
            continue
        after = word[i + 1] if i + 1 < len(word) else ""
        before = word[i - 1] if i else ""
        if c in "iu" and after and after in ("aeou" if c == "i" else "aeio"):
            continue
        if c in "iu" and before and before in "aeo":
            continue
        out.append(i)
    return out


@functools.lru_cache(None)
def data():
    return json.loads(DATA.read_text(encoding="utf-8"))


def stressed(word: str):
    """The place of the stressed vowel in a listed word; None for every other word."""
    spelled = data()["words"].get(word.lower())
    if not spelled:
        return None
    return next(i for i, c in enumerate(spelled) if plain(c) != c)


def bare(word: str) -> str:
    """"ultimo" of "l'ultimo"."""
    return word.strip("'").rsplit("'", 1)[-1]


def early_words(text: str):
    """The words of [text] stressed before the second-last syllable."""
    return [bare(w) for w in WORD.findall(text.lower().replace("’", "'")) if bare(w) in data()["words"]]


def with_accents(text: str) -> str:
    """[text] with the accent written on the words that go wrong: "sabato" becomes "sàbato".

    Not on a word that begins with it as "ùndici" or "ìsola" do: the voice then says another vowel, "indici" for
    undici in one recording of ten (heard by a speech recogniser, Dec 27).
    """
    def spell(m):
        word = m.group(0)
        spelled = data()["words"].get(word.lower())
        if not spelled or spelled[0] in "ùì":
            return word
        return "".join(s.upper() if w.isupper() else s for w, s in zip(word, spelled))

    return re.sub(r"[A-Za-zÀ-ÿ]+", spell, text)


# ---------------------------------------------------------------- sound


def to_sounds(word: str):
    """The sounds of a word the aligner's dictionary lacks, in that dictionary's own notation."""
    accents = {"à": "a", "á": "a", "è": "ɛ", "é": "e", "ì": "i", "í": "i", "ò": "ɔ", "ó": "o", "ù": "u", "ú": "u"}
    s = "".join(accents.get(c, c) for c in word.lower().replace("'", ""))
    out, i = [], 0
    while i < len(s):
        c = s[i]
        if c in SOUNDS:
            out.append(c)
            i += 1
            continue
        double = s[i + 1 : i + 2] == c and c != "h"
        j = i + 1 if double else i
        rest, long = s[j:], "ː" if double else ""
        soft = rest[1:2] and rest[1:2] in "ieɛ"
        if rest.startswith("sch"):
            out += ["s", "k"]
            i = j + 3
        elif rest.startswith("sc") and rest[2:3] and rest[2] in "ieɛ":
            out += ["s", "t͡ʃ"]
            i = j + 2 + (rest[2] == "i" and rest[3:4] in tuple("aouɔ"))
        elif rest.startswith("gli"):
            out.append("ʎ")
            i = j + 2 + (rest[3:4] in tuple(SOUNDS))
        elif rest.startswith("gn"):
            out.append("ɲ")
            i = j + 2
        elif rest[0] in "cg":
            if soft:
                out.append({"c": "t͡ʃ", "g": "d͡ʒ"}[rest[0]] + long)
                i = j + 1 + (rest[1] == "i" and rest[2:3] in tuple(SOUNDS))
            else:
                out.append({"c": "k", "g": "ɡ"}[rest[0]] + long)
                i = j + (2 if rest[1:2] == "h" else 1)
        elif rest[0] == "h":
            i = j + 1
        else:
            out += {"q": ["k" + long], "z": ["t͡s" if double else "s"], "x": ["k", "s"], "j": ["i"], "y": ["i"], "w": ["v"]}.get(rest[0], [rest[0] + long])
            i = j + 1
    return out


def spoken_words(text: str, known):
    return [w.strip("'") if w.strip("'") in known else w for w in WORD.findall(text.lower().replace("’", "'"))]


def align(folder: Path, texts):
    """Finds every sound of the recordings folder/<key>.wav; returns key -> list of (word, its sounds with times)."""
    home = mfa_home()
    known = collections.defaultdict(list)
    lines = (home / "italian.dict").read_text(encoding="utf-8").rstrip("\n").split("\n")
    for line in lines:
        cells = line.split("\t")
        known[cells[0].lower()].append(cells[-1].split())
    notation = {s for ways in known.values() for way in ways for s in way}
    for word in sorted({w for t in texts.values() for w in spoken_words(t, known)} - set(known)):
        sounds = to_sounds(word)
        if sounds and all(s in notation for s in sounds):
            known[word].append(sounds)
            lines.append(word + "\t" + " ".join(sounds))
    words = {k: spoken_words(t, known) for k, t in texts.items()}
    with tempfile.TemporaryDirectory() as tmp:
        dictionary = Path(tmp) / "words.dict"
        dictionary.write_text("\n".join(lines) + "\n", encoding="utf-8")
        for k, t in texts.items():
            (folder / f"{k}.lab").write_text(re.sub(r"\s+", " ", t), encoding="utf-8")
        env = {**os.environ, "PATH": f"{(home / 'env/bin').resolve()}:{os.environ['PATH']}", "MFA_ROOT_DIR": f"{tmp}/mfa"}
        subprocess.run(
            ["mfa", "align", str(folder), str(dictionary), str(home / "italian.zip"), f"{tmp}/out", "--clean", "--quiet",
             "-j", str(os.cpu_count() or 1), "--single_speaker", "--output_format", "json"],
            env=env, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
        )
        found = {}
        for k in texts:
            f = Path(tmp) / "out" / f"{k}.json"
            if f.exists():
                # Only the sounds are used: the aligner's list of words can belong to another recording.
                found[k] = by_word(words[k], json.loads(f.read_text())["tiers"]["phones"]["entries"], known)
        return found


def by_word(words, sounds, known):
    names = [s[2] for s in sounds]
    ends = {0: []}  # sounds used so far -> where each word began and how many sounds it has
    for word in words:
        after = {}
        for at, path in ends.items():
            if names[at : at + 1] == ["spn"]:
                after.setdefault(at + 1, path + [(at, 0)])
            for way in known.get(word, []):
                if names[at : at + len(way)] == way:
                    after.setdefault(at + len(way), path + [(at, len(way))])
        ends = after
    path = ends.get(len(names))
    return [(w, sounds[at : at + n]) for w, (at, n) in zip(words, path)] if path else []


def loudness_and_pitch(x):
    """Every hundredth of a second: how loud (dB) and how high (semitones; nan where there is no voice)."""
    import numpy as np

    hop, short, long = RATE // 100, 400, 800
    if len(x) < short + hop:
        return None
    frames = np.lib.stride_tricks.sliding_window_view(x, short)[::hop]
    loud = 10 * np.log10(((frames * np.hanning(short)) ** 2).mean(1) + 1e-9)
    wide = np.lib.stride_tricks.sliding_window_view(np.concatenate([x, np.zeros(long)]), long)[::hop][: len(frames)]
    spectrum = np.abs(np.fft.rfft(wide * np.hanning(long), 2048)) ** 2
    echo = np.fft.irfft(spectrum)[:, :300]
    echo = echo / (echo[:, :1] + 1e-9)
    low, high = RATE // 400, RATE // 65
    lag = echo[:, low:high].argmax(1) + low
    voiced = echo[np.arange(len(lag)), lag] > 0.4
    return loud, 12 * np.log2(np.where(voiced, RATE / lag, np.nan))


def vowels_of(word, sounds, loud, pitch):
    """What is measured of each vowel of [word], without those of an "l'" before it; None when sounds and spelling do not line up."""
    import numpy as np

    at = [i for i, s in enumerate(sounds) if s[2][0] in SOUNDS]
    own = len(nuclei(plain(bare(word))))
    if len(at) != own + len(nuclei(plain(word)[: -len(bare(word))].replace("'", ""))):
        return None
    out = []
    for i in at[len(at) - own :]:
        start, end, name = sounds[i]
        a, b = int(start * 100), max(int(start * 100) + 1, int(end * 100))
        tones = pitch[a:b][~np.isnan(pitch[a:b])]
        after = [s[2] for s in sounds[i + 1 : i + 3]]
        closed = bool(after) and after[0][0] not in SOUNDS and (len(after) < 2 or after[1][0] not in SOUNDS or "ː" in after[0])
        out.append(dict(
            time=end - start, loud=float(loud[a:b].max()) if len(loud[a:b]) else -60.0, tone=float(tones.max()) if len(tones) else np.nan,
            name=name[0], closed=closed, before=sounds[i - 1][1] - sounds[i - 1][0] if i else 0.0,
            after=sounds[i + 1][1] - sounds[i + 1][0] if i + 1 < len(sounds) else 0.0,
        ))
    return out


def compare(v, i, j, pause):
    """How vowel i stands out against its neighbour j."""
    import numpy as np

    a, b, n = v[i], v[j], len(v) - 1
    log = lambda x, y, e: float(np.log((x + e) / (y + e)))
    time, loud = log(a["time"], b["time"], 0.01), (a["loud"] - b["loud"]) / 5
    tone = a["tone"] - b["tone"]
    tone = 0.0 if np.isnan(tone) else float(np.clip(tone, -8, 8)) / 4
    later = float(j > i)
    return np.array([
        time, loud, tone, float(j == n and pause), float(j == n), float(i == n and pause), float(i == n),
        float(a["name"] in "iu") - float(b["name"] in "iu"), float(a["name"] == "a") - float(b["name"] == "a"),
        float(a["closed"]) - float(b["closed"]), later, later * time, later * loud, later * tone,
        log(a["after"], b["after"], 0.02), log(a["before"], b["before"], 0.02), 1.0,
    ])


def score(v, i, pause) -> float:
    """Above 0 when vowel i sounds more stressed than both its neighbours."""
    import numpy as np

    weights = np.array(data()["weights"])
    return min(float((compare(v, i, j, pause) - compare(v, j, i, pause)) @ weights) / 2 for j in (i - 1, i + 1) if 0 <= j < len(v))


def without_lead(file: Path):
    """Cuts the silence (or faint noise) before the voice begins. With it, the aligner gives the first vowel of "Ottimo!" to the
    silence and 30 ms of its own, and a word that is stressed well sounds wrong."""
    import numpy as np

    raw = file.read_bytes()
    at = raw.index(b"data") + 8
    x = np.frombuffer(raw[at:], dtype="<i2")
    hop = RATE // 100
    if len(x) < 20 * hop:
        return
    power = (x[: len(x) // hop * hop].reshape(-1, hop).astype(np.float64) ** 2).mean(1)
    start = max(0, int(np.argmax(power > power.max() * 1e-3)) - 6) * hop
    if start:
        with wave.open(str(file), "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(x[start:].tobytes())


def listen(recordings, texts):
    """[recordings]: key -> bytes of a sound file. Returns key -> {word: score} for the listed words that could be measured."""
    import numpy as np

    keys = [k for k in recordings if early_words(texts[k])]
    if not keys:
        return {}
    result = {}
    with tempfile.TemporaryDirectory() as tmp:
        folder = Path(tmp)

        def decode(k):
            source = folder / f"{k}.in"
            source.write_bytes(recordings[k])
            subprocess.run(["ffmpeg", "-nostdin", "-v", "error", "-y", "-i", str(source), "-ar", str(RATE), "-ac", "1", str(folder / f"{k}.wav")], check=True)
            source.unlink()
            without_lead(folder / f"{k}.wav")

        with ThreadPoolExecutor(os.cpu_count() or 1) as pool:
            list(pool.map(decode, keys))
        for k, words in align(folder, {k: texts[k] for k in keys}).items():
            raw = (folder / f"{k}.wav").read_bytes()
            measured = loudness_and_pitch(np.frombuffer(raw[raw.index(b"data") + 8 :], dtype="<i2").astype(np.float32) / 32768)
            if measured is None:
                continue
            for n, (whole, sounds) in enumerate(words):
                word = bare(whole)
                v = vowels_of(whole, sounds, *measured) if word in data()["words"] and sounds else None
                if v is None:
                    continue
                place = nuclei(plain(word)).index(stressed(word))
                follows = next((w[1][0][0] for w in words[n + 1 : n + 2] if w[1]), None)
                pause = n == len(words) - 1 or (follows is not None and follows - sounds[-1][1] > 0.08)
                scores = result.setdefault(k, {})
                scores[word] = min(scores.get(word, 99.0), round(score(v, place, pause), 2))
    return result


def worst(scores) -> float:
    return min(scores.values()) if scores else 99.0


# ---------------------------------------------------------------- the list of words


HAND = "subito:1 leggere:1 correre:1 compiti:1 fermano:1 capita:1 indica:0 pagano:1 cambiano:1 reddito:1 piovere:2 internet:0 comodo:1 vincere:1 figurati:3 desidero:3 desidera:3".split()
# Two words in one spelling, or stressed later than Wiktionary's other entry of the same spelling.
LEAVE_OUT = set("""presentati ancora idea famiglia capitano continuano continua continuo condomini divertiti tornati limitati pero farmacia trattoria
    capito tenere fatica seguito panino mattino aprile auguri barista usati usato usata scontrino vestiti partiti indicati comprati avevate
    periodo periodi qualsiasi olimpiade olimpiadi piantine macchinine amina
    management intelligence pennellino""".split())


def stress_in_wiktionary(dump: Path):
    """word -> the letters that may carry its stress, and word -> è or é, ò or ó where the accent is written or the sound given."""
    places, vowels = collections.defaultdict(set), {}

    def spelled(text):
        for word in re.findall(r"[a-zà-ÿ]+", text.lower()):
            marks = [i for i, c in enumerate(word) if plain(c) != c]
            flat = plain(word)
            # A written final accent ("telefonò") belongs to another word.
            if len(marks) == 1 and len(flat) == len(word) and marks[0] < max(i for i, c in enumerate(flat) if c in VOWELS):
                places[flat].add(marks[0])
                if word[marks[0]] in "èéòó":
                    vowels[flat] = word[marks[0]]

    with gzip.open(dump, "rt", encoding="utf-8") as lines:
        for line in lines:
            entry = json.loads(line)
            word = entry["word"].lower()
            if " " in word:
                continue
            for form in entry.get("forms", []):
                spelled(form.get("form", ""))
            for head in entry.get("head_templates", []):
                spelled(head.get("expansion", "").split("(")[0])
            for sound in entry.get("sounds", []):
                ipa = re.sub(".\u032f", "", (sound.get("ipa") or "").replace("ˌ", ""))
                if ipa.startswith("/") and ipa.count("ˈ") == 1 and " " not in ipa and plain(word) == word:
                    left = sum(c in SOUNDS for c in ipa.split("ˈ")[1])
                    # "Perìodo" has a vowel more than its spelling shows here, so counting from the end would miss.
                    if 1 <= left <= len(nuclei(word)) and sum(c in SOUNDS for c in ipa) <= len(nuclei(word)):
                        places[word].add(nuclei(word)[-left])
                        heard = next(c for c in ipa.split("ˈ")[1] if c in SOUNDS)
                        if heard in "ɛeɔo":
                            vowels.setdefault(word, {"ɛ": "è", "e": "é", "ɔ": "ò", "o": "ó"}[heard])
    return places, vowels


def place_of(word, places):
    hand = dict(h.split(":") for h in HAND)
    if word in hand:
        return int(hand[word])
    if word in LEAVE_OUT or plain(word) != word:
        return None
    if re.search("[aiu]t[ia]$", word) and any(i == nuclei(word)[-2] for i in places.get(word[:-1] + "o", ())):
        return None  # "invitati": guests, or "invite yourself"
    with_pronoun = re.fullmatch(r"(.*[aei]r)(mi|ti|ci|vi|si|lo|la|li|le|ne|gli)", word)
    if with_pronoun and places.get(with_pronoun[1] + "e"):
        found = places[with_pronoun[1] + "e"]
    else:
        found = places.get(word) or set()
        # A plural or a feminine is stressed like the word itself.
        for end, others in {"i": "oe", "e": "ao", "a": "oe", "o": "a"}.items():
            if found or not word.endswith(end):
                continue
            for stem in dict.fromkeys([word[:-1], word[:-2] if re.search("[cg]h[ie]$", word) else word[:-1]]):
                for other in others:
                    same = places.get(stem + other) or set()
                    if len(same) == 1 and min(same) < len(stem):
                        found = found or same
    return next(iter(found)) if len(found) == 1 else None


def cmd_words(args):
    from render_pack import collect_all

    places, vowels = stress_in_wiktionary(Path(args.dump))
    words = {}
    for text in {t for t, _ in collect_all(None).items.values()}:
        for w in WORD.findall(text.lower().replace("’", "'")):
            word = bare(w)
            syllables = nuclei(plain(word))
            if word in words or len(syllables) < 3:
                continue
            i = place_of(word, places)
            if i is None or i not in syllables or len(syllables) - syllables.index(i) < 3:
                continue
            letter = {"a": "à", "i": "ì", "u": "ù"}.get(word[i])
            if letter is None:
                closed = re.search("(ebbero|essimo|evano|evole|ettere|essero)$", word)
                kin = [word, re.sub("(mi|ti|ci|vi|si|lo|la|li|le|ne|gli)$", "e", word), re.sub("h?.$", "a", word), re.sub("h?.$", "o", word)]
                known = next((vowels[k] for k in kin if k in vowels and (len(k) >= len(word) - 2)), "é" if closed else "")
                letter = known if known and plain(known) == word[i] else {"e": "è", "o": "ò"}[word[i]]
            words[word] = word[:i] + letter + word[i + 1 :]
    old = json.loads(DATA.read_text(encoding="utf-8")) if DATA.exists() else {}
    save(DATA, {"weights": old.get("weights", []), "words": dict(sorted(words.items()))})
    print(f"{len(words)} words stressed before the second-last syllable")


def save(path: Path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, indent=0) + "\n", encoding="utf-8")


def cmd_check(args):
    from render_pack import collect_all

    items = collect_all(None).items
    wrong, heard, files = {}, 0, {}
    for pack in args.packs:
        with zipfile.ZipFile(pack) as z:
            names = [n[:-4] for n in z.namelist() if n.endswith(".m4a") and n[:-4] in items]
            recordings = {k: z.read(f"{k}.m4a") for k in names if early_words(items[k][0])}
        scores = listen(recordings, {k: items[k][0] for k in recordings})
        heard += len(scores)
        files.update({k: zlib.crc32(recordings[k]) for k in scores})
        wrong.update({k: s for k, s in scores.items() if worst(s) < WRONG})
    by_voice = collections.Counter(items[k][1] for k in wrong)
    by_word = collections.Counter(w for s in wrong.values() for w, x in s.items() if x < WRONG)
    print(f"{heard} recordings measured, {len(wrong)} with a word stressed wrongly: {dict(by_voice)}")
    print(", ".join(f"{w} {n}" for w, n in by_word.most_common(40)))
    if args.retake:
        save(RETAKE, {k: files[k] for k in sorted(wrong)})


def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest="cmd", required=True)
    p = sub.add_parser("words")
    p.add_argument("dump", help="the Italian entries from kaikki.org, gzipped")
    p.set_defaults(run=cmd_words)
    p = sub.add_parser("check")
    p.add_argument("packs", nargs="+")
    p.add_argument("--retake", action="store_true", help="write the wrong ones to retake.json, for the next recording run")
    p.set_defaults(run=cmd_check)
    args = ap.parse_args()
    args.run(args)


if __name__ == "__main__":
    main()
