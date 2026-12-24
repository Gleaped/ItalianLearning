#!/usr/bin/env bash
# Downloads the published voice packs and unpacks each into its own folder under $1,
# so render_pack.py can keep every line that is already rendered with an unchanged voice.
set -euo pipefail
dest="$1"
mkdir -p "$dest"

# Only a release that really holds no packs means starting from nothing. When GitHub does not answer the run
# stops here: publishing without the earlier packs would replace them with the few new lines.
published() {
  gh api --paginate "repos/$GITHUB_REPOSITORY/releases?per_page=100" --jq '.[] | select(.tag_name == "voicepack") | .assets[].name' | { grep -E '^voicepack.*\.zip$' || true; }
}
for try in 1 2 3 4; do
  if packs="$(published)"; then
    [ -n "$packs" ] || { echo "no earlier packs"; exit 0; }
    if gh release download voicepack -p 'voicepack*.zip' -D "$dest/zips" --clobber; then break; fi
  fi
  [ "$try" -lt 4 ] || { echo "the earlier packs could not be fetched"; exit 1; }
  sleep $((try * 20))
done

for z in "$dest"/zips/*.zip; do
  name="$(basename "$z" .zip)"
  mkdir -p "$dest/$name"
  unzip -o -q "$z" -d "$dest/$name"
  rm "$z"
done
