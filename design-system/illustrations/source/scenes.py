"""Les 8 scènes. Chaque scène = socle commun + objet héros indigo/encre + un seul accent (citron OU rose).

Le motif de marque (trajectoire pointillée, point plein au départ, anneau à la fin) traverse les huit.
Les noms (`name`) servent aux animations (AVD Android, JavaFX).
"""
import math
from formes import (P, G, asym, rrect, pilule, cercle, ligne, socle, vehicule,
                    points_sur, points_arc, points_d)

R_POINT = 3.4   # rayon d'un point de trajectoire (6,8 px à 320 px, 3,4 px à 160 px)
PAS = 12.5      # pas entre deux points


def anneau(x, y, r=6.5, couleur="trait", nom=None):
    return P(cercle(x, y, r), stroke=couleur, sw=3.4, name=nom)


def trace(segments, couleur="trait", fin_retrait=0, nom=None, debut=0.0):
    pts, total = points_sur(segments, PAS, debut=debut, fin=None)
    if fin_retrait:
        pts = [p for p in pts if True][:max(1, int((total - fin_retrait - debut) // PAS) + 1)]
    return P(points_d(pts, R_POINT), fill=couleur, name=nom), pts


# 1 ─ Hors ligne : le pick-up attend sous une antenne muette ; la trajectoire s'arrête.
def hors_ligne():
    cx, cy = 266, 44
    els = [socle(), P(pilule(30, 194, 232, 10), fill="blanc")]
    els.append(vehicule(38, 196))
    # trajectoire devant le véhicule, qui s'interrompt
    pts = [(184 + i * PAS, 184) for i in range(3)]
    els.append(P(points_d(pts, R_POINT), fill="trait", name="trace"))
    els.append(anneau(230, 184))
    # antenne relais : pylône en treillis
    def gx(y):
        return 246 + (260 - 246) * (196 - y) / 110
    def dx(y):
        return 286 - (286 - 272) * (196 - y) / 110
    zig = []
    for i, y in enumerate([194, 166, 138, 112, 88]):
        zig.append((gx(y), y) if i % 2 == 0 else (dx(y), y))
    els += [
        P(ligne((246, 196), (260, 86)), stroke="trait", sw=6),
        P(ligne((286, 196), (272, 86)), stroke="trait", sw=6),
        P(ligne(*zig), stroke="trait", sw=3.6),
        P(ligne((266, 92), (266, 56)), stroke="trait", sw=5),
        P(rrect(250, 70, 9, 26, 4.5), fill="masse"),
        P(rrect(273, 70, 9, 26, 4.5), fill="masse"),
    ]
    # ondes muettes : pointillées (le pointillé = « éteint » dans toute la marque)
    o1 = points_arc(cx, cy, 19, -28, 28, 3) + points_arc(cx, cy, 19, 152, 208, 3)
    o2 = points_arc(cx, cy, 30, -28, 28, 3) + points_arc(cx, cy, 30, 152, 208, 3)
    els += [P(points_d(o1, 2.8), fill="trait", name="ondes_1"),
            P(points_d(o2, 2.8), fill="trait", name="ondes_2")]
    els.append(G([P(cercle(cx, cy, 10.5), fill="citron", stroke="masse", sw=3.2),
                  P(pilule(cx - 5.5, cy - 1.6, 11, 3.2), fill="masse")],
                 name="balise", px=cx, py=cy))
    return els


# 2 ─ Serveur injoignable : le serveur fait une pause, le lien s'arrête avant lui.
def serveur():
    els = [socle()]
    # appareil
    els += [P(rrect(40, 92, 62, 104, 18), fill="indigo"),
            P(rrect(49, 104, 44, 64, 9), fill="blanc"),
            P(pilule(62, 178, 18, 6), fill="blanc")]
    # lien pointillé en arche, interrompu
    seg = [((71, 84), (86, 24), (168, 14), (194, 46))]
    pts, total = points_sur(seg, PAS)
    pts = pts[:-3]
    els.append(P(points_d(pts, R_POINT), fill="trait", name="trace"))
    ex, ey = pts[-1]
    els.append(anneau(*_suivant(seg, total, PAS * 2), nom="fin"))
    # serveur : une tour à trois tiroirs
    els.append(P(rrect(176, 52, 88, 144, 20), fill="masse"))
    for i, y in enumerate((66, 108, 150)):
        els += [P(pilule(192, y + 4, 40, 6), fill="blanc"),
                P(pilule(192, y + 16, 24, 6), fill="blanc")]
        if i < 2:
            els.append(P(pilule(176, y + 34, 88, 3), fill="socle"))
    els += [P(pilule(184, 194, 18, 9), fill="masse"), P(pilule(238, 194, 18, 9), fill="masse")]
    # étiquette « pause » rose accrochée au coin du serveur
    els.append(G([P(ligne((258, 66), (268, 84)), stroke="blanc", sw=3),
                  P(asym(248, 84, 46, 58, 12, 12, 22, 12), fill="rose", stroke="masse", sw=3),
                  P(rrect(262, 100, 6, 26, 3), fill="masse"),
                  P(rrect(274, 100, 6, 26, 3), fill="masse")],
                 name="etiquette", rot=8, px=258, py=66))
    return els


def _suivant(seg, total, retrait):
    pts, _ = points_sur(seg, 1)
    return pts[int(total - retrait)]


# 3 ─ Synchronisation en attente : les saisies restent au chaud dans le téléphone.
def synchro():
    els = [socle()]
    els += [P(rrect(62, 30, 100, 172, 24), fill="masse"),
            P(rrect(71, 44, 82, 146, 15), fill="blanc"),
            P(pilule(98, 35, 28, 5), fill="socle")]
    # trois saisies empilées ; la plus récente en citron
    carte = []
    for i, (fond, enc) in enumerate([("citron", "masse"), ("indigo", "blanc"), ("socle", "masse")]):
        y = 54 + i * 44
        grp = [P(rrect(79, y, 66, 36, 11), fill=fond),
               P(pilule(88, y + 10, 34, 6), fill=enc),
               P(pilule(88, y + 21, 20, 6), fill=enc)]
        carte.append(G(grp, name=f"saisie_{i + 1}"))
    els += carte
    # nuage (le serveur) avec une horloge d'attente
    els += [P(pilule(196, 84, 102, 38), fill="blanc"),
            P(cercle(228, 86, 22), fill="blanc"),
            P(cercle(258, 76, 27), fill="blanc"),
            P(cercle(282, 92, 15), fill="blanc"),
            P(cercle(254, 92, 15), fill="masse"),
            G([P(ligne((254, 92), (254, 82.5)), stroke="blanc", sw=3.4)], name="aiguille", px=254, py=92),
            P(ligne((254, 92), (260, 95)), stroke="blanc", sw=3.4)]
    # flux pointillé du téléphone vers le nuage : chaque point est animable
    seg = [((170, 150), (204, 150), (206, 126), (212, 128))]
    seg = [((170, 156), (200, 156), (214, 140), (220, 124))]
    pts, _ = points_sur(seg, PAS)
    for i, p in enumerate(pts):
        els.append(P(cercle(*p, R_POINT), fill="trait", name=f"flux_{i + 1}"))
    return els


# 4 ─ Aucune mission aujourd'hui : calendrier vide, la case du jour attend, le pick-up se repose.
def liste_vide():
    els = [socle(), P(pilule(28, 196, 120, 8), fill="blanc")]
    cal = [P(asym(126, 58, 156, 140, 22, 22, 48, 22), fill="blanc"),
           P(asym(126, 58, 156, 38, 22, 22, 0, 0), fill="indigo"),
           P(pilule(158, 44, 11, 28), fill="masse"),
           P(pilule(240, 44, 11, 28), fill="masse")]
    grille = []
    for r in range(3):
        for c in range(5):
            if (r, c) == (1, 2):
                continue
            grille.append((150 + c * 27, 118 + r * 24))
    cal.append(P(points_d(grille, 3.4), fill="masse"))
    cal.append(G([P(cercle(204, 142, 13), fill="citron", stroke="masse", sw=3.2)], name="jour", px=204, py=142))
    els.append(G(cal, name="calendrier", rot=4, px=204, py=128))
    v = vehicule(0, 0)
    els.append(G([v], name="vehicule_repos", tx=30, ty=196, sx=0.62, sy=0.62))
    return els


# 5 ─ Aucun message : deux bulles, la conversation n'a pas commencé.
def messages():
    els = [socle()]
    els += [P(asym(172, 50, 112, 80, 34, 34, 6, 34), fill="rose")]
    # la réponse n'est pas encore partie : trajectoire pointillée sous la bulle rose
    seg = [((272, 140), (274, 168), (252, 186), (236, 186))]
    pts, _ = points_sur(seg, PAS)
    els.append(P(points_d(pts[:-1], R_POINT), fill="trait", name="trace"))
    els.append(anneau(*pts[-1]))
    els += [P(asym(40, 96, 176, 106, 44, 44, 44, 6), fill="indigo")]
    for i, x in enumerate((96, 128, 160)):
        els.append(P(cercle(x, 149, 9), fill="blanc", name=f"point_{i + 1}"))
    return els


# 6 ─ Recherche sans résultat : la loupe ne trouve que du vide au bout de la route.
def recherche():
    els = [socle()]
    els += [P("M34 158C92 148 122 194 196 178S268 136 288 138", stroke="blanc", sw=13),
            P("M118 58C126 108 110 160 122 206", stroke="blanc", sw=13)]
    lx, ly, lr = 210, 108, 42
    els.append(P(cercle(lx, ly, lr), fill="blanc"))
    seg = [((62, 128), (86, 168), (150, 150), (164, 118)), ((164, 118), (174, 96), (196, 100), (204, 108))]
    pts, total = points_sur(seg, PAS, debut=8)
    els.append(P(points_d(pts[:-1], R_POINT), fill="route", name="trace"))
    els.append(anneau(212, 116, couleur="route", nom="fin"))
    els += [P(ligne((240, 140), (272, 172)), stroke="masse", sw=20),
            P(cercle(lx, ly, lr), stroke="masse", sw=12)]
    els += [P("M62 128C55 119 46 111 46 100A16 16 0 1 1 78 100C78 111 69 119 62 128Z", fill="rose",
              stroke="masse", sw=3),
            P(cercle(62, 100, 5.5), fill="masse")]
    return els


# 7 ─ Erreur inattendue : une crevaison. Triangle posé, on répare, on repart.
def erreur():
    els = [socle(), P(pilule(30, 196, 252, 10), fill="blanc")]
    v = vehicule(104, 196, roue_ar_plate=True, nom="vehicule")
    v.rot, v.px, v.py = -4, 104 + 106, 196 - 15
    els.append(v)
    # triangle de présignalisation (rappel du glyphe ▲ d'alerte)
    els.append(G([P("M60 120L88 170H32Z", fill="rose", stroke="masse", sw=4.4),
                  P("M60 140L70 158H50Z", fill="masse"),
                  P(ligne((46, 170), (40, 196)), stroke="masse", sw=4.4),
                  P(ligne((74, 170), (80, 196)), stroke="masse", sw=4.4)],
                 name="triangle", px=60, py=196))
    # roue de secours appuyée, prête
    els.append(G([P(cercle(272, 174, 21), fill="masse"), P(cercle(272, 174, 8), fill="blanc")],
                 name="secours", rot=0, px=272, py=174))
    return els


# 8 ─ Accès non autorisé : la barrière est baissée, la trajectoire s'arrête devant.
def acces():
    els = [socle(), P(pilule(30, 196, 256, 10), fill="blanc")]
    els += [P(asym(52, 96, 52, 100, 14, 14, 4, 4), fill="indigo"),
            P(pilule(46, 88, 64, 14), fill="masse"),
            P(pilule(62, 150, 32, 6), fill="blanc"),
            P(pilule(62, 162, 20, 6), fill="blanc")]
    # cadenas : l'anse passe derrière la lisse
    els.append(P("M184 150V116A12 12 0 0 1 208 116V150", stroke="masse", sw=6))
    els += [P(pilule(92, 112, 204, 18), fill="masse")]
    for x in (126, 174, 222):
        els.append(P(rrect(x, 112, 24, 18, 0), fill="blanc"))
    els += [P(cercle(100, 121, 5), fill="blanc")]
    els.append(G([P(rrect(174, 140, 44, 38, 12), fill="rose", stroke="masse", sw=3),
                  P(cercle(196, 155, 4.8), fill="masse"),
                  P(pilule(194, 156, 4, 12), fill="masse")],
                 name="cadenas", px=196, py=121))
    pts = [(284 - i * PAS, 184) for i in range(4)]
    els.append(P(points_d(pts, R_POINT), fill="trait", name="trace"))
    els.append(anneau(232, 184))
    return els


SCENES = {
    "hors-ligne": hors_ligne,
    "serveur-injoignable": serveur,
    "synchro-en-attente": synchro,
    "liste-vide": liste_vide,
    "aucun-message": messages,
    "recherche-vide": recherche,
    "erreur-inattendue": erreur,
    "acces-refuse": acces,
}
