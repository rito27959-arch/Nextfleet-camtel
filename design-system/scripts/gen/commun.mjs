// Outils communs aux générateurs.
import { depuisDtcg } from '../lib/couleur.mjs';
import { THEMES } from '../lib/jetons.mjs';

export const ENTETE = (direction, commentaire = '//') =>
  `${commentaire} FICHIER GÉNÉRÉ — NE PAS MODIFIER À LA MAIN.\n${commentaire} Source : design-system/directions/${direction}/*.tokens.json (W3C DTCG 2025.10)\n${commentaire} Régénérer : node design-system/scripts/generer.mjs`;

/** "color.text.primary" → ["color","text","primary"] → kebab "color-text-primary". */
export const kebab = (chemin) => chemin.split('.').join('-');

/** "text.primary" → "textPrimary" ; "surface-elevated" → "surfaceElevated". Préfixe si commence par un chiffre. */
export function camel(chemin, prefixeChiffre = 'n') {
  const parts = chemin.split(/[.\-]/).filter(Boolean);
  let s = parts.map((p, i) => (i === 0 ? p : p[0].toUpperCase() + p.slice(1))).join('');
  if (/^[0-9]/.test(s)) s = prefixeChiffre + s;
  return s;
}

export const CONSTANTE = (chemin) => chemin.replace(/[.\-]/g, '_').toUpperCase();

/** Jetons de couleur sémantiques (color.*) dans l'ordre de déclaration, identiques dans les deux thèmes (parité testée). */
export function cheminsCouleurs(themes) {
  return [...themes.clair.values()].filter((j) => j.type === 'color' && j.chemin.startsWith('color.')).map((j) => j.chemin);
}

/**
 * Jetons dépendant du thème (hors couleurs sémantiques) : déclarés dans les fichiers de thème, ou référençant une couleur
 * sémantique (ombres). Critère STRUCTUREL, pas « valeurs différentes » : la forme des API générées ne dépend pas des valeurs.
 */
export function cheminsThematiquesNonCouleur(themes) {
  return [...themes.clair.values()].filter((j) => !j.chemin.startsWith('color.') && !j.chemin.startsWith('palette.')
    && (/(clair|sombre)\.tokens\.json$/.test(j.fichier) || JSON.stringify(j.brut).includes('{color.'))).map((j) => j.chemin);
}

/** Jetons communs (identiques dans les deux thèmes), hors palette (primitives non exposées aux apps). */
export function jetonsCommuns(themes, type) {
  const variables = new Set(cheminsThematiquesNonCouleur(themes));
  return [...themes.clair.values()].filter((j) => j.type === type && !j.chemin.startsWith('palette.') && !j.chemin.startsWith('color.') && !variables.has(j.chemin));
}

/** Extensions d'un jeton, en remontant les alias (p. ex. font.family.display → font.family.text). */
export function extensionsDe(themes, chemin) {
  let j = themes.clair.get(chemin);
  while (j && !j.extensions && j.alias) j = themes.clair.get(j.alias);
  return j?.extensions ?? {};
}

/** Chemin de la famille d'un style typographique ("{font.family.display}" → "font.family.display"). */
export const familleDuStyle = (j) => j.brut.fontFamily.replace(/[{}]/g, '');

/** Faces embarquées d'une famille ([] si la direction s'appuie sur les polices système). */
export const facesDe = (themes, cheminFamille) => extensionsDe(themes, cheminFamille).faces ?? [];

/** Face embarquée correspondant exactement à un style (famille + graisse), ou null. */
export function faceDuStyle(themes, j, poidsNum) {
  return facesDe(themes, familleDuStyle(j)).find((f) => f.poids === poidsNum) ?? null;
}

/** Toutes les faces de la direction, dédoublonnées par fichier. */
export function toutesLesFaces(themes) {
  const vues = new Map();
  for (const j of themes.clair.values()) if (j.type === 'fontFamily') for (const f of facesDe(themes, j.chemin)) vues.set(f.fichier, { ...f, familleCss: (Array.isArray(j.valeur) ? j.valeur : [j.valeur])[0] });
  return [...vues.values()];
}

/** Jetons « aplat » ayant un frère « on-… » : [{chemin, sur, unique}]. */
export function aplatsAvecTexte(themes) {
  return [...themes.clair.values()].filter((j) => j.type === 'color' && j.extensions?.usage === 'aplat').map((j) => {
    const p = j.chemin.split('.');
    const sur = [...p.slice(0, -1), `on-${p.at(-1)}`].join('.');
    return { chemin: j.chemin, sur: themes.clair.has(sur) ? sur : null, unique: !!j.extensions.unique };
  });
}

export const rgba = (v) => depuisDtcg(v);
export const nombre = (n) => (Number.isInteger(n) ? String(n) : String(Math.round(n * 10000) / 10000));
export { THEMES };
