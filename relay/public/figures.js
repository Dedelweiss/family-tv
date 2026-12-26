/** The figures of the family, as the TV names them (Party.java), and the size of each picture. */

/** Those with a picture that stands by itself; the others are pawns, on their own foot. */
export const CAST = [['father', 'Papa'], ['mother', 'Maman'], ['daughter', 'Fille'], ['son', 'Garçon'], ['grandpa', 'Papi'], ['granny', 'Mamie'], ['baby', 'Bébé'],
  ['ginger', 'Chat roux'], ['greycat', 'Chat gris'], ['tuxedo', 'Chat noir et blanc'], ['labrador', 'Labrador'], ['yorkie', 'Yorkshire']];
const FAMILY = ['father', 'mother', 'son', 'daughter'], STANDING = new Set(CAST.map(([id]) => id));
const PAWNS = new Set(['lighthouse', 'sailboat', 'train', 'crepe', 'suitcase', 'umbrella', 'tabby', 'angelcat', 'angelrabbit', 'hens', 'turtles']);

export const known = figure => STANDING.has(figure) || PAWNS.has(figure);
export const standing = figure => PAWNS.has(figure) ? `${figure}-pawn` : `${figure}-stand`;
export const waving = (figure, i) => FAMILY.includes(figure) ? `${figure}-wave${i}` : standing(figure);
/** The foot under it, or null for a pawn, which has its own. */
export const foot = figure => PAWNS.has(figure) ? null : `base-${FAMILY.includes(figure) ? figure : 'guest'}`;

const THINGS = { sign: [3.4, 2.2, .12], shelf: [3.3, 2, .3], frame: [3.2, 1.8, .2], home: [1.7, 1.7, .25], suitcase: [1, 1, .06], 'cat-asleep': [1.1, .7, .1] };
/** Width, height and floor above the bottom edge, in units: one unit is the same length everywhere. */
export function units(name) {
  const [who, pose] = name.split('-');
  if (THINGS[name]) return THINGS[name];
  if (who === 'base') return [1.3, .5, .2];
  if (pose === 'pawn') return [1.6, 1.6, .16];
  if (pose === 'stand') return FAMILY.includes(who) ? [1.1, 1.7, .12] : [1.3, 1.8, .12];
  return [1.3, 1.7, .12]; // waving
}

/** What the TV says of the people, cleaned: it is only shown, but it comes from elsewhere. */
export function peopleIn(house) {
  if (!Array.isArray(house?.people)) return null;
  return house.people.slice(0, 10).map(p => ({ name: String(p?.name ?? '').trim().slice(0, 14), figure: known(p?.figure) ? p.figure : 'father' })).filter(p => p.name);
}
export const same = (a, b) => (a ?? '').trim().toLocaleLowerCase('fr') === (b ?? '').trim().toLocaleLowerCase('fr');
