#!/usr/bin/env python3
"""Measures the recordings of "Frase o domanda" (assets/sounds/pairs.json) and keeps the ones that sound right.

"Parte domani." and "Parte domani?" differ only in their melody, and a synthetic voice does not always raise a
question. For every pair and every talker (a to f) the question must rise at the end and the statement must fall;
the letters of the talkers who do both go into `talkers`, one string per pair, and the app uses only those.

  python3 tools/audio/check_melody.py build/packs/voicepack.zip            # only shows the result
  python3 tools/audio/check_melody.py build/packs/voicepack.zip --write    # also writes pairs.json

The measure is Melody.kt, number for number. Needs numpy and ffmpeg.
"""
import argparse
import json
import subprocess
import zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np

from render_pack import ASSETS, key

PAIRS = ASSETS / "sounds" / "pairs.json"
CONTRAST = "domanda"
TALKERS = "abcdef"
RATE = 8_000
MIN_HZ, MAX_HZ = 65, 480
MIN_VOICED, TAIL = 25, 8
QUIET, CERTAIN, NEARLY = 0.12, 0.55, 0.9
CLEAR_RISE, CLEAR_FALL = 3.0, -3.0


def decode(data: bytes) -> np.ndarray:
    # An m4a keeps its index at the end, so ffmpeg needs a file it can seek in.
    raw = subprocess.run(
        ["ffmpeg", "-v", "error", "-f", "mp4", "-i", "cache:pipe:0", "-f", "f32le", "-ac", "1", "-ar", str(RATE), "-"],
        input=data, capture_output=True, check=True,
    ).stdout
    return np.frombuffer(raw, dtype=np.float32).astype(np.float64)


def pitches(x: np.ndarray) -> np.ndarray:
    """The pitch of each hundredth of a second in Hz; 0 where there is no voice."""
    shortest, longest = RATE // MAX_HZ, RATE // MIN_HZ
    window, hop = longest * 2, RATE // 100
    if len(x) < window + longest:
        return np.zeros(0)
    starts = np.arange((len(x) - window - longest) // hop + 1) * hop
    frames = np.lib.stride_tricks.sliding_window_view(x, window)
    here = frames[starts]
    energy = (here ** 2).sum(1)
    scores = np.zeros((len(starts), longest + 1))
    for lag in range(shortest, longest + 1):
        there = frames[starts + lag]
        scores[:, lag] = (here * there).sum(1) / np.sqrt(energy * (there ** 2).sum(1) + 1e-12)
    loud = np.sqrt((x ** 2).mean())
    raw = np.zeros(len(starts))
    for f, s in enumerate(scores):
        if np.sqrt(energy[f] / window) < loud * QUIET or s.max() < CERTAIN:
            continue
        for lag in range(shortest + 1, longest):
            if s[lag] >= s.max() * NEARLY and s[lag] >= s[lag - 1] and s[lag] >= s[lag + 1]:
                raw[f] = RATE / lag
                break
    out = np.zeros(len(raw))
    for i in range(len(raw)):
        around = np.sort([v for v in raw[max(0, i - 2):i + 3] if v > 0])
        if raw[i] > 0 and len(around) >= 3:
            out[i] = around[len(around) // 2]
    return out


def end(x: np.ndarray) -> str:
    voiced = pitches(x)
    voiced = voiced[voiced > 0]
    if len(voiced) < MIN_VOICED:
        return "?"
    middle = np.sort(voiced)[len(voiced) // 2]
    tail = np.sort(12 * np.log2(voiced[-TAIL:] / middle))
    last = tail[len(tail) // 2]
    return "rises" if last >= CLEAR_RISE else "falls" if last <= CLEAR_FALL else "level"


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("pack", type=Path)
    parser.add_argument("--write", action="store_true", help="write the talkers into pairs.json")
    args = parser.parse_args()

    raw = PAIRS.read_text(encoding="utf-8")
    data = json.loads(raw)
    contrasts = data["contrasts"] if isinstance(data, dict) else data
    contrast = next(c for c in contrasts if c["id"] == CONTRAST)
    with zipfile.ZipFile(args.pack) as pack:
        names = {Path(n).stem: n for n in pack.namelist()}
        clips = {}
        for pair in contrast["pairs"]:
            for text in pair:
                for t in TALKERS:
                    if key(text, t) in names:
                        clips[text, t] = pack.read(names[key(text, t)])
    if not clips:
        raise SystemExit("None of the pairs is in this pack yet.")
    with ThreadPoolExecutor() as pool:
        ends = dict(zip(clips, pool.map(lambda c: end(decode(c)), clips.values())))
    talkers = []
    for statement, question in contrast["pairs"]:
        good = "".join(t for t in TALKERS if ends.get((statement, t)) == "falls" and ends.get((question, t)) == "rises")
        talkers.append(good)
        print(f"{good or '-':7}{question}")
    print(f"{sum(map(bool, talkers))} of {len(talkers)} pairs can be used; {len(clips)} recordings measured.")
    if args.write:
        contrast["talkers"] = talkers
        PAIRS.write_text(json.dumps(data, ensure_ascii=False, indent=1) + ("\n" if raw.endswith("\n") else ""), encoding="utf-8")


if __name__ == "__main__":
    main()
