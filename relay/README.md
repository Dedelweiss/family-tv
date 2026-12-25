# The relay: notes from far away

A page on the phone, a letter box on Cloudflare, and the TV that comes to look every minute while its home screen shows.

- **Private:** the note is encrypted on the phone and opened on the TV (AES-256-GCM). The relay cannot read it, and erases it once the TV has it.
  It still sees when a note passes, its size and the internet addresses of both sides.
- **Closed:** without the family's key, every request is refused. The key is in the QR code of the TV, after the `#` that browsers never send.
- **Nothing opens at home:** the TV asks, nobody can reach it from outside.
- Up to ten notes wait for the TV, which takes them all, oldest first. Without network a note stays on the phone and leaves later.
- **Coucou:** the TV can greet up to eight phones, one or all. Each gives itself a name, sealed as well; the relay only knows which phone to ring and which one saw the greeting. The greeting is encrypted too; the push that wakes the phone up is empty, and only goes to the push services of the browsers. On an iPhone, notifications only work from the home-screen icon. The last ten greetings stay in the relay, sealed.

## Try it on this computer

```bash
npm install
npm test          # the relay, its refusals, and the letter shared with the TV's tests
npm run dev       # http://127.0.0.1:8787, needs .dev.vars (tools/relay.py writes it)
```

## Put it online

```bash
npx wrangler login      # opens Cloudflare in the browser; a free account is enough
npm run deploy          # prints the address, https://glass-relay.<name>.workers.dev
cd .. && ./configure.sh relay https://glass-relay.<name>.workers.dev
```

The last line makes the key, gives its hash to the relay and the key to the TV (same Wi-Fi). Then on the TV: **Ambiance > Écrire de loin**, and scan.

A lost phone: run the last line again. The former key stops working and the other phones scan the new code.
`./configure.sh relay none` makes the TV forget the relay; `npx wrangler delete` takes it offline.

`public/sheet.js` is copied from `launcher/app/src/main/assets/note/sheet.js` by `build.js`: edit that one.
