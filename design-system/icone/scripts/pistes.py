"""Six pistes d'exploration (SVG 1024, autonomes) -> icone/exploration/."""
import math

from commun import (CITRON, CREME, ENCRE, ICONE, INDIGO, MANDARINE, POLICES, ROSE, svg, texte_en_chemin,
                    tuile_asym)

OUT = ICONE / "exploration"


def pointilles(pts, pas, r, couleur):
    """Points ronds régulièrement espacés le long d'une polyligne échantillonnée."""
    out, reste = [], 0.0
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        d = math.hypot(x1 - x0, y1 - y0)
        t = reste
        while t <= d:
            out.append((x0 + (x1 - x0) * t / d, y0 + (y1 - y0) * t / d))
            t += pas
        reste = t - d
    return "".join(f'<circle cx="{x:.1f}" cy="{y:.1f}" r="{r}" fill="{couleur}"/>' for x, y in out)


def bezier(p0, p1, p2, p3, n=200):
    pts = []
    for i in range(n + 1):
        t = i / n
        a, b, c, d = (1 - t) ** 3, 3 * t * (1 - t) ** 2, 3 * t * t * (1 - t), t ** 3
        pts.append((a * p0[0] + b * p1[0] + c * p2[0] + d * p3[0], a * p0[1] + b * p1[1] + c * p2[1] + d * p3[1]))
    return pts


def piste1():
    """N-trajet : le N tracé comme un itinéraire, du point de départ à l'anneau d'arrivée."""
    t = tuile_asym(64, 64, 896, 896, 200, 448)
    return svg(f'''<path d="{t}" fill="{INDIGO}"/>
<path d="M352,704 V336 L672,688 V400" fill="none" stroke="{CREME}" stroke-width="120" stroke-linecap="round" stroke-linejoin="round"/>
<circle cx="672" cy="300" r="100" fill="none" stroke="{CITRON}" stroke-width="64"/>
<circle cx="352" cy="736" r="84" fill="{MANDARINE}"/>''')


def piste2():
    """Trajectoire : courbe pointillée libre, point plein -> anneau."""
    pts = bezier((300, 724), (300, 420), (724, 604), (724, 330))
    dots = pointilles(pts[12:-30], 92, 34, CREME)
    return svg(f'''<rect x="64" y="64" width="896" height="896" rx="230" fill="{INDIGO}"/>
{dots}
<circle cx="300" cy="736" r="92" fill="{MANDARINE}"/>
<circle cx="724" cy="288" r="104" fill="none" stroke="{CITRON}" stroke-width="64"/>''')


def piste3():
    """Tuile asymétrique : la tuile citron et son grand coin portent l'anneau ; le point attend à l'opposé."""
    t = tuile_asym(64, 64, 896, 896, 160, 560)
    return svg(f'''<path d="{t}" fill="{CITRON}"/>
<circle cx="560" cy="560" r="230" fill="none" stroke="{ENCRE}" stroke-width="120"/>
<circle cx="268" cy="268" r="92" fill="{ENCRE}"/>''')


def piste4():
    """Véhicule abstrait : face avant en pilule ; phares = point plein et anneau."""
    return svg(f'''<rect x="64" y="64" width="896" height="896" rx="220" fill="{MANDARINE}"/>
<rect x="196" y="250" width="632" height="470" rx="150" fill="{ENCRE}"/>
<rect x="276" y="320" width="472" height="150" rx="75" fill="{CITRON}"/>
<circle cx="350" cy="600" r="62" fill="{CREME}"/>
<circle cx="674" cy="600" r="50" fill="none" stroke="{CREME}" stroke-width="32"/>
<rect x="250" y="700" width="120" height="96" rx="40" fill="{ENCRE}"/>
<rect x="654" y="700" width="120" height="96" rx="40" fill="{ENCRE}"/>''')


def piste5():
    """Épingle + pointillé : une épingle dont la tête est l'anneau, reliée au point de départ."""
    pts = bezier((290, 770), (520, 770), (560, 700), (600, 640))
    dots = pointilles(pts[10:-8], 74, 26, ENCRE)
    return svg(f'''<rect x="64" y="64" width="896" height="896" rx="220" fill="{CREME}"/>
<path d="M620,640 C540,540 430,470 430,370 A190,190 0 1 1 810,370 C810,470 700,540 620,640 Z" fill="{INDIGO}"/>
<circle cx="620" cy="370" r="86" fill="none" stroke="{CITRON}" stroke-width="56"/>
{dots}
<circle cx="260" cy="770" r="70" fill="{MANDARINE}"/>''')


def piste6():
    """Monogramme NF (proposition de la revue DA) en Bricolage Grotesque condensé ExtraBold."""
    ttf = POLICES / "nf_bricolage_condensed_extrabold.ttf"
    d, w = texte_en_chemin("NF", ttf, 560, 0, 0, interlettre=-6)
    x = 512 - w / 2
    d, _ = texte_en_chemin("NF", ttf, 560, x, 712, interlettre=-6)
    t = tuile_asym(64, 64, 896, 896, 200, 448)
    return svg(f'''<path d="{t}" fill="{INDIGO}"/>
<path d="{d}" fill="{CREME}"/>''')


PISTES = [
    ("01-n-trajet", "N-trajet", piste1),
    ("02-trajectoire", "Trajectoire libre", piste2),
    ("03-tuile-asymetrique", "Tuile asymétrique", piste3),
    ("04-vehicule", "Véhicule abstrait", piste4),
    ("05-epingle", "Épingle + pointillé", piste5),
    ("06-monogramme-nf", "Monogramme NF", piste6),
]

if __name__ == "__main__":
    OUT.mkdir(exist_ok=True)
    for slug, _, f in PISTES:
        (OUT / f"{slug}.svg").write_text(f())
        print("écrit", slug)
