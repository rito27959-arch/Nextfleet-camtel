// Générateur de documentation Markdown (déterministe : aucune date, aucun chemin absolu).
import { cheminsCouleurs, rgba, nombre, kebab, camel, aplatsAvecTexte, toutesLesFaces } from './commun.mjs';
import { contraste } from '../lib/couleur.mjs';
import { couleur } from '../lib/jetons.mjs';
import { versHex, versCss } from '../lib/couleur.mjs';
import { px, ms, poids } from '../lib/jetons.mjs';
import { mesurerContrastes, mesurerDaltonisme } from '../lib/analyse.mjs';
import { M3, M3_TYPO, M3_FORMES } from './android.mjs';

const fr = (x, d = 2) => x.toFixed(d).replace('.', ',');

export function genererDocs({ themes, meta, contrat }) {
  const dir = meta.direction.direction;
  const T = themes.clair;
  const couleurs = cheminsCouleurs(themes);
  const l = [];
  l.push(`<!-- FICHIER GÉNÉRÉ — NE PAS MODIFIER. Source : design-system/directions/${dir}/ — node design-system/scripts/generer.mjs -->`);
  l.push(`# NexFleet — référence des jetons (direction « ${dir} »)`, '');
  if (meta.direction.statut === 'provisoire') l.push(`> **Provisoire.** ${meta.direction.avertissement}`, '');
  l.push('Noms de plateforme : Compose `NfTokens.Light.colors.<camelCase>` / `Nf.colors.<camelCase>` ; JavaFX `-nf-color-…` ; web `--nf-color-…`.', '');

  l.push('## Couleurs sémantiques', '', '| Jeton | Clair | Sombre | Compose | Description |', '|:--|:--|:--|:--|:--|');
  for (const c of couleurs) {
    const a = themes.clair.get(c), b = themes.sombre.get(c);
    l.push(`| \`${c}\` | \`${versCss(rgba(a.valeur))}\` ← \`${a.alias}\` | \`${versCss(rgba(b.valeur))}\` ← \`${b.alias}\` | \`${camel(c.replace('color.', ''))}\` | ${a.description ?? ''} |`);
  }
  l.push('', `Opacité du verre : clair ${nombre(themes.clair.get('material.glass.opacity').valeur)}, sombre ${nombre(themes.sombre.get('material.glass.opacity').valeur)} ; flou ${nombre(px(T.get('material.glass.blur').valeur))} px (non reproductible en JavaFX).`, '');

  const ap = aplatsAvecTexte(themes);
  if (ap.length) {
    l.push('## Aplats — jamais porteurs de texte', '', 'Un aplat est une surface de couleur ; le texte posé dessus est toujours son frère « on-… ». L’usage en texte est interdit par rôle (règle testée), quel que soit le rapport affiché en dernière colonne.', '',
      '| Aplat | Unique par écran | Texte dessus | Rapport (clair / sombre) | Aplat sur le fond, pour information (clair / sombre) |', '|:--|:--|:--|--:|--:|');
    for (const a of ap) {
      const r = (t, x, y) => fr(contraste(couleur(themes[t], x), couleur(themes[t], y)));
      const fond = a.chemin.startsWith('color.driving.') ? 'color.driving.background' : 'color.background';
      l.push(`| \`${a.chemin}\` | ${a.unique ? 'oui' : 'non'} | ${a.sur ? `\`${a.sur}\`` : '—'} | ${a.sur ? `${r('clair', a.sur, a.chemin)} / ${r('sombre', a.sur, a.chemin)}` : '—'} | ${r('clair', a.chemin, fond)} / ${r('sombre', a.chemin, fond)} |`);
    }
    l.push('');
  }
  const fc = toutesLesFaces(themes);
  if (fc.length) {
    l.push('## Polices embarquées (OFL-1.1)', '', '| Fichier | Graisse | Android (`R.font`) | JavaFX (famille CSS) |', '|:--|--:|:--|:--|', ...fc.map((f) => `| \`${f.fichier}\` | ${f.poids} | \`${f.android}\` | « ${f.javafx.famille} »${f.javafx.gras ? ' gras' : ''} |`), '');
  }
  l.push('## Statuts — forme, libellé, couleur', '', '| Statut | Libellé | Forme | Glyphe | Chemin SVG (24×24) |', '|:--|:--|:--|:--|:--|');
  for (const [k, s] of Object.entries(meta.groupes).filter(([k]) => k.startsWith('status.'))) l.push(`| ${k.split('.')[1]} | ${s.libelle} | ${s.forme} | ${s.glyphe} | \`${s.svg}\` |`);

  l.push('', '## Typographie', '', '| Style | Famille | Taille | Interligne | Graisse | Interlettrage | Particularités |', '|:--|:--|--:|--:|--:|--:|:--|');
  for (const j of [...T.values()].filter((j) => j.type === 'typography')) {
    const v = j.valeur;
    l.push(`| \`${j.chemin}\` | \`${j.brut.fontFamily.replace(/[{}]/g, '')}\` | ${nombre(px(v.fontSize))} px | ${nombre(v.lineHeight)} (${nombre(px(v.fontSize) * v.lineHeight)} px) | ${poids(v.fontWeight)} | ${nombre(px(v.letterSpacing))} px | ${j.extensions?.fontFeatures ? 'OpenType ' + j.extensions.fontFeatures.join(', ') : ''}${j.description ? ' ' + j.description : ''} |`);
  }
  l.push('', '| Famille | Pile | Android | JavaFX |', '|:--|:--|:--|:--|');
  for (const f of ['text', 'display', 'mono']) {
    let j = T.get(`font.family.${f}`); const v = j.valeur;
    while (!j.extensions && j.alias) j = T.get(j.alias);
    l.push(`| \`font.family.${f}\` | ${(Array.isArray(v) ? v : [v]).join(', ')} | ${j.extensions?.android ?? '—'} | ${j.extensions?.javafx ?? '—'} |`);
  }

  const tableDim = (prefixe, titre) => {
    l.push('', `## ${titre}`, '', '| Jeton | Valeur | Description |', '|:--|--:|:--|');
    for (const j of [...T.values()].filter((j) => j.chemin.startsWith(prefixe) && j.type === 'dimension')) l.push(`| \`${j.chemin}\` | ${nombre(px(j.valeur))} px | ${j.description ?? ''} |`);
  };
  tableDim('space.', 'Espacements'); tableDim('radius.', 'Rayons'); tableDim('size.', 'Tailles et cibles');

  l.push('', '## Élévations', '', '| Niveau | Décalage Y | Flou | Couleur clair | Couleur sombre |', '|:--|--:|--:|:--|:--|');
  for (const j of [...T.values()].filter((j) => j.type === 'shadow')) {
    const s = j.valeur, s2 = themes.sombre.get(j.chemin).valeur;
    l.push(`| \`${j.chemin}\` | ${nombre(px(s.offsetY))} px | ${nombre(px(s.blur))} px | \`${versCss(rgba(s.color))}\` | \`${versCss(rgba(s2.color))}\` |`);
  }
  l.push('', '## Mouvement', '', '| Jeton | Valeur |', '|:--|:--|');
  for (const j of [...T.values()].filter((j) => j.chemin.startsWith('motion.'))) {
    const v = j.type === 'duration' ? `${ms(j.valeur)} ms` : j.type === 'cubicBezier' ? `cubic-bezier(${j.valeur.join(', ')})` : nombre(j.valeur);
    l.push(`| \`${j.chemin}\` | ${v} |`);
  }

  l.push('', '## Contrastes (WCAG 2.2) — mesurés à la génération', '', `Seuils : texte ${fr(contrat.seuils.texte, 1)}:1, interface ${fr(contrat.seuils.interface, 1)}:1, plein soleil (conduite) ${fr(contrat.seuils.pleinSoleil, 1)}:1.`, '');
  for (const t of ['clair', 'sombre']) {
    l.push(`### Thème ${t}`, '', '| Premier plan | Fond | Niveau | Rapport | Résultat |', '|:--|:--|:--|--:|:--|');
    for (const m of mesurerContrastes(themes[t], contrat)) l.push(`| \`${m.texte}\` | \`${m.fond}\` | ${m.niveau} (≥ ${fr(m.seuil, 1)}) | ${fr(m.rapport)}:1 | ${m.ok ? 'conforme' : '**ÉCHEC**'} |`);
    l.push('');
  }
  l.push('## Daltonisme — pire paire par groupe et par simulation', '', `Règle : ${contrat.seuils.daltonisme.regle} (ΔE2000 ≥ ${contrat.seuils.daltonisme.deltaE2000Min}, rapport ≥ ${fr(contrat.seuils.daltonisme.rapportLuminanceMin, 1)}). Simulation : Machado et al. 2009, sévérité 1,0.`, '');
  for (const t of ['clair', 'sombre']) {
    l.push(`### Thème ${t}`, '', '| Groupe | Simulation | Paire la plus proche | ΔE2000 | Rapport de luminance | Résultat |', '|:--|:--|:--|--:|--:|:--|');
    const parCle = new Map();
    for (const m of mesurerDaltonisme(themes[t], contrat)) {
      const k = `${m.groupe}|${m.simulation}`;
      const score = Math.max(m.deltaE / contrat.seuils.daltonisme.deltaE2000Min, m.rapportLuminance / contrat.seuils.daltonisme.rapportLuminanceMin);
      if (!parCle.has(k) || score < parCle.get(k).score) parCle.set(k, { ...m, score });
    }
    for (const m of parCle.values()) l.push(`| ${m.groupe} | ${m.simulation} | \`${m.a.replace('color.', '')}\` / \`${m.b.replace('color.', '')}\` | ${fr(m.deltaE, 1)} | ${fr(m.rapportLuminance)} | ${m.ok ? 'distinct' : '**CONFONDU**'} |`);
    l.push('');
  }

  l.push('## Correspondances Material 3 (Compose)', '', '| ColorScheme | Jeton |', '|:--|:--|', ...Object.entries(M3).map(([k, v]) => `| \`${k}\` | \`${v}\` |`));
  l.push('', '| Typography | Style |', '|:--|:--|', ...Object.entries(M3_TYPO).map(([k, v]) => `| \`${k}\` | \`typography.${v}\` |`));
  l.push('', '| Shapes | Rayon |', '|:--|:--|', ...Object.entries(M3_FORMES).map(([k, v]) => `| \`${k}\` | \`${v}\` (${nombre(px(T.get(v).valeur))} px) |`), '');
  return { 'docs/JETONS.md': l.join('\n') };
}
