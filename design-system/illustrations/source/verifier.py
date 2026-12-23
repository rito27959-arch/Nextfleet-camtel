"""Vérifications des livrables (à lancer après genere.py).

1. Relit chaque VectorDrawable / AnimatedVectorDrawable XML (et non le modèle Python), le retraduit en SVG en
   appliquant l'ordre de transformation documenté d'Android (échelle, rotation autour du pivot, puis translation),
   le rend dans Chrome et le compare pixel à pixel au SVG source.
2. Vérifie que chaque couleur utilisée est une valeur de jeton de build/web/nexfleet-jetons.css.
3. Vérifie que illustrations.json référence des fichiers existants.
"""
import re, sys, json, pathlib, io
import xml.etree.ElementTree as ET
from playwright.sync_api import sync_playwright
from PIL import Image, ImageChops

ICI = pathlib.Path(__file__).resolve().parent
RAC = ICI.parent
DS = RAC.parent
A = "{http://schemas.android.com/apk/res/android}"
AAPT = "{http://schemas.android.com/aapt}"

jetons = set(m.upper() for m in re.findall(r"#[0-9A-Fa-f]{6}\b", (DS / "build/web/nexfleet-jetons.css").read_text()))


def vd_vers_svg(vec):
    def el(n):
        if n.tag == "group":
            px, py = float(n.get(A + "pivotX", 0)), float(n.get(A + "pivotY", 0))
            r = float(n.get(A + "rotation", 0))
            sx, sy = float(n.get(A + "scaleX", 1)), float(n.get(A + "scaleY", 1))
            tx, ty = float(n.get(A + "translateX", 0)), float(n.get(A + "translateY", 0))
            tr = f"translate({tx} {ty}) translate({px} {py}) rotate({r}) scale({sx} {sy}) translate({-px} {-py})"
            return f'<g transform="{tr}">' + "".join(el(c) for c in n) + "</g>"
        a = f'd="{n.get(A + "pathData")}" fill="{n.get(A + "fillColor", "none")}"'
        if n.get(A + "fillType") == "evenOdd":
            a += ' fill-rule="evenodd"'
        if n.get(A + "strokeColor"):
            a += (f' stroke="{n.get(A + "strokeColor")}" stroke-width="{n.get(A + "strokeWidth")}"'
                  f' stroke-linecap="{n.get(A + "strokeLineCap", "butt")}" stroke-linejoin="{n.get(A + "strokeLineJoin", "miter")}"')
        return f"<path {a}/>"
    w, h = vec.get(A + "viewportWidth"), vec.get(A + "viewportHeight")
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">' + "".join(el(c) for c in vec) + "</svg>"


def couleurs(texte):
    return set(c.upper() for c in re.findall(r"#[0-9A-Fa-f]{6}\b", texte))


def main():
    erreurs = []
    paires = []
    for xml in sorted((RAC / "android/res/drawable").glob("*.xml")):
        racine = ET.parse(xml).getroot()
        if racine.tag == "animated-vector":
            vec = racine.find(AAPT + "attr").find("vector")
            # rendu à l'état « fixe » : opacités pleines (les ondes partent de 0,22 dans l'AVD)
            for p in vec.iter("path"):
                p.attrib.pop(A + "fillAlpha", None)
            # cibles animées présentes ?
            noms = {n.get(A + "name") for n in vec.iter() if n.get(A + "name")}
            for t in racine.findall("target"):
                if t.get(A + "name") not in noms:
                    erreurs.append(f"{xml.name}: cible absente {t.get(A + 'name')}")
        else:
            vec = racine
        m = re.match(r"nf_illu_(.+?)(_anime)?_(clair|sombre)\.xml", xml.name)
        ident, th = m.group(1).replace("_", "-"), m.group(3)
        src = (RAC / f"svg/{th}/{ident}.svg").read_text()
        paires.append((xml.name, src, vd_vers_svg(vec)))
        for c in couleurs(xml.read_text()) - jetons:
            erreurs.append(f"{xml.name}: couleur hors jetons {c}")

    with sync_playwright() as p:
        b = p.chromium.launch(channel="chrome")
        pg = b.new_page(viewport={"width": 640, "height": 480})
        pire = 0
        for nom, a, bsvg in paires:
            imgs = []
            for s in (a, bsvg):
                s = re.sub(r'width="\d+" height="\d+"', 'width="640" height="480"', s, count=1)
                pg.set_content(f'<body style="margin:0;background:#888">{s}</body>')
                imgs.append(Image.open(io.BytesIO(pg.screenshot(clip={"x": 0, "y": 0, "width": 640, "height": 480}))).convert("RGB"))
            diff = ImageChops.difference(*imgs).convert("L")
            n = sum(diff.histogram()[41:])
            pire = max(pire, n)
            if n > 30:
                erreurs.append(f"{nom}: {n} pixels différents du SVG source")
        b.close()
    print(f"VD/AVD relus : {len(paires)} ; pire écart : {pire} px sur 307 200")

    for svgf in (RAC / "svg").rglob("*.svg"):
        for c in couleurs(svgf.read_text()) - jetons:
            erreurs.append(f"{svgf}: couleur hors jetons {c}")
    for c in couleurs((RAC / "bureau/java/cm/camtel/nextfleet/designsystem/illustrations/NfIllustrations.java").read_text()) - jetons:
        erreurs.append(f"NfIllustrations.java: couleur hors jetons {c}")

    doc = json.loads((RAC / "illustrations.json").read_text())
    for i in doc["illustrations"]:
        for th in ("clair", "sombre"):
            for chemin in (i["fichiers"]["svg"][th], i["fichiers"]["bureau"]["png"][th]["1x"], i["fichiers"]["bureau"]["png"][th]["2x"]):
                if not (RAC / chemin).exists():
                    erreurs.append(f"json: fichier manquant {chemin}")
            for k, v in i["fichiers"]["android"].items():
                if not (RAC / "android/res/drawable" / (v.split("/")[1] + ".xml")).exists():
                    erreurs.append(f"json: drawable manquant {v}")
        if len(i["couleurs"]["clair"]) > 5 or len(i["couleurs"]["sombre"]) > 5:
            erreurs.append(f"{i['id']}: plus de 5 couleurs")
    print("Couleurs : toutes issues de build/web/nexfleet-jetons.css" if not any("couleur" in e for e in erreurs) else "")
    if erreurs:
        print("\n".join(erreurs))
        sys.exit(1)
    print("OK")


if __name__ == "__main__":
    main()
