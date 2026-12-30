"""Génère tous les livrables des illustrations d'états NexFleet depuis le modèle de formes.

    python3 design-system/illustrations/source/genere.py

Sorties (dans design-system/illustrations/) :
  svg/{clair,sombre}/<id>.svg                          sources vectorielles
  android/res/drawable/nf_illu_<id>_{clair,sombre}.xml  VectorDrawable
  android/res/drawable/nf_illu_<id>_anime_{clair,sombre}.xml  AnimatedVectorDrawable (hors-ligne, synchro)
  android/kotlin/.../NfEtatIllustration.kt              composable prêt à l'emploi
  bureau/png/{clair,sombre}/<id>.png et <id>@2x.png     320×240 et 640×480
  bureau/java/.../NfIllustrations.java                  SVGPath JavaFX + animations (Timeline)
  illustrations.json                                    textes, actions, fichiers, couleurs, règles
"""
import sys, json, pathlib, subprocess
from xml.sax.saxutils import escape

ICI = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(ICI))
from formes import P, G, ROLES, JETONS, W, H, f
from scenes import SCENES
from svg import svg
from textes import TEXTES, EXEMPLES
from animations import ANIMATIONS, echantillons, RESSORTS

RACINE = ICI.parent
THEMES = ("clair", "sombre")
ORDRE_ROLES = list(ROLES)


def snake(i):
    return i.replace("-", "_")


def ecrire(chemin, texte, binaire=False):
    chemin = RACINE / chemin
    chemin.parent.mkdir(parents=True, exist_ok=True)
    chemin.write_text(texte, encoding="utf-8")
    return chemin


def couleurs_utilisees(els, t):
    vues = set()
    def parcours(e):
        if isinstance(e, G):
            for c in e.enfants:
                parcours(c)
        else:
            for r in (e.fill, e.stroke):
                if r:
                    vues.add(ROLES[r][t])
    for e in els:
        parcours(e)
    return sorted(vues)


# ───────────────────────── Android : VectorDrawable ─────────────────────────
def vd_el(e, t, ind, alpha_init):
    pad = "    " * ind
    if isinstance(e, G):
        a = []
        if e.name:
            a.append(f'android:name="{e.name}"')
        if e.px or e.py:
            a += [f'android:pivotX="{f(e.px)}"', f'android:pivotY="{f(e.py)}"']
        if e.rot:
            a.append(f'android:rotation="{f(e.rot)}"')
        if e.sx != 1:
            a.append(f'android:scaleX="{f(e.sx)}"')
        if e.sy != 1:
            a.append(f'android:scaleY="{f(e.sy)}"')
        if e.tx:
            a.append(f'android:translateX="{f(e.tx)}"')
        if e.ty:
            a.append(f'android:translateY="{f(e.ty)}"')
        inner = "".join(vd_el(c, t, ind + 1, alpha_init) for c in e.enfants)
        sep = (" " + " ".join(a)) if a else ""
        return f"{pad}<group{sep}>\n{inner}{pad}</group>\n"
    a = []
    if e.name:
        a.append(f'android:name="{e.name}"')
    a.append(f'android:pathData="{e.d}"')
    if e.fill:
        a.append(f'android:fillColor="{ROLES[e.fill][t]}"')
    if e.evenodd:
        a.append('android:fillType="evenOdd"')
    if e.name in alpha_init:
        a.append(f'android:fillAlpha="{alpha_init[e.name]}"')
    if e.stroke:
        a += [f'android:strokeColor="{ROLES[e.stroke][t]}"', f'android:strokeWidth="{f(e.sw)}"',
              'android:strokeLineCap="round"', 'android:strokeLineJoin="round"']
    return f"{pad}<path\n{pad}    " + f"\n{pad}    ".join(a) + " />\n"


def vector(els, t, alpha_init=None, ind=0, ns=True):
    pad = "    " * ind
    xmlns = ' xmlns:android="http://schemas.android.com/apk/res/android"' if ns else ""
    corps = "".join(vd_el(e, t, ind + 1, alpha_init or {}) for e in els)
    return (f'{pad}<vector{xmlns}\n{pad}    android:width="{W}dp" android:height="{H}dp"\n'
            f'{pad}    android:viewportWidth="{W}" android:viewportHeight="{H}">\n{corps}{pad}</vector>\n')


PROP_AVD = {"alpha": ["fillAlpha"], "echelle": ["scaleX", "scaleY"], "translationY": ["translateY"],
            "rotation": ["rotation"]}


def avd(els, t, anim):
    init = {p["cible"]: echantillons(anim, p)[0][1] for p in anim["pistes"] if p["propriete"] == "alpha"}
    cibles = ""
    for p in anim["pistes"]:
        pvh = ""
        for prop in PROP_AVD[p["propriete"]]:
            kf = "".join(f'                        <keyframe android:fraction="{f(fr)}" android:value="{v}" />\n'
                         for fr, v in echantillons(anim, p))
            pvh += (f'                    <propertyValuesHolder android:propertyName="{prop}" android:valueType="floatType">\n'
                    f'{kf}                    </propertyValuesHolder>\n')
        cibles += (f'    <target android:name="{p["cible"]}">\n        <aapt:attr name="android:animation">\n'
                   f'            <objectAnimator android:duration="{anim["duree_ms"]}"\n'
                   f'                android:interpolator="@android:anim/linear_interpolator">\n'
                   f'{pvh}            </objectAnimator>\n        </aapt:attr>\n    </target>\n')
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<!-- Généré par design-system/illustrations/source/genere.py : ne pas modifier à la main.\n'
            f'     Un cycle de {anim["duree_ms"]} ms qui finit dans son état de départ (bouclable sans saut).\n'
            '     À NE PAS jouer si les animations sont réduites ou en conduite : afficher la version statique. -->\n'
            '<animated-vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    xmlns:aapt="http://schemas.android.com/aapt">\n'
            '    <aapt:attr name="android:drawable">\n'
            + vector(els, t, init, ind=2, ns=False) +
            '    </aapt:attr>\n' + cibles + '</animated-vector>\n')


# ───────────────────────── JavaFX : SVGPath + Timeline ─────────────────────────
def jstr(s):
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"') + '"'


def java_el(e, ind):
    pad = "    " * ind
    if isinstance(e, G):
        inner = (",\n").join(java_el(c, ind + 1) for c in e.enfants)
        return (f"{pad}groupe({jstr(e.name or '')}, {f(e.tx)}, {f(e.ty)}, {f(e.rot)}, {f(e.px)}, {f(e.py)}, "
                f"{f(e.sx)}, {f(e.sy)},\n{inner})")
    fi = ORDRE_ROLES.index(e.fill) if e.fill else -1
    st = ORDRE_ROLES.index(e.stroke) if e.stroke else -1
    return f"{pad}chemin(c, {jstr(e.d)}, {fi}, {st}, {f(e.sw)}, {jstr(e.name or '')})"


def java(scenes):
    enum = ",\n".join(f'        {snake(i).upper()}({jstr(i)})' for i in scenes)
    clair = ", ".join(f'Color.web("{ROLES[r][0]}")' for r in ORDRE_ROLES)
    sombre = ", ".join(f'Color.web("{ROLES[r][1]}")' for r in ORDRE_ROLES)
    roles = ", ".join(f"{r}={ROLES[r][0]}/{ROLES[r][1]}" for r in ORDRE_ROLES)
    methodes, cas = "", ""
    for i, els in scenes.items():
        corps = ",\n".join(java_el(e, 3) for e in els)
        m = snake(i)
        methodes += (f"    private static Group {m}(Color[] c) {{\n        return new Group(\n{corps});\n    }}\n\n")
        cas += f"            case {m.upper()} -> {m}(c);\n"
    anims, cas_anim = "", ""
    for i, anim in ANIMATIONS.items():
        m = snake(i)
        lignes = []
        for p in anim["pistes"]:
            ech = ", ".join(f"{f(fr * anim['duree_ms'])}, {v}" for fr, v in echantillons(anim, p))
            lignes.append(f'        piste(t, illu, {jstr(p["cible"])}, {jstr(p["propriete"])}, new double[]{{{ech}}});')
        anims += (f"    private static Timeline anime_{m}(Group illu) {{\n        Timeline t = new Timeline();\n"
                  + "\n".join(lignes) + "\n        return t;\n    }\n\n")
        cas_anim += f"            case {m.upper()} -> anime_{m}(illu);\n"
    z, k = RESSORTS["standard"]
    return f'''package cm.camtel.nextfleet.designsystem.illustrations;

// Généré par design-system/illustrations/source/genere.py : ne pas modifier à la main.
// Illustrations d'états NexFleet (direction « 03 · Haute tension ») en SVGPath JavaFX : nettes à toute
// taille et à tout facteur d'échelle d'écran, sans dépendance. Rôles de couleur (clair/sombre) : {roles}.

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.value.WritableValue;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;
import javafx.util.Duration;

public final class NfIllustrations {{
    private NfIllustrations() {{}}

    /** Largeur et hauteur natives (viewBox). Mettre à l'échelle avec {{@link #creer(Etat, boolean, double)}}. */
    public static final double LARGEUR = {W}, HAUTEUR = {H};

    public enum Etat {{
{enum};
        public final String id;
        Etat(String id) {{ this.id = id; }}
        /** Chemin de la PNG de repli dans les ressources (si l'on préfère une Image) : 2x choisi par JavaFX sur écran HiDPI. */
        public String png(boolean sombre) {{ return "/cm/camtel/nextfleet/desktop/illustrations/" + (sombre ? "sombre/" : "clair/") + id + ".png"; }}
    }}

    private static final Color[] CLAIR = {{{clair}}};
    private static final Color[] SOMBRE = {{{sombre}}};

    /** Illustration à sa taille native (320 × 240). Décorative : le titre de l'état porte le sens. */
    public static Group creer(Etat etat, boolean sombre) {{
        Color[] c = sombre ? SOMBRE : CLAIR;
        Group g = switch (etat) {{
{cas}        }};
        g.getStyleClass().add("nf-illustration");
        g.setAccessibleText(null);
        g.setFocusTraversable(false);
        return g;
    }}

    /** Illustration mise à l'échelle pour une largeur donnée (ex. 240 dans un panneau, 320 en plein écran). */
    public static Group creer(Etat etat, boolean sombre, double largeur) {{
        Group g = creer(etat, sombre);
        double k = largeur / LARGEUR;
        g.getTransforms().add(0, new Scale(k, k, 0, 0));
        return new Group(g);
    }}

    /**
     * Animation légère en boucle (hors-ligne, synchro) ou {{@code null}}. Retourne {{@code null}} aussi si les animations
     * sont réduites : afficher alors l'image fixe. Appeler {{@code play()}} quand l'état est visible, {{@code stop()}}
     * puis {{@link #reinitialiser(Node)}} quand il disparaît.
     */
    public static Animation animer(Group illu, Etat etat) {{
        if (animationsReduites()) return null;
        Timeline t = switch (etat) {{
{cas_anim}            default -> null;
        }};
        if (t != null) t.setCycleCount(Animation.INDEFINITE);
        return t;
    }}

    /**
     * « Réduire les animations » : préférence de l'app (à brancher sur le réglage utilisateur), ou
     * {{@code -Dnexfleet.animations.reduites=true}}. JavaFX n'expose pas le réglage du système.
     */
    public static volatile boolean reduireAnimations = Boolean.getBoolean("nexfleet.animations.reduites");

    public static boolean animationsReduites() {{ return reduireAnimations; }}

    /** Remet l'illustration dans son état fixe (opacités à 1, transformations d'animation neutres). */
    public static void reinitialiser(Node n) {{
        if (n instanceof SVGPath && n.getId() != null) n.setOpacity(1);
        Object a = n.getProperties().get("nf.anim");
        if (a instanceof Object[] t) {{
            ((Translate) t[0]).setY(0); ((Rotate) t[1]).setAngle(0); ((Scale) t[2]).setX(1); ((Scale) t[2]).setY(1);
        }}
        if (n instanceof Parent p) for (Node e : p.getChildrenUnmodifiable()) reinitialiser(e);
    }}

    // Ressort de référence (motion.spring.standard : amortissement {z}, raideur {k:.0f}) : les courbes ci-dessous sont
    // échantillonnées toutes les 40 ms depuis la même source que l'AnimatedVectorDrawable Android.
    private static void piste(Timeline t, Group illu, String cible, String prop, double[] ech) {{
        Node n = trouver(illu, cible);
        if (n == null) return;
        Object[] tr = (Object[]) n.getProperties().get("nf.anim");
        WritableValue<Number> v = switch (prop) {{
            case "alpha" -> n.opacityProperty();
            case "translationY" -> ((Translate) tr[0]).yProperty();
            case "rotation" -> ((Rotate) tr[1]).angleProperty();
            default -> null;
        }};
        for (int i = 0; i < ech.length; i += 2) {{
            Duration d = Duration.millis(ech[i]);
            if ("echelle".equals(prop)) {{
                Scale s = (Scale) tr[2];
                t.getKeyFrames().add(new KeyFrame(d, new KeyValue(s.xProperty(), ech[i + 1], Interpolator.LINEAR),
                        new KeyValue(s.yProperty(), ech[i + 1], Interpolator.LINEAR)));
            }} else {{
                t.getKeyFrames().add(new KeyFrame(d, new KeyValue(v, ech[i + 1], Interpolator.LINEAR)));
            }}
        }}
    }}

    private static Node trouver(Node n, String id) {{
        if (id.equals(n.getId())) return n;
        if (n instanceof Parent p) for (Node e : p.getChildrenUnmodifiable()) {{ Node r = trouver(e, id); if (r != null) return r; }}
        return null;
    }}

    private static SVGPath chemin(Color[] c, String d, int fond, int trait, double epaisseur, String id) {{
        SVGPath p = new SVGPath();
        p.setContent(d);
        p.setFill(fond < 0 ? null : c[fond]);
        if (trait >= 0) {{
            p.setStroke(c[trait]);
            p.setStrokeWidth(epaisseur);
            p.setStrokeLineCap(StrokeLineCap.ROUND);
            p.setStrokeLineJoin(StrokeLineJoin.ROUND);
        }}
        if (!id.isEmpty()) p.setId(id);
        return p;
    }}

    private static Group groupe(String id, double tx, double ty, double rot, double px, double py, double sx, double sy,
                                Node... enfants) {{
        Group g = new Group(enfants);
        if (tx != 0 || ty != 0) g.getTransforms().add(new Translate(tx, ty));
        if (rot != 0) g.getTransforms().add(new Rotate(rot, px, py));
        if (sx != 1 || sy != 1) g.getTransforms().add(new Scale(sx, sy, px, py));
        if (!id.isEmpty()) {{
            g.setId(id);
            Translate at = new Translate();
            Rotate ar = new Rotate(0, px, py);
            Scale as = new Scale(1, 1, px, py);
            g.getTransforms().addAll(at, ar, as);
            g.getProperties().put("nf.anim", new Object[]{{at, ar, as}});
        }}
        return g;
    }}

{methodes}{anims}}}
'''


# ───────────────────────── Compose ─────────────────────────
def kotlin(scenes):
    entrees = ",\n".join(
        f'    {"".join(w.capitalize() for w in i.split("-"))}(R.drawable.nf_illu_{snake(i)}_clair, R.drawable.nf_illu_{snake(i)}_sombre'
        + (f', R.drawable.nf_illu_{snake(i)}_anime_clair, R.drawable.nf_illu_{snake(i)}_anime_sombre, {ANIMATIONS[i]["duree_ms"]}' if i in ANIMATIONS else "")
        + ")" for i in scenes)
    return f'''package cm.camtel.nextfleet.designsystem.illustrations

// Généré par design-system/illustrations/source/genere.py : ne pas modifier à la main.
// Dépendance supplémentaire pour l'animation : androidx.compose.animation:animation-graphics (BOM Compose).

import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import cm.camtel.nextfleet.designsystem.R
import kotlinx.coroutines.delay

/** Les 8 illustrations d'états. Les ids correspondent à `illustrations.json`. */
enum class NfEtatIllustration(
    @DrawableRes val clair: Int,
    @DrawableRes val sombre: Int,
    @DrawableRes val animeClair: Int? = null,
    @DrawableRes val animeSombre: Int? = null,
    val cycleMs: Long = 0,
) {{
{entrees};
}}

/**
 * Illustration d'état. Décorative (`contentDescription = null`) : le titre affiché dessous porte le sens.
 * @param sombre passer `LocalDark.current` de l'app (le thème est choisi dans l'app, pas par le système).
 * @param animer `false` en conduite. L'animation est aussi coupée si « Supprimer les animations » est actif.
 */
@OptIn(ExperimentalAnimationGraphicsApi::class)
@Composable
fun NfIllustration(etat: NfEtatIllustration, sombre: Boolean, modifier: Modifier = Modifier, animer: Boolean = true) {{
    val ctx = LocalContext.current
    val reduites = remember {{
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }}
    val anime = if (sombre) etat.animeSombre else etat.animeClair
    if (!animer || reduites || anime == null) {{
        Image(painterResource(if (sombre) etat.sombre else etat.clair), null, modifier, contentScale = ContentScale.Fit)
        return
    }}
    // Un cycle AVD commence et finit dans le même état : on le rejoue en recréant le peintre à chaque tour.
    val image = AnimatedImageVector.animatedVectorResource(anime)
    var tour by remember {{ mutableIntStateOf(0) }}
    key(tour) {{
        var auBout by remember {{ mutableStateOf(false) }}
        LaunchedEffect(Unit) {{
            auBout = true
            delay(etat.cycleMs)
            tour++
        }}
        Image(rememberAnimatedVectorPainter(image, auBout), null, modifier, contentScale = ContentScale.Fit)
    }}
}}
'''


# ───────────────────────── principal ─────────────────────────
def main():
    scenes = {i: fn() for i, fn in SCENES.items()}
    index = []
    for i, els in scenes.items():
        tx = TEXTES[i]
        fichiers = {"svg": {}, "android": {}, "bureau": {"png": {}, "javafx": f"NfIllustrations.Etat.{snake(i).upper()}"}}
        for ti, th in enumerate(THEMES):
            ecrire(f"svg/{th}/{i}.svg", svg(els, th, titre=tx["titre"].replace("{", "").replace("}", "")))
            fichiers["svg"][th] = f"svg/{th}/{i}.svg"
            nom = f"nf_illu_{snake(i)}_{th}"
            ecrire(f"android/res/drawable/{nom}.xml",
                   '<?xml version="1.0" encoding="utf-8"?>\n<!-- Généré par design-system/illustrations/source/genere.py : '
                   'ne pas modifier à la main. -->\n' + vector(els, ti))
            fichiers["android"][th] = f"@drawable/{nom}"
            if i in ANIMATIONS:
                ecrire(f"android/res/drawable/nf_illu_{snake(i)}_anime_{th}.xml", avd(els, ti, ANIMATIONS[i]))
                fichiers["android"][f"anime_{th}"] = f"@drawable/nf_illu_{snake(i)}_anime_{th}"
            png_dir = RACINE / "bureau" / "png" / th
            png_dir.mkdir(parents=True, exist_ok=True)
            src = RACINE / f"svg/{th}/{i}.svg"
            for suff, larg in (("", W), ("@2x", W * 2)):
                subprocess.run(["rsvg-convert", "-w", str(larg), "-h", str(larg * H // W), "-o",
                                str(png_dir / f"{i}{suff}.png"), str(src)], check=True)
            fichiers["bureau"]["png"][th] = {"1x": f"bureau/png/{th}/{i}.png", "2x": f"bureau/png/{th}/{i}@2x.png"}
        accent = "citron" if any("citron" == r for r in _roles(els)) else "rose"
        entree = {
            "id": i,
            "titre": tx["titre"], "texte": tx["texte"], "texte_bureau": tx["texte_bureau"],
            "action": tx["action"], "action_secondaire": tx["action_secondaire"],
            "variables": sorted({v for v in EXEMPLES if "{" + v + "}" in tx["titre"] + tx["texte"] + tx["texte_bureau"]}),
            "accent": accent,
            "contient_citron": accent == "citron",
            "couleurs": {th: couleurs_utilisees(els, ti) for ti, th in enumerate(THEMES)},
            "fichiers": fichiers,
        }
        if "texte_action_bureau" in tx:
            entree["action_bureau"] = {"libelle": tx["texte_action_bureau"], "role": "principale"}
        if i in ANIMATIONS:
            a = ANIMATIONS[i]
            entree["animation"] = {"cycle_ms": a["duree_ms"], "intention": a["intention"],
                                   "pistes": [{"cible": p["cible"], "propriete": p["propriete"], "detail": p["detail"]} for p in a["pistes"]],
                                   "android": f"@drawable/nf_illu_{snake(i)}_anime_{{clair|sombre}} : AnimatedVectorDrawable, un cycle "
                                              f"de {a['duree_ms']} ms qui finit dans son état de départ ; NfIllustration() le relance en boucle.",
                                   "javafx": "NfIllustrations.animer(illu, etat) : Timeline INDEFINITE, images clés linéaires toutes les 40 ms "
                                             "échantillonnées depuis la même courbe que l'AVD (ressorts compris).",
                                   "echantillonnage_ms": 40,
                                   "coupee_si": ["animations réduites", "mode conduite", "état hors écran"]}
        index.append(entree)

    ecrire("bureau/java/cm/camtel/nextfleet/designsystem/illustrations/NfIllustrations.java", java(scenes))
    ecrire("android/kotlin/cm/camtel/nextfleet/designsystem/illustrations/NfIllustration.kt", kotlin(scenes))

    doc = {
        "$description": "Illustrations d'états NexFleet (direction 03 · Haute tension). Généré par source/genere.py.",
        "version": 1,
        "direction": "haute-tension",
        "viewBox": [0, 0, W, H],
        "tailles": {"android_dp": {"min": 160, "conseillee": 240, "max": 320},
                    "bureau_px": {"panneau": 240, "pleine_page": 320}},
        "roles_couleur": {r: {th: {"hex": ROLES[r][t], "jeton": JETONS[r][t]} for t, th in enumerate(THEMES)}
                          for r in ORDRE_ROLES},
        "regles": [
            "Une illustration = socle crème foncé à coins asymétriques + objet héros indigo/encre + un seul accent (citron OU rose).",
            "Si l'illustration contient du citron (contient_citron), l'écran n'a pas d'autre surface citron.",
            "L'action « principale » est la seule pilule mandarine de la vue ; la secondaire est un bouton texte.",
            "Illustrations décoratives : contentDescription = null (Android), pas de texte accessible (JavaFX). Le titre porte le sens.",
            "Les variables {…} sont remplacées par l'app ; exemples : " + json.dumps(EXEMPLES, ensure_ascii=False),
            "Animations seulement pour hors-ligne et synchro-en-attente ; coupées si « animations réduites », en conduite et hors écran.",
            "Bureau : hors-ligne et serveur-injoignable ne vident jamais la page. Bandeau color.status.danger.container avec l'illustration à 168 px, texte_bureau et bouton encre « Réessayer », au-dessus des dernières données connues grisées (REVUE §4.5).",
        ],
        "illustrations": index,
    }
    ecrire("illustrations.json", json.dumps(doc, ensure_ascii=False, indent=2) + "\n")
    print("ok", len(index), "illustrations")


def _roles(els):
    out = set()
    def p(e):
        if isinstance(e, G):
            for c in e.enfants:
                p(c)
        else:
            out.update(r for r in (e.fill, e.stroke) if r)
    for e in els:
        p(e)
    return out


if __name__ == "__main__":
    main()
