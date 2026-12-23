// Chargement, fusion, validation (W3C DTCG 2025.10) et résolution des jetons NexFleet. Aucune dépendance.
import { readFileSync, existsSync } from 'node:fs';
import { join, dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { depuisDtcg } from './couleur.mjs';

export const RACINE_DS = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..');
export const EXT = 'cm.camtel.nexfleet'; // clé $extensions (notation de domaine inversé, recommandée par DTCG)
export const THEMES = ['clair', 'sombre'];
const TYPES = new Set(['color', 'dimension', 'fontFamily', 'fontWeight', 'duration', 'cubicBezier', 'number',
  'strokeStyle', 'border', 'transition', 'shadow', 'gradient', 'typography']);
const ALIAS = /^\{([^{}]+)\}$/;
const POIDS_NOMMES = { thin: 100, hairline: 100, 'extra-light': 200, 'ultra-light': 200, light: 300, normal: 400, regular: 400,
  book: 400, medium: 500, 'semi-bold': 600, 'demi-bold': 600, bold: 700, 'extra-bold': 800, 'ultra-bold': 800, black: 900, heavy: 900,
  'extra-black': 950, 'ultra-black': 950 };

const lireJson = (f) => {
  try { return JSON.parse(readFileSync(f, 'utf8')); } catch (e) { throw new Error(`${f} : JSON illisible (${e.message})`); }
};

/** Dossier de la direction active : variable NF_DIRECTION_DIR, sinon direction.json → directions/<active>/. */
export function dossierDirection() {
  if (process.env.NF_DIRECTION_DIR) return resolve(process.env.NF_DIRECTION_DIR);
  const cfg = lireJson(join(RACINE_DS, 'direction.json'));
  const d = join(RACINE_DS, 'directions', cfg.active);
  if (!existsSync(d)) throw new Error(`direction.json : direction « ${cfg.active} » introuvable (${d})`);
  return d;
}

export function chargerContrat() {
  return lireJson(join(RACINE_DS, 'contrat', 'contrat.json'));
}

/**
 * Parcourt un arbre DTCG et renvoie la liste à plat des jetons {chemin, type, brut, description, extensions, fichier}.
 * Les erreurs de format sont accumulées dans `erreurs`.
 */
function aplatir(arbre, fichier, erreurs, prefixe = [], typeHerite = undefined, sortie = []) {
  const typeGroupe = arbre.$type ?? typeHerite;
  for (const [cle, v] of Object.entries(arbre)) {
    if (cle.startsWith('$')) {
      if (!['$type', '$description', '$extensions', '$deprecated', '$value', '$schema'].includes(cle)) {
        erreurs.push(`${fichier} : propriété réservée inconnue « ${cle} » dans ${prefixe.join('.') || '(racine)'}`);
      }
      continue;
    }
    if (/[{}.]/.test(cle)) erreurs.push(`${fichier} : nom invalide « ${cle} » (les caractères { } . sont interdits par DTCG)`);
    if (v === null || typeof v !== 'object' || Array.isArray(v)) {
      erreurs.push(`${fichier} : ${[...prefixe, cle].join('.')} n'est ni un groupe ni un jeton`);
      continue;
    }
    const chemin = [...prefixe, cle];
    if ('$ref' in v) erreurs.push(`${fichier} : ${chemin.join('.')} utilise $ref (pointeur JSON), non pris en charge ici : utilisez un alias {…}`);
    if ('$value' in v) {
      const type = v.$type ?? typeGroupe;
      sortie.push({ chemin: chemin.join('.'), type, brut: v.$value, description: v.$description, extensions: v.$extensions?.[EXT], fichier });
      for (const k of Object.keys(v)) if (!k.startsWith('$')) erreurs.push(`${fichier} : le jeton ${chemin.join('.')} contient un enfant « ${k} »`);
    } else {
      aplatir(v, fichier, erreurs, chemin, typeGroupe, sortie);
    }
  }
  return sortie;
}

/** Métadonnées de groupes ($extensions sans $value), p. ex. la forme et le libellé des statuts. */
function groupesAvecExtensions(arbre, prefixe = [], sortie = {}) {
  for (const [cle, v] of Object.entries(arbre)) {
    if (cle.startsWith('$') || !v || typeof v !== 'object' || '$value' in v) continue;
    const chemin = [...prefixe, cle];
    if (v.$extensions?.[EXT]) sortie[chemin.join('.')] = { description: v.$description, ...v.$extensions[EXT] };
    groupesAvecExtensions(v, chemin, sortie);
  }
  return sortie;
}

function estAlias(v) {
  return typeof v === 'string' && ALIAS.test(v);
}

/** Validation de forme d'une valeur littérale selon son type DTCG. Renvoie un message ou null. */
function validerLitteral(type, v) {
  const dim = (d) => d && typeof d === 'object' && typeof d.value === 'number' && ['px', 'rem'].includes(d.unit);
  switch (type) {
    case 'color': {
      try {
        const c = depuisDtcg(v);
        if ([c.r, c.g, c.b, c.a].some((x) => typeof x !== 'number' || x < 0 || x > 1)) return 'composantes hors de [0, 1]';
        if (v.hex) {
          const h = '#' + [c.r, c.g, c.b].map((x) => Math.round(x * 255).toString(16).padStart(2, '0')).join('').toUpperCase();
          if (h !== v.hex.toUpperCase()) return `hex ${v.hex} incohérent avec components (${h})`;
        }
        return null;
      } catch (e) { return e.message; }
    }
    case 'dimension': return dim(v) ? null : 'dimension attendue {value, unit: "px"|"rem"}';
    case 'duration': return v && typeof v.value === 'number' && ['ms', 's'].includes(v.unit) && v.value >= 0 ? null : 'durée attendue {value ≥ 0, unit: "ms"|"s"}';
    case 'cubicBezier': return Array.isArray(v) && v.length === 4 && v.every((x) => typeof x === 'number') && v[0] >= 0 && v[0] <= 1 && v[2] >= 0 && v[2] <= 1 ? null : 'cubicBezier attendu [x1, y1, x2, y2], x ∈ [0, 1]';
    case 'number': return typeof v === 'number' && Number.isFinite(v) ? null : 'nombre attendu';
    case 'fontFamily': return typeof v === 'string' || (Array.isArray(v) && v.length && v.every((s) => typeof s === 'string')) ? null : 'famille attendue (chaîne ou tableau de chaînes)';
    case 'fontWeight': return (typeof v === 'number' && v >= 1 && v <= 1000) || (typeof v === 'string' && v in POIDS_NOMMES) ? null : 'graisse attendue (1..1000 ou alias DTCG)';
    default: return null; // composites : validés après résolution
  }
}

/**
 * Charge la direction active et renvoie pour chaque thème une Map chemin → jeton résolu :
 * {chemin, type, brut, valeur, alias, description, extensions, fichier}.
 * Lève une erreur agrégée si le format, la fusion ou la résolution échouent.
 */
export function chargerJetons({ dossier = dossierDirection() } = {}) {
  const erreurs = [];
  const fichiers = { base: join(dossier, 'base.tokens.json'), clair: join(dossier, 'clair.tokens.json'), sombre: join(dossier, 'sombre.tokens.json') };
  const arbres = {};
  for (const [k, f] of Object.entries(fichiers)) {
    if (!existsSync(f)) throw new Error(`fichier de jetons manquant : ${f}`);
    arbres[k] = lireJson(f);
  }
  const plats = Object.fromEntries(Object.entries(arbres).map(([k, a]) => [k, aplatir(a, fichiers[k].replace(RACINE_DS + '/', ''), erreurs)]));
  const meta = { dossier, fichiers, direction: arbres.base.$extensions?.[EXT] ?? {}, groupes: groupesAvecExtensions(arbres.base) };

  const themes = {};
  for (const t of THEMES) {
    const m = new Map();
    for (const j of [...plats.base, ...plats[t]]) {
      if (m.has(j.chemin)) erreurs.push(`${j.chemin} est défini à la fois dans ${m.get(j.chemin).fichier} et ${j.fichier}`);
      m.set(j.chemin, { ...j });
    }
    // résolution (alias simples et alias dans les sous-valeurs des composites), avec détection de cycles
    const resoudre = (chemin, pile = []) => {
      const j = m.get(chemin);
      if (!j) return undefined;
      if ('valeur' in j) return j.valeur;
      if (pile.includes(chemin)) { erreurs.push(`[${t}] référence circulaire : ${[...pile, chemin].join(' → ')}`); return null; }
      const r = (v) => {
        if (estAlias(v)) {
          const cible = ALIAS.exec(v)[1];
          if (!m.has(cible)) { erreurs.push(`[${t}] ${chemin} : référence non résolue ${v}`); return null; }
          return resoudre(cible, [...pile, chemin]);
        }
        if (v && typeof v === 'object' && !Array.isArray(v) && !('colorSpace' in v) && !('unit' in v)) {
          return Object.fromEntries(Object.entries(v).map(([k, x]) => [k, r(x)]));
        }
        return v;
      };
      j.alias = estAlias(j.brut) ? ALIAS.exec(j.brut)[1] : null;
      if (j.alias && !j.type && m.get(j.alias)) { resoudre(j.alias, [...pile, chemin]); j.type = m.get(j.alias).type; }
      j.valeur = r(j.brut);
      return j.valeur;
    };
    for (const c of m.keys()) resoudre(c);
    for (const j of m.values()) {
      if (!j.type) { erreurs.push(`[${t}] ${j.chemin} : $type indéterminé (ni sur le jeton, ni hérité, ni par alias)`); continue; }
      if (!TYPES.has(j.type)) { erreurs.push(`[${t}] ${j.chemin} : $type « ${j.type} » hors spécification DTCG`); continue; }
      if (j.alias && m.get(j.alias)?.type && m.get(j.alias).type !== j.type) erreurs.push(`[${t}] ${j.chemin} : type ${j.type} ≠ type de la cible ${j.alias} (${m.get(j.alias).type})`);
      if (j.valeur == null) continue;
      const msg = validerLitteral(j.type, j.valeur);
      if (msg) erreurs.push(`[${t}] ${j.chemin} : ${msg}`);
      if (j.type === 'shadow') for (const k of ['color', 'offsetX', 'offsetY', 'blur', 'spread']) {
        const e = validerLitteral(k === 'color' ? 'color' : 'dimension', j.valeur[k]); if (e) erreurs.push(`[${t}] ${j.chemin}.${k} : ${e}`);
      }
      if (j.type === 'typography') {
        const v = j.valeur;
        const e = [validerLitteral('fontFamily', v.fontFamily), validerLitteral('dimension', v.fontSize), validerLitteral('fontWeight', v.fontWeight),
          validerLitteral('dimension', v.letterSpacing), validerLitteral('number', v.lineHeight)].filter(Boolean);
        if (e.length) erreurs.push(`[${t}] ${j.chemin} : typographie incomplète (${e.join(' ; ')})`);
      }
    }
    themes[t] = m;
  }
  if (erreurs.length) {
    const e = new Error(`jetons invalides :\n  - ${[...new Set(erreurs)].join('\n  - ')}`);
    e.erreurs = [...new Set(erreurs)];
    throw e;
  }
  return { themes, plats, meta };
}

// --- accesseurs pratiques
export const px = (d) => (d.unit === 'rem' ? d.value * 16 : d.value);
export const ms = (d) => (d.unit === 's' ? d.value * 1000 : d.value);
export const poids = (w) => (typeof w === 'number' ? w : POIDS_NOMMES[w]);
export const couleur = (theme, chemin) => {
  const j = theme.get(chemin);
  if (!j) throw new Error(`jeton absent : ${chemin}`);
  if (j.type !== 'color') throw new Error(`${chemin} n'est pas une couleur`);
  return depuisDtcg(j.valeur);
};
