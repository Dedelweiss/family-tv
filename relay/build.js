// The sheet is the one of the page served by the TV: copied from the app, never edited here.
import { copyFileSync } from 'node:fs';

copyFileSync(new URL('../launcher/app/src/main/assets/note/sheet.js', import.meta.url), new URL('./public/sheet.js', import.meta.url));
