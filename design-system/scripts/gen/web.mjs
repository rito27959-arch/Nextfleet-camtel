// Générateur web : nexfleet-jetons.css (custom properties) et catalogue.html (inspection visuelle des deux thèmes).
import { ENTETE, kebab, cheminsCouleurs, cheminsThematiquesNonCouleur, jetonsCommuns, rgba, nombre, toutesLesFaces, aplatsAvecTexte } from './commun.mjs';
import { versCss, MATRICES_DALTONISME } from '../lib/couleur.mjs';
import { px, ms, poids } from '../lib/jetons.mjs';

const pile = (f) => (Array.isArray(f) ? f : [f]).map((x) => (/[\s]/.test(x) && !/^(ui-|system-ui)/.test(x) ? `"${x}"` : x)).join(', ');

function ombreCss(s) {
  if (px(s.blur) === 0 && px(s.offsetY) === 0) return 'none';
  return `${nombre(px(s.offsetX))}px ${nombre(px(s.offsetY))}px ${nombre(px(s.blur))}px ${nombre(px(s.spread))}px ${versCss(rgba(s.color))}`;
}

export function genererWeb({ themes, meta }) {
  const dir = meta.direction.direction;
  const T = themes.clair;
  const couleurs = cheminsCouleurs(themes);
  const variables = cheminsThematiquesNonCouleur(themes);

  const blocTheme = (t) => {
    const l = couleurs.map((c) => `  --nf-${kebab(c)}: ${versCss(rgba(themes[t].get(c).valeur))};`);
    for (const c of variables) {
      const j = themes[t].get(c);
      if (j.type === 'shadow') l.push(`  --nf-${kebab(c)}: ${ombreCss(j.valeur)};`);
      else if (j.type === 'number') l.push(`  --nf-${kebab(c)}: ${nombre(j.valeur)};`);
    }
    const verre = { ...rgba(themes[t].get('color.material.glass').valeur), a: themes[t].get('material.glass.opacity').valeur };
    l.push(`  --nf-material-glass-fill: ${versCss(verre)};`);
    l.push(`  color-scheme: ${t === 'sombre' ? 'dark' : 'light'};`);
    return l.join('\n');
  };

  const communs = [];
  for (const j of jetonsCommuns(themes, 'dimension')) communs.push(`  --nf-${kebab(j.chemin)}: ${nombre(px(j.valeur))}px;`);
  for (const j of jetonsCommuns(themes, 'duration')) communs.push(`  --nf-${kebab(j.chemin)}: ${Math.round(ms(j.valeur))}ms;`);
  for (const j of jetonsCommuns(themes, 'cubicBezier')) communs.push(`  --nf-${kebab(j.chemin)}: cubic-bezier(${j.valeur.map(nombre).join(', ')});`);
  for (const j of jetonsCommuns(themes, 'number')) communs.push(`  --nf-${kebab(j.chemin)}: ${nombre(j.valeur)};`);
  for (const j of jetonsCommuns(themes, 'fontWeight')) communs.push(`  --nf-${kebab(j.chemin)}: ${poids(j.valeur)};`);
  for (const j of jetonsCommuns(themes, 'fontFamily')) communs.push(`  --nf-${kebab(j.chemin)}: ${pile(j.valeur)};`);
  const typos = [...T.values()].filter((j) => j.type === 'typography');
  for (const j of typos) {
    const v = j.valeur, k = kebab(j.chemin), fam = kebab(j.brut.fontFamily.replace(/[{}]/g, ''));
    communs.push(`  --nf-${k}-font-family: var(--nf-${fam});`, `  --nf-${k}-font-size: ${nombre(px(v.fontSize))}px;`,
      `  --nf-${k}-font-weight: ${poids(v.fontWeight)};`, `  --nf-${k}-line-height: ${nombre(v.lineHeight)};`,
      `  --nf-${k}-letter-spacing: ${nombre(px(v.letterSpacing))}px;`,
      `  --nf-${k}-font-feature-settings: ${j.extensions?.fontFeatures ? j.extensions.fontFeatures.map((x) => `"${x}"`).join(', ') : 'normal'};`);
  }

  const css = `${ENTETE(dir, '/*').replace(/\n\/\*/g, '\n *').replace(/$/, '\n */')}
${toutesLesFaces(themes).map((f) => `@font-face { font-family: "${f.familleCss}"; font-weight: ${f.poids}; font-style: normal; font-display: block; src: url("polices/${f.fichier.split('/').pop()}") format("truetype"); }`).join('\n')}
/* Thème clair par défaut ; sombre via [data-theme="dark"] ou la préférence système (sauf [data-theme="light"]). */
:root {
${communs.join('\n')}
}

:root, [data-theme="light"] {
${blocTheme('clair')}
}

[data-theme="dark"] {
${blocTheme('sombre')}
}

@media (prefers-color-scheme: dark) {
  :root:not([data-theme="light"]) {
${blocTheme('sombre').replace(/^/gm, '  ')}
  }
}

/* Classes typographiques */
${typos.map((j) => { const k = kebab(j.chemin); return `.nf-${k} { font-family: var(--nf-${k}-font-family); font-size: var(--nf-${k}-font-size); font-weight: var(--nf-${k}-font-weight); line-height: var(--nf-${k}-line-height); letter-spacing: var(--nf-${k}-letter-spacing); font-feature-settings: var(--nf-${k}-font-feature-settings); }`; }).join('\n')}
`;

  return { 'web/nexfleet-jetons.css': css, 'web/catalogue.html': catalogue({ themes, meta, couleurs }) };
}

const esc = (s) => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

function catalogue({ themes, meta, couleurs }) {
  const dir = meta.direction.direction;
  const statuts = Object.entries(meta.groupes).filter(([k]) => k.startsWith('status.')).map(([k, s]) => ({ cle: k.split('.')[1], ...s }));
  const typos = [...themes.clair.values()].filter((j) => j.type === 'typography');
  const puce = (s) => `<span class="puce" data-statut="${s.cle}" style="background:var(--nf-color-status-${s.cle}-container);color:var(--nf-color-status-${s.cle}-on-container)"><svg viewBox="0 0 24 24" width="16" height="16" aria-hidden="true"><path d="${s.svg}" fill="var(--nf-color-status-${s.cle}-content)"/></svg>${esc(s.libelle)}</span>`;
  const carte = `<svg class="fond-carte" viewBox="0 0 400 220" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
      <rect width="400" height="220" fill="var(--nf-color-map-land)"/>
      <path d="M0 170 C80 150 120 200 200 180 S330 140 400 160 V220 H0Z" fill="var(--nf-color-map-water)"/>
      <path d="M-10 60 L410 120 M120 -10 L180 230 M300 -10 L260 230" stroke="var(--nf-color-map-road)" stroke-width="12" fill="none"/>
      <polygon points="230,20 340,30 330,100 240,95" fill="none" stroke="var(--nf-color-map-geofence)" stroke-width="3" stroke-dasharray="8 5"/>
      <path d="M20 40 L130 70 L160 120 L280 135 L360 70" stroke="var(--nf-color-map-route)" stroke-width="5" fill="none" stroke-linecap="round" stroke-linejoin="round"/>
      <circle cx="280" cy="135" r="9" fill="var(--nf-color-map-vehicle)" stroke="var(--nf-color-map-vehicle-outline)" stroke-width="3"/>
      <text x="140" y="30" font-size="12" fill="var(--nf-color-map-label)" font-family="var(--nf-font-family-text)">Yaoundé — Centre</text>
    </svg>`;
  const aplats = aplatsAvecTexte(themes).filter((a) => a.sur && !a.chemin.startsWith('color.driving.') && !a.chemin.startsWith('color.status.'));
  const colonne = (t, attr) => `
  <section class="theme ecran" data-theme="${attr}" data-nom="${t}">
    <h2 class="nf-typography-title-large">Thème ${t}</h2>

    <h3 class="nf-typography-label secondaire">Boutons — cibles ${nombre(px(themes.clair.get('size.target.standard').valeur))} / ${nombre(px(themes.clair.get('size.target.field').valeur))} / ${nombre(px(themes.clair.get('size.target.driving').valeur))} px</h3>
    <div class="rangee">
      <button class="btn primaire" data-cible="size.target.standard">Valider</button>
      <button class="btn secondaire" data-cible="size.target.standard">Annuler</button>
      <button class="btn primaire focus" data-cible="size.target.standard">Focus</button>
      <button class="btn primaire" disabled>Désactivé</button>
    </div>
    <div class="rangee"><button class="btn primaire terrain" data-cible="size.target.field">Démarrer la mission</button></div>

    <h3 class="nf-typography-label secondaire">Champs</h3>
    <label class="champ"><span class="nf-typography-label secondaire">Kilométrage</span><input data-cible="size.target.standard" placeholder="ex. 124 500" class="nf-typography-numeric"></label>
    <label class="champ"><span class="nf-typography-label secondaire">Immatriculation (focus)</span><input data-cible="size.target.standard" class="focus" value="CE 123 AB"></label>

    <h3 class="nf-typography-label secondaire">Statuts (forme + libellé + couleur)</h3>
    <div class="rangee">${statuts.map(puce).join('')}</div>
    <div class="rangee">${statuts.map((s) => `<span class="nf-typography-body" style="color:var(--nf-color-status-${s.cle}-content)">${esc(s.glyphe)} ${esc(s.libelle)}</span>`).join(' ')}</div>

    <h3 class="nf-typography-label secondaire">Cartes</h3>
    <div class="carte-ui e1">
      <div class="rangee-espacee"><span class="plaque nf-typography-plate">LT 482 CE</span>${puce(statuts[1])}</div>
      <div class="nf-typography-title">Toyota Hilux — Direction Centre</div>
      <div class="secondaire nf-typography-body">Vidange dans <span class="nf-typography-numeric">1 240</span> km · dernier plein <span class="nf-typography-numeric">62,40</span> L</div>
      <div class="tertiaire nf-typography-caption">Mis à jour il y a 4 min</div>
      <hr><a class="lien nf-typography-label" href="#">Ouvrir la fiche</a>
    </div>
    <div class="carte-ui e2"><span class="nf-typography-headline">27</span> <span class="secondaire nf-typography-body">véhicules actifs</span></div>
    <div class="inverse nf-typography-body">Surface inverse — <span style="color:var(--nf-color-inverse-accent)">lien inverse</span></div>

    ${aplats.length ? `<h3 class="nf-typography-label secondaire">Aplats (le texte posé dessus est toujours le jeton « on-… »)</h3>
    <div class="bento">${aplats.map((a, i) => `<div class="tuile" data-aplat="${a.chemin}" style="background:var(--nf-${kebab(a.chemin)});color:var(--nf-${kebab(a.sur)})"><span class="nf-typography-label">${esc(a.chemin.split('.').pop())}</span><span class="${themes.clair.has('typography.hero') ? 'nf-typography-hero' : 'nf-typography-display'}">${[37, 5, 12, 148][i % 4]}</span></div>`).join('')}</div>` : ''}

    <h3 class="nf-typography-label secondaire">Verre sur carte</h3>
    <div class="carte-geo">${carte}
      <div class="verre"><div class="nf-typography-title">Mission M-2041</div><div class="secondaire nf-typography-body">Douala → Édéa · 63 km restants</div></div>
    </div>

    <h3 class="nf-typography-label secondaire">Mode conduite (≥ 7:1)</h3>
    <div class="conduite">
      <div class="nf-typography-driving" style="color:var(--nf-color-driving-text)">Tourner à droite dans 300 m</div>
      <div class="nf-typography-title-large" style="color:var(--nf-color-driving-text-secondary)">N3 — Édéa · 41 km</div>
      <button class="btn conduite" data-cible="size.target.driving">Arrivé</button>
    </div>

    <h3 class="nf-typography-label secondaire">Typographie</h3>
    ${typos.map((j) => `<div class="nf-${j.chemin.replace('.', '-')} specimen"><span class="etiquette">${j.chemin.split('.')[1]} · ${nombre(px(j.valeur.fontSize))}</span>${j.chemin.endsWith('plate') ? 'LT 482 CE' : j.chemin.endsWith('numeric') ? '1 234 567,89 · 0 111 888' : 'Flotte CAMTEL'}</div>`).join('\n    ')}

    <h3 class="nf-typography-label secondaire">Couleurs sémantiques</h3>
    <div class="nuancier" data-documentation>${couleurs.map((c) => `<div class="pastille"><span style="background:var(--nf-${c.replaceAll('.', '-')})"></span><code>${c.replace('color.', '')}</code></div>`).join('')}</div>
  </section>`;

  const vitesse = themes.clair.has('typography.speed') ? 'nf-typography-speed' : 'nf-typography-driving';
  const conduite = `
  <section class="theme ecran conduite-ecran" data-theme="light" data-nom="conduite">
    <h2 class="nf-typography-title-large" style="color:var(--nf-color-text-primary)">Conduite (jetons color.driving.*)</h2>
    <div class="telephone">
      <div class="rangee">${statuts.slice(0, 2).map(puce).join('')}</div>
      <div class="instruction" data-unique="color.driving.highlight"><span class="nf-typography-driving">400 m</span><span class="nf-typography-label">Route d’Obala</span></div>
      <svg class="carte-conduite" viewBox="0 0 320 150" aria-hidden="true"><rect width="320" height="150" rx="24" fill="var(--nf-color-driving-map-land)"/>
        <path d="M0 40 L320 60 M90 0 L120 150 M240 0 L220 150" stroke="var(--nf-color-driving-text-secondary)" stroke-opacity=".35" stroke-width="3" fill="none"/>
        <path d="M160 150 L160 100 Q165 70 260 40" stroke="var(--nf-color-driving-map-route)" stroke-width="9" fill="none" stroke-linecap="round"/>
        <circle cx="160" cy="112" r="11" fill="var(--nf-color-driving-action)" stroke="var(--nf-color-driving-background)" stroke-width="3"/></svg>
      <div class="rangee-espacee"><span class="${vitesse}" style="color:var(--nf-color-driving-text)">64</span><span class="nf-typography-label" style="color:var(--nf-color-driving-text-secondary)">km/h</span></div>
      <div class="trio">${[['38 km', 'restant'], ['08:21', 'arrivée'], ['62 %', 'réservoir']].map(([a, b]) => `<div class="case"><span class="nf-typography-title" style="color:var(--nf-color-driving-text)">${a}</span><span class="nf-typography-caption" style="color:var(--nf-color-driving-text-secondary)">${b}</span></div>`).join('')}</div>
      <div class="case bon" style="background:var(--nf-color-expressive-rose, var(--nf-color-driving-surface));color:var(--nf-color-expressive-on-rose, var(--nf-color-driving-text))"><span class="nf-typography-caption">Bon carburant actif</span><span class="nf-typography-title">BC-0412 · 40 L</span></div>
      <div class="rangee"><button class="btn rond" data-cible="size.target.driving" aria-label="Signaler un incident" style="background:var(--nf-color-expressive-rose, var(--nf-color-driving-surface));color:var(--nf-color-expressive-on-rose, var(--nf-color-driving-text))">!</button>
        <button class="btn conduite pilule" data-cible="size.target.driving">Arrivé à Obala →</button></div>
    </div>
  </section>`;

  const filtres = Object.entries(MATRICES_DALTONISME).map(([nom, m]) =>
    `<filter id="cvd-${nom}" color-interpolation-filters="linearRGB"><feColorMatrix type="matrix" values="${m.map((l) => `${l.join(' ')} 0 0`).join('  ')}  0 0 0 1 0"/></filter>`).join('\n    ');
  const bandeDaltonisme = (t, attr) => `
    <div class="cvd" data-theme="${attr}">
      ${['aucune', ...Object.keys(MATRICES_DALTONISME)].map((sim) => `<div class="cvd-col" ${sim === 'aucune' ? '' : `style="filter:url(#cvd-${sim})"`}>
        <div class="nf-typography-caption secondaire">${t} · ${sim === 'aucune' ? 'vision typique' : sim}</div>
        <div class="pile">${statuts.map(puce).join('')}</div>
        <svg viewBox="0 0 160 40" width="160" height="40"><rect width="160" height="40" fill="var(--nf-color-map-land)"/><path d="M5 30 L60 10 L100 28 L155 8" stroke="var(--nf-color-map-route)" stroke-width="4" fill="none"/><rect x="70" y="4" width="40" height="30" fill="none" stroke="var(--nf-color-map-geofence)" stroke-width="3" stroke-dasharray="5 3"/><circle cx="100" cy="28" r="6" fill="var(--nf-color-map-vehicle)" stroke="var(--nf-color-map-vehicle-outline)" stroke-width="2"/></svg>
      </div>`).join('')}
    </div>`;

  return `<!DOCTYPE html>
<!-- FICHIER GÉNÉRÉ — NE PAS MODIFIER. Source : design-system/directions/${esc(dir)}/ — node design-system/scripts/generer.mjs -->
<html lang="fr">
<head>
<meta charset="utf-8">
<title>NexFleet — catalogue du design system (${esc(dir)})</title>
<link rel="stylesheet" href="nexfleet-jetons.css">
<style>
  * { box-sizing: border-box; }
  body { margin: 0; font-family: var(--nf-font-family-text); background: #808080; width: 1720px; }
  .bandeau { padding: 12px 24px; background: #FFF4C2; color: #3D2A00; font: 600 15px/1.4 var(--nf-font-family-text); border-bottom: 2px solid #3D2A00; }
  .grille { display: grid; grid-template-columns: 1fr 1fr 440px; }
  .conduite-ecran { background: var(--nf-color-background); }
  .telephone { background: var(--nf-color-driving-background); border-radius: 40px; padding: var(--nf-space-5); display: flex; flex-direction: column; gap: var(--nf-space-3); border: 8px solid #000; }
  .instruction { background: var(--nf-color-driving-highlight); color: var(--nf-color-driving-on-highlight); border-radius: var(--nf-radius-xl); padding: var(--nf-space-4); display: flex; flex-direction: column; }
  .carte-conduite { width: 100%; height: auto; display: block; }
  .trio { display: grid; grid-template-columns: repeat(3, 1fr); gap: var(--nf-space-2); }
  .case { background: var(--nf-color-driving-surface); border-radius: var(--nf-radius-lg); padding: var(--nf-space-3); display: flex; flex-direction: column; }
  .btn.rond { min-height: var(--nf-size-target-driving); min-width: var(--nf-size-target-driving); border-radius: var(--nf-radius-full); padding: 0; font: 800 28px/1 var(--nf-font-family-display); }
  .btn.pilule { flex: 1; border-radius: var(--nf-radius-full); }
  .bento { display: grid; grid-template-columns: 1fr 1fr; gap: var(--nf-space-3); }
  .tuile { min-height: 150px; padding: var(--nf-space-4); display: flex; flex-direction: column; justify-content: space-between;
    border-radius: var(--nf-radius-tile-top-start, var(--nf-radius-xl)) var(--nf-radius-tile-top-end, var(--nf-radius-xl)) var(--nf-radius-tile-bottom-end, var(--nf-radius-xl)) var(--nf-radius-tile-bottom-start, var(--nf-radius-xl)); }
  .theme { background: var(--nf-color-background); color: var(--nf-color-text-primary); padding: var(--nf-space-6); display: flex; flex-direction: column; gap: var(--nf-space-3); }
  h2, h3 { margin: var(--nf-space-2) 0 0; }
  .secondaire { color: var(--nf-color-text-secondary); } .tertiaire { color: var(--nf-color-text-tertiary); }
  .rangee { display: flex; flex-wrap: wrap; gap: var(--nf-space-2); align-items: center; }
  .rangee-espacee { display: flex; justify-content: space-between; align-items: center; }
  .btn { min-height: var(--nf-size-target-standard); min-width: var(--nf-size-target-standard); padding: 0 var(--nf-space-6); border: 0; border-radius: var(--nf-radius-lg);
    font: var(--nf-typography-label-font-weight) var(--nf-typography-label-font-size)/1 var(--nf-typography-label-font-family); letter-spacing: var(--nf-typography-label-letter-spacing); cursor: pointer;
    transition: background var(--nf-motion-duration-short) var(--nf-motion-easing-standard); }
  .btn.pilule.conduite { min-width: 0; }
  .btn.primaire { background: var(--nf-color-action-accent); color: var(--nf-color-action-on-accent); }
  .btn.primaire:active { background: var(--nf-color-action-accent-pressed); }
  .btn.secondaire { background: var(--nf-color-action-accent-container); color: var(--nf-color-action-on-accent-container); }
  .btn.focus, input.focus { outline: var(--nf-size-border-focus) solid var(--nf-color-focus); outline-offset: 2px; }
  .btn:disabled { opacity: .38; }
  .btn.terrain { min-height: var(--nf-size-target-field); font-size: var(--nf-typography-title-font-size); }
  .btn.conduite { min-height: var(--nf-size-target-driving); background: var(--nf-color-driving-action); color: var(--nf-color-driving-on-action);
    font: var(--nf-typography-driving-font-weight) var(--nf-typography-driving-font-size)/1 var(--nf-typography-driving-font-family); }
  .champ { display: flex; flex-direction: column; gap: var(--nf-space-1); }
  .champ input { min-height: var(--nf-size-target-standard); padding: 0 var(--nf-space-3); border: var(--nf-size-border-hairline) solid var(--nf-color-border-control); border-radius: var(--nf-radius-md);
    background: var(--nf-color-surface); color: var(--nf-color-text-primary); font-size: var(--nf-typography-body-large-font-size); }
  .champ input::placeholder { color: var(--nf-color-text-tertiary); }
  .puce { display: inline-flex; align-items: center; gap: var(--nf-space-2); min-height: var(--nf-size-icon-xl); padding: var(--nf-space-1) var(--nf-space-3) var(--nf-space-1) var(--nf-space-2);
    border-radius: var(--nf-radius-full); font: var(--nf-typography-label-font-weight) var(--nf-typography-label-font-size)/1 var(--nf-typography-label-font-family); }
  .carte-ui { background: var(--nf-color-surface-elevated); border-radius: var(--nf-radius-xl); padding: var(--nf-space-4); display: flex; flex-direction: column; gap: var(--nf-space-2); }
  .carte-ui.e1 { box-shadow: var(--nf-elevation-1); } .carte-ui.e2 { box-shadow: var(--nf-elevation-2); }
  .carte-ui hr { border: 0; border-top: var(--nf-size-border-hairline) solid var(--nf-color-separator); width: 100%; margin: 0; }
  .lien { color: var(--nf-color-action-accent); }
  .plaque { border: var(--nf-size-border-focus) solid var(--nf-color-text-primary); border-radius: var(--nf-radius-sm); padding: 0 var(--nf-space-2); background: var(--nf-color-surface); }
  .inverse { background: var(--nf-color-inverse-surface); color: var(--nf-color-inverse-text); padding: var(--nf-space-3) var(--nf-space-4); border-radius: var(--nf-radius-lg); }
  .carte-geo { position: relative; height: 220px; border-radius: var(--nf-radius-xl); overflow: hidden; }
  .fond-carte { position: absolute; inset: 0; width: 100%; height: 100%; }
  .verre { position: absolute; left: var(--nf-space-4); right: var(--nf-space-4); bottom: var(--nf-space-4); padding: var(--nf-space-3) var(--nf-space-4); border-radius: var(--nf-radius-xl);
    background: var(--nf-material-glass-fill); -webkit-backdrop-filter: blur(var(--nf-material-glass-blur)); backdrop-filter: blur(var(--nf-material-glass-blur)); border: var(--nf-size-border-hairline) solid var(--nf-color-separator); }
  .conduite { background: var(--nf-color-driving-background); padding: var(--nf-space-6); border-radius: var(--nf-radius-xl); display: flex; flex-direction: column; gap: var(--nf-space-3); border: var(--nf-size-border-hairline) solid var(--nf-color-separator); }
  .specimen { display: flex; align-items: baseline; gap: var(--nf-space-3); white-space: nowrap; overflow: hidden; }
  .etiquette { font: 400 11px/1 var(--nf-font-family-mono); color: var(--nf-color-text-tertiary); width: 110px; flex: none; letter-spacing: 0; }
  .nuancier { display: grid; grid-template-columns: repeat(3, 1fr); gap: var(--nf-space-1) var(--nf-space-3); }
  .pastille { display: flex; align-items: center; gap: var(--nf-space-2); font-size: 11px; }
  .pastille span { width: 22px; height: 22px; border-radius: var(--nf-radius-sm); border: 1px solid var(--nf-color-separator); flex: none; }
  .pastille code { color: var(--nf-color-text-secondary); }
  .cvd { display: grid; grid-template-columns: repeat(4, 1fr); gap: var(--nf-space-3); padding: var(--nf-space-4) var(--nf-space-6); background: var(--nf-color-background); color: var(--nf-color-text-primary); }
  .cvd .pile { display: flex; flex-direction: column; align-items: flex-start; gap: var(--nf-space-1); margin: var(--nf-space-2) 0; }
</style>
</head>
<body>
  <div class="bandeau">Direction « ${esc(dir)} » — ${meta.direction.statut === 'provisoire' ? 'THÈME DE DÉMONSTRATION PROVISOIRE : sert à tester l’infrastructure, ce n’est pas une proposition esthétique.' : esc(meta.direction.avertissement ?? '')}</div>
  <svg width="0" height="0" style="position:absolute" aria-hidden="true">
    ${filtres}
  </svg>
  <div class="grille">${colonne('clair', 'light')}${colonne('sombre', 'dark')}${conduite}</div>
  <section id="daltonisme">
    ${bandeDaltonisme('clair', 'light')}
    ${bandeDaltonisme('sombre', 'dark')}
  </section>
</body>
</html>
`;
}
