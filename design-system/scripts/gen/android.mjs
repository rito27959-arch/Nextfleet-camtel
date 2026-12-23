// Générateur Kotlin / Jetpack Compose : NfTokens.kt (valeurs) et NfTheme.kt (ColorScheme M3, Typography, Shapes, thème).
import { ENTETE, camel, cheminsCouleurs, cheminsThematiquesNonCouleur, jetonsCommuns, rgba, nombre, facesDe, toutesLesFaces } from './commun.mjs';
import { versArgb } from '../lib/couleur.mjs';
import { px, ms, poids } from '../lib/jetons.mjs';

export const PAQUET = 'cm.camtel.nextfleet.designsystem';
const CHEMIN_PAQUET = PAQUET.replaceAll('.', '/');

/** Correspondance Material 3 → jetons sémantiques NexFleet (propre à la plateforme, indépendante de la direction). */
export const M3 = {
  primary: 'color.action.accent', onPrimary: 'color.action.on-accent',
  primaryContainer: 'color.action.accent-container', onPrimaryContainer: 'color.action.on-accent-container',
  inversePrimary: 'color.inverse.accent',
  secondary: 'color.text.secondary', onSecondary: 'color.surface',
  secondaryContainer: 'color.surface-sunken', onSecondaryContainer: 'color.text.primary',
  tertiary: 'color.status.info.content', onTertiary: 'color.surface',
  tertiaryContainer: 'color.status.info.container', onTertiaryContainer: 'color.status.info.on-container',
  background: 'color.background', onBackground: 'color.text.primary',
  surface: 'color.surface', onSurface: 'color.text.primary',
  surfaceVariant: 'color.surface-sunken', onSurfaceVariant: 'color.text.secondary',
  surfaceTint: 'color.action.accent',
  inverseSurface: 'color.inverse.surface', inverseOnSurface: 'color.inverse.text',
  error: 'color.status.danger.content', onError: 'color.surface',
  errorContainer: 'color.status.danger.container', onErrorContainer: 'color.status.danger.on-container',
  outline: 'color.border.control', outlineVariant: 'color.separator', scrim: 'color.scrim',
  surfaceBright: 'color.surface-elevated', surfaceDim: 'color.surface-sunken',
  surfaceContainerLowest: 'color.surface', surfaceContainerLow: 'color.background', surfaceContainer: 'color.surface',
  surfaceContainerHigh: 'color.surface-elevated', surfaceContainerHighest: 'color.surface-sunken',
};

/** Correspondance Typography M3 → styles NexFleet. */
export const M3_TYPO = {
  displayLarge: 'display-large', displayMedium: 'display', displaySmall: 'headline',
  headlineLarge: 'headline', headlineMedium: 'title-large', headlineSmall: 'title-large',
  titleLarge: 'title-large', titleMedium: 'title', titleSmall: 'label',
  bodyLarge: 'body-large', bodyMedium: 'body', bodySmall: 'caption',
  labelLarge: 'label', labelMedium: 'label', labelSmall: 'caption',
};
export const M3_FORMES = { extraSmall: 'radius.sm', small: 'radius.md', medium: 'radius.lg', large: 'radius.xl', extraLarge: 'radius.xxl' };

const PREFIXES = { space: 's', elevation: 'level' };
const MOTS_CLES = new Set(['as', 'break', 'class', 'continue', 'do', 'else', 'false', 'for', 'fun', 'if', 'in', 'interface', 'is', 'null', 'object', 'package', 'return', 'super', 'this', 'throw', 'true', 'try', 'typealias', 'typeof', 'val', 'var', 'when', 'while']);
const ident = (s) => (MOTS_CLES.has(s) ? `\`${s}\`` : s);
const PASCAL = (s) => { const c = camel(s); return c[0].toUpperCase() + c.slice(1); };
const kdoc = (d, ind) => (d ? `${ind}/** ${d.replace(/\*\//g, '* /')} */\n` : '');
const f = (n) => `${nombre(n)}f`;
const kstr = (s) => JSON.stringify(s).replace(/\$/g, '\\$');

function valeurKotlin(j) {
  switch (j.type) {
    case 'dimension': return { type: 'Dp', expr: `${nombre(px(j.valeur))}.dp` };
    case 'duration': return { type: 'Int', expr: `${Math.round(ms(j.valeur))}`, constante: true };
    case 'number': return { type: 'Float', expr: f(j.valeur), constante: true };
    case 'cubicBezier': return { type: 'CubicBezierEasing', expr: `CubicBezierEasing(${j.valeur.map(f).join(', ')})` };
    case 'fontWeight': return { type: 'FontWeight', expr: `FontWeight(${poids(j.valeur)})` };
    default: return null;
  }
}

function ombre(v) {
  return `NfShadow(color = Color(${versArgb(rgba(v.color))}), offsetX = ${nombre(px(v.offsetX))}.dp, offsetY = ${nombre(px(v.offsetY))}.dp, blur = ${nombre(px(v.blur))}.dp, spread = ${nombre(px(v.spread))}.dp)`;
}

/** Arbre d'objets Kotlin imbriqués à partir des chemins des jetons communs. */
function arbreObjets(jetons) {
  const racine = {};
  for (const j of jetons) {
    const p = j.chemin.split('.');
    let n = racine;
    for (const k of p.slice(0, -1)) n = (n[k] ??= {});
    n[p.at(-1)] = { $jeton: j };
  }
  return racine;
}

function emettreObjets(noeud, ind, groupe) {
  let s = '';
  for (const [k, v] of Object.entries(noeud)) {
    if (v.$jeton) {
      const j = v.$jeton, kv = valeurKotlin(j);
      if (!kv) continue;
      const nom = ident(camel(k, PREFIXES[groupe] ?? 'n'));
      s += kdoc(j.description, ind) + `${ind}${kv.constante ? 'const val' : 'val'} ${nom}: ${kv.type} = ${kv.expr}\n`;
    } else {
      s += `${ind}object ${PASCAL(k)} {\n${emettreObjets(v, ind + '    ', groupe ?? k)}${ind}}\n`;
    }
  }
  return s;
}

export function genererAndroid({ themes, meta }) {
  const dir = meta.direction.direction;
  const couleurs = cheminsCouleurs(themes);
  const nomCouleur = (c) => camel(c.replace(/^color\./, ''));
  const variables = cheminsThematiquesNonCouleur(themes);
  const typeVariable = (c) => themes.clair.get(c).type;
  const valeurVariable = (t, c) => {
    const j = themes[t].get(c);
    if (j.type === 'shadow') return ombre(j.valeur);
    if (j.type === 'number') return f(j.valeur);
    if (j.type === 'dimension') return `${nombre(px(j.valeur))}.dp`;
    throw new Error(`type thématique non pris en charge par le générateur Android : ${c} (${j.type})`);
  };
  const ktType = { shadow: 'NfShadow', number: 'Float', dimension: 'Dp' };

  const theme = (t) => `NfThemeValues(\n        colors = NfColors(\n${couleurs.map((c) =>
    `            ${nomCouleur(c)} = Color(${versArgb(rgba(themes[t].get(c).valeur))}),`).join('\n')}\n        ),\n${variables.map((c) =>
    `        ${camel(c)} = ${valeurVariable(t, c)},`).join('\n')}\n    )`;

  const communs = ['dimension', 'duration', 'number', 'cubicBezier', 'fontWeight'].flatMap((ty) => jetonsCommuns(themes, ty));
  const objets = emettreObjets(arbreObjets(communs), '    ');
  const statuts = Object.entries(meta.groupes).filter(([k]) => k.startsWith('status.'));

  const tokens = `${ENTETE(dir)}
@file:Suppress("unused", "MemberVisibilityCanBePrivate")

package ${PAQUET}

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Couleurs sémantiques d'un thème (une propriété par jeton color.*). */
@Immutable
data class NfColors(
${couleurs.map((c) => kdoc(themes.clair.get(c).description, '    ') + `    val ${nomCouleur(c)}: Color,`).join('\n')}
)

/** Ombre DTCG. [elevation] est une approximation (flou / 2) pour les API Compose qui n'acceptent qu'une élévation. */
@Immutable
data class NfShadow(val color: Color, val offsetX: Dp, val offsetY: Dp, val blur: Dp, val spread: Dp) {
    val elevation: Dp get() = blur / 2
}

/** Sens d'un statut : jamais la couleur seule — une forme (chemin SVG 24×24) et un libellé. */
@Immutable
data class NfStatusMeta(val key: String, val label: String, val shape: String, val glyph: String, val svgPath: String)

/** Valeurs qui dépendent du thème clair/sombre. */
@Immutable
data class NfThemeValues(
    val colors: NfColors,
${variables.map((c) => `    val ${camel(c)}: ${ktType[typeVariable(c)]},`).join('\n')}
)

object NfTokens {
    /** Direction artistique d'origine des valeurs. */
    const val DIRECTION: String = ${kstr(dir)}
    /** Vrai tant que la direction est le thème de démonstration provisoire. */
    const val PROVISOIRE: Boolean = ${meta.direction.statut === 'provisoire'}

    val Light: NfThemeValues = ${theme('clair')}

    val Dark: NfThemeValues = ${theme('sombre')}

${objets}
    object Status {
${statuts.map(([k, s]) => `        val ${camel(k.split('.')[1])}: NfStatusMeta = NfStatusMeta(key = ${kstr(k.split('.')[1])}, label = ${kstr(s.libelle)}, shape = ${kstr(s.forme)}, glyph = ${kstr(s.glyphe)}, svgPath = ${kstr(s.svg)})`).join('\n')}
        val all: List<NfStatusMeta> = listOf(${statuts.map(([k]) => camel(k.split('.')[1])).join(', ')})
    }

    /** Accès par nom de jeton (diagnostic, tests, outils). */
    fun colorByName(colors: NfColors, name: String): Color? = when (name) {
${couleurs.map((c) => `        ${kstr(c)} -> colors.${nomCouleur(c)}`).join('\n')}
        else -> null
    }

    val colorNames: List<String> = listOf(
${couleurs.map((c) => `        ${kstr(c)},`).join('\n')}
    )
}
`;

  // ---- NfTheme.kt
  const styles = [...themes.clair.values()].filter((j) => j.type === 'typography');
  const familleDe = (j) => ({ 'font.family.text': 'text', 'font.family.display': 'display', 'font.family.mono': 'mono' })[j.brut.fontFamily.replace(/[{}]/g, '')] ?? 'text';
  const familleAndroid = (chemin) => {
    const faces = facesDe(themes, chemin);
    if (faces.length) return `FontFamily(${faces.map((f) => `Font(R.font.${f.android}, FontWeight(${f.poids}))`).join(', ')})`;
    let j = themes.clair.get(chemin);
    while (!j.extensions?.android && j.alias) j = themes.clair.get(j.alias);
    const a = j.extensions?.android ?? 'Default';
    return `FontFamily.${a}`;
  };
  const polices = toutesLesFaces(themes).length > 0;
  const style = (j) => {
    const v = j.valeur, taille = px(v.fontSize);
    const ff = j.extensions?.fontFeatures;
    return `TextStyle(fontFamily = fonts.${familleDe(j)}, fontSize = ${nombre(taille)}.sp, lineHeight = ${nombre(taille * v.lineHeight)}.sp, ` +
      `fontWeight = FontWeight(${poids(v.fontWeight)}), letterSpacing = ${nombre(px(v.letterSpacing))}.sp${ff ? `, fontFeatureSettings = ${kstr(ff.join(', '))}` : ''})`;
  };
  const nomStyle = (j) => camel(j.chemin.replace(/^typography\./, ''));
  const schema = (t) => `${t === 'sombre' ? 'darkColorScheme' : 'lightColorScheme'}(\n${Object.entries(M3).map(([k, c]) =>
    `    ${k} = c.${nomCouleur(c)},`).join('\n')}\n)`;

  const themeKt = `${ENTETE(dir)}
@file:Suppress("unused")

package ${PAQUET}

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
${polices ? 'import androidx.compose.ui.text.font.Font\n' : ''}import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Familles de polices. ${polices ? 'Par défaut : les polices OFL embarquées (res/font générées, R du module designsystem).' : 'Par défaut : correspondances « android » déclarées dans les jetons ; l\'app peut injecter ses polices.'}
 */
@Immutable
data class NfFonts(
    val text: FontFamily = ${familleAndroid('font.family.text')},
    val display: FontFamily = ${familleAndroid('font.family.display')},
    val mono: FontFamily = ${familleAndroid('font.family.mono')},
)

/** Tous les styles typographiques NexFleet (échelle + styles spéciaux : chiffres tabulaires, plaques, conduite). */
@Immutable
data class NfTextStyles(
${styles.map((j) => kdoc(j.description, '    ') + `    val ${nomStyle(j)}: TextStyle,`).join('\n')}
)

fun nfTextStyles(fonts: NfFonts = NfFonts()): NfTextStyles = NfTextStyles(
${styles.map((j) => `    ${nomStyle(j)} = ${style(j)},`).join('\n')}
)

/** Typography Material 3 alimentée par les styles NexFleet. */
fun nfTypography(s: NfTextStyles = nfTextStyles()): Typography = Typography(
${Object.entries(M3_TYPO).map(([k, v]) => `    ${k} = s.${camel(v)},`).join('\n')}
)

/** Formes Material 3 alimentées par les rayons. */
val NfShapes: Shapes = Shapes(
${Object.entries(M3_FORMES).map(([k, v]) => `    ${k} = RoundedCornerShape(NfTokens.${v.split('.').map((x, i) => (i === 0 ? PASCAL(x) : camel(x))).join('.')}),`).join('\n')}
)

fun nfLightColorScheme(c: NfColors = NfTokens.Light.colors): ColorScheme = ${schema('clair').replace(/\n/g, '\n')}

fun nfDarkColorScheme(c: NfColors = NfTokens.Dark.colors): ColorScheme = ${schema('sombre')}

val LocalNfTheme = staticCompositionLocalOf { NfTokens.Light }
val LocalNfTextStyles = staticCompositionLocalOf { nfTextStyles() }

/** Thème NexFleet : MaterialTheme (couleurs, typographie, formes) + valeurs étendues (statuts, carte, conduite, verre). */
@Composable
fun NfTheme(
    dark: Boolean = isSystemInDarkTheme(),
    fonts: NfFonts = NfFonts(),
    content: @Composable () -> Unit,
) {
    val values = if (dark) NfTokens.Dark else NfTokens.Light
    val styles = nfTextStyles(fonts)
    CompositionLocalProvider(LocalNfTheme provides values, LocalNfTextStyles provides styles) {
        MaterialTheme(
            colorScheme = if (dark) nfDarkColorScheme(values.colors) else nfLightColorScheme(values.colors),
            typography = nfTypography(styles),
            shapes = NfShapes,
            content = content,
        )
    }
}

/** Accès courts depuis une composable : Nf.colors.textPrimary, Nf.type.plate… */
object Nf {
    val colors: NfColors
        @Composable @ReadOnlyComposable get() = LocalNfTheme.current.colors
    val values: NfThemeValues
        @Composable @ReadOnlyComposable get() = LocalNfTheme.current
    val type: NfTextStyles
        @Composable @ReadOnlyComposable get() = LocalNfTextStyles.current
}

/** Forme du statut en Path Compose (repère 24×24). */
fun NfStatusMeta.toPath(): Path = PathParser().parsePathString(svgPath).toPath()
`;
  return {
    [`android/kotlin/${CHEMIN_PAQUET}/NfTokens.kt`]: tokens,
    [`android/kotlin/${CHEMIN_PAQUET}/NfTheme.kt`]: themeKt,
  };
}
