/** What the home screen says, from what this phone knows. Nothing here touches the page. */
import { moment } from './light.js';

const RECENT = 150_000, SAID = 10 * 60_000, FRESH_WAVE = 3 * 86_400_000;

/** The TV shows its home screen: its line is open, or (before it had one) it asked for notes just now. */
export function tvHere(state, now) {
  if (!state?.tv) return Boolean(state?.looked) && now - state.looked < RECENT;
  return state.tv.here || state.looked > (state.tv.left?.at ?? 0) && now - state.looked < RECENT;
}

/** Where the last note of this phone is: 'kept' here, 'waiting' at the relay, 'coming', 'shown', 'refused' or null. */
export function noteAt({ state, outbox, mine, refused }, now) {
  if (outbox.length) return 'kept';
  if (refused) return 'refused';
  if (!mine || !state) return null;
  const its = state.letter?.id === mine.id ? state.letter : null;
  if (its?.taken) return its.fine ? now - its.taken < SAID ? 'shown' : null : 'refused';
  if (!state.waiting) return null;
  return tvHere(state, now) ? 'coming' : 'waiting';
}

const NEWS = {
  coming: 'Votre mot arrive sur la télé.',
  shown: 'Votre mot est sur la télé.',
  refused: 'Ce mot n’a pas pu s’afficher. Essayez avec moins de traits.',
};

/** kind: 'calm', 'far', 'hello', 'off' or 'offline'. */
export function situation(known, now) {
  const { state, trouble, wave, place } = known, note = noteAt(known, now), here = tvHere(state, now);
  const waiting = note === 'kept' ? known.outbox.length : note === 'waiting' ? 1 : 0;
  const all = { here, waiting, news: NEWS[note] ?? '' };
  if (trouble) return { ...all, kind: 'offline', title: trouble === 'network' ? 'Pas de réseau' : 'La maison ne répond pas', line: waiting ? leaving(waiting) : 'Écrivez quand même : le mot partira tout seul, page ouverte.' };
  if (wave) return { ...all, kind: 'hello', title: `${wave.by || 'La famille'} vous fait coucou`, line: `Depuis la télé, ${now - wave.sent < 120_000 ? 'à l’instant' : moment(wave.sent, now)}.` };
  if (place) return { ...all, kind: 'far', title: '', line: all.news || (waiting ? 'Votre mot attend la télé.' : '') };
  if (!state) return { ...all, kind: 'calm', title: '', line: 'On demande à la télé…' };
  if (here) return { ...all, kind: 'calm', title: '', line: all.news || (waiting ? 'Votre mot part…' : 'Rien en cours sur la télé.') };
  const asleep = state.tv?.left?.why === 'off';
  return { ...all, kind: 'off', asleep, title: asleep ? 'La télé est éteinte' : 'La télé est ailleurs',
    line: all.news || (waiting ? 'Votre mot attend. Il s’affichera ' : 'Vos mots s’afficheront ') + (asleep ? 'quand elle se rallumera.' : 'à son retour sur l’accueil.') };
}
const leaving = n => n > 1 ? `Vos ${n} mots attendent. Ils partiront au retour du réseau.` : 'Votre mot attend. Il partira au retour du réseau.';

/** A greeting nobody has seen on this phone, unless it is days old. */
export const unseen = (wave, seen, now) => wave && wave.id !== seen && now - wave.sent < FRESH_WAVE ? wave : null;
