#!/bin/sh
# Change Glass without rebuilding. Glass reloads immediately.
#   ./configure.sh dock com.stremio.one org.smarttube.beta com.spotify.tv.android com.netflix.ninja
#   ./configure.sh dock reset                 back to the order in res/values/config.xml
#   ./configure.sh hide org.videolan.vlc ...  hide apps from the grid (adds to the built-in list)
#   ./configure.sh hide reset                 show them again
#   ./configure.sh wallpaper ~/Pictures/x.jpg JPG or PNG, shown dimmed behind everything
#   ./configure.sh wallpaper none             back to pitch black
#   ./configure.sh album "https://photos.icloud.com/shared/album/..."   iCloud album (Public Website on)
#   ./configure.sh album none                 forget it and remove its photos from the TV
#   ./configure.sh trip voyage.txt            the journey shown by the Voyage tile ("none" removes it)
#   ./configure.sh places places.txt          cities of the home screen and towns of the games ("none" for the usual ones)
#   ./configure.sh spotify                    link a Spotify account: what it plays anywhere shows on the home screen
#   ./configure.sh spotify none               forget it
#   ./configure.sh relay https://…            new key for the notes written from far away (see relay/README.md)
#   ./configure.sh relay none                 forget the relay
#   ./configure.sh street ~/key.txt           Google Maps key for the walks of "Où est-ce ?" (see README), "none" forgets it
#   ./configure.sh gages my-dares.txt         dares of the goose game, one per line ("reset" for the built-in ones)
#   ./configure.sh voice record               record the storyteller of Loups-garous on this Mac, then send it
#   ./configure.sh voice send|reset           send voice/ to the TV, or go back to the usual storyteller
#   ./configure.sh apps                       list installed package names
# Files live in Glass's private folder and are written with run-as (works for debug builds).
set -e
DIR="$(cd "$(dirname "$0")" && pwd)"
TV="$DIR/tools/tv"
PKG=com.ivantrj.glasslauncher

# put <local-file> <name-in-files-dir>
put() {
  "$TV" push "$1" "/data/local/tmp/$2"
  "$TV" shell "run-as $PKG sh -c 'mkdir -p files && cat > files/$2' < /data/local/tmp/$2"
  "$TV" shell "rm /data/local/tmp/$2"
}
remove() { "$TV" shell "run-as $PKG rm -f files/$1"; }
reload() { "$TV" shell "am start -n $PKG/.HomeActivity --ez reload true" >/dev/null; echo "Glass reloaded."; }

TMP="${TMPDIR:-/tmp}/glass-config.$$"
trap 'rm -f "$TMP"' EXIT

case "$1" in
  dock|hide)
    file=dock.txt; [ "$1" = hide ] && file=hidden.txt
    shift
    if [ "$1" = reset ] || [ -z "$1" ]; then remove $file; else printf '%s\n' "$@" > "$TMP"; put "$TMP" $file; fi
    reload ;;
  wallpaper)
    "$TV" shell "run-as $PKG rm -f files/wallpaper.jpg files/wallpaper.png"
    if [ "$2" != none ]; then
      case "$2" in *.png|*.PNG) name=wallpaper.png ;; *) name=wallpaper.jpg ;; esac
      put "$2" $name
    fi
    reload ;;
  album)
    if [ "$2" = none ]; then remove album.txt; else
      case "$2" in https://photos.icloud.com/shared/album/*) ;; *) echo "Give the link copied from the shared album."; exit 1 ;; esac
      printf '%s\n' "$2" > "$TMP"; put "$TMP" album.txt
    fi
    reload ;;
  trip)
    if [ "$2" = none ]; then remove voyage.txt
    elif [ -f "$2" ]; then put "$2" voyage.txt
    else echo "Give the file of the journey (see README)."; exit 1; fi
    reload ;;
  places)
    if [ "$2" = none ]; then remove places.txt
    elif [ -f "$2" ]; then put "$2" places.txt
    else echo "Give the file of your places (see share/examples/places.txt)."; exit 1; fi
    reload ;;
  spotify)
    if [ "$2" = none ]; then remove spotify.json
    else ( umask 077; python3 "$DIR/tools/spotify.py" "$TMP" ) && put "$TMP" spotify.json; fi
    reload ;;
  relay)
    if [ "$2" = none ]; then remove relay.json
    else ( umask 077; python3 "$DIR/tools/relay.py" "$TMP" "$2" ) && put "$TMP" relay.json; fi
    reload ;;
  street)
    if [ "$2" = none ]; then remove street.txt
    elif [ -f "$2" ] && grep -Eqx 'AIza[A-Za-z0-9_-]{35}' "$2"; then put "$2" street.txt
    else echo "Give the file that holds the key, and nothing else."; exit 1; fi
    echo "Used from the next game." ;;
  gages)
    if [ "$2" = reset ]; then remove gages.txt
    elif [ -f "$2" ]; then put "$2" gages.txt
    else echo "Give a text file, one dare per line."; exit 1; fi
    echo "Used from the next goose game." ;;
  voice)
    case "$2" in
      record) exec python3 "$DIR/tools/voice/record.py" ;;
      send)
        [ -n "$(find "$DIR/voice" -name '*.m4a' 2>/dev/null)" ] || { echo "Nothing recorded yet: ./configure.sh voice record"; exit 1; }
        COPYFILE_DISABLE=1 tar -cf "$TMP" -C "$DIR" voice
        "$TV" push "$TMP" /data/local/tmp/voice.tar
        "$TV" shell "run-as $PKG sh -c 'mkdir -p files && cd files && rm -rf voice && tar -xf -' < /data/local/tmp/voice.tar"
        "$TV" shell "rm /data/local/tmp/voice.tar" ;;
      reset) "$TV" shell "run-as $PKG rm -rf files/voice" ;;
      *) echo "voice record, voice send or voice reset"; exit 1 ;;
    esac
    echo "Used from the next game." ;;
  apps)
    "$TV" shell "pm list packages" | sed 's/^package://' | sort ;;
  *)
    sed -n '2,22p' "$0"; exit 1 ;;
esac
