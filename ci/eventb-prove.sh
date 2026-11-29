#!/usr/bin/env bash
# Pack one Rodin zip per development under eventb/.
# A directory of Camille text is translated first. A directory that still
# holds a Rodin context is packed from those components. Proof files are
# not inputs: the Rodin job discharges them into the zip.
set -euo pipefail

root=$(cd "$(dirname "$0")/.." && pwd)
out=${1:?output directory}
mkdir -p "$out"
shopt -s nullglob
found=0

for dir in "$root"/eventb/*/; do
  name=$(basename "$dir")
  camille=("$dir"*.camille)
  if ((${#camille[@]})); then
    work=$(mktemp -d)
    python3 "$root/ci/camille_to_rodin.py" "$dir" "$work"
    (cd "$work" && zip -qr "$out/$name.zip" .)
    found=1
    continue
  fi
  sources=("$dir"*.buc "$dir"*.bum)
  if ((${#sources[@]})); then
    work=$(mktemp -d)
    cp "${sources[@]}" "$work/"
    (cd "$work" && zip -qr "$out/$name.zip" .)
    found=1
  fi
done

if ((found == 0)); then
  echo "no Event-B development under eventb/" >&2
  exit 1
fi
