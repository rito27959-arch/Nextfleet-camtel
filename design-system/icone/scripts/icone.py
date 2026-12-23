"""Icône NexFleet « N-trajet » : géométrie maîtresse, variantes et versions petites tailles.

Construction (unités sur 1024, grille de 64 = 1 px à 16 px) :
- tuile 896 × 896 posée à 64 ; trois coins r = 160, le coin haut-droit R = 278 ;
- le centre de ce grand coin (682, 342) est AUSSI le centre de l'anneau d'arrivée : l'anneau épouse la tuile ;
- trajet : trait 128, extrémités et jointures rondes ; départ (point plein mandarine, r 70) en bas à gauche,
  montée, diagonale, remontée qui se soude à l'anneau citron (rayon extérieur 104, épaisseur 64) : l'extrémité
  du trait s'arrête au milieu de la bande de l'anneau (écart -32). Anneau soudé = terminaison de la lettre, jamais
  un « ° » en exposant (une première version, anneau détaché, se lisait « N° »).
"""
from commun import CITRON, CREME, ENCRE, INDIGO, MANDARINE, svg, tuile_asym

# --- géométrie maîtresse (1024) ---------------------------------------------------------------
M = dict(
    tuile=(64, 64, 896, 896), r=160,
    L=346, Rx=682, ry=342,          # axe jambe gauche, axe jambe droite = centre de l'anneau
    trait=128, bas=708,
    anneau_r=104, anneau_e=64, ecart=-32,
    point_r=70,
)
M["R"] = 64 + 896 - M["Rx"]          # 278 : grand coin concentrique à l'anneau
assert M["R"] == M["ry"] - 64


def geometrie(g):
    """Coordonnées dérivées : haut du trait, fin de la jambe droite."""
    haut = g["ry"] - g["anneau_r"] + g["trait"] / 2          # le haut du N s'aligne sur le haut de l'anneau
    fin = g["ry"] + g["anneau_r"] + g["trait"] / 2 + g["ecart"]
    return haut, fin


def calques(g=M, fond=INDIGO, trait=CREME, anneau=CITRON, point=MANDARINE, tuile=True):
    x, y, w, h = g["tuile"]
    haut, fin = geometrie(g)
    L, Rx, ry, bas = g["L"], g["Rx"], g["ry"], g["bas"]
    out = []
    if tuile:
        out.append(f'<path id="tuile" d="{tuile_asym(x, y, w, h, g["r"], g["R"], "tr")}" fill="{fond}"/>')
    out.append(f'<path id="trajet" d="M{L},{bas} V{haut:g} L{Rx},{bas} V{fin:g}" fill="none" stroke="{trait}" '
               f'stroke-width="{g["trait"]}" stroke-linecap="round" stroke-linejoin="round"/>')
    out.append(f'<circle id="arrivee" cx="{Rx}" cy="{ry}" r="{g["anneau_r"] - g["anneau_e"] / 2:g}" fill="none" '
               f'stroke="{anneau}" stroke-width="{g["anneau_e"]}"/>')
    out.append(f'<circle id="depart" cx="{L}" cy="{bas}" r="{g["point_r"]}" fill="{point}"/>')
    return "\n".join(out)


def pleine(g=M, vb=1024, titre=True):
    t = "<title>NexFleet</title>\n" if titre else ""
    return svg(t + calques(g), vb)


def glyphe_masque(g, couleur="#000"):
    """Le glyphe (trajet + anneau + point) d'une seule couleur, pour les masques et la couche monochrome."""
    return calques(g, trait=couleur, anneau=couleur, point=couleur, tuile=False)


def monochrome(g=M, vb=1024, couleur=ENCRE):
    """Tuile pleine d'une couleur, glyphe évidé (vrai trou : lisible sur tout fond)."""
    x, y, w, h = g["tuile"]
    return svg(f'''<title>NexFleet (monochrome)</title>
<mask id="evide" maskUnits="userSpaceOnUse" x="0" y="0" width="{vb}" height="{vb}">
  <rect width="{vb}" height="{vb}" fill="#fff"/>
  {glyphe_masque(g)}
</mask>
<path d="{tuile_asym(x, y, w, h, g["r"], g["R"], "tr")}" fill="{couleur}" mask="url(#evide)"/>''', vb)


def glyphe_seul(g=M, vb=1024, couleur=ENCRE):
    """Glyphe seul sans tuile (icône symbolique Linux, couche monochrome Android)."""
    return svg("<title>NexFleet (glyphe)</title>\n" + glyphe_masque(g, couleur), vb)


# --- versions petites tailles : dessinées sur la grille de pixels ---------------------------
# Chaque taille a sa propre géométrie (en pixels) : tuile à fond perdu ou presque, trait à un
# nombre entier de pixels et jambes centrées sur des demi-pixels ou des pixels pleins pour que
# les verticales tombent net ; anneau agrandi, point au moins égal au trait.
PETITES = {
    16: dict(tuile=(0, 0, 16, 16), r=3, L=5, Rx=11, ry=5, trait=2, bas=12,
             anneau_r=3, anneau_e=1.5, ecart=-0.75, point_r=1.5),
    20: dict(tuile=(0, 0, 20, 20), r=4, L=6.5, Rx=13.5, ry=6.5, trait=3, bas=14.5,
             anneau_r=3.5, anneau_e=2, ecart=-1, point_r=2),
    24: dict(tuile=(0, 0, 24, 24), r=4.5, L=7.5, Rx=16.5, ry=7.5, trait=3, bas=17.5,
             anneau_r=4.5, anneau_e=2.5, ecart=-1.25, point_r=2),
    32: dict(tuile=(1, 1, 30, 30), r=5.5, L=10, Rx=22, ry=10, trait=4, bas=23,
             anneau_r=5.5, anneau_e=3, ecart=-1.5, point_r=2.75),
}
for _g in PETITES.values():
    x, y, w, h = _g["tuile"]
    _g["R"] = x + w - _g["Rx"]


def petite(px):
    return svg(f"<title>NexFleet {px} px</title>\n" + calques(PETITES[px]), px)


def petite_mono(px, couleur=ENCRE):
    return monochrome(PETITES[px], px, couleur)


# --- macOS : tuile de 824 dans 1024 (gabarit Big Sur, ombre exclue) -----------------------------
def macos():
    k = 824 / 896
    g = dict(M)
    g["tuile"] = (100, 100, 824, 824)
    for cle in ("r", "trait", "anneau_r", "anneau_e", "ecart", "point_r"):
        g[cle] = M[cle] * k
    g["L"] = 100 + (M["L"] - 64) * k
    g["Rx"] = 100 + (M["Rx"] - 64) * k
    g["ry"] = 100 + (M["ry"] - 64) * k
    g["bas"] = 100 + (M["bas"] - 64) * k
    g["R"] = 100 + 824 - g["Rx"]
    return svg("<title>NexFleet</title>\n" + calques(g))
