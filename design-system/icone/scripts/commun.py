"""Outils communs aux scripts de l'icône NexFleet (couleurs, formes, rendu)."""
import io
import math
import pathlib

import cairosvg
from PIL import Image

ICONE = pathlib.Path(__file__).resolve().parents[1]
DS = ICONE.parent
POLICES = DS / "build" / "web" / "polices"

# Couleurs exactes des jetons « Haute tension » (build/web/nexfleet-jetons.css)
INDIGO = "#3A1FD1"      # --nf-color-expressive-indigo
MANDARINE = "#FF5A1F"   # --nf-color-expressive-mandarine
CITRON = "#E3FF3B"      # --nf-color-expressive-citron
ROSE = "#FFB3D9"        # --nf-color-expressive-rose
CREME = "#FBF4E8"       # --nf-color-background (clair)
ENCRE = "#17120E"       # --nf-color-text-primary (clair)
NUIT = "#120A3D"        # --nf-color-driving-background
LAVANDE = "#A99CFF"     # --nf-color-driving-text-secondary


def tuile_asym(x, y, w, h, r, R, coin="br"):
    """Chemin d'une tuile aux coins asymétriques : trois coins de rayon r, un coin « coin » de rayon R."""
    rr = {"tl": r, "tr": r, "br": r, "bl": r}
    rr[coin] = R
    tl, tr, br, bl = rr["tl"], rr["tr"], rr["br"], rr["bl"]
    return (
        f"M{x + tl},{y} H{x + w - tr} A{tr},{tr} 0 0 1 {x + w},{y + tr} "
        f"V{y + h - br} A{br},{br} 0 0 1 {x + w - br},{y + h} "
        f"H{x + bl} A{bl},{bl} 0 0 1 {x},{y + h - bl} "
        f"V{y + tl} A{tl},{tl} 0 0 1 {x + tl},{y} Z"
    )


def svg(contenu, vb=1024, taille=None):
    t = f' width="{taille}" height="{taille}"' if taille else ""
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {vb} {vb}"{t}>\n{contenu}\n</svg>\n'
    )


def rendu(svg_txt, px):
    """SVG -> image Pillow RGBA à px × px (cairosvg)."""
    png = cairosvg.svg2png(bytestring=svg_txt.encode(), output_width=px, output_height=px)
    return Image.open(io.BytesIO(png)).convert("RGBA")


def texte_en_chemin(texte, ttf, taille, x, y, interlettre=0):
    """Convertit un texte en chemin SVG (aucune police requise au rendu). (x, y) = origine de la ligne de base."""
    from fontTools.pens.svgPathPen import SVGPathPen
    from fontTools.pens.transformPen import TransformPen
    from fontTools.ttLib import TTFont

    f = TTFont(str(ttf))
    gs = f.getGlyphSet()
    cmap = f.getBestCmap()
    upm = f["head"].unitsPerEm
    k = taille / upm
    morceaux = []
    cx = x
    for ch in texte:
        nom = cmap[ord(ch)]
        pen = SVGPathPen(gs)
        tp = TransformPen(pen, (k, 0, 0, -k, cx, y))
        gs[nom].draw(tp)
        morceaux.append(pen.getCommands())
        cx += gs[nom].width * k + interlettre
    return " ".join(morceaux), cx - x
