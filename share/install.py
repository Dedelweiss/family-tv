#!/usr/bin/env python3
"""Installs the family home screen on a Fire TV, from a Mac, a Windows PC or Linux.

  python3 install.py                       install or update, with a few questions
  python3 install.py --send FILE           send places.txt, voyage.txt or gages.txt (see the examples folder)
  python3 install.py --remove              give the TV back its Amazon home screen

Made to live beside family-tv.apk, tools/ and debloat/ (share/pack.sh puts them together).
"""
import json
import os
import pathlib
import re
import subprocess
import sys
import tempfile
import urllib.parse
import urllib.request
import venv

HERE = pathlib.Path(__file__).resolve().parent
ENV = HERE / '.venv'
APK = HERE / 'family-tv.apk'
IP = HERE / '.tv-ip'
MARK = HERE / '.home'  # the Home button was wanted
PKG = 'com.ivantrj.glasslauncher'
SERVICE = f'{PKG}/{PKG}.HomeButtonService'
AMAZON = ('com.amazon.tv.launcher', 'com.amazon.firehomestarter')
FILES = ('places.txt', 'voyage.txt', 'gages.txt')
ALBUM = r'https://photos\.icloud\.com/shared/album/[\w\-#%./?=&]+'


def ensure_helper():
    """adb-shell in a folder of its own, then the same script again with it."""
    python = ENV / ('Scripts/python.exe' if os.name == 'nt' else 'bin/python')
    if pathlib.Path(sys.prefix).resolve() == ENV.resolve():
        return
    ready = python.exists() and subprocess.run([python, '-c', 'import adb_shell'], capture_output=True).returncode == 0
    if not ready:
        print("Préparation (une seule fois, environ une minute)…")
        venv.create(ENV, with_pip=True, clear=True)
        if subprocess.run([python, '-m', 'pip', 'install', '-q', '--disable-pip-version-check', 'adb-shell==0.4.4']).returncode:
            sys.exit("L'outil qui parle à la télé ne s'est pas installé. Vérifiez la connexion Internet, puis relancez.")
    sys.exit(subprocess.run([python, __file__, *sys.argv[1:]]).returncode)


def yes(question, usual):
    answer = input(f"{question} [{'O/n' if usual else 'o/N'}] ").strip().lower()
    return usual if not answer else answer[0] in 'oy'


# ---------------------------------------------------------------- the TV

class Tv:
    def __init__(self, tool):
        self.tool = tool
        self.device = tool.connect()

    def shell(self, command):
        return (self.tool.shell(self.device, command) or '').replace('\r', '').strip()

    def push(self, local, remote):
        self.tool.push(self.device, str(local), remote)

    def put(self, local, name):
        """Into the private folder of the app."""
        self.push(local, f'/data/local/tmp/{name}')
        self.shell(f"run-as {PKG} sh -c 'mkdir -p files && cat > files/{name}' < /data/local/tmp/{name}")
        self.shell(f'rm /data/local/tmp/{name}')

    def write(self, text, name):
        with tempfile.TemporaryDirectory() as folder:
            path = pathlib.Path(folder) / name
            path.write_text(text, encoding='utf-8')
            self.put(path, name)

    def open(self):
        self.shell(f'am start -n {PKG}/.HomeActivity --ez reload true')


def reach():
    known = IP.read_text().strip() if IP.exists() else ''
    print("\nSur la télé : Paramètres > Ma Fire TV > À propos > Réseau. L'adresse IP ressemble à 192.168.1.23.")
    while True:
        ip = input(f"Adresse IP de la télé{f' [{known}]' if known else ''} : ").strip().replace(',', '.') or known
        if re.fullmatch(r'\d{1,3}(\.\d{1,3}){3}', ip):
            break
        print("Il faut quatre nombres séparés par des points.")
    os.environ['TV_IP'] = ip
    sys.path.insert(0, str(HERE / 'tools'))
    import tv as tool
    print("Connexion… Si la télé demande « Autoriser le débogage USB ? », cochez « Toujours autoriser » puis OK.")
    try:
        tv = Tv(tool)
    except Exception as e:  # refused, asleep, wrong address: the same three things to check
        sys.exit(f"""La télé ne répond pas ({type(e).__name__}). À vérifier :
  - elle est allumée, sur le même Wi-Fi que cet ordinateur ;
  - Paramètres > Ma Fire TV > Options pour les développeurs > Débogage ADB est activé ;
  - l'adresse IP est la bonne. Puis relancez.""")
    IP.write_text(ip + '\n')
    return tv


def install(tv):
    print("Envoi de l'application (une à trois minutes)…")
    tv.push(APK, '/data/local/tmp/family-tv.apk')
    result = tv.shell('pm install -r -g /data/local/tmp/family-tv.apk 2>&1')
    tv.shell('rm /data/local/tmp/family-tv.apk')
    if 'INCOMPATIBLE' in result:
        sys.exit("Une autre version (Glass d'origine, par exemple) est déjà là. Retirez-la d'abord : python3 install.py --remove")
    if 'Success' not in result:
        sys.exit(f"La télé a refusé l'application : {result[-300:]}")
    tv.shell(f'pm grant {PKG} android.permission.ACCESS_FINE_LOCATION')  # the name of the Wi-Fi
    tv.shell(f'cmd notification allow_listener {PKG}/{PKG}.MediaListener')  # the music being played
    print("Application installée.")


# ---------------------------------------------------------------- the settings

def find(name):
    """The rows of the TV: name|latitude|longitude|zone. Open-Meteo only receives the name."""
    url = 'https://geocoding-api.open-meteo.com/v1/search?count=1&language=fr&name=' + urllib.parse.quote(name)
    try:
        with urllib.request.urlopen(url, timeout=15) as answer:
            found = json.load(answer).get('results')
    except (OSError, ValueError):
        print("  La recherche de villes ne répond pas : elles se choisissent aussi sur la télé.")
        return None
    if not found:
        print(f"  « {name} » : introuvable.")
        return None
    town = found[0]
    print(f"  {town['name']} ({', '.join(filter(None, (town.get('admin1'), town.get('country'))))})")
    return f"ville|{town['name'].replace('|', ' ')}|{town['latitude']:.3f}|{town['longitude']:.3f}|{town['timezone']}"


def settings(tv):
    print("\nQuelques réglages. Entrée pour passer : tout se change ensuite sur la télé, dans Ambiance.")
    names = [n.strip() for n in input("Vos villes, la vôtre en premier, séparées par des virgules (six au plus) : ").split(',') if n.strip()]
    rows = list(filter(None, map(find, names[:6])))
    if rows and yes("  C'est bien ça ?", True):
        own = HERE / 'places.txt'
        games = [line for line in own.read_text(encoding='utf-8').splitlines() if line.startswith(('jeu|', 'pont|'))] if own.exists() else []
        own.write_text('\n'.join(rows + games) + '\n', encoding='utf-8')
        send_places(tv, own)
    link = input("Lien d'un album partagé iCloud (avec « Public Website » activé) : ").strip()
    if link and not re.fullmatch(ALBUM, link):
        print("  Ce n'est pas un lien d'album partagé iCloud : laissé de côté.")
    elif link:
        tv.write(link + '\n', 'album.txt')


def send_places(tv, local):
    """The cities chosen on the TV give way to the file. Stopping the app switches its Home button off: put back after."""
    tv.put(local, 'places.txt')
    before = services(tv)
    tv.shell(f'am force-stop {PKG}')
    tv.shell(f"run-as {PKG} sed -i '/name=\"cities\"/d' shared_prefs/glass.xml")
    if SERVICE in before:
        listen(tv, before)


def listen(tv, names):
    tv.shell(f"settings put secure enabled_accessibility_services '{':'.join(names)}'")
    tv.shell('settings put secure accessibility_enabled 1')


def services(tv):
    now = tv.shell('settings get secure enabled_accessibility_services')
    return [s for s in now.split(':') if s and s != 'null']


def make_home(tv):
    tv.shell(f'cmd package set-home-activity {PKG}/.HomeActivity')
    tv.shell(f'pm disable-user --user 0 {AMAZON[0]} 2>&1')  # refused by Fire OS 8: the service below does it
    listen(tv, [s for s in services(tv) if s != SERVICE] + [SERVICE])
    MARK.touch()
    print("Le bouton Accueil ouvre maintenant votre écran.")


def packages(everything):
    """The telemetry and the ads of Amazon; {everything}: also what only one household chose to switch off."""
    wanted, out = everything, []
    for line in (HERE / 'debloat/disable-list.txt').read_text(encoding='utf-8').splitlines():
        if line.startswith('## '):
            wanted = everything or line.startswith('## Amazon')
        elif wanted and line and not line.startswith('#'):
            out.append(line.strip())
    return out


def quiet(tv):
    off = sum('new state: disabled' in tv.shell(f'pm disable-user --user 0 {p} 2>&1') for p in packages(False))
    print(f"{off} services de publicité et de pistage coupés. « --remove » les rallume.")


# ---------------------------------------------------------------- what can be asked

def run_install():
    if not APK.exists():
        sys.exit("family-tv.apk manque à côté de ce script : décompressez toute l'archive, puis relancez.")
    tv = reach()
    model, version = tv.shell('getprop ro.product.model'), tv.shell('getprop ro.build.version.sdk')
    if not version.isdigit() or int(version) < 30:
        sys.exit(f"Cette télé ({model}) est trop ancienne : il faut Fire OS 8 ou plus récent.")
    print(f"Connecté à {model}.")
    known = 'package:' in tv.shell(f'pm path {PKG}')
    is_home = SERVICE in services(tv) or MARK.exists()
    install(tv)
    if known and is_home:
        make_home(tv)  # an update, or an app stopped by hand, may have switched the button off
    if not known or yes("Refaire les réglages ?", False):
        settings(tv)
        if yes("Ouvrir cet écran avec le bouton Accueil, à la place de celui d'Amazon ?", True):
            make_home(tv)
        if yes("Couper aussi les publicités et le pistage d'Amazon ? (réversible)", False):
            quiet(tv)
    tv.open()
    print("\nC'est prêt. Sur la télé : Ambiance pour les villes, les photos et la famille ; Jeux pour jouer avec les téléphones."
          "\nSpotify, un mot écrit de loin, la balade dans les rues : Ambiance > Options, la télé vous guide.")


def run_send(path):
    local = pathlib.Path(path)
    if local.name not in FILES or not local.is_file():
        sys.exit(f"Fichiers possibles : {', '.join(FILES)}. Des modèles sont dans le dossier examples.")
    tv = reach()
    if local.name == 'places.txt':
        send_places(tv, local)
    else:
        tv.put(local, local.name)
    tv.open()
    print(f"{local.name} est sur la télé.")


def run_remove():
    tv = reach()
    if not yes("Remettre l'accueil d'Amazon et désinstaller celui-ci (classements et réglages compris) ?", False):
        return
    for package in (*packages(True), *AMAZON):
        if package in tv.shell(f'pm list packages -d {package}').replace('package:', '').split():
            tv.shell(f'pm enable --user 0 {package}')
    tv.shell(f'cmd package set-home-activity {AMAZON[0]}/.ui.HomeActivity_vNext')
    others = [s for s in services(tv) if s != SERVICE]
    if others:
        listen(tv, others)
    else:
        tv.shell('settings delete secure enabled_accessibility_services')
        tv.shell('settings put secure accessibility_enabled 0')
    MARK.unlink(missing_ok=True)
    print("Désinstallation :", tv.shell(f'pm uninstall {PKG}') or 'faite')


def main():
    for stream in (sys.stdout, sys.stderr):
        stream.reconfigure(encoding='utf-8', errors='replace')
    args = sys.argv[1:]
    if args and args[0] not in ('--send', '--remove') or args[:1] == ['--send'] and len(args) != 2:
        sys.exit(__doc__)
    ensure_helper()
    if not args:
        run_install()
    elif args[0] == '--send':
        run_send(args[1])
    else:
        run_remove()


if __name__ == '__main__':
    try:
        main()
    except (KeyboardInterrupt, EOFError):
        sys.exit("\nArrêté.")
