#!/bin/sh
# Builds the app and puts together the archive for friends: dist/family-tv.zip.
# Nothing of this household goes in: no places.txt, no journey, no album, no key, no address.
# The app must always be signed by the same Mac (~/.android/debug.keystore), or a TV refuses the update.
set -e
DIR="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$DIR/dist/family-tv"
(cd "$DIR/launcher" && ./gradlew -q testDebugUnitTest assembleDebug)
rm -rf "$OUT" "$OUT.zip"
mkdir -p "$OUT/tools" "$OUT/debloat"
cp "$DIR/launcher/app/build/outputs/apk/debug/app-debug.apk" "$OUT/family-tv.apk"
cp "$DIR/share/install.py" "$DIR/share/LISEZMOI.txt" "$DIR/LICENSE" "$OUT/"
cp -R "$DIR/share/examples" "$OUT/examples"
cp "$DIR/tools/tv.py" "$OUT/tools/"
cp "$DIR/debloat/disable-list.txt" "$OUT/debloat/"
(cd "$DIR/dist" && zip -qrX family-tv.zip family-tv -x '*.DS_Store')
echo "$OUT.zip"
