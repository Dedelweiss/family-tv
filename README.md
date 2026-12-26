# Fire TV Glass

**Your Fire TV, minus the ads and the tracking.**

**Tu veux l'installer chez toi ?** [Suis le tuto en français](#tuto).

Glass is a small, fast home screen for the Fire TV Stick, plus scripts that switch off
Amazon's telemetry, ad and preloaded packages over Wi-Fi. No root, nothing to sideload by
hand, and no new apps beyond the launcher.

[![Stock Fire TV home on the left, Glass on the right](docs/before-after.jpg)](docs/before-after.jpg)

**Everything is reversible.** Packages are disabled with `pm disable-user`, never uninstalled.
`./restore.sh` turns everything back on and gives Home back to Amazon's launcher.

<a id="tuto"></a>

## Tuto : l'installer chez toi

**C'est quoi ?** Un écran d'accueil pour ta Fire TV, sans les pubs d'Amazon : l'heure en grand, la météo de tes villes,
tes photos, un mot écrit au doigt depuis un téléphone, et vingt et un jeux où les téléphones servent de manettes.
C'est gratuit, sans compte à créer, et ça s'enlève avec une commande.

**Déjà installée ?** Voici [la dernière version et ce qui change](../../releases/latest). À partir de la 1.2, la télé prévient toute seule quand une nouvelle version sort.

[Il te faut](#tuto-besoin) · [1. La télé](#tuto-tele) · [2. L'ordinateur](#tuto-ordinateur) · [3. Les réglages](#tuto-reglages) · [4. Jouer](#tuto-jouer) · [5. Les options](#tuto-options) · [Ça coince ?](#tuto-aide)

<a id="tuto-besoin"></a>

### Il te faut

- Une **Fire TV sous Fire OS 8 ou plus récent**. L'installateur vérifie et te le dit si elle est trop ancienne.
- Un **ordinateur sur le même Wi-Fi** que la télé. Testé depuis un Mac ; Windows et Linux sont prévus, mais pas encore essayés.
- **Python 3**, à prendre sur [python.org](https://www.python.org/downloads/). Sur Windows, coche **Add python.exe to PATH** pendant l'installation.
- Le fichier **`family-tv.zip`**, dans les [**Releases**](../../releases/latest) de la page GitHub du projet, ou reçu de la personne qui te l'a conseillé.

L'ordinateur ne sert que pour l'installation. Ensuite, la télé se débrouille seule.

<a id="tuto-tele"></a>

### 1. Prépare la télé

Par défaut, une Fire TV refuse qu'un ordinateur lui envoie une application. On l'autorise :

1. Ouvre **Paramètres > Ma Fire TV > À propos**.
2. Clique **7 fois** sur le nom de l'appareil, jusqu'au message disant que tu es développeur.
3. Reviens en arrière, ouvre **Options pour les développeurs** et active **Débogage ADB**.
4. Dans **À propos > Réseau**, note l'**adresse IP**. Elle ressemble à `192.168.1.23`.

<a id="tuto-ordinateur"></a>

### 2. Lance l'installation

1. Décompresse `family-tv.zip`.
2. Ouvre un terminal dans le dossier `family-tv` :
   - **Mac** : ouvre **Terminal**, tape `cd` puis une espace, glisse le dossier dans la fenêtre et appuie sur Entrée.
   - **Windows** : clic droit dans le dossier, puis **Ouvrir dans le terminal**.
3. Tape la commande :

   | Mac ou Linux | Windows |
   |---|---|
   | `python3 install.py` | `py install.py` |

4. Donne l'adresse IP. La télé affiche **Autoriser le débogage USB ?** : coche **Toujours autoriser**, puis **OK**.
5. Réponds aux questions. Dans le doute, appuie sur Entrée :

   | Question | Ce que ça fait |
   |---|---|
   | Tes villes | Leur météo s'affiche sur l'accueil. Mets la tienne en premier, six au plus. |
   | Album partagé iCloud | Tes photos en fond d'écran. Entrée pour passer. |
   | Bouton Accueil | **Oui** : la touche Accueil ouvre cet écran au lieu de celui d'Amazon. |
   | Publicités et pistage | **Oui** : coupe les services de pub et de pistage d'Amazon. Réversible. |

Quand le terminal affiche **C'est prêt**, regarde la télé. Tu peux alors désactiver **Débogage ADB** ; il faudra le réactiver pour une mise à jour.

<a id="tuto-reglages"></a>

### 3. Mets-la à ton goût

Tout se passe dans **Ambiance**, en haut de l'accueil, ou avec la touche ☰ de la télécommande :

- **Villes** : **Ajouter ou retirer une ville**.
- **Photos** : **Ajouter depuis le téléphone**, puis scanne le QR code.
- **Mot** : **Écrire un mot**, scanne, dessine au doigt. La télé le réécrit trait par trait.
- **Famille** : **Ajouter ou retirer quelqu'un** choisit les petits personnages au pied de l'horloge.

- **Fêtes** : le décor suit le calendrier (Noël, Saint-Valentin, Pâques, 14 juillet, Halloween). **Essayer un décor** en montre un jusqu'à minuit.

Pour ranger les applications, appuie sur ☰ ou garde OK enfoncé sur l'une d'elles.

<a id="tuto-jouer"></a>

### 4. Joue

1. Ouvre **Jeux** et choisis un jeu.
2. Règle la partie si tu veux, puis **Jouer**.
3. Si le jeu se joue au téléphone, chacun scanne le QR code **sur le même Wi-Fi que la télé** et entre le code à quatre chiffres. Rien à installer.

| Vous êtes | Essayez |
|---|---|
| Seul | Solitaire, Sudoku, Démineur, Mahjong, Blocs |
| Deux | Échecs, Billard, Bataille navale, Pong |
| Trois à six | Où est-ce ?, Dessin, Poker, Président, L'oie |
| Une bande (jusqu'à 12) | Loups-garous |
| Toute la soirée | **Soirée** : plusieurs jeux courts à la suite, puis un podium |

Tu ne connais pas un jeu ? **Les règles** sont dans son menu, dans chaque pause et sur les téléphones.

<a id="tuto-options"></a>

### 5. Active des options, si tu veux

Tout ce qui précède marche sans compte ni clé. Quatre options demandent un lien ou une clé **à toi**. Elles sont coupées au départ :
va dans **Ambiance > Options**, choisis-en une, scanne le QR code. Le tuto s'ouvre sur ton téléphone ou ton ordinateur, et tu colles la clé à la fin.

| Option | Ce que ça ajoute | Il faut |
|---|---|---|
| **Album iCloud** | Les photos d'un album partagé en fond d'écran | un iPhone ou un Mac |
| **Écrire de loin** | Un mot sur la télé depuis n'importe où, et un coucou en retour | un compte Cloudflare et un compte GitHub, gratuits |
| **Spotify** | Le morceau écouté sur un autre appareil | Spotify Premium |
| **Balade dans les rues** | Marcher dans Google Street View et deviner la ville | un compte Google avec une carte bancaire ; gratuit si tu poses la limite indiquée |

Le même menu coupe une option et efface sa clé de la télé.

<a id="tuto-aide"></a>

### Ça coince ?

| Problème | Solution |
|---|---|
| « La télé ne répond pas » | Vérifie que la télé est allumée, sur le même Wi-Fi, avec **Débogage ADB** activé, et que l'adresse IP est la bonne. |
| `python3` ou `py` introuvable | Installe Python, puis ferme et rouvre le terminal. |
| « Une autre version est déjà là » | Lance `python3 install.py --remove`, puis recommence. |
| L'accueil d'Amazon apparaît un instant | C'est normal : Fire OS l'ouvre toujours en premier, celui-ci le remplace aussitôt. |
| Le téléphone n'ouvre pas le jeu | Coupe la 4G/5G et le VPN, et évite le Wi-Fi « invité ». |
| Pas de carte **Balade** dans Où est-ce ? | Elle demande une clé Google personnelle : [active l'option](#tuto-options). Les photos et le duel marchent sans. |

### Mettre à jour, enlever

Sur Windows, remplace `python3` par `py`.

- **Mettre à jour** : relance `python3 install.py` depuis la nouvelle archive. Tes réglages et tes classements restent.
- **Être prévenu** : la télé l'affiche sur l'accueil, puis dans **Ambiance > Mettre à jour**. Par e-mail : avec un compte GitHub, **Watch > Custom > Releases** en haut de cette page.
- **Tout enlever** : `python3 install.py --remove`. L'accueil d'Amazon revient ; tes réglages et tes classements sont effacés.
- **Aller plus loin** : le dossier `examples` contient des modèles pour mettre tes lieux dans les jeux, écrire tes gages ou suivre un voyage en Asie.

### Et mes données ?

Tes photos, scores, réglages et clés restent sur la télé. Elle va sur Internet pour la météo, les cartes et les images, et demande une fois par jour à GitHub s'il y a une nouvelle version, sans compte.
Quand tu colles une clé, elle passe par ton Wi-Fi sans chiffrement : fais-le chez toi, pas sur un réseau public.
Si tu relies un album iCloud, sache que son lien public est lisible par toute personne qui l'a, et qu'il révèle le nom et l'adresse e-mail du propriétaire.

---

*The rest of this page is the technical guide, in English.*

## Share it with friends

```bash
share/pack.sh
```

Runs the tests, builds the app and makes `dist/family-tv.zip`: the app, `install.py` (in French, for Mac, Windows or Linux),
`LISEZMOI.txt` and `examples/`. A friend needs only Python 3 and a TV on Fire OS 8 or newer: no Android Studio, no copy of this repository.

- `python3 install.py` installs or updates, and asks a few questions (cities, iCloud album, Home button, Amazon's ads).
- `python3 install.py --send places.txt` (or `voyage.txt`, `gages.txt`) sends a file.
- `python3 install.py --remove` uninstalls and gives Home back to Amazon.

Always build the archive on the same Mac: a TV refuses an update signed with another key. Tried from a Mac on a blank emulator
only, not yet on a friend's TV nor from Windows.

## Quick start

You need a Mac on the same Wi-Fi as your Fire TV. To build the launcher you also need
[Android Studio](https://developer.android.com/studio) (install it and open it once).

### 1. On the TV

1. Go to **Settings > My Fire TV > About** and click your device's name **7 times**.
   You'll see "You are now a developer".
2. Go back to **Settings > My Fire TV > Developer Options** and turn on **ADB debugging**.

### 2. On your Mac

1. Get this repository: clone it, or use **Code > Download ZIP** on GitHub.
   The [original Glass](https://github.com/ivantrj/firetv-glass-launcher) is a different app.
2. Open the **Terminal** app, type `cd ` (with a space), drag the project folder into the
   Terminal window, and press Enter.
3. Run the setup and follow what it says:

   ```bash
   ./setup.sh
   ```

   It asks for your TV's IP address and tells you where to find it on the TV. When the TV asks
   **Allow USB debugging?**, tick **Always allow** and choose **OK**.

### 3. Clean up the TV and install Glass

```bash
./debloat.sh
```

Switches off Amazon's ads, tracking and preinstalled extras.

```bash
./install.sh
```

Installs Glass and makes it your home screen. That's it.

If your TV later gets a new IP address, run `./setup.sh` again.

## What's in the repo

| Path | What it is |
|---|---|
| `setup.sh` | One-time setup: installs the TV helper, asks for your TV's IP, checks the connection |
| `debloat.sh` | Disables everything in `debloat/disable-list.txt` (safe to re-run) |
| `restore.sh` | Re-enables one package, or everything, and gives Home back to Amazon |
| `install.sh` | Builds Glass, installs it, makes it the home screen |
| `configure.sh` | Changes dock apps, hidden apps or the wallpaper without rebuilding |
| `debloat/disable-list.txt` | Every package that gets disabled, by category, with notes |
| `share/` | The archive for friends: `pack.sh`, the installer `install.py`, its French notes and example files |
| `relay/` | Optional: the phone page and the Cloudflare Worker for notes written from far away and greetings from the TV |
| `launcher/` | Glass source (Java, Android Studio / Gradle project) |
| `tools/tv` | The ADB client all scripts use (see [Why not `adb`](#why-not-adb)) |

## What gets disabled

Full list with comments in [`debloat/disable-list.txt`](debloat/disable-list.txt). Edit it
before running `./debloat.sh` if you want to keep something.

- **Telemetry:** Minerva metrics, device logger, telemetry emitter, wireless metrics,
  perf collection, ACR (content recognition).
- **Content and ads:** recommendations, the sponsored screensaver (`kso.blackbird`),
  ad-ID service, shopping, miniTV, Ambient Experience, sneak-peek previews.
- **Background:** sharing proxy, Kindle connect, phone sign-in companion,
  print and pro-tips stubs.
- **Preloaded:** tutorials, Amazon Kids, game hub, website launcher.
- **Personal picks** (remove the lines if you use them): HBO Max, Live TV, Amazon Music and
  Photos, phone casting (Fling/DIAL), Miracast, the forced updater.

Fire OS refuses to disable 8 "protected" packages (crash/log managers, `device.metrics`,
the usage-stats proxy, ad deeplinking, csapp and the core OTA service). They're marked in the
list. Updates can still arrive, and a Fire OS update may switch things back on. Run
`./debloat.sh` again if that happens.

## The launcher

[![The home screen](docs/home.png)](docs/home.png)

One stage, looking south, lit by the real sun over each city: the light, the shadows of the clock and the
colour of the sky follow the hour and the weather. Sunrise and sunset are computed on the TV, so it also works offline.

- **Dock:** up to five apps. **Down** shows every other app, six per row.
- **Cities:** weather, and one sentence about the rain or the light. OK gives five days; Left and Right change city.
  **Ambiance > Ajouter ou retirer une ville** changes them on the TV, six at most: suggestions, or any name (only that name is sent, to
  Open-Meteo's geocoder). The first one abroad gets the large clock on the left, the others show their own time. The defaults come from `places.txt`, else from `res/values/config.xml` (Paris, Marseille, Tokyo).
- **Clock:** Left and Right push the hour and move the sun, and say when is a good time to call the far city.
- **The family's note:** OK on the sheet shows a QR code. Whoever scans it writes with a finger, and the TV
  writes the note again stroke by stroke. A picture can go under the drawing: it belongs to the note, leaves with it,
  and never joins the photos. It is framed on the phone (move, enlarge) and the note grows while it is chosen. A new note replaces the one on the sign; the last twelve are in **Ambiance > Derniers mots**, to read again, put back or delete.
  With a [relay](relay/README.md), it can also be written from anywhere in the world, encrypted all the way, and the family can greet up to eight phones back, one or all: choose the figures at the foot of the clock, or the words **La famille** written there when they were taken away (**Faire coucou**). The TV says who saw it.
  The relay's page opens on a home screen where you write straight away, and which says whether the TV is there, asleep or on another app, and where your note is.
  While Glass is on screen, an open line (WebSocket) brings a note at once; otherwise the TV still looks every minute. « Films » and « Photos » are marked « bientôt »: not built yet.
- **The family:** small figures at the foot of the clock, with two that fly. **Ambiance > Ajouter ou retirer quelqu'un** chooses among
  seventeen (`FamilyMembers`, `FamilyView`, modelled in `tools/pieces/family.py`).
- **Top line:** what is playing on the TV, or anywhere with a [linked Spotify account](#music) (OK pauses it), Wi-Fi, Ambiance and the Fire TV settings.
- **Feasts:** each one puts a piece between the clocks, dresses the figures and the blocks, and sends a shower when the screen comes back, then every ten minutes:
  Christmas (1 December to 1 January: fir tree, snow), Valentine's Day (8 to 14 February: hearts), Easter (a week before, to the Monday: chocolate rabbit, grass and flowers, petals),
  the 14th of July (from the 8th: Eiffel Tower, tricolour bunting, fireworks) and Halloween (15 to 31 October: pumpkins, cobwebs, bats). **Ambiance > Les fêtes** puts the current one
  away for the season; **Essayer un décor** shows any of them until midnight (`Feast`, `FeastTrim`, `FeastSky`, modelled in `tools/pieces/seasons.py`).
- **Birthdays:** a date given to someone in **Jeux > Famille** hangs bunting with the name across the clock that day, puts a cake beside it, a few showers of
  confetti and « Bon anniversaire » in the top line. **Ambiance** shows the next one and can put the decoration away (`Birthdays`, `Bunting`).
- **New version** (`Updates`): once a day at most, the TV reads the address of the latest GitHub release and says so on the home screen and in Ambiance. It never downloads or installs anything.
- **Options** (`Option`, `OptionMenu`, `OptionPanel`, `OptionInbox`): what needs a link or a key of one's own is off until **Ambiance > Options** links it. While its panel is open the TV serves the tutorial
  (`assets/options/`, port 8765, four-digit code); a pasted key goes in and is never sent back. The relay's address is tried before it is kept. Spotify is linked by pasting back the address its sign-in page ends on (`SpotifyPairing`).
- **Ambiance:** the light of the hour, photos or black; the note; the photos; resting. The **Menu** key (☰) opens it from anywhere.
- **Rest:** the apps sink and the day plays again from sunrise, with a ribbon of daylight here and in the far city. Any key wakes it.
- **Menu** (☰), or holding OK, on an app: move it, take it off the dock, hide it, or open its system page.
- **Back** returns to the dock. **Home** while already on Glass does the same.
- Native Java, drawn on two canvases (`StageView`, `FrontView`): about a 5 MB APK and 105 MB of RAM.

### Family games

The **Jeux** app opens twenty-one games on four shelves (Cartes, Plateau, Ensemble, Casse-tête: `GamesMenu`; a shelf holds six). It moves, docks and hides like any app (`glass:games` in `configure.sh dock`).
Home leaves a game paused; the app returns to it.

| Game | Players | Played with |
|---|---|---|
| **Nos villes** | 2 to 6 | remote or phones |
| **L'oie** | 2 to 6 | remote or phones |
| **Petits chevaux** | 1 to 4, the TV can take seats | remote or phones |
| **Pong** | 2 to 4 | phones |
| **Dessin** | 2 to 6 | phones |
| **Où est-ce ?** | 1 to 8 | phones |
| **Blocs** | 1 | remote |
| **Memory** | 1 to 4 | remote |
| **Loups-garous** | 4 to 12 | phones |
| **Échecs** | 1 against the TV, or 2 | remote or phones |
| **Solitaire** | 1, alone or racing the TV | remote |
| **Mahjong** | 1 | remote |
| **Démineur** | 1 | remote |
| **Sudoku** | 1 | remote |
| **Belote** | 1 to 4, the TV takes the empty seats | remote alone, phones together |
| **Président** | 3 to 6, the TV can take seats | remote alone, phones together |
| **Poker** | 1 against the TV, or 2 to 6 | remote alone, phones together |
| **8 américain** | 1 against the TV, or 2 to 6 | remote alone, phones together |
| **Bataille** | 1 against the TV, or 2 | remote or phones |
| **Billard** | 1 against the TV, or 2 | remote or phones |
| **Bataille navale** | 1 against the TV, or 2 | remote or phone against the TV, phones for 2 |

- **Phones as controllers:** scan the QR code on the same Wi-Fi, nothing to install. The room opens only while a game
  is on screen, asks for the four-digit code, and locks after twelve wrong ones (`Room`, `PhonePage`, `assets/phone/`).
- **Settings:** each game asks for its own before it starts, and keeps them (`GameSetups`): lives, rounds, speed and bonuses for Pong,
  time and turns for Dessin, starting level and pace for Blocs, and so on. Jouer is chosen at first, so OK starts at once.
- **Pong bonuses** (`PongBonus`): bigger paddle, smaller opponents, shield, extra life, extra ball, hidden ball. They go to whoever hit the ball last.
- **Rules** (`assets/rules.json`, one text for the TV and the phones): ☰ on a game of the menu or at any moment of a game (it waits), **Les règles** above Jouer
  and in every pause, **Règles** on each phone, which can read while the others play (`Rules`, `RulesSheet`, `rules.js`). A game is found by its name in the menu.
  Lines of text, then `show`: cards (`"V♥ 9♥"`, `?` for a hidden one, `under` for their worth), a piece, or a key. `RulesTest` checks the pages, and the values of Belote,
  Poker and Loups-garous against the games: change a rule, change its page.
- **Players and rankings:** **Famille** (Up from the games) holds the names and pawns, offered in every game. **Classements**, beside it,
  has one ranking per game, one per difficulty for Blocs, Solitaire, Mahjong, Démineur and Sudoku, and the head-to-head results between two people. Everything stays on the TV.
- **Sounds** (`Sounds`): synthesised by `tools/sounds/make.py`, no recording. Play/Pause in the list of games turns them off.
- **The household's places:** `places.txt` also names the five towns of Nos villes and L'oie (without it: Lille, Bordeaux, Marseille, Paris, Tokyo),
  see [Customise](#customise).
- **Nos villes** is a property game with its own board and pieces. The rules follow the usual ones: auctions, mortgages, four houses
  then a hotel, trades, three doubles. Differences: 28 squares, a limited stock scaled to 15 plots, no auction for the last
  houses, and trades and mortgages only during one's own turn. Saved before each turn.
- **Blocs** speeds up at every level without a ceiling, unless its pace is set to Détente; from level 10 grey rows rise. Clearing rows in a row builds a combo.
- **L'oie:** the dares are in `assets/gages.txt`: edit it, then `./configure.sh gages <file>`. **Dessin:** the words are in `assets/mots.txt`.
- **Loups-garous:** the TV tells the story and each phone holds a secret card. Basic cards, advanced ones, or any mix (`WolfRole`, `WolfDeck`).
  The sentences are in `assets/conteur.txt`; `tools/voice/storyteller.py` says them on an Apple silicon Mac with an invented voice (Qwen3-TTS, Apache 2.0),
  checks them by listening back, and nothing leaves the Mac. `tools/voice/samples` has three voices to choose from. At night every death has the same scene, so that the village
  does not learn who struck; **Morts de la nuit** on the cards screen shows wolves, potion or sword instead (`WolfDeaths`);
  a vote ends on the pyre, the guillotine or the catapult, then a werewolf shows its face and somebody innocent floats away.
  At the end, **Raconter la partie** replays every event with who did what, saved lives and bites included (`WolfTale`), with or without the voice.
  Names are only written: the sentences are recorded in advance.
  `./configure.sh voice record` opens a local page to read them oneself, `voice send` copies them to the TV, `voice reset` brings the storyteller back.
- **Échecs:** five levels, from Débutant to Expert (`ChessBot`, checked with perft in `ChessTest`). Only games between two people are ranked.
- **Solitaire:** every deal can be won. The TV plays the same deal at its own pace. Play/Pause takes a move back.
- **Mahjong** (solitaire): 72 or 144 tiles, with the classic signs, the figures of the other games, or the family's photos (six at least). Ten shapes, five for each size,
  never the same twice in a row (`MahjongShapes`). Play/Pause shows a pair.
- **Démineur:** three sizes; the first square is safe, and the panel says when the field needs no guessing. Play/Pause plants a flag.
- **Sudoku:** four levels, one solution each. Below Expert no grid asks to guess (`SudokuGame.simple`). OK opens the digits beside the cell, Play/Pause writes
  one as a small note; the pause menu takes a move back.
- **Petits chevaux:** the usual French rules (`HorsesGame`): a 6 to go out and to play again, the exact number to reach the ladder, then 1 to 6 in order.
  Settings: horses each, a 1 also goes out, free ladder, and up to three rivals played by the TV (then the game is not ranked).
- **Poker:** Texas hold'em without a limit, with 1000 chips each and never any money (`PokerGame`: blinds, side pots; `PokerHands`: what a hand is worth).
  Each phone holds its own two cards; a tap hides them. The TV can take seats, at three levels (`PokerBot` only knows its own cards). Stopping early gives the bets back, the richest wins.
- **Belote** (`BeloteGame`): two against two, 32 cards, two rounds to take, follow, trump and overtrump as usual, belote and rebelote, last trick, capot, dedans and litige.
  No other announcements (tierce, carré). One deal, 501 or 1001 points. Ranked with four people only.
- **Président** (`PresidentGame`): singles to fours, the 2 closes the trick, a four of a kind turns the order over (can be turned off). Between two deals the exchange is made
  by the TV: the last one's best cards for the first one's worst.
- **8 américain** (`EightsGame`): same suit or rank, an 8 at any time. The special cards (2, jack, ace) can be turned off. From five players on, two packs.
- **Bataille** (`WarGame`): 40 or 90 tricks, or until the last card; the cards turn by hand or by themselves.
- **Surprises** (`Power`, `PowerShow`; each game can turn them off): nine cards of Bataille hide a bonus or a penalty, eight squares of Petits chevaux too, and four crates float
  under each sea of Bataille navale. `PowerShow` is the scene they share; what each one does is in the rules of its game (`WarGame.spark`, `HorsesGame.carried`, `SeaGame.open`).
- **Teams** (`Teams`, `TeamsScreen`, `Party.team`): two against two in Pong and Petits chevaux, two teams or more in Dessin and Où est-ce ?, and the choice of partners in Belote with four phones.
  They are made after the players have arrived, with the remote or each on their phone. In the rankings a team's win counts for each of its players.
- **Cards** (`CardScreen` is the common part of the games with a hand; `CardTable` and `CardPainter` on the TV, `cards.js` on the phone): if a phone leaves, the remote sees its hand and plays for it.
- **Dice** (`Dice`): computed cubes that roll across the board and fall on the number drawn beforehand; no picture, no physics engine.
- **Soirée** (above the shelves; `Evening`, `EveningScreen`): three or four short games in a row with the same phones, 5, 3, 2 and 1 points by place, the last one
  double if wanted, and a podium. OK on a game to come opens its own short settings (`EveningSetups`, kept apart from those of the game alone)
  or puts another one in its place; only games that suit the number of players are offered (`Evening.LEAST`, `MOST`), never Loups-garous. One that was left can be skipped. Each game is also recorded in its own ranking.
- **Où est-ce ?** (`GeoGame`, `GeoScreen`, `GeoAnswer`, `geo.js`): a photo on the TV, a map to touch on each phone, points by distance. Grounds: the world, France, Asia, and
  the journey once the album has five photos that can be placed. `assets/geo/photos.txt` lists free photos of Wikimedia Commons with their exact spot; the TV
  downloads them two ahead, without an account, and keeps a few for a day without Internet. `GeoDeck` remembers what was played: a place comes back only
  when all the others have been seen, a photo refused with **Passer** never. To make the list longer: `tools/geo/harvest.py`, then `tools/geo/places.py`.
  **Duel** (`GeoGame.duel`): 6000 lives each, the best of a round takes the difference from the others, harder from the fourth photo on, until one player or team is left.
  **Glow** (`Glow`, all games): the great moments colour the edges of the screen for a second and a half, at most every three seconds, so that a light strip with a camera follows. ⏪ in the menu turns it off.
  Games with many settings open on two or three ways to play, as cards (`WaysScreen`, `Way`, `WayArt`); every setting stays behind « Ajuster » (`TuneSheet`), kept for each way. Eleven games do (`WaySetups`, `RivalSetups`, `CardSetups`); those with one to three settings show them all on one screen (`SetupScreen`, `GameSetups`).
  **Balade** (`GeoStreet`, `Walks`): everyone walks from the same street on their own phone, in Google Street View (Maps JavaScript API). Needs a Google Maps key: enable only that API, restrict the key to it and to the address of the TV
  (`http://<tv>:8770/*`), set the quota « Map loads per day » to 150 (it also counts Street View; measured 25/12/2026: one view per panorama made, walking is free), then `./configure.sh street key.txt`. The first 5,000 views of a month are free.
  Up to four walkers, the TV shows live what each one sees (`GeoWatch`, a web view over the game; one more view of the quota per player and per game); beyond that, or without a web view, one road each. A compass on the phones and under each view. Brave's Shields hide the street: the phone says so.
  In a duel, the first who validates leaves 15 seconds to the others (`GeoClock`: alarm, then beats that speed up).
  The TV counts them too and hides the setting at its limit. The view lives alone in a sandboxed frame (`walk.html`) with its own CSP; the key only goes to phones that gave the code. Nothing from Google is stored.
  A photo that nobody could place goes into `tools/geo/refused.txt`.
  The map comes from `tools/geo/map.py` (Natural Earth, geo.api.gouv.fr, AWS Terrain Tiles).
- **Billard:** eight-ball, with force and spin (`BilliardTable` is the physics, `BilliardGame` the rules). No pocket to call and no cushion rule.
  On the phone: a finger on the table aims, the wheel below corrects, then force, spin and Tirer (`pool.js`).
- **Bataille navale:** five ships each. Between two people the TV only shows the shots: each fleet stays on its owner's phone (`SeaGame`, `SeaBot`).
- **Pawns:** the family's figures and the six souvenirs (`Party.SHAPES`: add at the end, the numbers are saved).
- The pieces and the village are rendered with Blender by `tools/pieces/render.py`, then `tools/pieces/pack.sh` makes them light (WebP).

The rules (`*Game`, `Results`, `Records`) are plain Java, tested without a device; `Look` draws everything.

### Voyage

For the family to follow somebody's long journey (choose the figures at the foot of the clock, then **Suivre**): the map with the real night moving over it, the way done and the way to
come, the hour and the weather there, when to call, and the photos sent from there. It exists only when the TV has a journey:

```
Camille
Bangkok|13.754|100.501|Asia/Bangkok|2027-06-01|2027-06-10
> 25.0|121.5
Séoul|37.566|126.978|Asia/Seoul|2027-06-11|2027-06-30
```

First the name, then one step per line: name, latitude, longitude, time zone, from, to. A line with `>` is only passed on the way.
Send it with `./configure.sh trip voyage.txt` (git ignores that file). The map covers Asia (`tools/map`).

- The current step follows the dates. No account and no server: the photos are those of the iCloud shared album below.
- Words written when sharing photos show under them. Begin with a place and a colon (`Luang Prabang : le marché`) to move the traveller
  there; a name that is not a step is looked up once with Open-Meteo's geocoder.

### Music

The TV shows by itself what plays on the TV, Spotify Connect included. To see what an account plays on a phone or a speaker, run
`./configure.sh spotify`: it explains how to create the free developer app Spotify asks for (Premium account), opens Spotify's sign-in page,
and keeps the keys only on the TV. They allow reading the current song and pausing it, nothing else. Asked every 8 seconds during a song,
every 30 otherwise, only while the home screen shows (`SpotifyLink`). `./configure.sh spotify none` forgets it.

### Photos behind the home screen

In **Ambiance**, send photos from a phone: scan the QR code on the same Wi-Fi. The TV keeps
up to 300 of them, and you can sort through them one by one.

Or follow an iCloud shared album: turn on **Public Website** in the album's settings, copy its link and run
`./configure.sh album "<link>"`. The TV checks it every hour while Glass is on screen, and removes what you
remove. Anyone with the link can see the album, and Apple's servers also tell them the owner's name and
email address. Apple does not document this access: if it changes, the photos already on the TV stay.

Over photos, the Fire TV screensaver is
held off for two hours after the last key.

**Ambiance > Photos > Changer de photo** sets how long each one stays, from 10 seconds to 15 minutes (a minute at first).

**A theme** (**Ambiance > Photos > Un thème**) shows photos from the internet instead of the household's own, never mixed with them.
Type a name on a phone (QR code) or with the remote; a name with several meanings is asked about. The last themes stay in the list.

- No account and no key. French Wikipedia finds the subject and Wikimedia Commons gives the photos that show it, the best judged first;
  names that are no Wikipedia article go to Openverse. Only the name is sent.
- Forty photos at most, wide and large enough for the TV, fetched little by little while the home screen shows. Author and licence
  are written at the top right.
- Maps, flags, drawings and adult content are left out by their titles and categories: a filter on words, not a guarantee.
- Limits: Wikimedia allows 10 searches a minute without an account (the TV keeps to 9, and fetches one photo at a time), Openverse 10 searches a day for a home.

### Customise

All of these take effect immediately, no rebuild:

```bash
./configure.sh dock com.netflix.ninja com.stremio.one org.smarttube.beta com.spotify.tv.android
```

```bash
./configure.sh hide org.videolan.vlc com.nordvpn.android
```

```bash
./configure.sh wallpaper ~/Pictures/mountains.jpg   # scaled and dimmed; "none" for black
```

```bash
./configure.sh apps    # list installed package names
```

```bash
./configure.sh places places.txt   # cities of the home screen and towns of the games; "none" for the usual ones
```

`places.txt` is private (ignored by git); start from [`share/examples/places.txt`](share/examples/places.txt).

`dock reset` and `hide reset` go back to the defaults in
`launcher/app/src/main/res/values/config.xml`. Edit that file and run `./install.sh` to change
the built-in defaults.

## Undo

One package:

```bash
./restore.sh com.amazon.tv.livetv
```

Everything, plus Home back to Amazon's launcher and Glass's Home-button service switched off:

```bash
./restore.sh
```

## How it works, and gotchas

### Home on Fire OS 8

Fire OS protects its launcher: `pm disable-user` is refused, and `cmd package set-home-activity`
is accepted but ignored. So Glass includes a small accessibility service ("Glass Home button",
switched on by `install.sh`). Whenever the Amazon launcher comes to the front (Home button,
boot, an app exiting), it brings Glass straight back. It only listens to window events from
the Amazon launcher's package; there's no polling.

Side effects:

- The Amazon home screen flashes for about 0.4 s before Glass appears.
- Fire OS doesn't pass remote key presses to accessibility services, so Home can't be caught earlier.
- You can't reach the Amazon home screen while it's on. Turn it off with `./restore.sh`, or in
  **Settings > Accessibility**.

### Why not `adb`

On macOS the stock `adb` binary (and Xcode's Python) can get "No route to host" because of
Local Network privacy, even with port 5555 open. `tools/tv` uses the `adb-shell` Python package
instead, and pushes files as base64 chunks through the shell with an md5 check. If plain `adb`
works for you, the scripts' commands work the same way with `adb shell`.

```bash
tools/tv shell 'pm list packages -d'
```

```bash
tools/tv key DPAD_DOWN DPAD_CENTER
```

```bash
tools/tv screencap shot.png
```

### One `pm` command per call

Chaining `pm` commands in one shell call (`pm disable-user a; pm disable-user b`) can silently
stop after the first, so every script runs them one at a time.

## Tested on

| Device | Fire OS | Chipset |
|---|---|---|
| Fire TV Stick 4K (AFTKRT) | Fire OS 8 (Android 11, API 30) | MediaTek |
| Fire TV Stick (AFTKM) | Fire OS 8 (Android 11, API 30) | MediaTek |

Other Fire OS 8 sticks should work. If you try one, open an issue or PR with what happened.

## Related

Built in the spirit of [CleanYourTV](https://github.com/Gathin23/cleanyourtv), which does the
same for Android TV and Google TV sets.

## License

MIT, see [LICENSE](LICENSE). The **Anybody** and **Instrument Sans** fonts are under the SIL Open
Font License 1.1 (see [`assets/fonts`](launcher/app/src/main/assets/fonts)).
The Voyage map is made from [Terrain Tiles](https://registry.opendata.aws/terrain-tiles/) (SRTM and GMTED2010 courtesy of the U.S. Geological Survey,
ETOPO1 from NOAA) and [Natural Earth](https://www.naturalearthdata.com) borders, public domain.
