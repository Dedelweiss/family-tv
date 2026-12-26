// The sheet is the one of the page served by the TV: copied from the app, never edited here.
// The copy is kept in git: the "Deploy to Cloudflare" button only takes this folder, without the app beside it.
import { copyFileSync, existsSync } from 'node:fs';

const sheet = new URL('../launcher/app/src/main/assets/note/sheet.js', import.meta.url);
if (existsSync(sheet)) copyFileSync(sheet, new URL('./public/sheet.js', import.meta.url));
