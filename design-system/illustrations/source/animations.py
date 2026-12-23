"""Animations légères (hors-ligne, synchro) décrites une seule fois, échantillonnées pour Android (AVD)
et JavaFX (Timeline) afin que le mouvement soit identique sur les deux apps.

Ressorts : jetons motion.spring.standard (amortissement 0,8, raideur 380) et gentle (0,8, 200).
Chaque cycle commence et finit dans le même état : on peut le relancer en boucle sans saut.
"""
import math

RESSORTS = {"standard": (0.8, 380.0), "gentle": (0.8, 200.0)}


def ressort(t, nom="standard"):
    """Réponse indicielle d'un ressort amorti (masse 1), t en secondes -> 0..~1,015."""
    if t <= 0:
        return 0.0
    z, k = RESSORTS[nom]
    w = math.sqrt(k)
    wd = w * math.sqrt(1 - z * z)
    return 1 - math.exp(-z * w * t) * (math.cos(wd * t) + z * w / wd * math.sin(wd * t))


def bezier_std(x):
    """motion.easing.standard = cubic-bezier(0.2, 0, 0, 1)."""
    x1, y1, x2, y2 = 0.2, 0, 0, 1
    lo, hi = 0.0, 1.0
    for _ in range(40):
        t = (lo + hi) / 2
        bx = 3 * (1 - t) ** 2 * t * x1 + 3 * (1 - t) * t * t * x2 + t ** 3
        lo, hi = (t, hi) if bx < x <= 1 else (lo, t)
    t = (lo + hi) / 2
    return 3 * (1 - t) ** 2 * t * y1 + 3 * (1 - t) * t * t * y2 + t ** 3


def impulsion(t, t0, monte, t1, base, pic, nom="standard"):
    """Valeur qui part de `base`, rejoint `pic` par ressort à t0, puis revient à `base` par ressort à t1."""
    if t < t0:
        return base
    if t < t1:
        return base + (pic - base) * ressort(t - t0, nom)
    return pic + (base - pic) * ressort(t - t1, nom)


def onde(t, t0, monte, descend, base, pic):
    """Fondu d'opacité : base -> pic en `monte` s, puis pic -> base en `descend` s (easing standard)."""
    if t < t0:
        return base
    if t < t0 + monte:
        return base + (pic - base) * bezier_std((t - t0) / monte)
    if t < t0 + monte + descend:
        return pic + (base - pic) * bezier_std((t - t0 - monte) / descend)
    return base


def _flux_pistes(n):
    pistes = []
    for i in range(n):
        t0 = 0.10 + i * 0.16
        pistes.append({"cible": f"flux_{i + 1}", "propriete": "alpha", "detail": f"opacité 0,22 → 1 en 160 ms à partir de {int(t0 * 1000)} ms, retour en 420 ms",
                       "f": (lambda t, t0=t0: onde(t, t0, 0.16, 0.42, 0.22, 1.0))})
    return pistes


ANIMATIONS = {
    "hors-ligne": {
        "duree_ms": 2400,
        "intention": "L'antenne cherche le réseau : les ondes pointillées s'allument de l'intérieur vers l'extérieur "
                     "et la balise citron « respire » sur un ressort. Le pick-up, lui, reste immobile (il est à l'arrêt).",
        "pistes": [
            {"cible": "ondes_1", "propriete": "alpha", "detail": "opacité 0,22 → 1 de 100 à 300 ms, retour à 0,22 à 900 ms (easing standard)", "f": lambda t: onde(t, 0.10, 0.20, 0.60, 0.22, 1.0)},
            {"cible": "ondes_2", "propriete": "alpha", "detail": "même onde décalée de 220 ms (320 → 520 → 1120 ms)", "f": lambda t: onde(t, 0.32, 0.20, 0.60, 0.22, 1.0)},
            {"cible": "balise", "propriete": "echelle", "detail": "échelle 1 → 1,16 par ressort standard (0,8 / 380) à 0 ms, retour à 1 par le même ressort à 500 ms ; pivot au centre de la balise", "f": lambda t: impulsion(t, 0.0, 0, 0.50, 1.0, 1.16)},
        ],
    },
    "synchro-en-attente": {
        "duree_ms": 2800,
        "intention": "Les saisies attendent au chaud : la plus récente (citron) se soulève puis se repose sur un ressort "
                     "doux, des points remontent vers le nuage, l'aiguille de l'horloge fait un tour.",
        "pistes": [
            {"cible": "saisie_1", "propriete": "translationY", "detail": "0 → −7 px par ressort gentle (0,8 / 200) à 0 ms, retour à 0 à 900 ms", "f": lambda t: impulsion(t, 0.0, 0, 0.9, 0.0, -7.0, "gentle")},
            {"cible": "aiguille", "propriete": "rotation", "detail": "un tour (0 → 360°) sur 2800 ms, easing standard, pivot au centre de l'horloge", "f": lambda t: 360.0 * bezier_std(min(t / 2.8, 1.0))},
        ] + _flux_pistes(6),
    },
}

PAS_MS = 40


def echantillons(anim, piste):
    d = anim["duree_ms"]
    out = []
    for ms in range(0, d + 1, PAS_MS):
        out.append((ms / d, round(piste["f"](ms / 1000.0), 4)))
    # dernier échantillon = premier (cycle bouclable sans saut)
    if piste["propriete"] != "rotation":
        out[-1] = (1.0, out[0][1])
    # retire les points intermédiaires sur des paliers (allège les fichiers)
    net = [out[0]]
    for i in range(1, len(out) - 1):
        if not (out[i - 1][1] == out[i][1] == out[i + 1][1]):
            net.append(out[i])
    net.append(out[-1])
    return net
