// Auto-vérification : on casse volontairement une copie de la direction (ou des sorties) et on exige que le test
// concerné ÉCHOUE. Un test qui ne détecte pas sa mutation est un faux filet de sécurité.
import { cpSync, mkdtempSync, readFileSync, writeFileSync, rmSync, appendFileSync } from 'node:fs';
import { join } from 'node:path';
import { tmpdir } from 'node:os';
import { spawnSync } from 'node:child_process';
import { dossierDirection, RACINE_DS } from '../scripts/lib/jetons.mjs';

const SOURCE = dossierDirection();
const TEST = join(RACINE_DS, 'tests', 'jetons.test.mjs');
const lire = (d, f) => JSON.parse(readFileSync(join(d, f), 'utf8'));
const ecrire = (d, f, o) => writeFileSync(join(d, f), JSON.stringify(o, null, 2));
const poser = (o, chemin, v) => { const p = chemin.split('.'); let n = o; for (const k of p.slice(0, -1)) n = n[k]; n[p.at(-1)] = v; };
const retirer = (o, chemin) => { const p = chemin.split('.'); let n = o; for (const k of p.slice(0, -1)) n = n[k]; delete n[p.at(-1)]; };
const px = (v) => ({ value: v, unit: 'px' });

const MUTATIONS = [
  { nom: 'texte tertiaire illisible (= fond)', attendu: 'contraste WCAG 2.2 de chaque paire déclarée — thème clair',
    f: (d) => { const o = lire(d, 'clair.tokens.json'); o.color.text.tertiary.$value = o.color.background.$value; ecrire(d, 'clair.tokens.json', o); } },
  { nom: 'texte de conduite secondaire = surface de conduite', attendu: 'plein soleil',
    f: (d) => { const o = lire(d, 'sombre.tokens.json'); o.color.driving['text-secondary'].$value = o.color.driving.surface.$value; ecrire(d, 'sombre.tokens.json', o); } },
  { nom: 'jeton supprimé du thème sombre', attendu: 'parité clair/sombre',
    f: (d) => { const o = lire(d, 'sombre.tokens.json'); retirer(o, 'color.map.label'); ecrire(d, 'sombre.tokens.json', o); } },
  { nom: 'référence vers une primitive inexistante', attendu: 'format DTCG valide',
    f: (d) => { const o = lire(d, 'clair.tokens.json'); o.color.focus.$value = '{palette.inexistante.x}'; ecrire(d, 'clair.tokens.json', o); } },
  { nom: 'couleur en dur dans un thème', attendu: 'pas de valeur en dur dupliquée',
    f: (d) => { const o = lire(d, 'clair.tokens.json'); o.color.focus.$value = { colorSpace: 'srgb', components: [0.2, 0.4, 0.8], hex: '#3366CC' }; ecrire(d, 'clair.tokens.json', o); } },
  { nom: 'primitive dupliquée dans la palette', attendu: 'pas de valeur en dur dupliquée',
    f: (d) => { const o = lire(d, 'base.tokens.json'); const g = Object.keys(o.palette).find((k) => !k.startsWith('$')); const f = Object.keys(o.palette[g]).find((k) => !k.startsWith('$')); o.palette[g]['zz-doublon'] = structuredClone(o.palette[g][f]); ecrire(d, 'base.tokens.json', o); } },
  { nom: 'statut sans libellé', attendu: 'statuts : chaque statut',
    f: (d) => { const o = lire(d, 'base.tokens.json'); delete o.status.danger.$extensions['cm.camtel.nexfleet'].libelle; ecrire(d, 'base.tokens.json', o); } },
  { nom: 'deux statuts de même forme', attendu: 'statuts : chaque statut',
    f: (d) => { const o = lire(d, 'base.tokens.json'); o.status.info.$extensions['cm.camtel.nexfleet'].svg = o.status.success.$extensions['cm.camtel.nexfleet'].svg; ecrire(d, 'base.tokens.json', o); } },
  { nom: 'danger de même couleur qu’attention', attendu: 'daltonisme (deutéranopie, protanopie, tritanopie) : couleurs de statut et de carte distinctes — thème clair',
    f: (d) => { const o = lire(d, 'clair.tokens.json'); o.color.status.danger.content.$value = o.color.status.warning.content.$value; ecrire(d, 'clair.tokens.json', o); } },
  { nom: 'cible de conduite à 64 px', attendu: 'tailles de cibles minimales',
    f: (d) => { const o = lire(d, 'base.tokens.json'); o.size.target.driving.$value = px(64); ecrire(d, 'base.tokens.json', o); } },
  { nom: 'légende plus grande que l’affiche', attendu: 'échelle typographique monotone',
    f: (d) => { const o = lire(d, 'base.tokens.json'); o.typography.caption.$value.fontSize = structuredClone(o.typography['display-large'].$value.fontSize); ecrire(d, 'base.tokens.json', o); } },
  { nom: 'espacement hors base 4', attendu: 'espacements en base 4',
    f: (d) => { const o = lire(d, 'base.tokens.json'); o.space['3'].$value = px(10); ecrire(d, 'base.tokens.json', o); } },
  { nom: 'courbe refusée par JavaFX (y > 1)', attendu: 'mouvement et matières cohérents',
    f: (d) => { const o = lire(d, 'base.tokens.json'); o.motion.easing.standard.$value = [0.2, 0, 0, 1.3]; ecrire(d, 'base.tokens.json', o); } },
  { nom: 'jeton texte marqué « aplat »', attendu: 'aplats : jamais porteurs de texte',
    f: (d) => { const o = lire(d, 'clair.tokens.json'); o.color.text.secondary.$extensions = { 'cm.camtel.nexfleet': { usage: 'aplat' } }; ecrire(d, 'clair.tokens.json', o); } },
  { nom: 'jeton ajouté « on-X » illisible sur X (règle implicite)', attendu: 'contraste WCAG 2.2 de chaque paire déclarée — thème clair',
    f: (d) => { for (const t of ['clair', 'sombre']) { const o = lire(d, `${t}.tokens.json`); o.color.essai = { $value: o.color.background.$value }; o.color['on-essai'] = { $value: o.color.background.$value }; ecrire(d, `${t}.tokens.json`, o); } } },
  { nom: 'face de police manquante pour une graisse utilisée', attendu: 'polices embarquées', siPolices: true,
    f: (d) => { const o = lire(d, 'base.tokens.json'); const x = o.font.family.text.$extensions['cm.camtel.nexfleet']; const w = o.font.weight[o.typography.body.$value.fontWeight.replace(/[{}]/g, '').split('.').pop()].$value; x.faces = x.faces.filter((f) => f.poids !== w); ecrire(d, 'base.tokens.json', o); } },
  { nom: 'build/ modifié à la main', attendu: 'fichiers générés à jour', build: true,
    f: (_d, b) => appendFileSync(join(b, 'javafx', 'nexfleet-jetons.css'), '\n/* retouche manuelle */\n') },
];

let ko = 0, na = 0;
const aDesPolices = JSON.stringify(lire(SOURCE, 'base.tokens.json')).includes('"faces"');
for (const m of MUTATIONS) {
  if (m.siPolices && !aDesPolices) { console.log(`sans objet    ${m.nom} (la direction n'embarque pas de police)`); na++; continue; }
  const tmp = mkdtempSync(join(tmpdir(), 'nf-mut-'));
  const dir = join(tmp, 'direction'), build = join(tmp, 'build');
  cpSync(SOURCE, dir, { recursive: true });
  const env = { ...process.env, NF_DIRECTION_DIR: m.build ? SOURCE : dir };
  if (m.build) { cpSync(join(RACINE_DS, 'build'), build, { recursive: true }); env.NF_BUILD_DIR = build; }
  m.f(dir, build);
  const r = spawnSync(process.execPath, ['--test', '--test-reporter=tap', TEST], { env, encoding: 'utf8' });
  const echoues = [...r.stdout.matchAll(/^not ok \d+ - (.*)$/gm)].map((x) => x[1]);
  const detecte = r.status !== 0 && echoues.some((n) => n.startsWith(m.attendu));
  console.log(`${detecte ? 'détectée ' : 'NON DÉTECTÉE'}  ${m.nom}  →  ${detecte ? echoues.filter((n) => n.startsWith(m.attendu))[0] : `attendu « ${m.attendu} », échecs : ${echoues.join(' | ') || 'aucun'}`}`);
  if (!detecte) ko++;
  rmSync(tmp, { recursive: true, force: true });
}
console.log(`${MUTATIONS.length - na - ko}/${MUTATIONS.length - na} mutations détectées${na ? ` (${na} sans objet)` : ''}`);
process.exit(ko ? 1 : 0);
