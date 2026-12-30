"""Primitives de dessin des illustrations NexFleet (direction 03 · Haute tension).

Tout est ramené à des chemins (`d`) pour qu'un seul modèle produise le SVG, le VectorDrawable,
l'AnimatedVectorDrawable et les SVGPath JavaFX à l'identique. Aucune primitive n'utilise
`stroke-dasharray` (absent des VectorDrawable) : les pointillés de marque sont de vrais points.
"""
import math

# Rôles de couleur -> (clair, sombre). Chaque valeur est un jeton de design-system/build/web.
ROLES = {
    "socle":  ("#F2E8D6", "#2D251F"),  # color.surface-sunken (clair) / color.surface-elevated (sombre)
    "masse":  ("#17120E", "#0E0B08"),  # color.text-primary (clair) / color.surface-sunken (sombre)
    "trait":  ("#17120E", "#FBF4E8"),  # color.text-primary
    "blanc":  ("#FFFFFF", "#FBF4E8"),  # color.surface (clair) / color.text-primary (sombre)
    "indigo": ("#3A1FD1", "#3A1FD1"),  # color.expressive.indigo (aplat conservé en sombre)
    "route":  ("#3A1FD1", "#A99CFF"),  # color.action.accent
    "rose":   ("#FFB3D9", "#FFB3D9"),  # color.expressive.rose
    "citron": ("#E3FF3B", "#E3FF3B"),  # color.expressive.citron (unique)
}
JETONS = {
    "socle":  ("color.surface-sunken", "color.surface-elevated"),
    "masse":  ("color.text-primary", "color.surface-sunken"),
    "trait":  ("color.text-primary", "color.text-primary"),
    "blanc":  ("color.surface", "color.text-primary"),
    "indigo": ("color.expressive.indigo", "color.expressive.indigo"),
    "route":  ("color.action.accent", "color.action.accent"),
    "rose":   ("color.expressive.rose", "color.expressive.rose"),
    "citron": ("color.expressive.citron", "color.expressive.citron"),
}

W, H = 320, 240


def f(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return "0" if s in ("-0", "") else s


class P:
    """Un chemin plein ou tracé."""
    def __init__(self, d, fill=None, stroke=None, sw=0, name=None, evenodd=False, alpha=1.0):
        self.d, self.fill, self.stroke, self.sw, self.name, self.evenodd, self.alpha = d, fill, stroke, sw, name, evenodd, alpha


class G:
    """Un groupe transformable (translation, rotation et échelle autour d'un pivot)."""
    def __init__(self, enfants, name=None, tx=0, ty=0, rot=0, px=0, py=0, sx=1, sy=1):
        self.enfants, self.name = enfants, name
        self.tx, self.ty, self.rot, self.px, self.py, self.sx, self.sy = tx, ty, rot, px, py, sx, sy


# ---------- formes ----------
def cercle(cx, cy, r):
    return f"M{f(cx - r)} {f(cy)}a{f(r)} {f(r)} 0 1 0 {f(2 * r)} 0a{f(r)} {f(r)} 0 1 0 {f(-2 * r)} 0Z"


def asym(x, y, w, h, tl, tr, br, bl):
    """Rectangle à coins asymétriques (la signature 28/28/80/28 de la direction)."""
    return (f"M{f(x + tl)} {f(y)}H{f(x + w - tr)}A{f(tr)} {f(tr)} 0 0 1 {f(x + w)} {f(y + tr)}"
            f"V{f(y + h - br)}A{f(br)} {f(br)} 0 0 1 {f(x + w - br)} {f(y + h)}"
            f"H{f(x + bl)}A{f(bl)} {f(bl)} 0 0 1 {f(x)} {f(y + h - bl)}"
            f"V{f(y + tl)}A{f(tl)} {f(tl)} 0 0 1 {f(x + tl)} {f(y)}Z")


def rrect(x, y, w, h, r):
    r = min(r, w / 2, h / 2)
    return asym(x, y, w, h, r, r, r, r)


def pilule(x, y, w, h):
    return rrect(x, y, w, h, min(w, h) / 2)


def ligne(*pts):
    return "M" + "L".join(f"{f(x)} {f(y)}" for x, y in pts)


# ---------- pointillés de marque ----------
def _bez(p0, p1, p2, p3, t):
    u = 1 - t
    return (u ** 3 * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t ** 3 * p3[0],
            u ** 3 * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t ** 3 * p3[1])


def points_sur(segments, pas, debut=0.0, fin=None):
    """Points espacés de `pas` (longueur d'arc) le long d'une suite de courbes de Bézier cubiques."""
    ech = []
    for seg in segments:
        for i in range(400):
            ech.append(_bez(*seg, i / 400))
    ech.append(_bez(*segments[-1], 1))
    cum = [0.0]
    for a, b in zip(ech, ech[1:]):
        cum.append(cum[-1] + math.dist(a, b))
    total = cum[-1]
    fin = total if fin is None else fin
    pts, s, j = [], debut, 0
    while s <= fin + 1e-6:
        while j < len(cum) - 2 and cum[j + 1] < s:
            j += 1
        a, b = ech[j], ech[j + 1]
        k = 0 if cum[j + 1] == cum[j] else (s - cum[j]) / (cum[j + 1] - cum[j])
        pts.append((a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k))
        s += pas
    return pts, total


def points_arc(cx, cy, r, a0, a1, n):
    return [(cx + r * math.cos(math.radians(a0 + (a1 - a0) * i / (n - 1))),
             cy + r * math.sin(math.radians(a0 + (a1 - a0) * i / (n - 1)))) for i in range(n)]


def points_d(pts, r):
    return "".join(cercle(x, y, r) for x, y in pts)


# ---------- le socle commun ----------
def socle():
    """Tuile crème foncé à coins asymétriques : même cadre pour les 8 états."""
    return P(asym(16, 40, 288, 184, 28, 28, 72, 28), fill="socle", name="socle")


# ---------- objets récurrents ----------
def vehicule(x0, y0, caisse="indigo", cargo=None, nom="vehicule", roue_ar_plate=False):
    """Pick-up de service stylisé, vu de profil, avant à droite. (x0, y0) = arrière, sol."""
    els = [
        P(rrect(x0, y0 - 46, 136, 30, 10), fill=caisse),
        P(f"M{f(x0 + 64)} {f(y0 - 40)}V{f(y0 - 68)}Q{f(x0 + 64)} {f(y0 - 78)} {f(x0 + 74)} {f(y0 - 78)}"
          f"H{f(x0 + 98)}Q{f(x0 + 106)} {f(y0 - 78)} {f(x0 + 111)} {f(y0 - 71)}L{f(x0 + 128)} {f(y0 - 46)}"
          f"V{f(y0 - 40)}Z", fill=caisse),
        P(f"M{f(x0 + 74)} {f(y0 - 50)}V{f(y0 - 65)}Q{f(x0 + 74)} {f(y0 - 70)} {f(x0 + 79)} {f(y0 - 70)}"
          f"H{f(x0 + 97)}Q{f(x0 + 101)} {f(y0 - 70)} {f(x0 + 104)} {f(y0 - 66)}L{f(x0 + 115)} {f(y0 - 50)}Z",
          fill="blanc"),
        P(pilule(x0 + 127, y0 - 40, 11, 7), fill="blanc"),        # phare
        P(pilule(x0 + 8, y0 - 36, 44, 5), fill="blanc", alpha=1),  # liseré de benne
    ]
    if cargo == "touret":  # touret de câble télécom sur la benne
        els += [P(cercle(x0 + 34, y0 - 61, 16), fill=cargo_couleur(cargo)),
                P(cercle(x0 + 34, y0 - 61, 6), fill="masse")]
    for cx in (x0 + 30, x0 + 106):
        if roue_ar_plate and cx == x0 + 30:
            els += [P(rrect(cx - 18, y0 - 22, 36, 22, 10), fill="masse"),
                    P(pilule(cx - 7, y0 - 14, 14, 7), fill="blanc")]
        else:
            els += [P(cercle(cx, y0 - 15, 15), fill="masse"), P(cercle(cx, y0 - 15, 5.5), fill="blanc")]
    return G(els, name=nom)


def cargo_couleur(c):
    return "rose"
