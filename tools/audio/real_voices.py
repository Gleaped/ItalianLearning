#!/usr/bin/env python3
"""Puts the chosen recordings of real people into the app (assets/voices/real) for Parole piccole and Prova d'orecchio.

The people read sentences aloud for FLEURS (Google, https://huggingface.co/datasets/google/fleurs, CC BY 4.0);
the Italian part is https://storage.googleapis.com/xtreme_translations/FLEURS102/it_it.tar.gz (2.6 GB).
A line of assets/practice/voci.txt reads `level | clip | sentence with [gap]`; a clip is w (woman) or m (man) and
the number of its file in FLEURS. The lines of orecchio.txt have no level and no gap.

  python3 tools/audio/real_voices.py <folder it_it of the unpacked archive>

Pauses at both ends are cut, the loudness is made even, and each recording is saved as Opus, about 3 kB a second.
Needs ffmpeg. A clip that is already there is left alone.
"""
import re
import subprocess
import sys
from pathlib import Path

ASSETS = Path(__file__).resolve().parent.parent.parent / "app" / "src" / "main" / "assets"
QUIET = "silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.12"


def main(folder: Path) -> None:
    files = {f.stem: f for f in folder.glob("audio/*/*.wav")}
    out = ASSETS / "voices" / "real"
    out.mkdir(parents=True, exist_ok=True)
    lists = [ASSETS / "practice" / name for name in ("voci.txt", "orecchio.txt")]
    clips = [m[1] for f in lists for m in re.finditer(r"^(?:\w\w \| )?([wm]\d+) \|", f.read_text(encoding="utf-8"), re.M)]
    for clip in clips:
        target = out / f"{clip}.ogg"
        if target.exists():
            continue
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", files[clip[1:]], "-af",
                        f"{QUIET},areverse,{QUIET},areverse,highpass=f=70,loudnorm=I=-18:TP=-2:LRA=11",
                        "-ar", "24000", "-ac", "1", "-c:a", "libopus", "-b:a", "24k", target], check=True)
    for old in out.glob("*.ogg"):
        if old.stem not in clips:
            old.unlink()
    print(len(clips), "clips,", sum(f.stat().st_size for f in out.glob("*.ogg")) // 1024, "kB")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
