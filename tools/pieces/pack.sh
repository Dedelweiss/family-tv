#!/bin/zsh
# Turns the rendered PNGs of the app into WebP, about six times lighter for the same look. Run after render.py.
cd "${0:h}/../../launcher/app/src/main/assets" || exit 1
for f in pieces/*.png(N) family/*.png(N); do print -r -- "$f"; done | xargs -P 6 -I{} sh -c 'cwebp -quiet -q 88 -alpha_q 95 -m 6 "$1" -o "${1%.png}.webp" && rm "$1"' _ {}
du -sh pieces family
