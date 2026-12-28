#!/usr/bin/env python3
"""Renders the natural-voice packs: one small .m4a per spoken line of the course, per voice.

The app looks lines up by a key (SHA-256 of "voice|text", first 16 hex digits, see
domain/speech/AudioKey.kt), so every text collected here must be spoken by the app exactly as
written. A line a pack lacks is read by the phone's own voice, so gaps are harmless.

Engine: Qwen3-TTS (Apache-2.0), which speaks Italian natively. Every voice in voices.json is
first *designed* from a written description (VoiceDesign model, one short reference clip per
voice), then every line is spoken by *cloning* that clip (Base model), so each voice stays the
same person across thousands of lines and the voices really sound like different people.

Steps (the Voice pack workflow runs them; each also works locally, CPU is fine but slow):
  pip install qwen-tts soundfile numpy        (and ffmpeg)
  python3 tools/audio/render_pack.py list
  python3 tools/audio/render_pack.py design  --refs build/refs --preview build/preview
  python3 tools/audio/render_pack.py render  --refs build/refs --previous build/previous --out build/shard-0 --shard 0/20
  python3 tools/audio/render_pack.py publish --refs build/refs --previous build/previous --shards build/shards --out build/packs

Packs: voicepack.zip holds the default woman and man (a, b) and the sound-training talkers (c to f);
every other voice is its own zip (voicepack-<code>.zip), downloaded only when the learner picks it.
Settings lets the learner choose the woman's voice (main lines) and the man's voice (second speaker)
separately. Every zip carries manifest.json with each voice's signature, so a later run re-renders
only voices whose design changed and lines that are new.
"""
import argparse
import hashlib
import io
import itertools
import json
import os
import re
import subprocess
import sys
import time
import zipfile
import zlib
from pathlib import Path

import stress

ROOT = Path(__file__).resolve().parent.parent.parent
ASSETS = ROOT / "app" / "src" / "main" / "assets"
VOICES_FILE = Path(__file__).resolve().parent / "voices.json"
# Bump when the rendering itself changes (chunking, loudness, encoding) to re-render every voice.
RENDER_VERSION = "q1"
DESIGN_MODEL = "Qwen/Qwen3-TTS-12Hz-1.7B-VoiceDesign"
DEFAULT_BASE_MODEL = "Qwen/Qwen3-TTS-12Hz-1.7B-Base"
LANGUAGE = "Italian"
SAMPLE_RATE_OUT = 24000
TALKER_CODES = "abcdef"
# How often a line with a wrongly stressed word is recorded again.
REPAIRS = 4
# With only a few sentences left, as when a run is there to mend them, there is time to go on trying.
FEW, REPAIRS_OF_FEW = 60, 30

# Each run tries its luck anew: a line recorded again because it came out wrong must not come out the same.
RUN = os.environ.get("GITHUB_RUN_NUMBER", "")

CONFIG = json.loads(VOICES_FILE.read_text(encoding="utf-8"))
VOICE_DEFS = CONFIG["voices"]
WOMEN, MEN, TALKERS = CONFIG["women"], CONFIG["men"], CONFIG["talkers"]
REFS_DIR = VOICES_FILE.parent
SAMPLE = CONFIG["sample"]
REFERENCE_TEXT = CONFIG["referenceText"]
# Unit files write {name} for the learner and the app swaps in their name. A line that only greets
# them by name is recorded without it, so it plays for any name (NameInAudio.kt in the app).
NAME_PLACEHOLDER = "{name}"
NAME_AFTER_COMMA = re.compile(r",[ \t]*\{name\}[ \t]*(?=[,.!?])")
NAME_AFTER_GREETING = re.compile(
    r"\b(Ciao|ciao|Buongiorno|buongiorno|Buonasera|buonasera|Grazie|grazie|mille|Scusa|scusa)[ \t]+\{name\}(?=[ \t]*[,.!?])"
)
NAME_SIGN_OFF = re.compile(r"(?:,[ \t]*|[ \t]*\n\s*)\{name\}(?:[ \t]+Smith)?\s*$")


def spoken_without_name(text: str):
    """NameInAudio.spoken: the recorded text of a line written with {name}, or None when the name
    carries the meaning ("Mi chiamo {name}.") and the phone's voice must read it."""
    if NAME_PLACEHOLDER not in text:
        return text
    text = NAME_SIGN_OFF.sub("", text)
    text = NAME_AFTER_COMMA.sub("", text)
    text = NAME_AFTER_GREETING.sub(r"\1", text)
    return None if NAME_PLACEHOLDER in text else text

# Spoken "c'ho" sounds like the word "ciò", but a voice that reads the letters says "co".
SPOKEN_AVERE = re.compile(r"\b([Cc])'h(?=[oa])|\b([Cc])'(?=(?:abbiamo|avete|avev)\w*)")

# Left as they are, a plus comes out as the English "plus" and "XII secolo" as nothing at all.
CENTURIES = {"XI": "undicesimo", "XII": "dodicesimo", "XIII": "tredicesimo", "XIV": "quattordicesimo", "XV": "quindicesimo", "XVI": "sedicesimo", "XVII": "diciassettesimo", "XVIII": "diciottesimo", "XIX": "diciannovesimo", "XX": "ventesimo", "XXI": "ventunesimo"}
SIGNS = [
    (re.compile(r" \+ "), " più "),
    (re.compile(r" × "), " per "),
    (re.compile(r"(?<=\d) = (?=\d)"), " uguale "),
    (re.compile(r"(?<=\d)/60\b"), " su sessanta"),
    (re.compile(r"\b([XVI]{2,5})(?= secolo\b)"), lambda m: CENTURIES.get(m.group(1), m.group(1))),
    # What people type in a chat is said in full: the voice made "Cencime TQ" of "cmq".
    (re.compile(r"\bCmq dom\b"), "Comunque domani"),
    (re.compile(r"\bCmq\b"), "Comunque"),
    (re.compile(r"\bcmq\b"), "comunque"),
    (re.compile(r"\bNn\b"), "Non"),
    (re.compile(r"\bnn\b"), "non"),
    (re.compile(r"\btvb\b"), "ti voglio bene"),
]


UNITS = "zero uno due tre quattro cinque sei sette otto nove dieci undici dodici tredici quattordici quindici sedici diciassette diciotto diciannove".split()
TENS = "venti trenta quaranta cinquanta sessanta settanta ottanta novanta".split()
SHORT_FORMS = [
    (re.compile(r"\bn\. (?=\d)"), "numero "),
    (re.compile(r"\bArt\. (?=\d)"), "Articolo "),
    (re.compile(r"\bSpett\.le\b"), "Spettabile"),
    (re.compile(r"\bS\.V\."), "Signoria Vostra"),
    (re.compile(r"\bS\.r\.l\."), "esse erre elle"),
    (re.compile(r"\bu\.s\.(?=\s+[A-ZÈ]|$)"), "ultimo scorso."),
    (re.compile(r"\bu\.s\."), "ultimo scorso"),
    (re.compile(r"(?<=\d) h\b"), " ore"),
    (re.compile(r"(?<=\d) min\b"), " minuti"),
    (re.compile(r"(?<=\d) GHz\b"), " gigahertz"),
]


def in_words(n: int) -> str:
    """A whole number below a million as it is said: 1965 is millenovecentosessantacinque."""
    if n < 20:
        return UNITS[n]
    if n < 100:
        tens, unit = divmod(n, 10)
        word = TENS[tens - 2][:-1] if unit in (1, 8) else TENS[tens - 2]
        return word + ("tré" if unit == 3 else UNITS[unit] if unit else "")
    if n < 1000:
        hundreds, rest = divmod(n, 100)
        head = ("" if hundreds == 1 else UNITS[hundreds]) + "cento"
        tail = in_words(rest) if rest else ""
        return (head[:-1] if tail.startswith("ott") else head) + tail  # centottanta
    thousands, rest = divmod(n, 1000)
    head = "mille" if thousands == 1 else in_words(thousands).replace("tré", "tre") + "mila"
    return head + (in_words(rest) if rest else "")


def figures_said(text: str) -> str:
    """Figures and the short forms of letters in words. Left as they are the voices garble them now and then: "nel 1265"
    came out as "nel bodicento" and "il 17" as nothing Italian (heard by two speech recognisers, Dec 28)."""
    for short, word in SHORT_FORMS:
        text = short.sub(word, text)
    if not re.search(r"\d", text):
        return text
    text = re.sub(r"\b(\d{1,3})\.(\d{3})\b", r"\1\2", text)  # 25.000
    text = re.sub(r"\b1°", "primo", text)
    text = re.sub(r"\b3ª", "terza", text)
    text = re.sub(r"(?<=\d)[–-](?=\d)", ", ", text)  # 4–5 frasi
    text = re.sub(r"\b1,(\d\d) euro\b", lambda m: f"un euro e {in_words(int(m[1]))}", text)
    text = re.sub(r"\b(\d+),(\d\d) euro\b", lambda m: f"{in_words(int(m[1]))} euro e {in_words(int(m[2]))}", text)
    text = re.sub(r"(?<=\d),(?=\d)", " virgola ", text)
    # Half past eight is 8.30 or 8:30, a full hour 14.00; five past is "e zero cinque".
    text = re.sub(r"\b(\d{1,2})[.:]00\b", r"\1", text)
    text = re.sub(r"\b(\d{1,2})[.:]0(\d)\b", r"\1 e zero \2", text)
    text = re.sub(r"\b(\d{1,2})[.:](\d\d)\b", r"\1 e \2", text)
    text = re.sub(r"(?<=\d) ?%", " per cento", text)
    text = re.sub(r"(?<=[A-Za-z])(?=\d)", " ", text)  # B2, Luca82
    return re.sub(r"\d+", lambda m: in_words(int(m[0])) if len(m[0]) < 7 else " ".join(UNITS[int(c)] for c in m[0]), text)


def as_said(text: str) -> str:
    """[text] spelled the way it sounds, for the model only: the line keeps its own key."""
    for sign, word in SIGNS:
        text = sign.sub(word, text)
    text = figures_said(text)
    text = re.sub(r"\b([Cc])'ho\b", r"\1iò", text)
    text = re.sub(r"\b([Cc])'ha\b", r"\1ià", text)
    return SPOKEN_AVERE.sub(lambda m: (m.group(1) or m.group(2)) + "i", text)


BECOMES = re.compile(r"\s+[→=]\s+")
SPEAKER_LABEL = re.compile(r"^[A-Z][a-z]+: (?=[A-Z])")  # RoleplayTurn.said
TASK_SENTENCE = re.compile(r"(?<=[.?!…])\s+")
ENGLISH = set(
    "the you your and say are is at with what where how one each like ask asks her she his someone see do use order "
    "answer time meet from thing or".split()
)
TURN_BREAK = re.compile(r"(?:^|\s+)[–—]\s+")
BRACKETED = re.compile(r"\s*\([^)]*\)")
BOTH_ARTICLES = re.compile(r"\b([Ii]l|[Ll]o)/la\b")
OTHER_ENDING = re.compile(r"(?<=[a-z][oi])/[ae]\b")
SLOT = re.compile(r"\{(\w+)(?:\|([^}]*))?\}")


def norm(text: str) -> str:
    return " ".join(text.split())


def key(text: str, voice: str) -> str:
    return hashlib.sha256(f"{voice}|{norm(text)}".encode("utf-8")).hexdigest()[:16]


# SpeakerGender.kt, pattern for pattern: who is talking, as far as the words themselves tell.
MEN_NAMES = set(
    "Alessandro Andrea Antonio Battista Carlo Cesare Daniele Davide Elia Ettore Fabio Francesco Franco "
    "Gabriele Giorgio Giovanni Giuseppe Lorenzo Luca Luigi Marco Marek Mario Matteo Mattia Michele Nicola Paolo "
    "Pietro Raffaele Roberto Sandro Simone Stefano Tommaso".split()
)
WOMEN_NAMES = set(
    "Adele Alessandra Alice Anna Beatrice Caterina Chiara Elena Elisa Franca Francesca Giulia Ingrid Irene Laura "
    "Lucia Maria Marta Martina Matilde Paola Roberta Sara Silvia Sofia Teresa Valentina".split()
)
WOMAN_TITLES = {"signora", "signorina", "dottoressa", "professoressa", "ingegnera", "avvocata", "assessora"}
INTRODUCTION = re.compile(
    r"\b(?:[Ss]ono|[Mm]i chiamo) ([A-Z][a-zàèéìòù]+)(?![a-zàèéìòù])(?! e )"
)
OWN_ROLE = re.compile(
    r"\b[Ss]ono (la|il) (?:figlia|figlio|madre|padre|mamma|papà|mediatrice|moglie|marito)(?![a-zàèéìòù])"
)
AGREEMENT = re.compile(
    r"\b(?:sono|ero|sarei|sarò|fossi)\s+"
    r"(?:(?:appena|sempre|già|ancora|così|proprio|davvero|mai|molto|più|stat[oa])\s+)?"
    r"(?:andat|arrivat|tornat|partit|rimast|stat|uscit|venut|entrat|nat|cresciut|salit|sces|diventat|riuscit|iscritt|"
    r"trasferit|svegliat|alzat|vestit|sentit|divertit|sbagliat|accort|pentit|abituat|laureat|sposat|innamorat|"
    r"addormentat|dimenticat|preoccupat|arrabbiat|fermat|sedut|pers|mess|fatt|res|stanc|sicur|content|pront|convint|"
    r"emozionat|stupit|sorpres|caut)([oa])(?![a-zàèéìòù])",
    re.IGNORECASE,
)
TITLE = re.compile(
    r"(?:^|[.!?,:] |[Bb]uongiorno |[Bb]uonasera |[Gg]razie |[Cc]on la |[Cc]on il |[Cc]on l')"
    r"([Ss]ignora|[Ss]ignorina|[Dd]ottoressa|[Pp]rofessoressa|[Ii]ngegnera|[Aa]vvocata|[Aa]ssessora|"
    r"[Ss]ignor|[Dd]ottore|[Dd]ottor|[Pp]rofessore|[Pp]rofessor)(?=[,.?!]| [A-Z])"
)
CALLED = re.compile(
    r"(?:^|[.!?,] |[Aa]llora |[Cc]iao |[Gg]razie |[Cc]on |[Cc]on noi )([A-Z][a-z]+)(?=[,.?!]| [A-Z][a-z]+,)"
)
BY_ENDING = {"o": "b", "il": "b", "a": "a", "la": "a"}


def own_voice(text: str):
    """SpeakerGender.ownVoice: the voice the speaker needs, or None when the words do not say."""
    for match in INTRODUCTION.finditer(text):
        name = match.group(1)
        voice = "b" if name in MEN_NAMES else "a" if name in WOMEN_NAMES else BY_ENDING.get(name[-1])
        if voice:
            return voice
    role = OWN_ROLE.search(text)
    if role:
        return BY_ENDING[role.group(1).lower()]
    endings = {m.group(1).lower() for m in AGREEMENT.finditer(text)}
    return BY_ENDING[endings.pop()] if len(endings) == 1 else None


def addressed_voice(text: str):
    """SpeakerGender.addressedVoice: the voice of the person the text is said to, or None."""
    title = TITLE.search(text)
    name = next((m for m in CALLED.finditer(text) if m.group(1) in WOMEN_NAMES or m.group(1) in MEN_NAMES), None)
    if title and (name is None or title.start() <= name.start()):
        return "a" if title.group(1).lower() in WOMAN_TITLES else "b"
    if name:
        return "a" if name.group(1) in WOMEN_NAMES else "b"
    return None


def starts_second(turns) -> bool:
    """SpeakerGender.startsSecond: whether the man starts a dialogue nobody gave voices."""
    for i, turn in enumerate(turns):
        speaker = own_voice(turn) or {"a": "b", "b": "a"}.get(addressed_voice(turn))
        if speaker:
            return (speaker == "b") != (i % 2 == 1)
    return False


def auto_voice(text: str) -> str:
    """AudioKey.autoVoice: the speaker's own voice when the words say it, else the man's when the
    first hex digit of key(text, "auto") is odd."""
    own = own_voice(norm(text))
    if own:
        return own
    return "b" if int(key(text, "auto")[0], 16) % 2 == 1 else "a"


def gap_part(sentence: str) -> str:
    """SpeakableText.gapPart: of "«Sono stanca.» → Ha detto che ___ stanca." only the half with the gap."""
    return next((p for p in BECOMES.split(sentence) if "___" in p), sentence)


def italian_part(task: str) -> str:
    """SpeakableText.italianPart: a task up to its first English sentence."""
    out = []
    for s in TASK_SENTENCE.split(task):
        if sum(w in ENGLISH for w in re.split(r"[^a-zàèéìòù]+", s.lower())) >= 2:
            break
        out.append(s)
    return " ".join(out).strip()


def for_card(text: str) -> str:
    stripped = OTHER_ENDING.sub("", BOTH_ARTICLES.sub(r"\1", BRACKETED.sub(" ", text)))
    tidy = re.sub(r"\s+([,.;:!?])", r"\1", " ".join(stripped.split()))
    return tidy or text


def example_line(text):
    """SpeakableText.example: an example under a rule without the notes written for the eye, or None when a gap stays open."""
    parts = re.sub(r"(?<=[.?!])\s+/\s+", " ", BRACKETED.sub(" ", text or "")).strip().removeprefix("→").strip()
    first, *rest = [p.strip() for p in BECOMES.split(parts)]
    rest = [p for p in rest if p]
    if "___" in first:
        if not rest or " " in rest[0]:
            return None
        said = first.replace("___", rest[0])
    else:
        said = " ".join([first, *itertools.takewhile(lambda p: p[0] == "«" or p[0].isupper(), rest)])
    return re.sub(r"\s+([,.;:!?])", r"\1", " ".join(said.split())).removeprefix("…") or None


def dialogue_turns(text: str):
    parts = [p.strip() for p in TURN_BREAK.split(text.strip()) if p.strip()]
    return parts or [text]


def quick_turns(text: str):
    """SpeakableText.quickTurns: a short question and its answer, on a line nobody marked as a dialogue."""
    turns = dialogue_turns(text)
    if len(text) <= 160 and len(turns) > 1 and all(t[-1] in ".?!…" for t in turns[:-1]):
        return turns
    return [text]


def pack_of(voice: str) -> str:
    """The default woman and man and the talkers share one pack; every other voice is its own download."""
    if voice in (WOMEN[0], MEN[0]) or voice in TALKERS:
        return CONFIG["defaultPack"]
    return f"voicepack-{voice}.zip"


def design_signature(voice: str) -> str:
    """What makes the voice: its pinned reference clip, or its description and seed."""
    d = VOICE_DEFS[voice]
    if d.get("reference"):
        return "ref-" + hashlib.sha256((REFS_DIR / d["reference"]).read_bytes()).hexdigest()[:12]
    blob = json.dumps([DESIGN_MODEL, d["describe"], d["seed"], REFERENCE_TEXT], ensure_ascii=False)
    return hashlib.sha256(blob.encode("utf-8")).hexdigest()[:12]


def signature(voice: str, base_model: str) -> str:
    blob = json.dumps([RENDER_VERSION, base_model, design_signature(voice), REFERENCE_TEXT], ensure_ascii=False)
    return hashlib.sha256(blob.encode("utf-8")).hexdigest()[:12]


class Lines:
    """Every line to voice: key -> (text, voice). Main lines get a twin in every woman's voice, second-speaker lines in every man's."""

    def __init__(self, only=None):
        keep = lambda v: only is None or v in only or v in (WOMEN[0], MEN[0])
        self.twins = {
            "a": [v for v in WOMEN if v != "a" and keep(v)],
            "b": [v for v in MEN if v != "b" and keep(v)],
        }
        self.items = {}

    def add(self, text, voice=None, twins=True):
        """[voice] None: a line no feature gives a speaker, voiced by auto_voice so they split evenly."""
        if isinstance(text, str) and voice is None and len(quick_turns(text)) > 1:
            # Each turn gets a voice. The whole line stays too, for the player of a listening round.
            self.add_dialogue(text)
        if isinstance(text, str):
            text = spoken_without_name(text)
        if isinstance(text, str) and text.strip():
            voice = voice or auto_voice(text)
            self.items.setdefault(key(text, voice), (norm(text), voice))
            if twins:
                for styled in self.twins.get(voice, []):
                    self.items.setdefault(key(text, styled), (norm(text), styled))

    def add_dialogue(self, text, second=None):
        """Turns alternate, starting as starts_second finds unless [second] is set; a lone line with no set speaker goes by auto_voice."""
        turns = dialogue_turns(text)
        if len(turns) == 1 and second is None:
            self.add(turns[0])
            return
        if second is None:
            second = starts_second(turns)
        for i, turn in enumerate(turns):
            self.add(turn, "b" if bool(second) != (i % 2 == 1) else "a")

    def voices(self):
        return sorted({v for _, v in self.items.values()})


SPEAKING_TYPES = ("speak_repeat", "shadow", "speak_respond", "minimal_pair_say")


def speaking_start(unit_id: str) -> int:
    """Same as SpeakingVoices.start in the app."""
    return int(key(unit_id, "speak")[0], 16) % 2


def collect_exercise(e, out: Lines, speaker="a"):
    """[speaker] voices a speaking item: they alternate between "a" and "b" (content/SpeakingVoices.kt)."""
    t = e.get("type")
    if t in ("listen_transcribe", "listen_choose", "listen_order", "gap_listen", "speed_ladder", "dialogue_dictation"):
        if "audioText" in e:
            out.add_dialogue(e["audioText"])
            # Sound training: the same line voiced by several talkers (see TALKER_CODES).
            for code in TALKER_CODES[1 : max(1, min(int(e.get("talkers", 1) or 1), 6))]:
                out.add(e["audioText"], code, twins=False)
        for part in e.get("lines", []) or []:
            if isinstance(part, str):
                out.add(part)
            elif isinstance(part, dict):
                out.add(part.get("text"), "b" if part.get("speaker") == "b" else "a")
        # ListenOrder.voices: two people in turns, or one voice for the whole story.
        lines = e.get("sentences", []) or []
        man = starts_second(lines) if e.get("dialogue") else auto_voice(" ".join(lines)) == "b"
        for i, s in enumerate(lines):
            out.add(s, "b" if man != (bool(e.get("dialogue")) and i % 2 == 1) else "a")
    elif t in ("speak_repeat", "shadow"):
        out.add(e.get("text"), speaker)
    elif t == "speak_respond":
        out.add(italian_part(e.get("prompt") or ""), speaker)
        out.add(e.get("modelAnswer"), speaker)
    elif t == "minimal_pair":
        for s in e.get("sentences", []):
            out.add(s)
    elif t == "minimal_pair_say":
        for s in e.get("words", []) or []:
            out.add(s, speaker)
    elif t == "flashcard":
        out.add(for_card(e.get("front", "")))
        out.add(e.get("example"))
    elif t == "grammar_note":
        for ex in e.get("examples", []) or []:
            out.add(example_line(ex.get("it")))
    elif t == "reading":
        # A text with gaps to fill is not read aloud (ReadAlong.canBeRead).
        if "___" not in (e.get("passage") or ""):
            out.add(e.get("passage"))
            # "Leggi e ascolta" plays the passage sentence by sentence (ReadAlong.sentences in the app),
            # all of them in the voice of the passage.
            narrator = auto_voice(e.get("passage"))
            for s in READ_ALONG_END.split((e.get("passage") or "").strip()):
                out.add(s.strip(), narrator)
    elif t == "roleplay":
        # The partner speaks in the voice of the role ("partnerVoice", or a turn's own "voice"); the
        # learner's model lines in the woman's voice. Same as Roleplay.manVoice in the app.
        for turn in e.get("turns", []):
            if turn.get("speaker") == "you":
                out.add(turn.get("text"))  # the learner's model line: no set speaker
            else:
                out.add(SPEAKER_LABEL.sub("", turn.get("text") or ""), "a" if (turn.get("voice") or e.get("partnerVoice")) == "woman" else "b")
    elif t == "free_write":
        out.add(e.get("modelAnswer"))
    collect_say_it(e, out)


class SayIt:
    """Adds lines as LessonViewModel.sayable speaks them: through SpeakableText.forCard."""

    def __init__(self, lines):
        self.lines = lines

    def add(self, text, voice=None):
        if isinstance(text, str) and text.strip():
            self.lines.add(for_card(text), voice)


def collect_say_it(e, out: Lines):
    """After a typed answer the lesson offers "Listen and say it" with the correct sentence
    (LessonViewModel.sayable): the gap filled in, or whichever accepted answer matched, with any
    bracketed cue left out."""
    out = SayIt(out)
    t = e.get("type")
    answers = [a for a in e.get("answers", []) or [] if isinstance(a, str) and a.strip()]
    if t == "gap_fill":
        for a in answers:
            out.add(gap_part(e.get("sentence", "")).replace("___", a))
    elif t in ("transform", "error_correction", "listen_transcribe"):
        for a in answers:
            out.add(a)
    elif t == "translate" and e.get("direction", "en_it") != "it_en":
        for a in answers:
            out.add(a)
    elif t == "sentence_build":
        out.add(" ".join(e.get("tiles", [])))
        for a in e.get("accepted", []):
            out.add(a)


def collect_units(out: Lines):
    for f in sorted((ASSETS / "course" / "units").glob("*.json")):
        collect_unit(json.loads(f.read_text(encoding="utf-8")), out)


def collect_unit(unit, out: Lines):
    # Speaking items alternate between the woman's and the man's voice through each unit, starting
    # with either by the unit id so the course as a whole comes out about even.
    speaking = speaking_start(unit.get("id", ""))
    for lesson in unit.get("lessons", []):
        for e in lesson.get("exercises", []):
            if e.get("type") in SPEAKING_TYPES:
                collect_exercise(e, out, "b" if speaking % 2 == 1 else "a")
                speaking += 1
            else:
                collect_exercise(e, out)
    for tip in unit.get("grammarTips", []):
        ex = tip.get("example") or {}
        out.add(example_line(ex.get("it")))


def expand(text, slots):
    """Every way the text can be spoken once its {slot|default} placeholders are filled."""
    names = []
    for m in SLOT.finditer(text):
        if m.group(1) not in names:
            names.append(m.group(1))
    if not names:
        return [tidy_filled(text)]
    domains = []
    for n in names:
        d = SLOT.search(text)
        defaults = [m.group(2) for m in SLOT.finditer(text) if m.group(1) == n and m.group(2) is not None]
        domains.append(list(slots.get(n, [])) + defaults[:1] + ([""] if not defaults else []))
    results = set()
    for combo in itertools.islice(itertools.product(*domains), 200):
        values = dict(zip(names, combo))
        filled = SLOT.sub(lambda m: values.get(m.group(1), m.group(2) or ""), text)
        results.add(filled)
    return sorted({tidy_filled(r) for r in results})


def tidy_filled(text: str) -> str:
    """Exactly what ConversationEngine.fill does after filling: one space, no space before
    punctuation, trimmed, first letter capitalised. Every partner line goes through it, so the
    audio must be keyed on the tidied text or the app never finds it."""
    text = re.sub(r"\s+", " ", text)
    text = re.sub(r"\s+([,.;:!?])", r"\1", text).strip()
    return text[:1].upper() + text[1:]


def collect_sounds(out: Lines):
    """Orecchio, the sound drill: every word of every minimal pair, voiced by all six talkers."""
    f = ASSETS / "sounds" / "pairs.json"
    if not f.exists():
        return
    for contrast in json.loads(f.read_text()):
        for pair in contrast.get("pairs", []):
            for word in pair:
                for code in TALKER_CODES:
                    out.add(word, code, twins=False)


# Same as FollowUp.ALL in the app (FollowUpTest checks it).
FOLLOW_UPS = [
    "E perché?",
    "Mi interessa. Un esempio?",
    "E com'è andata a finire?",
    "E chi la pensa diversamente, che cosa direbbe?",
    "E che effetto fa?",
]


def collect_conversations(out: Lines):
    for f in sorted((ASSETS / "conversations").glob("*.json")):
        sc = json.loads(f.read_text(encoding="utf-8"))
        slots = sc.get("slots", {})
        # The partner speaks in the woman's voice when the role is a woman ("partnerVoice"), else the man's.
        partner = "a" if sc.get("partnerVoice") == "woman" else "b"
        for st in sc.get("states", []) + [s for t in sc.get("twists", []) for s in t["states"]]:
            for line in st.get("say", []) + st.get("reprompt", []) + st.get("followUp", []) + [m for b in st.get("expect", []) for m in b.get("reply", [])]:
                for filled in expand(line, slots):
                    out.add(filled, partner)
            if st.get("model"):
                out.add(st["model"])
        # The opening when the two have talked before.
        for line in sc.get("again", []):
            out.add(line, partner)
        # Answers to the learner's own questions.
        for faq in sc.get("faq", []):
            for line in faq.get("say", []):
                for filled in expand(line, slots):
                    out.add(filled, partner)
        # ConversationEngine.DEFAULT_REPROMPT, said when a state has no reprompt of its own.
        out.add("Come, scusi?", partner)
        for ph in sc.get("phrases", []):
            out.add(ph.get("it"))
    # The short lines every partner shares (PartnerLines.kt), in both voices.
    for group in json.loads((ASSETS / "partner" / "lines.json").read_text(encoding="utf-8")).values():
        for line in group:
            out.add(line, "a")
            out.add(line, "b")
    # The questions after a spoken answer in a lesson (domain/practice/FollowUp.kt), in both voices.
    for line in FOLLOW_UPS:
        out.add(line, "a")
        out.add(line, "b")
    # The question of "La tua voce nel tempo" (domain/progress/VoiceTimeline.kt).
    out.add("Raccontami di te: chi sei, che cosa fai e che cosa ti piace?")
    # The goodbyes at the end of the day's session (SessionEndScreen.kt).
    out.add("A domani!", "b")
    out.add("Arrivederci!", "a")


def collect_oral(out: Lines):
    for f in sorted((ASSETS / "oral").glob("*.json")):
        data = json.loads(f.read_text(encoding="utf-8"))

        def walk(o, examiner=False):
            if isinstance(o, dict):
                for k, v in o.items():
                    walk(v, examiner or k in ("examiner", "followUps", "turns", "greeting", "closing"))
            elif isinstance(o, list):
                for v in o:
                    walk(v, examiner)
            elif isinstance(o, str) and examiner:
                # The examiner is Elena, so the woman's voice (EXAMINER_IS_MAN in OralExamScreen.kt).
                out.add(o, "a")

        walk(data)
        for task in data.get("tasks", []):
            out.add(task.get("modelAnswer"))


def capitalise(text: str) -> str:
    return text[:1].upper() + text[1:]


# What whoever guesses may say about any word: DescribingEngine.common.
# What the Italian says when only part has come across, and when nothing has (Interpreting.common).
INTERPRET_LINES = ["Sì? E poi?", "Come, scusi?"]

# What anybody with an opinion may say (ArguingEngine.common).
ARGUE_LINES = [
    "Mah, non mi convinci.", "Può darsi.", "Dici?", "Non la vedo così.", "Come, scusa?",
    "Così è troppo facile! Non c'è proprio niente che diresti contro?", "Tutto qui? Spiegati meglio.",
    "Su questo punto, almeno, mi darai ragione.", "E perché, secondo te?", "Dammi almeno una ragione.", "Fammi un esempio.",
    "Ma a te è mai successo?", "E allora tu che cosa proponi?", "E tu, come faresti?",
]

DESCRIBE_LINES = [
    "Dimmi, che cosa cerchi?", "E adesso, che cosa cerchi?", "Ma allora lo sai già!", "Prova a dirmelo con altre parole.",
    "Mi arrendo! Che cos'è?", "Come, scusa?", "E a che cosa serve?", "Dove si trova, di solito?", "Com'è fatto?", "Di che cosa è fatto?",
    "Che sapore ha?", "E come si usa?", "E che cosa fa questa persona?", "Fammi un esempio.", "In che situazione la incontri?",
    "E che cosa ci si fa?", "E com'è?", "Dove vive?", "Che cosa fa di speciale?", "Quando succede, per esempio?", "E che cosa si fa?",
]


def collect_practice(out: Lines):
    """The Pratica drills' model sentences, each with its own speaker button."""
    practice = ASSETS / "practice"
    # Connettivi, Collocazioni and Famiglie di parole: ConnectorQuestion.model.
    for name in ("connectors.json", "collocations.json", "families.json"):
        f = practice / name
        if f.exists():
            for g in json.loads(f.read_text(encoding="utf-8")).get("gaps", []):
                s = g.get("s", "")
                for part in g.get("answer", "").split("|"):
                    s = s.replace("___", part, 1)
                out.add(capitalise(s))
    # Preposizioni: PrepositionDrill.gapQuestion.
    f = practice / "prepositions.json"
    if f.exists():
        for g in json.loads(f.read_text(encoding="utf-8")).get("gaps", []):
            s = g.get("s", "")
            for blank in g.get("blanks", []):
                if blank:
                    s = s.replace("___", blank[0], 1)
            out.add(capitalise(s.replace("' ", "'")))
    # Numeri al volo: the numbers that have a recording (NumberDrill.parseRecorded).
    f = practice / "numbers.txt"
    if f.exists():
        for line in f.read_text(encoding="utf-8").splitlines():
            out.add(line.split("|")[3])
    # Parla: the everyday questions and their answers (SpeakingQuestions.parse), each in the voice its words ask for.
    f = practice / "questions.txt"
    if f.exists():
        for line in f.read_text(encoding="utf-8").splitlines():
            if not line.startswith("#") and line.count("|") == 4:
                out.add(line.split("|")[1].strip())
                out.add(line.split("|")[4].strip())
    # Reagisci al volo: what one is told, and the two reactions shown (Reactions.parse).
    # and La tua mossa, whose lines are written the same way (Moves.parse).
    for f in [practice / "reactions.txt", practice / "moves.txt"]:
        for line in f.read_text(encoding="utf-8").splitlines():
            if not line.startswith("#") and line.count("|") == 5:
                fields = line.split("|")
                out.add(fields[3].strip())
                for model in fields[5].split("/"):
                    out.add(model.strip())
    # A raffica: the sentence to change and the first answer, which is the one read aloud (Rapid.parse).
    f = practice / "rapid.txt"
    if f.exists():
        for line in f.read_text(encoding="utf-8").splitlines():
            if line.strip() and line[0] not in "#=" and line.count("|") == 1:
                cue, answers = line.split("|")
                out.add(cue.strip())
                out.add(answers.split("/")[0].strip())
    # Fai tu le domande: what each person says, in their own voice, and the question that finds each thing out (Asking.kt).
    f = practice / "people.json"
    if f.exists():
        for p in json.loads(f.read_text(encoding="utf-8")):
            voice = "a" if p["voice"] == "woman" else "b"
            for line in [p["hello"], p["again"], p["invite"], p["bye"], "Come, scusi?" if p.get("lei") else "Come, scusa?"]:
                out.add(line, voice)
            for fact in p["facts"]:
                for line in fact["say"] + ([fact["back"]] if fact.get("back") else []):
                    out.add(line, voice)
                out.add(fact["ask"])
            for e in p.get("extra", []):
                for line in e["say"]:
                    out.add(line, voice)
    # Fai da interprete: what the Italian says, in their own voice, and the ways to say Sam's lines (Interpreting.parse).
    f = practice / "interpreter.txt"
    if f.exists():
        voice = "a"
        for line in f.read_text(encoding="utf-8").splitlines():
            fields = [x.strip() for x in line[1:].split("|")]
            if line.startswith("="):
                voice = "a" if fields[2] == "woman" else "b"
                for common in INTERPRET_LINES:
                    out.add(common, voice)
            elif line.startswith(("<", "!")):
                out.add(fields[0], voice)
            elif line.startswith(">"):
                for model in fields[2:]:
                    out.add(model)
    # In compagnia: both people, each in their own voice (CompanyEngine.parse, spoken and pardon).
    f = practice / "company.txt"
    if f.exists():
        def spoken(text, voice):
            if text[:3] in ("W: ", "M: "):
                voice, text = ("a" if text[0] == "W" else "b"), text[3:]
            out.add(text, voice)

        cut, pardon = None, ""
        for line in f.read_text(encoding="utf-8").splitlines():
            fields = [x.strip() for x in line.split("|")]
            voice = "a" if len(fields) > 1 and fields[1] == "W" else "b"
            if line.startswith("="):
                pardon = "Come, scusi?" if fields[4] == "lei" else "Come, scusa?"
            elif fields[0] in ("W", "M"):
                out.add(fields[1], "a" if fields[0] == "W" else "b")
            elif fields[0] == "i":
                cut = fields
                out.add(fields[2])
            elif fields[0] in ("q", "x", "b"):
                if fields[0] != "x":
                    out.add(fields[2], voice)
                out.add(pardon, voice)
                for answer in (cut if fields[0] == "x" else fields)[3:]:
                    spoken(answer.split(">", 1)[1].strip(), voice)
    # Passaparola: the message in the voice of whoever left it, the questions in the other, the model in any (Retelling.parse).
    f = practice / "messages.txt"
    if f.exists():
        for line in f.read_text(encoding="utf-8").splitlines():
            fields = [x.strip() for x in line.split("|")]
            if line.startswith("="):
                sender, listener = ("a", "b") if fields[2] == "woman" else ("b", "a")
                out.add("Come, scusa?", listener)
            elif fields[0] == "s":
                out.add(fields[1], sender)
            elif fields[0] == "p":
                out.add(fields[2], listener)
            elif fields[0] == "b":
                out.add(fields[1], listener)
            elif fields[0] == "m":
                out.add(fields[1])
    # Pronto?: everything the caller says, in their own voice (CallEngine.parse and pardon).
    f = practice / "calls.txt"
    if f.exists():
        voice = "a"
        for line in f.read_text(encoding="utf-8").splitlines():
            fields = [x.strip() for x in line.split("|")]
            if line.startswith("="):
                voice = "a" if fields[2] == "woman" else "b"
                out.add("Come, scusi?" if fields[5] == "lei" else "Come, scusa?", voice)
            elif fields[0] == "t":
                out.add(fields[1], voice)
                for answer in fields[2:]:
                    out.add(answer.split(">", 1)[1].strip(), voice)
            elif fields[0] == "b":
                out.add(fields[1], voice)
    # Non sono d'accordo: everything the other says, in their own voice, and the two good arguments (ArguingEngine.parse).
    f = practice / "opinions.txt"
    if f.exists():
        voice = "a"
        for line in f.read_text(encoding="utf-8").splitlines():
            fields = [x.strip() for x in line.split("|")]
            if line.startswith("="):
                voice = "a" if fields[2] == "woman" else "b"
                for common in ARGUE_LINES:
                    out.add(common, voice)
            elif fields[0] in ("o", "c", "e"):
                out.add(fields[1], voice)
            elif fields[0] == "r":
                out.add(fields[2], voice)
            elif fields[0] == "m":
                out.add(fields[1])
    # Dillo con altre parole: the words take turns between the woman and the man who guess (Describing.kt).
    f = practice / "describe.txt"
    if f.exists():
        rows = [line.split("|") for line in f.read_text(encoding="utf-8").splitlines() if line.strip() and not line.startswith("#")]
        for i, fields in enumerate(rows):
            word, near, model = fields[2].strip(), fields[5].strip(), fields[6].strip()
            voice = "b" if i % 2 else "a"
            out.add(("Ah, " if len(word) % 2 == 0 else "Ho capito: ") + word + "!", voice)
            out.add(near, voice)
            out.add(word)
            out.add(model)
        for line in DESCRIBE_LINES:
            out.add(line, "a")
            out.add(line, "b")
    # Quattro chiacchiere: the written lines of the partner, in the friend's own voice (FreeTalk.lines). What the model says
    # in between is new every time and has no recording.
    free = ROOT / "app/src/main/java/com/gleaped/italianlearning/domain/partner/FreeTalk.kt"
    if free.exists():
        source = free.read_text(encoding="utf-8")
        topics = source[source.index("enum class TalkTopic"):source.index("fun openingBy")]
        for opening, asks in re.findall(r'\n        "([^"\n]*)",\n        listOf\((.*)\)', topics):
            out.add(opening.replace("sopravvissuto anch'io", "sopravvissuta anch'io"), "a")
            out.add(opening, "b")
            for ask in re.findall(r'"([^"]*)"', asks):
                out.add(ask, "a")
                out.add(ask, "b")
        # Prova generale: each part has one voice.
        parts = source[source.index("enum class Rehearsal"):source.index("data class TalkPart")]
        for man, opening, asks in re.findall(r'", "[^"\n]*", (true|false), (?:true|false),\n        "[^"\n]*",\n        "([^"\n]*)",\n        listOf\((.*)\)', parts):
            out.add(opening, "b" if man == "true" else "a")
            for ask in re.findall(r'"([^"]*)"', asks):
                out.add(ask, "b" if man == "true" else "a")
        own = re.findall(r'const val (?:WHO_I_AM|GET_HELP|BYE|BYE_FORMAL|OWN_OPENING|OWN_OPENING_FORMAL) = "([^"]*)"', source)
        for asks in re.findall(r'val OWN_ASKS(?:_FORMAL)? = listOf\((.*)\)', source):
            own += re.findall(r'"([^"]*)"', asks)
        for line in own:
            out.add(line, "a")
            out.add(line, "b")
    # Dal vivo: every line in the voice written before it (LiveListening.parse); the stars only mark what is worth hearing.
    f = practice / "dalvivo.txt"
    if f.exists():
        for line in f.read_text(encoding="utf-8").splitlines():
            if re.match(r"[a-f]:", line):
                out.add(line[2:].replace("*", "").strip(), line[0], twins=line[0] in "ab")
    # A tavola and Radiodramma: everybody in the voice of their letter, also the question to the learner; the two answers have no
    # speaker, and a woman and a man tell the story so far in turn (TableTalks.parse, TableTalk.manTells).
    for f in (practice / "tavolata.txt", practice / "radiodramma.txt"):
        episode = 0
        for line in f.read_text(encoding="utf-8").splitlines():
            if re.match(r"[a-f][:>]", line):
                out.add(line[2:].strip(), line[0], twins=line[0] in "ab")
            elif line.startswith("~"):
                out.add(line[1:].strip())
            elif line.startswith("@"):
                episode = int(re.search(r"(\d+) \|", line).group(1))
            elif line.startswith("<"):
                out.add(line[1:].strip(), "a" if episode % 2 else "b")
    # Vocali: every line in its sender's voice; the two replies have no speaker (VoiceNotes.parse).
    f = practice / "vocali.txt"
    if f.exists():
        for line in f.read_text(encoding="utf-8").splitlines():
            if re.match(r"[a-f]:", line):
                out.add(line[2:].strip(), line[0], twins=line[0] in "ab")
            elif line.startswith("~"):
                out.add(line[1:].strip())
    # Parole piccole: its own sentences (SmallWords.parse); the brackets mark what is left open. The others are core words' sentences.
    f = practice / "piccole.txt"
    if f.exists():
        for line in f.read_text(encoding="utf-8").splitlines():
            if "|" in line and not line.startswith("#"):
                out.add(re.sub(r"[\[\]]", "", line.partition("|")[2]).strip())
    # Come dicono davvero: every sentence but the chat messages (SpokenItalian.parse), without the brackets.
    f = practice / "parlato.txt"
    if f.exists():
        for line in f.read_text(encoding="utf-8").splitlines():
            fields = [p.strip() for p in line.split("|")]
            if len(fields) == 7 and not line.startswith("#") and fields[1] != "chat":
                out.add(re.sub(r"[\[\]]", "", fields[2]))
    # La tua vita in italiano: each moment's story and its three lines.
    f = ASSETS / "life" / "moments.json"
    if f.exists():
        book = json.loads(f.read_text(encoding="utf-8"))
        # The letter from the future: how it begins and ends, and a part for each moment.
        out.add(book.get("opening", {}).get("it"))
        out.add(book.get("closing", {}).get("it"))
        for chapter in book.get("chapters", []):
            for m in chapter.get("moments", []):
                out.add(m.get("story"))
                out.add(m.get("letter", {}).get("it"))
                for p in m.get("phrases", []):
                    out.add(p.get("it"))
    # Tra te e te: the questions and the two thoughts of each.
    f = ASSETS / "life" / "pensieri.json"
    if f.exists():
        for place in json.loads(f.read_text(encoding="utf-8")).get("places", []):
            for q in place.get("questions", []):
                for part in ("ask", "short", "full"):
                    out.add(q.get(part, {}).get("it"))
    # Ai fornelli: everything the cook says in the cook's voice (Fornelli.TIME_IS_UP in both), and how somebody tells it, which has no set speaker.
    f = ASSETS / "life" / "fornelli.json"
    if f.exists():
        for r in json.loads(f.read_text(encoding="utf-8")).get("recipes", []):
            voice = "b" if r.get("voice") == "man" else "a"
            for said in [r.get("hello", {}), r.get("table", {}), *r.get("shopping", []), *r.get("steps", [])]:
                out.add(said.get("it"), voice)
            out.add("Ecco, il tempo è passato. Dai un'occhiata!", voice)
            out.add(r.get("tell", {}).get("it"))
    # Al bivio: every page; the choices are only read.
    f = ASSETS / "life" / "bivi.json"
    if f.exists():
        for story in json.loads(f.read_text(encoding="utf-8")).get("stories", []):
            for page in story.get("pages", []):
                out.add(page.get("text"))
    # La posta: each letter and what comes back in its writer's voice, and the model answer.
    f = ASSETS / "life" / "posta.json"
    if f.exists():
        for p in json.loads(f.read_text(encoding="utf-8")).get("people", []):
            voice = "b" if p.get("voice") == "man" else "a"
            for letter in p.get("letters", []):
                out.add(letter.get("text"), voice)
                out.add(letter.get("after"), voice)
                if letter.get("no"):
                    out.add(letter["no"].get("after"), voice)
                out.add(letter.get("model"))
    # Le tue storie: each question and somebody's answer.
    f = ASSETS / "life" / "stories.json"
    if f.exists():
        for p in json.loads(f.read_text(encoding="utf-8")).get("prompts", []):
            out.add(p.get("question"))
            out.add(p.get("example"))
    # Dare del Lei: the model is the first Lei form, or the tu form the other way round.
    f = practice / "lei.json"
    if f.exists():
        for p in json.loads(f.read_text(encoding="utf-8")).get("pairs", []):
            out.add(p.get("tu"))
            if p.get("lei"):
                out.add(p["lei"][0])
    # Trappole: the right sentence.
    f = ASSETS / "traps" / "traps.json"
    if f.exists():
        for t in json.loads(f.read_text(encoding="utf-8")).get("traps", []):
            out.add(t.get("right"))
    # Grammatica: the examples of every rule.
    f = ASSETS / "grammar" / "reference.json"
    if f.exists():
        for section in json.loads(f.read_text(encoding="utf-8")).get("sections", []):
            for topic in section.get("topics", []):
                for ex in topic.get("examples", []):
                    out.add(example_line(ex.get("it")))
    # Le tue frasi (Progressi): each phrase of the repertoire.
    f = ASSETS / "phrases" / "repertoire.json"
    if f.exists():
        for p in json.loads(f.read_text(encoding="utf-8")).get("phrases", []):
            out.add(p.get("it"))
    # Parole di base: the word on the card and its sentence (CoreDeck.front, CoreDeck.example).
    f = practice / "core_words.json"
    if f.exists():
        for w in json.loads(f.read_text(encoding="utf-8")):
            out.add(for_card(w.get("front") or w["lemma"]))
            out.add(w["example"])
    # Diario: the day's prompt, written in Kotlin.
    diary = ROOT / "app/src/main/java/com/gleaped/italianlearning/domain/writing/Diary.kt"
    if diary.exists():
        for m in re.finditer(r'DiaryPrompt\("[^"]*", "((?:[^"\\]|\\.)*)"', diary.read_text(encoding="utf-8")):
            out.add(m.group(1).replace('\\"', '"'))


def collect_all(only=None) -> Lines:
    lines = Lines(only)
    collect_units(lines)
    collect_conversations(lines)
    collect_oral(lines)
    collect_sounds(lines)
    collect_practice(lines)
    # The sample each voice plays in Settings, so the learner hears the real recording before choosing.
    for v in lines.voices():
        lines.add(SAMPLE, v, twins=False)
    return lines


# ---------------------------------------------------------------- audio helpers

SENTENCE_END = re.compile(r"(?<=[.!?…])\s+")
# ReadAlong.SENTENCE_END: a full stop before a small letter or a figure belongs to a short form.
READ_ALONG_END = re.compile(r"(?:(?<=[.!?…])|(?<=[.!?…]»))\s+(?![a-zàèéìòù0-9])")
MAX_CHUNK = 220


def chunks(text: str):
    """Long texts are spoken sentence by sentence (joined later): the model stays steadier and batches better."""
    if len(text) <= MAX_CHUNK:
        return [text]
    out, cur = [], ""
    for s in SENTENCE_END.split(text):
        if cur and len(cur) + 1 + len(s) > MAX_CHUNK:
            out.append(cur)
            cur = s
        else:
            cur = f"{cur} {s}".strip()
    if cur:
        out.append(cur)
    return out


def sentences(chunk: str):
    """The sentences of a chunk; one of a word or two stays with the one before it."""
    out = []
    for s in SENTENCE_END.split(chunk):
        if out and (len(s) < 25 or len(out[-1]) < 25):
            out[-1] = f"{out[-1]} {s}"
        else:
            out.append(s)
    return out


def plausible(samples, sr, text) -> bool:
    """Catches the rare runaway or truncated generation: the length must fit the text."""
    seconds = len(samples) / sr
    expected = max(len(text), 2) / 14.0
    return 0.25 * expected - 0.15 <= seconds <= 2.8 * expected + 2.0


def trim(samples, sr):
    import numpy as np

    if len(samples) == 0:
        return samples
    a = np.abs(samples)
    level = max(float(a.max()) * 0.02, 1e-4)
    loud = np.nonzero(a > level)[0]
    if len(loud) == 0:
        return samples
    pad = int(0.06 * sr)
    return samples[max(0, loud[0] - pad) : min(len(samples), loud[-1] + pad)]


def finish(parts, sr):
    """Joins a line's chunks with a short pause, adds a little lead-in and evens out loudness."""
    import numpy as np

    gap = np.zeros(int(0.32 * sr), dtype=np.float32)
    pieces = []
    for i, p in enumerate(parts):
        if i:
            pieces.append(gap)
        pieces.append(trim(np.asarray(p, dtype=np.float32), sr))
    audio = np.concatenate([np.zeros(int(0.05 * sr), dtype=np.float32), *pieces, np.zeros(int(0.1 * sr), dtype=np.float32)])
    rms = float(np.sqrt(np.mean(audio**2))) if len(audio) else 0.0
    if rms > 1e-5:
        audio = audio * (10 ** (-19 / 20) / rms)
    peak = float(np.abs(audio).max()) if len(audio) else 0.0
    if peak > 0.95:
        audio = audio * (0.95 / peak)
    return audio


def encode(samples, sr) -> bytes:
    import soundfile as sf
    import tempfile

    wav = io.BytesIO()
    sf.write(wav, samples, sr, format="WAV")
    # MP4 output needs a seekable file, so ffmpeg writes to a temporary one.
    with tempfile.TemporaryDirectory() as tmp:
        target = os.path.join(tmp, "line.m4a")
        subprocess.run(
            ["ffmpeg", "-loglevel", "error", "-y", "-i", "pipe:0", "-ar", str(SAMPLE_RATE_OUT), "-c:a", "aac", "-b:a", "40k", "-ac", "1", target],
            input=wav.getvalue(), capture_output=True, check=True,
        )
        with open(target, "rb") as f:
            return f.read()


# ---------------------------------------------------------------- model


def load_model(model_id):
    import torch
    from qwen_tts import Qwen3TTSModel

    torch.set_num_threads(max(1, os.cpu_count() or 1))
    if torch.cuda.is_available():
        return Qwen3TTSModel.from_pretrained(model_id, device_map="cuda:0", dtype=torch.bfloat16)
    return Qwen3TTSModel.from_pretrained(model_id, device_map="cpu", dtype=torch.float32)


def seed(n):
    import random
    import numpy as np
    import torch

    random.seed(n)
    np.random.seed(n % (2**32))
    torch.manual_seed(n)


def max_tokens(texts):
    # The codec makes 12 tokens a second; allow for slow voices and pauses, but stop a runaway.
    longest = max(len(t) for t in texts)
    return int(12 * (longest / 7.0 + 5))


class Cloner:
    """Speaks text in the designed voices, from their reference clips."""

    def __init__(self, base_model, refs: Path):
        self.model = load_model(base_model)
        self.refs = refs
        self.prompts = {}

    def prompt(self, voice):
        if voice not in self.prompts:
            import soundfile as sf

            audio, sr = sf.read(self.refs / f"{voice}.wav", dtype="float32")
            self.prompts[voice] = self.model.create_voice_clone_prompt(
                ref_audio=(audio, sr), ref_text=REFERENCE_TEXT, x_vector_only_mode=False
            )
        return self.prompts[voice]

    def speak(self, voice, texts, salt=0, accents=True):
        """One batch of [texts] in [voice]; returns (list of float arrays or None where implausible, sr).
        With [accents] the model reads "sàbato": of 54 lines it used to stress wrongly, it then got 85% right at once
        instead of 50%, with every word still clear (Dec 24)."""
        seed(int(hashlib.sha256(f"{voice}|{salt}|{texts[0]}|{RUN}".encode()).hexdigest()[:8], 16))
        wavs, sr = self.model.generate_voice_clone(
            text=[stress.with_accents(as_said(t)) if accents else as_said(t) for t in texts],
            language=[LANGUAGE] * len(texts),
            voice_clone_prompt=self.prompt(voice) * len(texts),
            max_new_tokens=max_tokens(texts),
        )
        return [w if plausible(w, sr, t) else None for w, t in zip(wavs, texts)], sr


# ---------------------------------------------------------------- previous packs


def retakes():
    """The recordings that stress a word wrongly (stress.py check --retake): key -> CRC of the file to replace."""
    return json.loads(stress.RETAKE.read_text()) if stress.RETAKE.exists() else {}


def kept_files(previous: Path, items, sigs):
    """Files of earlier packs still valid: the line is still in the course, its voice is unchanged and it is not to be recorded again."""
    kept, again = {}, retakes()
    if not previous or not previous.exists():
        return kept
    for manifest in previous.glob("*/manifest.json"):
        try:
            data = json.loads(manifest.read_text())
        except ValueError:
            continue
        old, stale = data.get("voices", {}), set(data.get("stale", []))
        for f in manifest.parent.glob("*.m4a"):
            item = items.get(f.stem)
            if item and f.stem not in stale and old.get(item[1]) == sigs.get(item[1]) and (
                f.stem not in again or again[f.stem] != zlib.crc32(f.read_bytes())
            ):
                kept[f.stem] = f
    return kept


# ---------------------------------------------------------------- commands


def cmd_list(args):
    lines = collect_all(args.voices)
    from collections import Counter

    count, chars = Counter(), Counter()
    for _, (t, v) in lines.items.items():
        count[v] += 1
        chars[v] += len(t)
    for v in sorted(count):
        print(f"{v} {VOICE_DEFS[v]['name']:<14} {count[v]:>6} lines {chars[v]:>8} characters  -> {pack_of(v)}")
    print(f"{len(lines.items)} lines, {sum(chars.values())} characters", file=sys.stderr)


def cmd_design(args):
    """Designs a reference clip for every voice whose description changed, then renders the Settings sample of each."""
    refs = Path(args.refs)
    refs.mkdir(parents=True, exist_ok=True)
    index_file = refs / "refs.json"
    index = json.loads(index_file.read_text()) if index_file.exists() else {}
    voices = collect_all(args.voices).voices()
    todo = [v for v in voices if index.get(v) != design_signature(v) or not (refs / f"{v}.wav").exists()]
    candidates_dir = Path(args.preview or refs) / "candidates"
    candidates = []
    print(f"designing {len(todo)} of {len(voices)} voices: {' '.join(todo)}", file=sys.stderr)
    if todo:
        import soundfile as sf

        model = None
        for v in todo:
            d = VOICE_DEFS[v]
            if d.get("reference"):
                (refs / f"{v}.wav").write_bytes((REFS_DIR / d["reference"]).read_bytes())
            else:
                model = model or load_model(DESIGN_MODEL)
                # Candidate 1 is the voice; with --candidates N, N-1 alternatives (other seeds) go to the preview to choose from.
                for k in range(1, max(1, args.candidates) + 1):
                    for attempt in range(4):
                        seed((d["seed"] + 1000 * (k - 1)) * 101 + attempt)
                        wavs, sr = model.generate_voice_design(
                            text=REFERENCE_TEXT, instruct=d["describe"], language=LANGUAGE, max_new_tokens=max_tokens([REFERENCE_TEXT])
                        )
                        if plausible(wavs[0], sr, REFERENCE_TEXT):
                            break
                    target = refs / f"{v}.wav" if k == 1 else candidates_dir / f"{v}-{k}.wav"
                    target.parent.mkdir(parents=True, exist_ok=True)
                    sf.write(target, trim(wavs[0], sr), sr)
                    if k > 1:
                        candidates.append((v, k, target))
            index[v] = design_signature(v)
            index_file.write_text(json.dumps(index, indent=1))
            print(f"designed {v} ({d['name']})", file=sys.stderr)
        del model
    if args.preview:
        preview = Path(args.preview)
        preview.mkdir(parents=True, exist_ok=True)
        cloner = Cloner(args.base_model, refs)
        demo = args.demo_text or "Scusi, sa dov'è la stazione? Devo prendere il treno delle cinque per Firenze, ma mi sono perso."
        for v in voices:
            name = re.sub(r"[^a-z]+", "-", VOICE_DEFS[v]["name"].lower()).strip("-")
            for label, text in (("sample", SAMPLE), ("demo", demo)):
                wavs, sr = cloner.speak(v, [text])
                if wavs[0] is None:
                    wavs, sr = cloner.speak(v, [text], salt=1)
                if wavs[0] is not None:
                    (preview / f"{v}-{name}-{label}.m4a").write_bytes(encode(finish([wavs[0]], sr), sr))
            (preview / f"{v}-{name}-reference.wav").write_bytes((refs / f"{v}.wav").read_bytes())
        # Alternatives for redesigned voices: the same sample line in each candidate voice.
        for v, k, ref in candidates:
            import soundfile as sf

            audio, sr0 = sf.read(ref, dtype="float32")
            prompt = cloner.model.create_voice_clone_prompt(ref_audio=(audio, sr0), ref_text=REFERENCE_TEXT, x_vector_only_mode=False)
            name = re.sub(r"[^a-z]+", "-", VOICE_DEFS[v]["name"].lower()).strip("-")
            cloner.prompts[f"{v}-{k}"] = prompt
            wavs, sr = cloner.speak(f"{v}-{k}", [SAMPLE])
            if wavs[0] is not None:
                (candidates_dir / f"{v}-{name}-option{k}-sample.m4a").write_bytes(encode(finish([wavs[0]], sr), sr))
            ref.rename(candidates_dir / f"{v}-{name}-option{k}-reference.wav")
        print(f"preview in {preview}", file=sys.stderr)


def repair(takes, items, cloner, out: Path, sr, deadline):
    """Listens to what was just recorded and records again, up to REPAIRS times (a FEW sentences: REPAIRS_OF_FEW), every
    sentence with a word stressed wrongly. The best takes are kept."""
    import numpy as np
    import soundfile as sf

    def heard(samples, said=None):
        """How sure each of [samples] sounds; [said] gives their texts when they are not whole chunks."""
        name = lambda u: "-".join(str(x) for x in u)
        recordings = {}
        for u, w in samples.items():
            wav = io.BytesIO()
            sf.write(wav, w, sr, format="WAV")
            recordings[name(u)] = wav.getvalue()
        scores = stress.listen(recordings, {name(u): said[u] if said else chunks(items[u[0]][0])[u[1]] for u in samples})
        return {u: stress.worst(scores.get(name(u))) for u in samples}

    def in_a_row(parts):
        """The sentences of one chunk after one another, with the breath the voice takes between them."""
        breath = np.zeros(int(0.28 * sr), dtype=np.float32)
        return np.concatenate([x for i, p in enumerate(parts) for x in ((breath, trim(p, sr)) if i else (trim(p, sr),))])

    try:
        score = heard(takes)
        first = sum(s < stress.SURE for s in score.values())
        # A chunk of several sentences is repaired sentence by sentence: read again as a whole, it would stress some
        # other word wrongly just as easily. (key, chunk, sentence) -> its text, best take and score.
        texts, best, points = {}, {}, {}
        for c in (c for c in takes if score[c] < stress.SURE):
            parts = sentences(chunks(items[c[0]][0])[c[1]])
            for n, t in enumerate(parts):
                texts[(*c, n)] = t
                if len(parts) == 1:
                    best[(*c, n)], points[(*c, n)] = takes[c], score[c]
        for attempt in range(1, REPAIRS_OF_FEW + 1):
            wrong = sorted((u for u in texts if points.get(u, -99.0) < stress.SURE), key=lambda u: (items[u[0]][1], len(texts[u])))
            if not wrong or (attempt > REPAIRS and len(wrong) > FEW) or time.time() > deadline:
                break
            print(f"stress, take {attempt}: {len(wrong)} of {len(texts)} sentences to record again", file=sys.stderr)
            fresh = {}
            for voice, group in itertools.groupby(wrong, key=lambda u: items[u[0]][1]):
                group = list(group)
                for at in range(0, len(group), 3):
                    if time.time() > deadline:
                        break
                    batch = group[at : at + 3]
                    wavs, _ = cloner.speak(voice, [texts[u] for u in batch], salt=100 + attempt, accents=attempt % REPAIRS != 0)
                    fresh.update({u: np.asarray(w, dtype=np.float32) for u, w in zip(batch, wavs) if w is not None})
            for u, s in (heard(fresh, texts) if fresh else {}).items():
                if u not in best or s > points[u]:
                    best[u], points[u] = fresh[u], s
        changed = set()
        for c in {u[:2] for u in texts}:
            units = sorted(u for u in texts if u[:2] == c)
            if all(u in best for u in units) and min(points[u] for u in units) > score[c]:
                score[c], takes[c] = min(points[u] for u in units), in_a_row([best[u] for u in units])
                changed.add(c[0])
        for k in changed:
            parts = [takes[(k, i)] for i in range(len(chunks(items[k][0]))) if (k, i) in takes]
            if len(parts) == len(chunks(items[k][0])):
                (out / f"{k}.m4a").write_bytes(encode(finish(parts, sr), sr))
        print(f"stress: {first} chunks were wrong, {sum(s < stress.WRONG for s in score.values())} still are", file=sys.stderr)
    except Exception as ex:  # the lines are recorded; a failed check must not lose them
        print(f"stress not checked: {ex}", file=sys.stderr)


def cmd_render(args):
    import numpy as np

    refs = Path(args.refs)
    lines = collect_all(args.voices)
    items = lines.items
    sigs = {v: signature(v, args.base_model) for v in lines.voices()}
    kept = kept_files(Path(args.previous) if args.previous else None, items, sigs)
    index, total = (int(x) for x in args.shard.split("/"))
    order = {v: i for i, v in enumerate("abcdefghijklmnopqrstuvwxyz")}
    todo = [
        (k, t, v) for k, (t, v) in items.items()
        if k not in kept and int(k[:8], 16) % total == index
    ]
    todo.sort(key=lambda x: (order.get(x[2], 99), x[0]))
    if args.limit:
        todo = todo[: args.limit]
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    print(f"shard {index}/{total}: {len(kept)} lines kept from earlier packs, {len(todo)} to render "
          f"({sum(len(t) for _, t, _ in todo)} characters)", file=sys.stderr)
    if not todo:
        return
    # The last part of the time is for hearing the lines and repairing them.
    start = time.time()
    deadline = start + args.deadline_minutes * 60 * 0.8
    cloner = Cloner(args.base_model, refs)
    started, done_chars, skipped = time.time(), 0, 0
    takes = {}  # (key, chunk) -> samples, for the lines with words that are easily stressed wrongly
    for voice, group in itertools.groupby(todo, key=lambda x: x[2]):
        group = list(group)
        pieces = {}  # (key, index) -> samples
        jobs = [(k, i, c) for k, t, _ in group for i, c in enumerate(chunks(t))]
        need = {k: len(chunks(t)) for k, t, _ in group}
        jobs.sort(key=lambda j: len(j[2]))
        sr = SAMPLE_RATE_OUT
        pos = 0
        while pos < len(jobs):
            if time.time() > deadline:
                print("deadline reached: the next run carries on from here", file=sys.stderr)
                break
            # Batches of similar length; fewer items when the lines are long.
            size = max(1, min(args.batch, int(args.batch_chars / max(1, len(jobs[pos][2])))))
            batch = jobs[pos : pos + size]
            pos += size
            try:
                wavs, sr = cloner.speak(voice, [c for _, _, c in batch])
            except Exception as ex:  # one bad batch must not stop the pack
                print(f"batch failed ({ex}); retrying one by one", file=sys.stderr)
                wavs = [None] * len(batch)
            for (k, i, c), w in zip(batch, wavs):
                attempt = 1
                while w is None and attempt <= 2:
                    try:
                        w = cloner.speak(voice, [c], salt=attempt)[0][0]
                    except Exception as ex:
                        print(f"failed {c!r}: {ex}", file=sys.stderr)
                    attempt += 1
                if w is None:
                    skipped += 1
                    print(f"skipped {c!r} in {voice}", file=sys.stderr)
                    need.pop(k, None)
                    continue
                pieces[(k, i)] = w
                if stress.available() and stress.early_words(items[k][0]):
                    takes[(k, i)] = np.asarray(w, dtype=np.float32)
                done_chars += len(c)
                if k in need and all((k, j) in pieces for j in range(need[k])):
                    parts = [pieces.pop((k, j)) for j in range(need.pop(k))]
                    (out / f"{k}.m4a").write_bytes(encode(finish(parts, sr), sr))
            elapsed = time.time() - started
            print(f"{voice}: {pos}/{len(jobs)} chunks, {done_chars / max(elapsed, 1):.1f} characters/s", file=sys.stderr)
        else:
            continue
        break
    if takes:
        repair(takes, items, cloner, out, sr, start + args.deadline_minutes * 60)
    print(f"shard done: {len(list(out.glob('*.m4a')))} files, {skipped} skipped", file=sys.stderr)


def cmd_publish(args):
    lines = collect_all(args.voices)
    items = lines.items
    sigs = {v: signature(v, args.base_model) for v in lines.voices()}
    files = kept_files(Path(args.previous) if args.previous else None, items, sigs)
    for f in Path(args.shards).glob("**/*.m4a"):
        if f.stem in items:
            files[f.stem] = f
    # While a new voice or model is rendered over several runs, a line not yet redone keeps its older
    # recording so the app still plays it; "stale" in the manifest makes the next run redo it.
    stale = set()
    if args.previous:
        for f in Path(args.previous).glob("voicepack*/*.m4a"):
            if f.stem in items and f.stem not in files:
                files[f.stem] = f
                stale.add(f.stem)
    print(f"{len(stale)} lines keep an older recording until they are rendered again", file=sys.stderr)
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    packs = {}
    for k, f in files.items():
        packs.setdefault(pack_of(items[k][1]), []).append((k, f))
    # Lines no longer in the course stay in their pack for one more run, because an app that is not yet updated
    # may still ask for them; the manifest names them as "old". The run after that moves them out into
    # retired-<date>.zip, which no app downloads, so the packs do not grow with every change. --prune does so at once.
    old, retired = {}, []
    if args.previous:
        for d in Path(args.previous).iterdir():
            if not (d.is_dir() and d.name.startswith("voicepack")):
                continue
            manifest = d / "manifest.json"
            was_old = set(json.loads(manifest.read_text()).get("old", [])) if manifest.exists() else set()
            for f in d.glob("*.m4a"):
                if f.stem in items:
                    continue
                if args.prune or f.stem in was_old:
                    retired.append((d.name, f))
                else:
                    packs.setdefault(d.name + ".zip", []).append((f.stem, f))
                    old.setdefault(d.name + ".zip", []).append(f.stem)
    print(f"{sum(map(len, old.values()))} lines kept for older app versions, {len(retired)} retired", file=sys.stderr)
    if retired:
        with zipfile.ZipFile(out / f"retired-{time.strftime('%Y%m%d-%H%M')}.zip", "w", zipfile.ZIP_STORED) as z:
            for pack, f in retired:
                z.write(f, f"{pack}/{f.name}")
    for pack in sorted({pack_of(v) for v in lines.voices()}):
        members = sorted(packs.get(pack, []))
        voices = {v: sigs[v] for v in lines.voices() if pack_of(v) == pack}
        wanted = sum(1 for _, v in items.values() if pack_of(v) == pack)
        manifest = {"voices": voices, "count": len(members), "wanted": wanted,
                    "names": {v: VOICE_DEFS[v]["name"] for v in voices},
                    "stale": sorted(k for k, _ in members if k in stale), "old": sorted(old.get(pack, []))}
        # Stored, not compressed: the app updates a voice by cutting only the new lines out of the zip (RemoteZip.kt).
        with zipfile.ZipFile(out / pack, "w", zipfile.ZIP_STORED) as z:
            for k, f in members:
                z.write(f, f"{k}.m4a")
            z.writestr("manifest.json", json.dumps(manifest, indent=1))
        size = (out / pack).stat().st_size / 1e6
        print(f"{pack}: {len(members)}/{wanted} lines, {size:.1f} MB", file=sys.stderr)


def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest="cmd", required=True)

    def common(p):
        p.add_argument("--voices", type=lambda s: [c for c in s.split(",") if c] or None, default=None,
                       help="comma-separated optional voices to include (default: all in voices.json)")
        p.add_argument("--base-model", default=DEFAULT_BASE_MODEL)

    p = sub.add_parser("list")
    common(p)
    p = sub.add_parser("design")
    common(p)
    p.add_argument("--refs", required=True)
    p.add_argument("--preview")
    p.add_argument("--demo-text")
    p.add_argument("--candidates", type=int, default=1, help="design N options for each new voice, to choose from")
    p = sub.add_parser("render")
    common(p)
    p.add_argument("--refs", required=True)
    p.add_argument("--previous")
    p.add_argument("--out", required=True)
    p.add_argument("--shard", default="0/1")
    p.add_argument("--deadline-minutes", type=float, default=330)
    p.add_argument("--batch", type=int, default=8)
    p.add_argument("--batch-chars", type=int, default=700)
    p.add_argument("--limit", type=int, default=0)
    p = sub.add_parser("publish")
    common(p)
    p.add_argument("--previous")
    p.add_argument("--shards", required=True)
    p.add_argument("--out", required=True)
    p.add_argument("--prune", action="store_true", help="move lines that are no longer in the course out of the packs at once")
    args = ap.parse_args()
    if args.voices:
        unknown = [v for v in args.voices if v not in VOICE_DEFS]
        if unknown:
            ap.error(f"unknown voices: {unknown}")
    {"list": cmd_list, "design": cmd_design, "render": cmd_render, "publish": cmd_publish}[args.cmd](args)


if __name__ == "__main__":
    main()
