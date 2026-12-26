# The relay: notes from far away

A page on the phone, a letter box on Cloudflare, and the TV that comes to look while its home screen shows: at once when its open line says so, every minute otherwise.

- **Private:** the note is encrypted on the phone and opened on the TV (AES-256-GCM). The relay cannot read it, and erases it once the TV has it.
  It still sees when a note passes, its size and the internet addresses of both sides.
- **Closed:** without the family's key, every request is refused. The key is in the QR code of the TV, after the `#` that browsers never send.
- **Nothing opens at home:** the TV asks, nobody can reach it from outside.
- **Open line:** the TV (while its home screen shows) and the phones (while their page shows) each keep a WebSocket to `/api/live`. The relay says "look" to the TV
  and tells the phones where the note is, and whether the TV is there, asleep or on another app. A phone has nothing to say on it yet. Without it everything still works, more slowly.
- **Who lives there:** the TV gives the first names and figures of its games, sealed, so that a phone can say whose it is. The relay keeps the last list and cannot read it.
- Up to ten notes wait for the TV, which takes them all, oldest first. Without network up to five notes stay on the phone and leave later.
- **Coucou:** the TV can greet up to eight phones, one or all. Each gives itself a name, sealed as well; the relay only knows which phone to ring and which one saw the greeting. The greeting is encrypted too; the push that wakes the phone up is empty, and only goes to the push services of the browsers. On an iPhone, notifications only work from the home-screen icon. The last ten greetings stay in the relay, sealed.

## Try it on this computer

```bash
npm install
npm test          # the relay, its refusals, and the letter shared with the TV's tests
npm run dev       # http://127.0.0.1:8787, needs .dev.vars (tools/relay.py writes it)
```

## Put it online

**Without a computer's terminal:** on the TV, **Ambiance > Options > Écrire de loin** opens a tutorial with a
[Deploy to Cloudflare](https://deploy.workers.cloudflare.com/?url=https://github.com/Dedelweiss/family-tv/tree/main/relay) link. It copies this folder to your GitHub account
and asks for `DOOR`, the code given by the TV. That is why `public/sheet.js`, a copy, is kept in git.

**With a terminal:**

```bash
npx wrangler login      # opens Cloudflare in the browser; a free account is enough
npm run deploy          # prints the address, https://glass-relay.<name>.workers.dev
cd .. && ./configure.sh relay https://glass-relay.<name>.workers.dev
```

The last line makes the key, gives its hash to the relay and the key to the TV (same Wi-Fi). Then on the TV: **Ambiance > Écrire de loin**, and scan.

A lost phone: run the last line again. The former key stops working and the other phones scan the new code.
`./configure.sh relay none` makes the TV forget the relay; `npx wrangler delete` takes it offline.

`public/sheet.js` is copied from `launcher/app/src/main/assets/note/sheet.js` by `build.js`: edit that one.

## The page

| File | What it holds |
|---|---|
| `status.js` | what the home screen says, from what the phone knows; no drawing, tested |
| `home.js`, `note.js`, `who.js` | the home screen, the full sheet, whose phone it is and the key |
| `stage.js`, `figures.js`, `light.js` | pictures on their ground and how they move, the figures of the TV, the hour and its light |
| `live.js`, `post.js`, `waves.js`, `letter.js` | the open line, the notes, the greetings, what is sealed |
| `app.js` | wires them together |

A new file or picture must be listed in `sw.js` (a test checks it); a changed picture needs a new `NAME` there.
"Films" and "Photos" stand on the home screen marked "bientôt" until they are built.
