/** Whose phone this is, and what it needs once: the greetings that ring, the icon, the key. */
import { CAST, foot, same, standing } from './figures.js';
import { esc } from './stage.js';

const picture = figure => `${foot(figure) ? `<img class="base" src="img/${foot(figure)}.webp" alt="">` : ''}<img class="figure ${foot(figure) ? '' : 'pawn'}" src="img/${standing(figure)}.webp" alt="">`;

const family = ({ people, me }) => `<div id="family" class="${people.length < 5 ? 'few' : ''}">${people.map(p => `<button type="button" data-do="be" data-with="${esc(p.name)}" aria-pressed="${same(p.name, me?.name)}"><span class="stage">${picture(p.figure)}</span><span class="plaque">${esc(p.name)}</span></button>`).join('')}</div>`;

/** For somebody the TV does not know, or before the TV has said who lives there. */
const other = ({ people, me }, picked) => `<form id="other" ${people.length && !picked.open ? 'hidden' : ''}>
  <label class="name">Votre prénom <input id="name" type="text" maxlength="14" autocomplete="given-name" enterkeyhint="done" value="${esc(picked.name ?? me?.name ?? '')}"></label>
  <div id="cast" role="group" aria-label="Votre figurine">${CAST.map(([id, name]) => `<button type="button" data-do="cast" data-with="${id}" aria-label="${name}" aria-pressed="${id === picked.figure}">${picture(id)}</button>`).join('')}</div>
  <p id="trouble" role="alert"></p><button type="submit" class="go">C’est moi</button></form>
  ${people.length && !picked.open ? '<button type="button" class="block" data-do="other">Quelqu’un d’autre</button>' : ''}`;

function bell({ bell: b }) {
  if (b === 'none') return '';
  const text = { denied: 'Les notifications sont refusées. Pour les remettre\u00a0: <b lang="en">Settings</b>, <b lang="en">Notifications</b>, puis <b>Mot maison</b>.',
    rings: 'Ce téléphone sonne quand la famille fait coucou depuis la télé.', failed: 'L’inscription n’a pas marché. Vérifiez le réseau et réessayez.' }[b] ?? 'Quand la famille fait coucou depuis la télé, ce téléphone peut sonner.';
  return `<section><h2>Les coucous de la maison</h2><p>${text}</p>${b === 'ask' || b === 'failed' ? '<button type="button" class="block" data-do="ring">Me prévenir</button>' : ''}</section>`;
}
const install = `<section><h2>À garder sur l’écran d’accueil</h2>
  <p>Dans Safari\u00a0: <b lang="en">Share</b>, puis <b lang="en">Add to Home Screen</b>. C’est aussi ce qui permet de recevoir les coucous. Si la clé est demandée en ouvrant l’icône, copiez-la ici et collez-la là-bas.</p>
  <button type="button" class="block" data-do="copy">Copier la clé</button></section>`;

export const whoScreen = (known, picked, back) => `<div class="top">${known.me ? back : ''}<h1 tabindex="-1">Qui est sur ce téléphone\u00a0?</h1></div>
  ${known.people.length ? family(known) : ''}${other(known, picked)}
  ${known.me ? `${bell(known)}${known.installed ? '' : install}` : ''}`;

/** Without the key, nothing else shows. */
export const lockScreen = why => `<h1 tabindex="-1">Il manque la clé de la maison</h1>
  <p>${why || 'Sur la télé\u00a0: <b>Ambiance</b>, puis <b>Écrire de loin</b>. Scannez le code affiché, ou collez ici la clé copiée.'}</p>
  <form id="unlock"><label class="name">Clé <input id="key" type="text" autocomplete="off" autocapitalize="none" spellcheck="false" aria-describedby="trouble"></label>
  <p id="trouble" role="alert"></p><button type="submit" class="go">Ouvrir</button></form>`;
