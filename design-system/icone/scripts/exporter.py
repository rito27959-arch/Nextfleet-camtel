"""Exporte toutes les sorties de l'icône NexFleet.

  python3 design-system/icone/scripts/exporter.py

source/   SVG maîtres et variantes
bureau/   windows/nexfleet.ico, linux/ (PNG 16→1024 + arborescence hicolor), macos/nexfleet.icns, javafx/ (PNG fenêtre)
android/  res/ (VectorDrawable + adaptive-icon) prêts à copier, et nexfleet-play-512.png
"""
import io
import shutil
import struct

import icnsutil
from PIL import Image

import icone as I
from commun import CREME, ENCRE, ICONE, INDIGO, rendu, svg

SRC = ICONE / "source"
BUR = ICONE / "bureau"
AND = ICONE / "android"

# Petites tailles retouchées (géométrie propre) ; au-delà, la source maîtresse.
I.PETITES[22] = dict(tuile=(0, 0, 22, 22), r=4, L=7.5, Rx=15.5, ry=6.5, trait=3, bas=16.5,
                     anneau_r=4, anneau_e=2.25, ecart=-1.125, point_r=2, R=6.5)


def image(px):
    if px in I.PETITES:
        return rendu(I.petite(px), px)
    return rendu(I.pleine(titre=False), px)


# ------------------------------------------------------------------ sources SVG
def sources():
    SRC.mkdir(parents=True, exist_ok=True)
    fichiers = {
        "nexfleet-icone.svg": I.pleine(),
        "nexfleet-icone-macos.svg": I.macos(),
        "nexfleet-icone-mono-encre.svg": I.monochrome(couleur=ENCRE),
        "nexfleet-icone-mono-creme.svg": I.monochrome(couleur=CREME),
        "nexfleet-glyphe-encre.svg": I.glyphe_seul(couleur=ENCRE),
        "nexfleet-glyphe-creme.svg": I.glyphe_seul(couleur=CREME),
        "nexfleet-glyphe-indigo.svg": I.glyphe_seul(couleur=INDIGO),
    }
    for px in sorted(I.PETITES):
        fichiers[f"nexfleet-icone-{px}px.svg"] = I.petite(px)
        fichiers[f"nexfleet-icone-{px}px-mono-encre.svg"] = I.petite_mono(px)
    for nom, txt in fichiers.items():
        (SRC / nom).write_text(txt)
    return list(fichiers)


# ------------------------------------------------------------------ ICO écrit à la main
def _bmp_entree(im):
    """Entrée ICO au format DIB 32 bits BGRA + masque AND (compatibilité maximale)."""
    w, h = im.size
    px = im.tobytes("raw", "BGRA")
    lignes = [px[y * w * 4:(y + 1) * w * 4] for y in range(h)][::-1]
    xor = b"".join(lignes)
    pas = ((w + 31) // 32) * 4
    alpha = im.getchannel("A")
    masque = bytearray()
    for y in range(h - 1, -1, -1):
        ligne = bytearray(pas)
        for x in range(w):
            if alpha.getpixel((x, y)) == 0:
                ligne[x // 8] |= 0x80 >> (x % 8)
        masque += ligne
    entete = struct.pack("<IiiHHIIiiII", 40, w, h * 2, 1, 32, 0, len(xor) + len(masque), 0, 0, 0, 0)
    return entete + xor + bytes(masque)


def ecrire_ico(chemin, images):
    """Images 16→128 en DIB 32 bits, 256 en PNG (convention Windows depuis Vista)."""
    donnees = []
    for im in images:
        if im.size[0] >= 256:
            b = io.BytesIO()
            im.save(b, "PNG", optimize=True)
            donnees.append(b.getvalue())
        else:
            donnees.append(_bmp_entree(im))
    n = len(images)
    off = 6 + 16 * n
    tete = struct.pack("<HHH", 0, 1, n)
    rep = b""
    for im, d in zip(images, donnees):
        w = im.size[0]
        rep += struct.pack("<BBBBHHII", w % 256, w % 256, 0, 0, 1, 32, len(d), off)
        off += len(d)
    chemin.write_bytes(tete + rep + b"".join(donnees))


ICO_TAILLES = [16, 20, 24, 32, 40, 48, 64, 96, 128, 256]
LINUX_TAILLES = [16, 20, 22, 24, 32, 40, 48, 64, 96, 128, 256, 512, 1024]
HICOLOR = [16, 22, 24, 32, 48, 64, 96, 128, 256, 512]
JAVAFX_TAILLES = [16, 32, 48, 64, 128, 256]


def bureau():
    for d in ("windows", "linux", "macos", "javafx"):
        (BUR / d).mkdir(parents=True, exist_ok=True)
    # Windows
    ecrire_ico(BUR / "windows" / "nexfleet.ico", [image(p) for p in ICO_TAILLES])
    # Linux : PNG à plat + arborescence hicolor + SVG « scalable »
    for p in LINUX_TAILLES:
        image(p).save(BUR / "linux" / f"nexfleet-{p}.png", optimize=True)
    shutil.copy(BUR / "linux" / "nexfleet-512.png", BUR / "linux" / "nexfleet.png")  # pour jpackage --icon
    for p in HICOLOR:
        d = BUR / "linux" / "hicolor" / f"{p}x{p}" / "apps"
        d.mkdir(parents=True, exist_ok=True)
        image(p).save(d / "nexfleet.png", optimize=True)
    d = BUR / "linux" / "hicolor" / "scalable" / "apps"
    d.mkdir(parents=True, exist_ok=True)
    (d / "nexfleet.svg").write_text(I.pleine())
    d = BUR / "linux" / "hicolor" / "symbolic" / "apps"
    d.mkdir(parents=True, exist_ok=True)
    (d / "nexfleet-symbolic.svg").write_text(I.glyphe_seul(couleur="#2e3436"))
    # JavaFX : icônes de fenêtre (Stage.getIcons)
    for p in JAVAFX_TAILLES:
        image(p).save(BUR / "javafx" / f"nexfleet-{p}.png", optimize=True)
    # macOS : gabarit 824/1024 ; 16 et 32 reprennent les petites tailles retouchées
    mac = I.macos()
    def m(px):
        return rendu(I.petite(px), px) if px in (16, 32) else rendu(mac, px)
    icns = icnsutil.IcnsFile()
    for cle, px in [("icp4", 16), ("icp5", 32), ("icp6", 64), ("ic07", 128), ("ic08", 256), ("ic09", 512),
                    ("ic10", 1024), ("ic11", 32), ("ic12", 64), ("ic13", 256), ("ic14", 512)]:
        b = io.BytesIO()
        m(px).save(b, "PNG", optimize=True)
        icns.add_media(cle, data=b.getvalue())
    icns.write(str(BUR / "macos" / "nexfleet.icns"))


# ------------------------------------------------------------------ Android (VectorDrawable)
def _cercle(cx, cy, r):
    return f"M{cx - r:g},{cy:g} a{r:g},{r:g} 0 1,0 {2 * r:g},0 a{r:g},{r:g} 0 1,0 {-2 * r:g},0 Z"


# Zone de sécurité 66 dp : le cercle qui englobe le glyphe (rayon ≈ 341 u autour de (512, 507))
# est ramené à un rayon de 30 dp, soit 3 dp de marge dans la zone de sécurité.
ECHELLE = 30 / 341
CX, CY = 512, 507


def _vd_glyphe(couleur, couleurs=None):
    g = I.M
    haut, fin = I.geometrie(g)
    c = couleurs or {"trajet": couleur, "anneau": couleur, "point": couleur}
    L, Rx, ry, bas = g["L"], g["Rx"], g["ry"], g["bas"]
    tx, ty = 54 - CX * ECHELLE, 54 - CY * ECHELLE
    return f'''    <group
        android:name="glyphe"
        android:translateX="{tx:.4f}"
        android:translateY="{ty:.4f}"
        android:scaleX="{ECHELLE:.6f}"
        android:scaleY="{ECHELLE:.6f}">
        <path
            android:name="trajet"
            android:pathData="M{L},{bas} V{haut:g} L{Rx},{bas} V{fin:g}"
            android:strokeColor="{c['trajet']}"
            android:strokeWidth="{g['trait']}"
            android:strokeLineCap="round"
            android:strokeLineJoin="round" />
        <path
            android:name="arrivee"
            android:pathData="{_cercle(Rx, ry, g['anneau_r'] - g['anneau_e'] / 2)}"
            android:strokeColor="{c['anneau']}"
            android:strokeWidth="{g['anneau_e']}" />
        <path
            android:name="depart"
            android:pathData="{_cercle(L, bas, g['point_r'])}"
            android:fillColor="{c['point']}" />
    </group>'''


def _vd(corps, nom):
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- NexFleet · {nom} · généré par design-system/icone/scripts/exporter.py (ne pas retoucher à la main) -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
{corps}
</vector>
'''


def android():
    res = AND / "res"
    (res / "drawable").mkdir(parents=True, exist_ok=True)
    (res / "mipmap-anydpi-v26").mkdir(parents=True, exist_ok=True)
    (res / "values").mkdir(parents=True, exist_ok=True)
    av = _vd(_vd_glyphe(None, {"trajet": "#FFFBF4E8", "anneau": "#FFE3FF3B", "point": "#FFFF5A1F"}),
             "avant-plan de l'icône adaptative (glyphe dans la zone de sécurité de 66 dp)")
    ar = _vd('''    <path
        android:name="fond"
        android:pathData="M0,0 H108 V108 H0 Z"
        android:fillColor="@color/nf_icone_fond" />''', "arrière-plan de l'icône adaptative (indigo plein)")
    mono = _vd(_vd_glyphe("#FFFFFFFF"), "couche monochrome (icônes à thème, Android 13+) : le système la teinte")
    (res / "drawable" / "ic_launcher_nexfleet_foreground.xml").write_text(av)
    (res / "drawable" / "ic_launcher_nexfleet_background.xml").write_text(ar)
    (res / "drawable" / "ic_launcher_nexfleet_monochrome.xml").write_text(mono)
    adapt = '''<?xml version="1.0" encoding="utf-8"?>
<!-- NexFleet · icône adaptative (API 26+) ; <monochrome> pris en compte à partir d'Android 13 (API 33) -->
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_nexfleet_background" />
    <foreground android:drawable="@drawable/ic_launcher_nexfleet_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_nexfleet_monochrome" />
</adaptive-icon>
'''
    (res / "mipmap-anydpi-v26" / "ic_launcher.xml").write_text(adapt)
    (res / "mipmap-anydpi-v26" / "ic_launcher_round.xml").write_text(adapt)
    (res / "values" / "nf_icone.xml").write_text('''<?xml version="1.0" encoding="utf-8"?>
<resources>
    <!-- expressive.indigo (design-system Haute tension) -->
    <color name="nf_icone_fond">#3A1FD1</color>
</resources>
''')
    # Icône Play Store (512, carré plein : Google applique lui-même le masque)
    rendu(svg(f'<rect width="1024" height="1024" fill="{INDIGO}"/>' + vd_vers_svg(av, 1024 / 108, interne=True)), 512) \
        .save(AND / "nexfleet-play-512.png", optimize=True)


# ------------------------------------------------------------------ VectorDrawable -> SVG (contrôle)
def vd_vers_svg(xml_txt, k=1.0, interne=False):
    """Relit un VectorDrawable (sous-ensemble utilisé ici) et le traduit en SVG : sert à rendre les PNG de contrôle
    À PARTIR DES XML LIVRÉS (et non de la source), ce qui vérifie aussi leur contenu."""
    from lxml import etree
    A = "{http://schemas.android.com/apk/res/android}"
    racine = etree.fromstring(xml_txt.encode())
    assert racine.tag == "vector"

    def coul(v):
        if v is None:
            return "none"
        if v.startswith("@color/nf_icone_fond"):
            return INDIGO
        v = v.lstrip("#")
        return "#" + (v[2:] if len(v) == 8 else v)

    def noeud(n):
        if n.tag == "group":
            t = (f'translate({n.get(A + "translateX", "0")},{n.get(A + "translateY", "0")}) '
                 f'scale({n.get(A + "scaleX", "1")},{n.get(A + "scaleY", "1")})')
            return f'<g transform="{t}">' + "".join(noeud(c) for c in n if isinstance(c.tag, str)) + "</g>"
        if n.tag == "path":
            return (f'<path d="{n.get(A + "pathData")}" fill="{coul(n.get(A + "fillColor"))}" '
                    f'stroke="{coul(n.get(A + "strokeColor"))}" stroke-width="{n.get(A + "strokeWidth", "0")}" '
                    f'stroke-linecap="{n.get(A + "strokeLineCap", "butt")}" '
                    f'stroke-linejoin="{n.get(A + "strokeLineJoin", "miter")}"/>')
        return ""

    corps = "".join(noeud(c) for c in racine if isinstance(c.tag, str))
    corps = f'<g transform="scale({k})">{corps}</g>'
    return corps if interne else svg(corps, 108 * k)


if __name__ == "__main__":
    print("sources :", len(sources()))
    bureau()
    android()
    print("ok")
