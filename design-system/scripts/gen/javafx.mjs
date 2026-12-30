// Générateur JavaFX : nexfleet-jetons.css (couleurs « looked-up » -nf-… dans .root / .root.dark),
// nexfleet-composants.css (classes .nf-… ; les dimensions y sont recopiées car JavaFX ne résout que des couleurs),
// NfJetons.java (dimensions, durées, courbes, ressorts, statuts — tout ce qu'une feuille JavaFX ne peut pas porter).
import { ENTETE, kebab, cheminsCouleurs, jetonsCommuns, rgba, nombre, CONSTANTE, camel, faceDuStyle, toutesLesFaces, aplatsAvecTexte } from './commun.mjs';
import { versCss, versHex } from '../lib/couleur.mjs';
import { px, ms, poids } from '../lib/jetons.mjs';

export const CLASSE_SOMBRE = 'dark';
const v = (c) => `-nf-${kebab(c)}`; // color.text.primary → -nf-color-text-primary

function familleFx(themes, chemin) {
  let j = themes.clair.get(chemin);
  while (!j.extensions?.javafx && j.alias) j = themes.clair.get(j.alias);
  return j.extensions?.javafx ?? 'System';
}

export function genererJavafx({ themes, meta }) {
  const dir = meta.direction.direction;
  const couleurs = cheminsCouleurs(themes);
  const T = themes.clair;
  const d = (c) => `${nombre(px(T.get(c).valeur))}px`;
  const n = (c) => nombre(px(T.get(c).valeur));

  const bloc = (t) => {
    const lignes = couleurs.map((c) => `    ${v(c)}: ${versCss(rgba(themes[t].get(c).valeur))};`);
    // verre : la teinte et l'opacité sont combinées ici (JavaFX ne sait pas appliquer une opacité à une couleur nommée)
    const verre = { ...rgba(themes[t].get('color.material.glass').valeur), a: themes[t].get('material.glass.opacity').valeur };
    lignes.push(`    -nf-material-glass-fill: ${versCss(verre)};`);
    return lignes.join('\n');
  };
  const faces = toutesLesFaces(themes);
  const fontFace = faces.length ? `/* Polices OFL embarquées (chemins relatifs à cette feuille ; JavaFX les charge au chargement de la feuille). */
${faces.map((f) => `@font-face { font-family: "${f.javafx.famille}"; src: url("polices/${f.fichier.split('/').pop()}"); }`).join('\n')}
` : '';
  const jetonsCss = `${ENTETE(dir, '/*').replace(/\n\/\*/g, '\n *').replace(/$/, '\n */')}
${fontFace}/* Couleurs sémantiques « looked-up » (JavaFX ne résout que les couleurs). Thème sombre : ajouter la classe "${CLASSE_SOMBRE}" à la racine. */
.root {
${bloc('clair')}
}

.root.${CLASSE_SOMBRE} {
${bloc('sombre')}
}
`;

  // ---- composants
  const typo = [...T.values()].filter((j) => j.type === 'typography');
  const familleDe = (j) => j.brut.fontFamily.replace(/[{}]/g, '');
  // JavaFX ne distingue que normal/gras dans une famille : on vise la face embarquée exacte (famille propre à la graisse).
  const policeCss = (j) => {
    const val = j.valeur, taille = px(val.fontSize), w = poids(val.fontWeight);
    const f = faceDuStyle(themes, j, w);
    if (f) return `-fx-font-family: "${f.javafx.famille}"; -fx-font-size: ${nombre(taille)}px; -fx-font-weight: ${f.javafx.gras ? 'bold' : 'normal'};`;
    return `-fx-font-family: "${familleFx(themes, familleDe(j))}"; -fx-font-size: ${nombre(taille)}px; -fx-font-weight: ${w};`;
  };
  const style = (nom) => T.get(`typography.${nom}`);
  const ombre = (niveau) => {
    const s = T.get(`elevation.${niveau}`).valeur;
    if (px(s.blur) === 0) return 'null';
    // approximation : rayon gaussien JavaFX = flou DTCG ; l'écart DTCG (spread, en px) n'a pas d'équivalent exact
    return `dropshadow(gaussian, -nf-color-shadow, ${nombre(px(s.blur))}, 0, ${nombre(px(s.offsetX))}, ${nombre(px(s.offsetY))})`;
  };
  const statuts = Object.entries(meta.groupes).filter(([k]) => k.startsWith('status.'));
  const bouton = (cls, fond, fondPresse, texte, cible, styleTexte) => `
.button.${cls} {
    -fx-background-color: ${fond};
    -fx-text-fill: ${texte};
    -fx-background-radius: ${d('radius.lg')};
    -fx-border-radius: ${d('radius.lg')};
    -fx-min-height: ${d(cible)};
    -fx-pref-height: ${d(cible)};
    -fx-min-width: ${d(cible)};
    -fx-padding: 0 ${d('space.6')};
    ${policeCss(style(styleTexte))}
    -fx-cursor: hand;
}
.button.${cls}:hover, .button.${cls}:armed { -fx-background-color: ${fondPresse}; }
.button.${cls}:focused {
    -fx-border-color: -nf-color-focus;
    -fx-border-width: ${d('size.border.focus')};
    -fx-border-insets: -${n('size.border.focus') + 1}px;
}
.button.${cls}:disabled { -fx-opacity: 0.38; }`;

  const composantsCss = `${ENTETE(dir, '/*').replace(/\n\/\*/g, '\n *').replace(/$/, '\n */')}
/* Composants de base NexFleet. Requiert nexfleet-jetons.css chargée AVANT. Les dimensions sont recopiées depuis les jetons. */

.nf-racine {
    -fx-background-color: -nf-color-background;
    ${policeCss(style('body'))}
}

/* ---- typographie (JavaFX : pas d'interlettrage ni de chiffres tabulaires en CSS — voir README) */
${typo.map((j) => `.nf-type-${j.chemin.split('.')[1]} { ${policeCss(j)} -fx-line-spacing: ${nombre(Math.max(0, px(j.valeur.fontSize) * (j.valeur.lineHeight - 1)))}px; }`).join('\n')}

.nf-texte-primaire { -fx-text-fill: -nf-color-text-primary; }
.nf-texte-secondaire { -fx-text-fill: -nf-color-text-secondary; }
.nf-texte-tertiaire { -fx-text-fill: -nf-color-text-tertiary; }
.nf-texte-accent { -fx-text-fill: -nf-color-action-accent; }

/* ---- boutons (cibles : standard ${d('size.target.standard')}, terrain ${d('size.target.field')}, conduite ${d('size.target.driving')}) */
${bouton('nf-bouton', '-nf-color-action-accent', '-nf-color-action-accent-pressed', '-nf-color-action-on-accent', 'size.target.standard', 'label')}
${bouton('nf-bouton-secondaire', '-nf-color-action-accent-container', '-nf-color-surface-sunken', '-nf-color-action-on-accent-container', 'size.target.standard', 'label')}
${bouton('nf-bouton-terrain', '-nf-color-action-accent', '-nf-color-action-accent-pressed', '-nf-color-action-on-accent', 'size.target.field', 'title')}
${bouton('nf-bouton-conduite', '-nf-color-driving-action', '-nf-color-action-accent-pressed', '-nf-color-driving-on-action', 'size.target.driving', 'driving')}

/* ---- champs */
.text-field.nf-champ {
    -fx-background-color: -nf-color-surface;
    -fx-text-fill: -nf-color-text-primary;
    -fx-prompt-text-fill: -nf-color-text-tertiary;
    -fx-highlight-fill: -nf-color-action-accent-container;
    -fx-highlight-text-fill: -nf-color-action-on-accent-container;
    -fx-border-color: -nf-color-border-control;
    -fx-border-width: ${d('size.border.hairline')};
    -fx-border-radius: ${d('radius.md')};
    -fx-background-radius: ${d('radius.md')};
    -fx-min-height: ${d('size.target.standard')};
    -fx-pref-height: ${d('size.target.standard')};
    -fx-padding: 0 ${d('space.3')};
    ${policeCss(style('body-large'))}
}
.text-field.nf-champ:focused {
    -fx-border-color: -nf-color-focus;
    -fx-border-width: ${d('size.border.focus')};
}
.nf-champ-libelle { -fx-text-fill: -nf-color-text-secondary; ${policeCss(style('label'))} }

/* ---- puces de statut : conteneur + forme (SVG) + libellé — jamais la couleur seule */
.nf-puce {
    -fx-background-radius: ${d('radius.full')};
    -fx-padding: ${d('space.1')} ${d('space.3')} ${d('space.1')} ${d('space.2')};
    -fx-spacing: ${d('space.2')};
    -fx-alignment: center-left;
    -fx-min-height: ${d('size.icon.xl')};
}
.nf-puce-forme {
    -fx-min-width: ${d('size.icon.sm')}; -fx-pref-width: ${d('size.icon.sm')}; -fx-max-width: ${d('size.icon.sm')};
    -fx-min-height: ${d('size.icon.sm')}; -fx-pref-height: ${d('size.icon.sm')}; -fx-max-height: ${d('size.icon.sm')};
    -fx-scale-shape: true;
}
.nf-puce-libelle { ${policeCss(style('label'))} }
${statuts.map(([k, s]) => {
    const st = k.split('.')[1];
    return `.nf-puce.nf-statut-${st} { -fx-background-color: -nf-color-status-${st}-container; }
.nf-statut-${st} .nf-puce-forme { -fx-background-color: -nf-color-status-${st}-content; -fx-shape: "${s.svg}"; }
.nf-statut-${st} .nf-puce-libelle { -fx-text-fill: -nf-color-status-${st}-on-container; }
.nf-statut-${st}-texte { -fx-text-fill: -nf-color-status-${st}-content; }`;
  }).join('\n')}

/* ---- cartes et matières */
.nf-carte {
    -fx-background-color: -nf-color-surface-elevated;
    -fx-background-radius: ${d('radius.xl')};
    -fx-padding: ${d('space.4')};
    -fx-spacing: ${d('space.2')};
    -fx-effect: ${ombre(1)};
}
.nf-carte-elevee { -fx-effect: ${ombre(2)}; }
.nf-carte-flottante { -fx-effect: ${ombre(3)}; }
.nf-verre {
    -fx-background-color: -nf-material-glass-fill;
    -fx-background-radius: ${d('radius.xl')};
    -fx-border-color: -nf-color-separator;
    -fx-border-radius: ${d('radius.xl')};
    -fx-padding: ${d('space.4')};
}
.nf-separateur { -fx-background-color: -nf-color-separator; -fx-min-height: ${d('size.border.hairline')}; -fx-max-height: ${d('size.border.hairline')}; }
.nf-plaque {
    -fx-background-color: -nf-color-surface;
    -fx-border-color: -nf-color-text-primary;
    -fx-border-width: ${d('size.border.focus')};
    -fx-border-radius: ${d('radius.sm')};
    -fx-background-radius: ${d('radius.sm')};
    -fx-padding: ${d('space.1')} ${d('space.2')};
    -fx-text-fill: -nf-color-text-primary;
    ${policeCss(style('plate'))}
}

/* ---- aplats (jamais porteurs de texte sur le fond : le texte posé dessus est le frère « on-… ») */
${aplatsAvecTexte(themes).filter((a) => a.sur).map((a) => `.nf-aplat-${kebab(a.chemin.replace(/^color\./, ''))} { -fx-background-color: ${v(a.chemin)}; -fx-background-radius: ${d('radius.xl')}; -fx-padding: ${d('space.4')}; }
.nf-aplat-${kebab(a.chemin.replace(/^color\./, ''))} .label { -fx-text-fill: ${v(a.sur)}; }
.button.nf-aplat-${kebab(a.chemin.replace(/^color\./, ''))}, .button.nf-aplat-${kebab(a.chemin.replace(/^color\./, ''))}:hover, .button.nf-aplat-${kebab(a.chemin.replace(/^color\./, ''))}:armed { -fx-background-color: ${v(a.chemin)}; -fx-text-fill: ${v(a.sur)}; -fx-padding: 0 ${d('space.6')}; }`).join('\n')}
${T.has('radius.tile.top-start') ? `.nf-tuile { -fx-background-radius: ${['top-start', 'top-end', 'bottom-end', 'bottom-start'].map((k) => d(`radius.tile.${k}`)).join(' ')}; }` : ''}
.nf-pilule, .button.nf-pilule { -fx-background-radius: ${d('radius.full')}; -fx-border-radius: ${d('radius.full')}; }

/* ---- mode conduite */
.nf-conduite { -fx-background-color: -nf-color-driving-background; -fx-padding: ${d('space.6')}; -fx-spacing: ${d('space.4')}; }
.nf-conduite-surface { -fx-background-color: -nf-color-driving-surface; -fx-background-radius: ${d('radius.lg')}; -fx-padding: ${d('space.3')}; }
.nf-conduite-surface .label { -fx-text-fill: -nf-color-driving-text; }
.nf-conduite-surface .nf-conduite-texte-secondaire { -fx-text-fill: -nf-color-driving-text-secondary; ${policeCss(style('caption'))} }
.nf-conduite-instruction { -fx-background-color: -nf-color-driving-highlight; -fx-background-radius: ${d('radius.xl')}; -fx-padding: ${d('space.4')}; }
.nf-conduite-instruction .label { -fx-text-fill: -nf-color-driving-on-highlight; }
.nf-conduite-carte { -fx-background-color: -nf-color-driving-map-land; -fx-background-radius: ${d('radius.xl')}; }
.nf-conduite-vitesse { -fx-text-fill: -nf-color-driving-text; ${policeCss(T.get('typography.speed') ?? style('driving'))} }
.nf-conduite-texte { -fx-text-fill: -nf-color-driving-text; ${policeCss(style('driving'))} }
.nf-conduite-texte-secondaire { -fx-text-fill: -nf-color-driving-text-secondary; ${policeCss(style('title-large'))} }
`;

  // ---- NfJetons.java
  const communs = ['dimension', 'duration', 'number', 'cubicBezier', 'fontWeight'].flatMap((ty) => jetonsCommuns(themes, ty));
  const jLigne = (j) => {
    const nom = CONSTANTE(j.chemin);
    switch (j.type) {
      case 'dimension': return `    public static final double ${nom} = ${nombre(px(j.valeur))};`;
      case 'duration': return `    public static final Duration ${nom} = Duration.millis(${Math.round(ms(j.valeur))});`;
      case 'number': return `    public static final double ${nom} = ${nombre(j.valeur)};`;
      case 'fontWeight': return `    public static final int ${nom} = ${poids(j.valeur)};`;
      case 'cubicBezier': return `    public static final Interpolator ${nom} = Interpolator.SPLINE(${j.valeur.map(nombre).join(', ')});`;
      default: return '';
    }
  };
  const java = `${ENTETE(dir)}
package cm.camtel.nextfleet.designsystem;

import javafx.animation.Interpolator;
import javafx.scene.paint.Color;
import javafx.util.Duration;

/** Jetons NexFleet pour le code JavaFX (ce que le CSS JavaFX ne peut pas porter : dimensions, mouvement, statuts). */
public final class NfJetons {
    private NfJetons() {}

    public static final String DIRECTION = ${JSON.stringify(dir)};
    public static final boolean PROVISOIRE = ${meta.direction.statut === 'provisoire'};
    /** Classe CSS à ajouter à la racine de la scène pour le thème sombre. */
    public static final String CLASSE_SOMBRE = ${JSON.stringify(CLASSE_SOMBRE)};

${communs.map(jLigne).filter(Boolean).join('\n')}

    /** Polices embarquées (dossier polices/ à côté des feuilles ; aussi déclarées en @font-face dans nexfleet-jetons.css). */
    public static final String[] POLICES = { ${toutesLesFaces(themes).map((f) => JSON.stringify(f.fichier.split('/').pop())).join(', ')} };

    public static final double MATERIAL_GLASS_OPACITY_CLAIR = ${nombre(themes.clair.get('material.glass.opacity').valeur)};
    public static final double MATERIAL_GLASS_OPACITY_SOMBRE = ${nombre(themes.sombre.get('material.glass.opacity').valeur)};

    /** Statut : forme (chemin SVG 24×24) + libellé ; la couleur n'est qu'un renfort. */
    public enum Statut {
${Object.entries(meta.groupes).filter(([k]) => k.startsWith('status.')).map(([k, s]) => `        ${CONSTANTE(k.split('.')[1])}(${JSON.stringify(k.split('.')[1])}, ${JSON.stringify(s.libelle)}, ${JSON.stringify(s.forme)}, ${JSON.stringify(s.glyphe)}, ${JSON.stringify(s.svg)})`).join(',\n')};

        public final String cle, libelle, forme, glyphe, cheminSvg;
        Statut(String cle, String libelle, String forme, String glyphe, String cheminSvg) {
            this.cle = cle; this.libelle = libelle; this.forme = forme; this.glyphe = glyphe; this.cheminSvg = cheminSvg;
        }
        /** Classe CSS de la puce (voir nexfleet-composants.css). */
        public String classeCss() { return "nf-statut-" + cle; }
    }

    /** Couleurs sémantiques : nom de jeton, variable CSS, valeurs claire et sombre. */
    public enum Couleur {
${couleurs.map((c) => `        ${CONSTANTE(c.replace(/^color\./, ''))}(${JSON.stringify(c)}, ${JSON.stringify(v(c))}, ${JSON.stringify(versHex(rgba(themes.clair.get(c).valeur), true))}, ${JSON.stringify(versHex(rgba(themes.sombre.get(c).valeur), true))})`).join(',\n')};

        public final String jeton, variableCss, clair, sombre;
        Couleur(String jeton, String variableCss, String clair, String sombre) {
            this.jeton = jeton; this.variableCss = variableCss; this.clair = clair; this.sombre = sombre;
        }
        public Color valeur(boolean sombreActif) { return Color.web(sombreActif ? sombre : clair); }
    }
}
`;
  return {
    'javafx/nexfleet-jetons.css': jetonsCss,
    'javafx/nexfleet-composants.css': composantsCss,
    'javafx/cm/camtel/nextfleet/designsystem/NfJetons.java': java,
  };
}
