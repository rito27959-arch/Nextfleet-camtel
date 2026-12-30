// Tests des jetons et des sorties générées. Exécution : node --test design-system/tests/jetons.test.mjs
// Variables : NF_DIRECTION_DIR (direction à tester, défaut : direction active), NF_BUILD_DIR (sorties à comparer).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, readdirSync, statSync, mkdtempSync, rmSync, existsSync } from 'node:fs';
import { join, relative } from 'node:path';
import { tmpdir } from 'node:os';
import { execFileSync } from 'node:child_process';
import { chargerJetons, chargerContrat, dossierDirection, RACINE_DS, THEMES, px, ms } from '../scripts/lib/jetons.mjs';
import { mesurerContrastes, mesurerDaltonisme, aplats } from '../scripts/lib/analyse.mjs';
import { toutesLesFaces, faceDuStyle, familleDuStyle, facesDe, aplatsAvecTexte } from '../scripts/gen/commun.mjs';
import { M3 } from '../scripts/gen/android.mjs';
import { contraste } from '../scripts/lib/couleur.mjs';
import { couleur, poids } from '../scripts/lib/jetons.mjs';

const contrat = chargerContrat();
let jeu, erreurChargement;
try { jeu = chargerJetons(); } catch (e) { erreurChargement = e; }
const charge = () => { if (erreurChargement) assert.fail(erreurChargement.message); return jeu; };
const fmt = (l) => `\n  - ${l.join('\n  - ')}`;

test('format DTCG valide et toutes les références résolues (sans cycle)', () => {
  charge();
});

test('jetons requis par le contrat présents, avec le bon $type, dans les deux thèmes', () => {
  const { themes } = charge();
  const manquants = [];
  for (const t of THEMES) for (const [type, chemins] of Object.entries(contrat.jetonsRequis)) for (const c of chemins) {
    const j = themes[t].get(c);
    if (!j) manquants.push(`[${t}] ${c} absent`);
    else if (j.type !== type) manquants.push(`[${t}] ${c} : $type ${j.type}, attendu ${type}`);
  }
  assert.deepEqual(manquants, [], fmt(manquants));
});

test('parité clair/sombre : mêmes jetons, mêmes types', () => {
  const { plats, themes } = charge();
  const cles = (t) => new Map(plats[t].map((j) => [j.chemin, j.type]));
  const a = cles('clair'), b = cles('sombre'), ecarts = [];
  for (const [k, ty] of a) if (!b.has(k)) ecarts.push(`${k} absent du thème sombre`); else if (b.get(k) !== ty) ecarts.push(`${k} : type ${ty} / ${b.get(k)}`);
  for (const k of b.keys()) if (!a.has(k)) ecarts.push(`${k} absent du thème clair`);
  for (const k of themes.clair.keys()) if (themes.clair.get(k).type !== themes.sombre.get(k)?.type) ecarts.push(`${k} : type résolu différent`);
  assert.deepEqual(ecarts, [], fmt(ecarts));
});

test('pas de valeur en dur dupliquée : couleurs littérales uniquement dans la palette, et uniques', () => {
  const { plats } = charge();
  const ecarts = [];
  for (const t of ['clair', 'sombre']) for (const j of plats[t]) {
    if (j.type === 'color' && !(typeof j.brut === 'string' && /^\{palette\./.test(j.brut))) ecarts.push(`[${t}] ${j.chemin} : couleur sémantique non aliasée vers palette.* (${JSON.stringify(j.brut)})`);
  }
  const vus = new Map();
  for (const j of plats.base) {
    if (j.type !== 'color') continue;
    if (!j.chemin.startsWith('palette.')) { ecarts.push(`${j.chemin} : couleur littérale hors palette`); continue; }
    if (typeof j.brut === 'string') continue;
    const k = JSON.stringify([j.brut.components, j.brut.alpha ?? 1]);
    if (vus.has(k)) ecarts.push(`${j.chemin} duplique ${vus.get(k)}`); else vus.set(k, j.chemin);
  }
  // dimensions : pas deux littéraux identiques dans un même groupe (space, radius, size.*)
  const groupes = new Map();
  for (const j of plats.base) if (j.type === 'dimension' && typeof j.brut === 'object') {
    const g = j.chemin.split('.').slice(0, -1).join('.');
    const k = `${g}|${px(j.brut)}`;
    if (groupes.has(k)) ecarts.push(`${j.chemin} duplique ${groupes.get(k)} (${px(j.brut)} px)`); else groupes.set(k, j.chemin);
  }
  assert.deepEqual(ecarts, [], fmt(ecarts));
});

for (const t of THEMES) {
  test(`contraste WCAG 2.2 de chaque paire déclarée — thème ${t}`, () => {
    const { themes } = charge();
    const m = mesurerContrastes(themes[t], contrat);
    assert.ok(m.length >= 60, `trop peu de paires mesurées (${m.length})`);
    const ko = m.filter((x) => !x.ok).map((x) => `${x.texte} sur ${x.fond} : ${x.rapport.toFixed(2)}:1 < ${x.seuil}:1 (${x.niveau})`);
    assert.deepEqual(ko, [], fmt(ko));
  });
}

test('plein soleil : textes et actions de conduite ≥ 7:1 dans les deux thèmes', () => {
  const { themes } = charge();
  const requis = ['color.driving.text', 'color.driving.text-secondary', 'color.driving.on-action'];
  for (const r of requis) assert.ok(contrat.paires.some((p) => p.texte === r && p.niveau === 'pleinSoleil'), `${r} n'est pas déclaré au niveau pleinSoleil`);
  assert.ok(contrat.seuils.pleinSoleil >= 7);
  const ko = [];
  for (const t of THEMES) for (const x of mesurerContrastes(themes[t], contrat)) if (x.niveau === 'pleinSoleil' && x.rapport < 7) ko.push(`[${t}] ${x.texte} / ${x.fond} : ${x.rapport.toFixed(2)}:1`);
  assert.deepEqual(ko, [], fmt(ko));
});

test('statuts : chaque statut a une forme, un libellé, un glyphe distincts, et ses couleurs', () => {
  const { meta, themes } = charge();
  const ecarts = [];
  const vus = { libelle: new Set(), forme: new Set(), svg: new Set(), glyphe: new Set() };
  for (const s of contrat.statuts) {
    const g = meta.groupes[`status.${s}`];
    if (!g) { ecarts.push(`status.${s} : métadonnées absentes ($extensions)`); continue; }
    for (const k of Object.keys(vus)) {
      if (!g[k] || !String(g[k]).trim()) ecarts.push(`status.${s} : ${k} manquant`);
      else if (vus[k].has(g[k])) ecarts.push(`status.${s} : ${k} « ${g[k]} » déjà utilisé`);
      else vus[k].add(g[k]);
    }
    if (g.svg && !/^M[\d\s.,\-MLHVCSQTAZmlhvcsqtaz]+$/.test(g.svg)) ecarts.push(`status.${s} : chemin SVG invalide`);
    for (const r of ['content', 'container', 'on-container']) for (const t of THEMES) if (!themes[t].get(`color.status.${s}.${r}`)) ecarts.push(`[${t}] color.status.${s}.${r} absent`);
  }
  assert.deepEqual(ecarts, [], fmt(ecarts));
});

for (const t of THEMES) {
  test(`daltonisme (deutéranopie, protanopie, tritanopie) : couleurs de statut et de carte distinctes — thème ${t}`, () => {
    const { themes } = charge();
    const m = mesurerDaltonisme(themes[t], contrat);
    const ko = m.filter((x) => !x.ok).map((x) => `${x.groupe} / ${x.simulation} : ${x.a} ≈ ${x.b} (ΔE2000 ${x.deltaE.toFixed(1)}, luminance ${x.rapportLuminance.toFixed(2)})`);
    assert.deepEqual(ko, [], fmt(ko));
  });
}

test('tailles de cibles minimales (standard ≥ 48, terrain ≥ 56, conduite ≥ 76)', () => {
  const { themes } = charge();
  const ko = [];
  for (const [c, min] of Object.entries(contrat.seuils.cibles)) {
    const v = px(themes.clair.get(c).valeur);
    if (v < min) ko.push(`${c} = ${v} < ${min}`);
  }
  assert.ok(contrat.seuils.cibles['size.target.standard'] >= 48 && contrat.seuils.cibles['size.target.field'] >= 56 && contrat.seuils.cibles['size.target.driving'] >= 76, 'le contrat a été affaibli');
  assert.deepEqual(ko, [], fmt(ko));
});

test('échelle typographique monotone, tailles et interlignes lisibles', () => {
  const { themes } = charge();
  const s = contrat.seuils.typographie, T = themes.clair, ko = [];
  const tailles = contrat.echelleTypographique.map((c) => [c, px(T.get(c).valeur.fontSize)]);
  for (let i = 1; i < tailles.length; i++) if (!(tailles[i][1] < tailles[i - 1][1])) ko.push(`${tailles[i][0]} (${tailles[i][1]}) n'est pas plus petit que ${tailles[i - 1][0]} (${tailles[i - 1][1]})`);
  for (const j of [...T.values()].filter((j) => j.type === 'typography')) {
    const v = j.valeur;
    if (px(v.fontSize) < s.tailleMinPx) ko.push(`${j.chemin} : ${px(v.fontSize)} px < ${s.tailleMinPx}`);
    if (v.lineHeight < s.interligneMin || v.lineHeight > s.interligneMax) ko.push(`${j.chemin} : interligne ${v.lineHeight} hors [${s.interligneMin}, ${s.interligneMax}]`);
  }
  for (const c of contrat.stylesCorps) if (T.get(c).valeur.lineHeight < s.interligneCorpsMin) ko.push(`${c} : interligne < ${s.interligneCorpsMin}`);
  if (px(T.get('typography.driving').valeur.fontSize) < s.tailleConduiteMinPx) ko.push(`typography.driving < ${s.tailleConduiteMinPx} px`);
  if (!T.get('typography.numeric').extensions?.fontFeatures?.includes('tnum')) ko.push('typography.numeric : chiffres tabulaires (tnum) absents');
  if (T.get('typography.plate').brut.fontFamily !== '{font.family.mono}') ko.push('typography.plate doit utiliser font.family.mono');
  assert.deepEqual(ko, [], fmt(ko));
});

test('espacements en base 4, rayons et tailles positifs', () => {
  const { themes } = charge();
  const b = contrat.seuils.baseEspacement, ko = [];
  for (const j of themes.clair.values()) {
    if (j.chemin.startsWith('space.') && px(j.valeur) % b !== 0) ko.push(`${j.chemin} = ${px(j.valeur)} px (pas multiple de ${b})`);
    if (j.chemin.startsWith('size.target.') && px(j.valeur) % b !== 0) ko.push(`${j.chemin} = ${px(j.valeur)} px (pas multiple de ${b})`);
    if (j.type === 'dimension' && px(j.valeur) < 0) ko.push(`${j.chemin} négatif`);
  }
  const esp = [...themes.clair.values()].filter((j) => j.chemin.startsWith('space.')).map((j) => px(j.valeur));
  for (let i = 1; i < esp.length; i++) if (esp[i] <= esp[i - 1]) ko.push(`space.* non croissant (${esp.join(', ')})`);
  assert.deepEqual(ko, [], fmt(ko));
});

test('mouvement et matières cohérents', () => {
  const { themes } = charge();
  const ko = [];
  const d = ['instant', 'short', 'medium', 'long'].map((k) => ms(themes.clair.get(`motion.duration.${k}`).valeur));
  for (let i = 1; i < d.length; i++) if (d[i] <= d[i - 1]) ko.push(`durées non croissantes : ${d.join(', ')}`);
  for (const t of THEMES) {
    const o = themes[t].get('material.glass.opacity').valeur;
    if (o < contrat.seuils.opaciteVerreMin || o > 1) ko.push(`[${t}] opacité du verre ${o} hors [${contrat.seuils.opaciteVerreMin}, 1]`);
  }
  for (const j of themes.clair.values()) if (j.chemin.startsWith('motion.spring.') && j.valeur <= 0) ko.push(`${j.chemin} ≤ 0`);
  // JavaFX Interpolator.SPLINE exige des points de contrôle dans [0, 1] (y compris y)
  for (const j of themes.clair.values()) if (j.type === 'cubicBezier' && j.valeur.some((x) => x < 0 || x > 1)) ko.push(`${j.chemin} : point de contrôle hors [0, 1] (refusé par JavaFX)`);
  assert.deepEqual(ko, [], fmt(ko));
});

test('aplats : jamais porteurs de texte (contrat, sorties générées, Material 3) et toujours un « on-… » lisible', () => {
  const { themes } = charge();
  const ko = [];
  const fx = readFileSync(join(process.env.NF_BUILD_DIR ?? join(RACINE_DS, 'build'), 'javafx/nexfleet-composants.css'), 'utf8');
  const web = readFileSync(join(process.env.NF_BUILD_DIR ?? join(RACINE_DS, 'build'), 'web/catalogue.html'), 'utf8');
  for (const t of THEMES) {
    for (const a of aplats(themes[t])) {
      if (contrat.paires.some((p) => p.texte === a && p.niveau !== 'interface')) ko.push(`[${t}] ${a} est déclaré comme couleur de TEXTE dans le contrat`);
      const p = a.split('.'), sur = [...p.slice(0, -1), `on-${p.at(-1)}`].join('.');
      if (!themes[t].has(sur)) ko.push(`[${t}] ${a} : aucun jeton ${sur} pour le texte posé dessus`);
      const v = a.replaceAll('.', '-');
      if (new RegExp(`-fx-(text-fill|fill)\\s*:\\s*-nf-${v}\\s*;`).test(fx)) ko.push(`JavaFX : ${a} utilisé comme couleur de texte`);
      if (new RegExp(`(?<![-\\w])color\\s*:\\s*var\\(--nf-${v}[,)]`).test(web)) ko.push(`web : ${a} utilisé comme couleur de texte`);
      for (const [k, c] of Object.entries(M3)) if (/^(on|inverseOn)/.test(k) && c === a) ko.push(`Material 3 : ${k} (rôle de texte) → ${a}`);
    }
  }
  assert.deepEqual(ko, [], fmt(ko));
});

test('polices embarquées : fichiers présents (TrueType), licence OFL jointe, une face par graisse utilisée', () => {
  const { themes, meta } = charge();
  const ko = [], faces = toutesLesFaces(themes);
  for (const f of faces) {
    const chemin = join(meta.dossier, f.fichier);
    if (!existsSync(chemin)) { ko.push(`${f.fichier} absent`); continue; }
    const tete = readFileSync(chemin).subarray(0, 4).toString('hex');
    if (!['00010000', '74727565', '4f54544f'].includes(tete)) ko.push(`${f.fichier} n'est pas une police TrueType/OpenType (${tete})`);
    if (!/^[a-z0-9_]+$/.test(f.android)) ko.push(`${f.android} : nom de ressource Android invalide`);
    if (!f.javafx?.famille || !f.javafx?.nom) ko.push(`${f.fichier} : correspondance JavaFX incomplète`);
  }
  if (faces.length && !readdirSync(join(meta.dossier, 'polices')).some((x) => /^OFL/.test(x))) ko.push('licence OFL absente de polices/');
  for (const j of themes.clair.values()) if (j.type === 'typography' && facesDe(themes, familleDuStyle(j)).length && !faceDuStyle(themes, j, poids(j.valeur.fontWeight)))
    ko.push(`${j.chemin} : graisse ${poids(j.valeur.fontWeight)} sans face embarquée dans ${familleDuStyle(j)} (rendu synthétique ou de repli)`);
  assert.deepEqual(ko, [], fmt(ko));
});

// ---- sorties générées
const BUILD = process.env.NF_BUILD_DIR ?? join(RACINE_DS, 'build');
const lister = (d) => readdirSync(d).flatMap((f) => (statSync(join(d, f)).isDirectory() ? lister(join(d, f)).map((x) => join(f, x)) : [f]));
const SOUS = ['android', 'javafx', 'web', 'docs', 'resolu'];

test('fichiers générés à jour : régénérer ne produit aucune différence', () => {
  const tmp = mkdtempSync(join(tmpdir(), 'nf-gen-'));
  try {
    execFileSync(process.execPath, [join(RACINE_DS, 'scripts', 'generer.mjs'), '--sortie', tmp], { stdio: 'pipe' });
    const diffs = [];
    for (const s of SOUS) {
      const a = existsSync(join(BUILD, s)) ? lister(join(BUILD, s)) : [], b = lister(join(tmp, s));
      for (const f of b) if (!a.includes(f)) diffs.push(`${s}/${f} manquant dans build/`);
      for (const f of a) if (!b.includes(f)) diffs.push(`${s}/${f} obsolète (plus généré)`);
      for (const f of b.filter((x) => a.includes(x))) if (!readFileSync(join(BUILD, s, f)).equals(readFileSync(join(tmp, s, f)))) diffs.push(`${s}/${f} diffère de la source`);
    }
    assert.deepEqual(diffs, [], `${fmt(diffs)}\n  → lancer : node design-system/scripts/generer.mjs`);
  } finally { rmSync(tmp, { recursive: true, force: true }); }
});

test('chaque couleur sémantique est exposée sur les trois plateformes, dans les deux thèmes', () => {
  const { themes } = charge();
  const couleurs = [...themes.clair.keys()].filter((k) => k.startsWith('color.'));
  const fx = readFileSync(join(BUILD, 'javafx/nexfleet-jetons.css'), 'utf8');
  const [fxClair, fxSombre] = fx.split('.root.dark');
  const web = readFileSync(join(BUILD, 'web/nexfleet-jetons.css'), 'utf8');
  const kt = readFileSync(join(BUILD, 'android/kotlin/cm/camtel/nextfleet/designsystem/NfTokens.kt'), 'utf8');
  const ko = [];
  for (const c of couleurs) {
    const v = c.replaceAll('.', '-');
    if (!fxClair.includes(`-nf-${v}:`) || !fxSombre.includes(`-nf-${v}:`)) ko.push(`JavaFX : -nf-${v}`);
    if ((web.match(new RegExp(`--nf-${v}:`, 'g')) ?? []).length < 3) ko.push(`web : --nf-${v} (clair, sombre, prefers-color-scheme)`);
    if (!kt.includes(`"${c}" -> colors.`)) ko.push(`Kotlin : ${c}`);
  }
  assert.deepEqual(ko, [], fmt(ko));
});

test('direction déclarée et marquée (provisoire visible dans les sorties)', () => {
  const { meta } = charge();
  assert.ok(meta.direction.direction, 'base.tokens.json : $extensions.cm.camtel.nexfleet.direction manquant');
  assert.ok(['provisoire', 'retenue'].includes(meta.direction.statut), 'statut de direction attendu : provisoire | retenue');
  assert.ok(dossierDirection());
});
