#!/usr/bin/env bash
# Puts the Montreal Forced Aligner and its Italian model into $1, for stress.py (then set MFA_HOME=$1).
set -euo pipefail
home="$1"
models=https://github.com/MontrealCorpusTools/mfa-models/releases/download
mkdir -p "$home"
curl -fsSL https://conda.anaconda.org/conda-forge/linux-64/micromamba-2.0.5-0.tar.bz2 | tar -xj -C "$home" bin/micromamba
curl -fsSL -o "$home/italian.zip" "$models/acoustic-italian_cv-v2.0.0/italian_cv.zip"
curl -fsSL -o "$home/italian.dict" "$models/dictionary-italian_cv-v2.0.0/italian_cv.dict"
MAMBA_ROOT_PREFIX="$(realpath "$home")/mamba" "$home/bin/micromamba" create -y -q -p "$(realpath "$home")/env" -c conda-forge montreal-forced-aligner python=3.11
