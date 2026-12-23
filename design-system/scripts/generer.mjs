#!/usr/bin/env node
// Génère toutes les sorties du design system à partir de la direction active.
// Usage : node design-system/scripts/generer.mjs [--sortie <dossier>]   (défaut : design-system/build)
// Sorties : android/ (Kotlin Compose), javafx/ (CSS + Java), web/ (CSS + catalogue.html), docs/JETONS.md, resolu/*.json
import { mkdirSync, writeFileSync, rmSync, existsSync, readFileSync, readdirSync } from 'node:fs';
import { join, dirname, resolve } from 'node:path';
import { chargerJetons, chargerContrat, RACINE_DS, THEMES } from './lib/jetons.mjs';
import { versHex } from './lib/couleur.mjs';
import { rgba, cheminsCouleurs, toutesLesFaces, faceDuStyle } from './gen/commun.mjs';
import { poids } from './lib/jetons.mjs';
import { genererAndroid } from './gen/android.mjs';
import { genererJavafx } from './gen/javafx.mjs';
import { genererWeb } from './gen/web.mjs';
import { genererDocs } from './gen/docs.mjs';

const i = process.argv.indexOf('--sortie');
const sortie = resolve(i > 0 ? process.argv[i + 1] : join(RACINE_DS, 'build'));

let jeu;
try {
  jeu = chargerJetons();
} catch (e) {
  console.error(e.message);
  process.exit(1);
}
const contrat = chargerContrat();
const ctx = { ...jeu, contrat };

// Valeurs résolues à plat (consommées par les tests JavaFX/web/Android pour comparer le rendu aux jetons).
const resolu = {};
for (const t of THEMES) {
  const o = {};
  for (const c of cheminsCouleurs(jeu.themes)) o[c] = versHex(rgba(jeu.themes[t].get(c).valeur), true);
  for (const j of jeu.themes[t].values()) if (j.type === 'dimension' && !j.chemin.startsWith('palette.')) o[j.chemin] = j.valeur.value * (j.valeur.unit === 'rem' ? 16 : 1);
  // nom de face attendu par style (JavaFX) — null si la direction s'appuie sur les polices système
  for (const j of jeu.themes[t].values()) if (j.type === 'typography') o[`police.${j.chemin}`] = faceDuStyle(jeu.themes, j, poids(j.valeur.fontWeight))?.javafx?.nom ?? null;
  resolu[`resolu/jetons-${t}.json`] = JSON.stringify(o, null, 2) + '\n';
}

// Polices embarquées (+ licences OFL) copiées vers les trois cibles. Android : res/font (noms en minuscules).
const polices = {};
const faces = toutesLesFaces(jeu.themes);
for (const f of faces) {
  const src = join(jeu.meta.dossier, f.fichier);
  if (!existsSync(src)) { console.error(`police déclarée mais absente : ${src}`); process.exit(1); }
  const b = readFileSync(src), nom = f.fichier.split('/').pop();
  polices[`android/res/font/${f.android}.ttf`] = b;
  polices[`javafx/polices/${nom}`] = b;
  polices[`web/polices/${nom}`] = b;
}
if (faces.length) {
  const dp = join(jeu.meta.dossier, 'polices');
  for (const l of readdirSync(dp).filter((x) => /^OFL.*\.txt$/.test(x))) {
    const b = readFileSync(join(dp, l));
    for (const cible of ['android/polices-licences', 'javafx/polices', 'web/polices']) polices[`${cible}/${l}`] = b;
  }
}

resolu['resolu/uniques.json'] = JSON.stringify([...jeu.themes.clair.values()].filter((j) => j.type === 'color' && j.extensions?.unique).map((j) => j.chemin), null, 2) + '\n';
const fichiers = { ...genererAndroid(ctx), ...genererJavafx(ctx), ...genererWeb(ctx), ...genererDocs(ctx), ...resolu, ...polices };

// Seules les sous-arborescences générées sont remplacées (le dossier peut contenir d'autres choses).
for (const d of ['android', 'javafx', 'web', 'docs', 'resolu']) if (existsSync(join(sortie, d))) rmSync(join(sortie, d), { recursive: true });
for (const [chemin, contenu] of Object.entries(fichiers)) {
  const f = join(sortie, chemin);
  mkdirSync(dirname(f), { recursive: true });
  writeFileSync(f, contenu);
}
console.log(`${Object.keys(fichiers).length} fichiers générés dans ${sortie} (direction « ${jeu.meta.direction.direction} »)`);
