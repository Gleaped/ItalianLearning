#!/usr/bin/env bash
# Downloads the published voice packs and unpacks each into its own folder under $1,
# so render_pack.py can keep every line that is already rendered with an unchanged voice.
set -euo pipefail
dest="$1"
mkdir -p "$dest"
gh release download voicepack -p 'voicepack*.zip' -D "$dest/zips" || { echo "no earlier packs"; exit 0; }
for z in "$dest"/zips/*.zip; do
  name="$(basename "$z" .zip)"
  mkdir -p "$dest/$name"
  unzip -o -q "$z" -d "$dest/$name"
  rm "$z"
done
