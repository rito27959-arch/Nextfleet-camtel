"""Planches de contrôle (HTML -> PNG, Playwright + Chrome) et PNG de contrôle Android.

  python3 design-system/icone/scripts/planches.py
"""
import io
import sys

from PIL import Image, ImageChops, ImageDraw
from playwright.sync_api import sync_playwright

import icone as I
import pistes as P
from commun import CITRON, CREME, ENCRE, ICONE, INDIGO, LAVANDE, MANDARINE, NUIT, POLICES, ROSE, rendu, svg
from exporter import AND, BUR, SRC, image, vd_vers_svg

PL = ICONE / "planches"
HTML = PL / "html"
CTRL = AND / "controle"


# ------------------------------------------------------------------ PNG de contrôle Android
def superellipse(n, s, exp=4.0):
    """Masque « squircle » (superellipse |x|^e + |y|^e = 1)."""
    m = Image.new("L", (s * 4, s * 4), 0)
    d = ImageDraw.Draw(m)
    pts = []
    import math
    for i in range(720):
        t = 2 * math.pi * i / 720
        c, si = math.cos(t), math.sin(t)
        x = (abs(c) ** (2 / exp)) * (1 if c >= 0 else -1)
        y = (abs(si) ** (2 / exp)) * (1 if si >= 0 else -1)
        pts.append((2 * s + x * 2 * s, 2 * s + y * 2 * s))
    d.polygon(pts, fill=255)
    return m.resize((s, s), Image.LANCZOS)


def masque(forme, s):
    """Masques de lanceur appliqués à la zone visible de 72 dp sur 108 dp (ici dessinés dans un carré s = 72 dp)."""
    m = Image.new("L", (s * 4, s * 4), 0)
    d = ImageDraw.Draw(m)
    if forme == "cercle":
        d.ellipse((0, 0, s * 4 - 1, s * 4 - 1), fill=255)
    elif forme == "carre-arrondi":
        d.rounded_rectangle((0, 0, s * 4 - 1, s * 4 - 1), radius=int(s * 4 * 0.22), fill=255)
    elif forme == "squircle":
        return superellipse(1, s)
    elif forme == "goutte":
        r = s * 2
        d.ellipse((0, 0, s * 4 - 1, s * 4 - 1), fill=255)
        d.rectangle((r, r, s * 4 - 1, s * 4 - 1), fill=255)
    return m.resize((s, s), Image.LANCZOS)


def controles_android():
    CTRL.mkdir(parents=True, exist_ok=True)
    res = AND / "res" / "drawable"
    k = 8  # 108 dp -> 864 px
    fond = vd_vers_svg((res / "ic_launcher_nexfleet_background.xml").read_text(), k, interne=True)
    avant = vd_vers_svg((res / "ic_launcher_nexfleet_foreground.xml").read_text(), k, interne=True)
    mono = vd_vers_svg((res / "ic_launcher_nexfleet_monochrome.xml").read_text(), k, interne=True)
    plein = rendu(svg(fond + avant, 864), 864)
    # zone visible : 72 dp centrés (18 dp de débord de chaque côté pour la parallaxe)
    visible = plein.crop((18 * k, 18 * k, 90 * k, 90 * k))
    s = visible.size[0]
    sorties = {}
    for forme in ("cercle", "squircle", "carre-arrondi", "goutte"):
        im = Image.new("RGBA", (s, s), (0, 0, 0, 0))
        im.paste(visible, (0, 0), masque(forme, s))
        im.save(CTRL / f"masque-{forme}.png", optimize=True)
        sorties[forme] = im
    # icônes à thème (Android 13+) : le système teinte la couche monochrome sur un fond tonal dérivé du fond d'écran
    for nom, (bg, fg) in {"theme-clair": ("#E4DEFF", "#2A12A8"), "theme-sombre": ("#2A2440", "#C9C0FF")}.items():
        corps = f'<rect width="864" height="864" fill="{bg}"/>' + mono.replace("#FFFFFF", fg).replace("#FFFFFFFF", fg)
        im = rendu(svg(corps, 864), 864).crop((18 * k, 18 * k, 90 * k, 90 * k))
        out = Image.new("RGBA", (s, s), (0, 0, 0, 0))
        out.paste(im, (0, 0), masque("cercle", s))
        out.save(CTRL / f"masque-{nom}.png", optimize=True)
    # calques complets avec zone de sécurité, pour la planche
    guide = svg(fond + avant + f'''
<rect x="{18 * k}" y="{18 * k}" width="{72 * k}" height="{72 * k}" fill="none" stroke="{CREME}" stroke-width="3" stroke-dasharray="14 10"/>
<circle cx="{54 * k}" cy="{54 * k}" r="{33 * k}" fill="none" stroke="{CITRON}" stroke-width="3" stroke-dasharray="14 10"/>''', 864)
    rendu(guide, 864).save(CTRL / "calques-zone-de-securite.png", optimize=True)
    rendu(svg(avant, 864), 864).save(CTRL / "calque-avant-plan.png", optimize=True)
    rendu(svg(mono.replace("#FFFFFF", ENCRE), 864), 864).save(CTRL / "calque-monochrome.png", optimize=True)


# ------------------------------------------------------------------ HTML commun
def css():
    return f'''
@font-face {{ font-family: "Bricolage"; src: url("{(POLICES / 'nf_bricolage_condensed_extrabold.ttf').as_uri()}"); font-weight: 800; }}
@font-face {{ font-family: "Bricolage"; src: url("{(POLICES / 'nf_bricolage_condensed_bold.ttf').as_uri()}"); font-weight: 700; }}
@font-face {{ font-family: "NfInter"; src: url("{(POLICES / 'nf_inter_regular.ttf').as_uri()}"); font-weight: 400; }}
@font-face {{ font-family: "NfInter"; src: url("{(POLICES / 'nf_inter_semibold.ttf').as_uri()}"); font-weight: 600; }}
@font-face {{ font-family: "NfInter"; src: url("{(POLICES / 'nf_inter_bold.ttf').as_uri()}"); font-weight: 700; }}
* {{ box-sizing: border-box; margin: 0; padding: 0; }}
body {{ background: {CREME}; color: {ENCRE}; font: 400 15px/1.45 NfInter, sans-serif; padding: 56px; width: 1600px; }}
h1 {{ font: 800 72px/1.0 Bricolage; letter-spacing: -1px; }}
h2 {{ font: 800 30px/1.1 Bricolage; margin-bottom: 6px; }}
.cap {{ font: 700 12px/1 NfInter; letter-spacing: .8px; text-transform: uppercase; color: #5E554C; }}
.chapo {{ font-size: 18px; max-width: 1100px; margin: 14px 0 40px; color: #3a322b; }}
.pix {{ image-rendering: pixelated; }}
.badge {{ display:inline-block; padding: 5px 12px; border-radius: 999px; font: 700 12px/1 NfInter; letter-spacing:.4px; }}
'''


def page(titre, chapo, corps, extra_css=""):
    return f'''<!doctype html><html lang="fr"><head><meta charset="utf-8"><style>{css()}{extra_css}</style></head>
<body><div class="cap">NexFleet · icône d'application · direction 03 Haute tension</div>
<h1 style="margin-top:12px">{titre}</h1><p class="chapo">{chapo}</p>{corps}</body></html>'''


def uri(p):
    return p.as_uri()


# ------------------------------------------------------------------ planche 1 : pistes
VERDICTS = {
    "01-n-trajet": ("Retenue", CITRON,
                    "Le seul dessin qui dise à la fois « NexFleet » (N) et « trajet de mission » (point → anneau). "
                    "Silhouette de lettre, lisible à 16 px. À corriger : anneau détaché lu « N° », grand coin sans "
                    "rapport avec le glyphe."),
    "02-trajectoire": ("Écartée", "#E9DFCF",
                       "Le motif de marque à l'état pur, mais un pointillé n'a aucune masse : à 16 px il ne reste "
                       "que deux taches. Proche aussi des pictogrammes « itinéraire » génériques des applis de carte."),
    "03-tuile-asymetrique": ("Écartée", "#E9DFCF",
                             "La silhouette la plus forte en petit. Mais un anneau + un point dans un carré arrondi "
                             "se lit comme un objectif d'appareil photo et rappelle trop un glyphe de réseau social "
                             "très connu."),
    "04-vehicule": ("Écartée", "#E9DFCF",
                    "Phares point/anneau astucieux, mais c'est un émoji « bus » : générique, daté, et faux pour une "
                    "flotte de 4×4 et de berlines. Détails illisibles sous 32 px."),
    "05-epingle": ("Écartée", "#E9DFCF",
                   "Épingle de localisation : la métaphore la plus attendue de la catégorie, trop proche des applis "
                   "de cartographie grand public. Fond crème invisible sur une barre claire."),
    "06-monogramme-nf": ("Écartée", "#E9DFCF",
                         "Proposition de la revue DA. Propre, mais deux lettres condensées deviennent une bouillie "
                         "à 16 px, et rien ne raconte le métier : c'est un logo de cabinet, pas une icône."),
}


def planche_pistes():
    cartes = []
    for slug, nom, _ in P.PISTES:
        f = ICONE / "exploration" / f"{slug}.svg"
        v, coul, txt = VERDICTS[slug]
        tailles = "".join(f'<img src="{uri(f)}" width="{s}" height="{s}">' for s in (64, 32, 24, 16))
        cartes.append(f'''<div class="carte">
  <div class="tete"><span class="cap">Piste {slug[:2]}</span><span class="badge" style="background:{coul}">{v}</span></div>
  <h2>{nom}</h2>
  <div class="hero"><img src="{uri(f)}" width="236" height="236"></div>
  <div class="tailles clair">{tailles}</div>
  <div class="tailles sombre">{tailles}</div>
  <p>{txt}</p></div>''')
    corps = f'<div class="grille">{"".join(cartes)}</div>'
    extra = f'''.grille {{ display:grid; grid-template-columns: repeat(3, 1fr); gap: 24px; }}
.carte {{ background:#fff; border-radius: 28px 28px 80px 28px; padding: 26px 28px 34px; }}
.tete {{ display:flex; justify-content:space-between; align-items:center; margin-bottom:10px; }}
.hero {{ display:flex; justify-content:center; padding: 14px 0 18px; }}
.tailles {{ display:flex; gap: 22px; align-items:flex-end; padding: 14px 18px; border-radius: 16px; }}
.clair {{ background: #F3F3F3; }} .sombre {{ background: #1F1F1F; margin-top: 8px; }}
.carte p {{ margin-top: 16px; color:#3a322b; }}'''
    return page("Six pistes, une seule raconte le métier",
                "Même contrainte pour toutes : palette Haute tension, aplats francs, aucun emprunt à une marque. "
                "Chaque piste est montrée à 236 px puis en taille réelle (64, 32, 24, 16 px) sur barre claire et sombre.",
                corps, extra)


# ------------------------------------------------------------------ planche 2 : icône finale + construction
def construction_svg():
    g = I.M
    haut, fin = I.geometrie(g)
    lignes = "".join(f'<line x1="{i * 64}" y1="0" x2="{i * 64}" y2="1024"/><line x1="0" y1="{i * 64}" x2="1024" y2="{i * 64}"/>'
                     for i in range(17))
    cx, cy = g["Rx"], g["ry"]
    guides = f'''
<g stroke="{ENCRE}" stroke-opacity=".12" stroke-width="2">{lignes}</g>
{I.calques(g).replace(f'fill="{INDIGO}"', f'fill="{INDIGO}" fill-opacity=".9"')}
<g fill="none" stroke="{ROSE}" stroke-width="4">
  <circle cx="{cx}" cy="{cy}" r="{g["R"]}" stroke-dasharray="16 10"/>
  <circle cx="{cx}" cy="{cy}" r="{g["anneau_r"]}"/>
  <line x1="{g["L"]}" y1="40" x2="{g["L"]}" y2="984" stroke-dasharray="6 8"/>
  <line x1="{cx}" y1="40" x2="{cx}" y2="984" stroke-dasharray="6 8"/>
  <line x1="40" y1="{cy - g["anneau_r"]}" x2="984" y2="{cy - g["anneau_r"]}" stroke-dasharray="6 8"/>
  <line x1="40" y1="{g["bas"] + g["point_r"]}" x2="984" y2="{g["bas"] + g["point_r"]}" stroke-dasharray="6 8"/>
  <circle cx="512" cy="512" r="341" stroke="{CITRON}" stroke-dasharray="4 10"/>
</g>
<g fill="{ROSE}"><circle cx="{cx}" cy="{cy}" r="9"/></g>
<g font-family="NfInter" font-weight="700" font-size="24" fill="{CREME}">
  <text x="{cx - 250}" y="{cy - g["R"] + 40}">coin R 278 = centre de l'anneau</text>
</g>'''
    return svg(guides)


def planche_finale():
    (HTML / "construction.svg").write_text(construction_svg())
    variantes = [
        ("Pleine", SRC / "nexfleet-icone.svg", "#FFFFFF"),
        ("Monochrome encre", SRC / "nexfleet-icone-mono-encre.svg", "#FFFFFF"),
        ("Monochrome crème", SRC / "nexfleet-icone-mono-creme.svg", "#17120E"),
        ("Glyphe seul", SRC / "nexfleet-glyphe-indigo.svg", "#FFFFFF"),
        ("Glyphe symbolique", SRC / "nexfleet-glyphe-creme.svg", INDIGO),
        ("Gabarit macOS", SRC / "nexfleet-icone-macos.svg", "#E9E4DA"),
    ]
    vs = "".join(f'<figure><div class="vbox" style="background:{bg}"><img src="{uri(f)}" width="150"></div>'
                 f'<figcaption>{n}</figcaption></figure>' for n, f, bg in variantes)
    pal = [("Indigo", INDIGO, "tuile", "#fff"), ("Crème", CREME, "trajet", ENCRE), ("Citron", CITRON, "arrivée", ENCRE),
           ("Mandarine", MANDARINE, "départ", ENCRE), ("Encre", ENCRE, "monochrome", "#fff")]
    ps = "".join(f'<div class="sw" style="background:{c};color:{t}"><b>{n}</b><span>{c}</span><i>{r}</i></div>'
                 for n, c, r, t in pal)
    corps = f'''<div class="duo">
  <div class="grand"><img src="{uri(SRC / 'nexfleet-icone.svg')}" width="600"></div>
  <div class="grand constr">{construction_svg().replace('<svg ', '<svg width="600" height="600" ', 1)}</div>
</div>
<div class="notes">
  <div><h2>Le N-trajet</h2><p>Un seul trait part du <b>point plein</b> mandarine (le départ), monte, traverse la diagonale et
  se soude à l'<b>anneau</b> citron (l'arrivée). La lettre N et la trajectoire de mission sont le même dessin. Le trait
  est plein : c'est l'état « GPS allumé » du moment signature n° 1, où la trajectoire pointillée devient pleine au départ.</p></div>
  <div><h2>Construction</h2><p>Grille de 64 sur 1024 (1 case = 1 px à 16 px). Tuile 896 ; coins 160, sauf le coin
  haut-droit, <b>R 278, concentrique à l'anneau</b> : la tuile asymétrique de la direction épouse l'arrivée.
  Trait 128, anneau 104 / 64, point 70 (un peu plus que le demi-trait pour qu'il se lise comme un point et pas comme un bout arrondi).
  Centre de masse ramené à (511, 502) : légèrement au-dessus du centre géométrique, à l'équilibre optique.</p></div>
  <div><h2>Contrôles</h2><p>Aucune lettre isolée qui se lise « fermer » ; l'anneau est soudé pour ne jamais faire « N° ».
  Comparé mentalement aux icônes de VTC, de navigation, de cartographie et de télématique de flotte :
  aucune n'emploie une lettre-trajet sur tuile asymétrique. Aucun élément de la marque CAMTEL.</p></div>
</div>
<div class="cap" style="margin:40px 0 14px">Variantes livrées (source/)</div><div class="vs">{vs}</div>
<div class="cap" style="margin:40px 0 14px">Couleurs : jetons exacts de nexfleet-jetons.css</div><div class="pal">{ps}</div>'''
    extra = '''.duo { display:flex; gap: 48px; } .grand { background:#fff; border-radius: 28px; padding: 60px; }
.constr { background: #fff; }
.notes { display:grid; grid-template-columns: repeat(3,1fr); gap: 36px; margin-top: 40px; }
.notes p { color:#3a322b; }
.vs { display:flex; gap: 22px; } figure { text-align:center; } figcaption { margin-top: 10px; font-weight:600; }
.vbox { width: 226px; height: 226px; display:flex; align-items:center; justify-content:center; border-radius: 22px; }
.pal { display:flex; gap: 14px; } .sw { width: 280px; height: 120px; border-radius: 20px 20px 48px 20px; padding: 18px;
 display:flex; flex-direction:column; outline: 1px solid rgba(0,0,0,.08); }
.sw b { font: 800 26px Bricolage; } .sw span { font-weight:600; } .sw i { font-style: normal; opacity:.8; margin-top:auto; }'''
    return page("N-trajet : la lettre est l'itinéraire",
                "Piste 01 affinée : anneau soudé, grand coin concentrique à l'arrivée, équilibre optique recalé, "
                "petites tailles redessinées au pixel.", corps, extra)


# ------------------------------------------------------------------ planche 3 : tailles réelles
def planche_tailles():
    tailles = [16, 20, 24, 32, 40, 48, 64, 96, 128, 256]
    def rangee(bg, nom, coul):
        imgs = "".join(f'<div class="t"><img src="{uri(BUR / "linux" / f"nexfleet-{s}.png")}" width="{s}" height="{s}">'
                       f'<span style="color:{coul}">{s}</span></div>' for s in tailles)
        return f'<div class="rang" style="background:{bg}"><div class="nom" style="color:{coul}">{nom}</div>{imgs}</div>'
    rangs = (rangee("#FFFFFF", "Blanc", "#5E554C") + rangee(CREME, "Crème", "#5E554C") +
             rangee("#202020", "Gris sombre", "#A3978A") + rangee("#000000", "Noir", "#A3978A") +
             rangee(INDIGO, "Indigo (pire cas)", "#E4DEFF"))
    # comparaison retouché / réduit, agrandi ×8 sans lissage
    tmp = HTML / "cmp"
    tmp.mkdir(exist_ok=True)
    cmp = ""
    for s in (16, 20, 24, 32):
        a = image(s)
        b = rendu(I.pleine(titre=False), s)
        a.save(tmp / f"r{s}.png")
        b.save(tmp / f"b{s}.png")
        z = 8 if s <= 24 else 6
        cmp += f'''<div class="paire"><div class="cap">{s} px · ×{z}</div><div class="ab">
<figure><img class="pix" src="{uri(tmp / f"b{s}.png")}" width="{s * z}"><figcaption>réduction brute</figcaption></figure>
<figure><img class="pix" src="{uri(tmp / f"r{s}.png")}" width="{s * z}"><figcaption><b>retouchée (livrée)</b></figcaption></figure></div></div>'''
    corps = f'''{rangs}<div class="cap" style="margin:44px 0 14px">Petites tailles redessinées au pixel</div>
<div class="cmps">{cmp}</div>
<p style="margin-top:22px;max-width:1150px;color:#3a322b">Sous 40 px, chaque taille a sa propre géométrie (scripts/icone.py, PETITES) :
tuile à fond perdu, trait d'un nombre entier de pixels centré pour que les jambes tombent net, anneau et point agrandis, bande de
l'anneau d'au moins 1,5 px. À partir de 40 px, la source maîtresse suffit.</p>'''
    extra = f'''.rang {{ display:flex; align-items:flex-end; gap: 34px; padding: 26px 30px; border-radius: 18px; margin-bottom: 12px; }}
.nom {{ width: 150px; font-weight:700; align-self:center; }} .t {{ display:flex; flex-direction:column; align-items:center; gap:8px; }}
.t span {{ font-size: 12px; font-weight:600; }}
.cmps {{ display:flex; flex-wrap: wrap; gap: 26px; align-items:flex-start; }} .paire {{ background:#fff; border-radius: 20px; padding: 18px 22px; }}
.ab {{ display:flex; gap: 18px; margin-top: 12px; }} figure {{ text-align:center; }} figcaption {{ margin-top:8px; font-size:13px; }}'''
    return page("Taille réelle, de 16 à 256 px", "Rendu à 1 pixel CSS = 1 pixel d'écran (PNG livrés, sans mise à l'échelle). "
                "Ouvrir à 100 % pour juger.", corps, extra)


# ------------------------------------------------------------------ planche 4 : barre des tâches / dock
GEN = ["#7A8BA6", "#C9A66B", "#6BA08A", "#B07A9E", "#8E8E8E", "#5D7FC9"]


def generique(i, s, forme):
    """Icône générique neutre (aucune marque) : tuile + forme simple."""
    c = GEN[i % len(GEN)]
    f = ["<circle cx='50' cy='50' r='20' fill='#fff' fill-opacity='.85'/>",
         "<rect x='30' y='30' width='40' height='40' rx='6' fill='#fff' fill-opacity='.85'/>",
         "<path d='M50 28 L74 70 H26 Z' fill='#fff' fill-opacity='.85'/>",
         "<rect x='26' y='40' width='48' height='22' rx='11' fill='#fff' fill-opacity='.85'/>"][i % 4]
    rx = {"carre": 22, "rond": 50}[forme]
    return (f"<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 100 100' width='{s}' height='{s}'>"
            f"<rect x='4' y='4' width='92' height='92' rx='{rx}' fill='{c}'/>{f}</svg>")


def planche_bureau():
    nx = lambda s: f'<img src="{uri(BUR / "linux" / f"nexfleet-{s}.png")}" width="{s}" height="{s}">'

    def windows(sombre):
        bar = "#1C1C1C" if sombre else "#EEF0F3"
        txt = "#F2F2F2" if sombre else "#1A1A1A"
        fond = "linear-gradient(135deg,#2B3550,#151A28)" if sombre else "linear-gradient(135deg,#C9D6E8,#EAD9C9)"
        win = "#202020" if sombre else "#FFFFFF"
        ic = [f'<div class="ti">{generique(i, 24, "carre")}</div>' for i in range(4)]
        return f'''<div class="ecran" style="background:{fond}">
  <div class="fen" style="background:{win};color:{txt}">
    <div class="titre">{nx(16)}<span>NexFleet — CAMTEL</span><span class="ctl">— ▢ ✕</span></div>
    <div class="contenu" style="background:{'#17120E' if sombre else CREME}"></div>
  </div>
  <div class="barre" style="background:{bar}">
    <div class="ti">{generique(4, 24, "carre")}</div>{"".join(ic[:2])}
    <div class="ti actif" style="background:{'#2E2E2E' if sombre else '#FFFFFF'}">{nx(24)}<i></i></div>
    {"".join(ic[2:])}<div class="horloge" style="color:{txt}">07:42<br>22/12/2026</div>
  </div></div>'''

    def linux(sombre):
        dock = "rgba(20,20,20,.92)" if sombre else "rgba(255,255,255,.88)"
        top = "#111" if sombre else "#F6F5F4"
        txt = "#EEE" if sombre else "#222"
        fond = "linear-gradient(160deg,#3B2F55,#121018)" if sombre else "linear-gradient(160deg,#E7E2F7,#F7E8D8)"
        ic = [f'<div class="di">{generique(i + 1, 48, "rond")}</div>' for i in range(4)]
        grille = "".join(f'<div class="app">{generique(i, 64, "rond")}<span>Appli {i + 1}</span></div>' for i in range(5))
        return f'''<div class="ecran" style="background:{fond}">
  <div class="haut" style="background:{top};color:{txt}"><span>Activités</span><span class="appnom">{nx(16)} NexFleet</span><span>mar. 22 déc. 07:42</span></div>
  <div class="dock" style="background:{dock}">{"".join(ic[:2])}<div class="di">{nx(48)}<b style="background:{txt}"></b></div>{"".join(ic[2:])}</div>
  <div class="lanceur" style="color:{txt}"><div class="app">{nx(64)}<span>NexFleet</span></div>{grille}</div></div>'''

    loupe = f'''<div class="loupe"><div class="cap">Loupe ×4 · barre Windows à 100 % (24 px) et barre de titre (16 px)</div>
<div style="display:flex;gap:26px;margin-top:12px;align-items:flex-end">
<img class="pix" src="{uri(BUR / 'linux' / 'nexfleet-24.png')}" width="96" style="background:#EEF0F3;padding:16px">
<img class="pix" src="{uri(BUR / 'linux' / 'nexfleet-24.png')}" width="96" style="background:#1C1C1C;padding:16px">
<img class="pix" src="{uri(BUR / 'linux' / 'nexfleet-16.png')}" width="64" style="background:#FFFFFF;padding:16px">
<img class="pix" src="{uri(BUR / 'linux' / 'nexfleet-16.png')}" width="64" style="background:#202020;padding:16px"></div></div>'''
    corps = f'''<div class="cap" style="margin-bottom:12px">Windows · barre des tâches (24 px) et barre de titre (16 px) · clair / sombre</div>
<div class="paire2">{windows(False)}{windows(True)}</div>
<div class="cap" style="margin:34px 0 12px">Linux · dock (48 px), barre du haut (16 px) et lanceur (64 px) · clair / sombre</div>
<div class="paire2">{linux(False)}{linux(True)}</div>{loupe}'''
    extra = '''.paire2 { display:flex; gap: 24px; flex-wrap: wrap; } .ecran { position:relative; width: 732px; height: 420px; border-radius: 14px; overflow:hidden; }
.fen { position:absolute; left: 70px; top: 46px; width: 520px; height: 250px; border-radius: 8px; box-shadow: 0 10px 30px rgba(0,0,0,.25); overflow:hidden; }
.titre { display:flex; align-items:center; gap: 10px; height: 32px; padding: 0 10px; font: 400 12px "Segoe UI", NfInter, sans-serif; }
.titre .ctl { margin-left:auto; letter-spacing: 14px; opacity:.7; }
.contenu { height: 218px; }
.barre { position:absolute; left:0; right:0; bottom:0; height: 48px; display:flex; justify-content:center; align-items:center; gap: 6px; }
.ti { position:relative; width: 40px; height: 40px; border-radius: 6px; display:flex; align-items:center; justify-content:center; }
.ti.actif i { position:absolute; bottom: 2px; width: 16px; height: 3px; border-radius: 2px; background: #3A1FD1; }
.horloge { position:absolute; right: 14px; font: 400 11px/1.3 NfInter; text-align:right; }
.haut { position:absolute; top:0; left:0; right:0; height: 28px; display:flex; justify-content:space-between; align-items:center; padding: 0 14px; font: 600 12px NfInter; }
.appnom { display:flex; align-items:center; gap:6px; }
.dock { position:absolute; left: 10px; top: 60px; bottom: 30px; width: 72px; border-radius: 18px; display:flex; flex-direction:column; align-items:center; justify-content:center; gap: 10px; }
.di { position:relative; width:56px; height:56px; display:flex; align-items:center; justify-content:center; }
.di b { position:absolute; left: -4px; width: 4px; height: 8px; border-radius: 2px; }
.lanceur { position:absolute; left: 130px; top: 80px; display:grid; grid-template-columns: repeat(3, 150px); gap: 26px 20px; }
.app { display:flex; flex-direction:column; align-items:center; gap: 8px; font: 600 13px NfInter; }
.loupe { margin-top: 30px; }'''
    return page("En situation : barre des tâches et dock",
                "Maquettes génériques (aucune interface propriétaire reproduite, icônes voisines neutres). "
                "Les PNG livrés sont affichés à leur taille réelle.", corps, extra)


# ------------------------------------------------------------------ planche 5 : Android
def planche_android():
    formes = [("cercle", "Cercle"), ("squircle", "Squircle"), ("carre-arrondi", "Carré arrondi"), ("goutte", "Goutte")]
    ms = "".join(f'<figure><img src="{uri(CTRL / f"masque-{f}.png")}" width="180"><figcaption>{n}</figcaption></figure>'
                 for f, n in formes)
    th = "".join(f'<figure><div class="fondth" style="background:{bg}"><img src="{uri(CTRL / f"masque-{f}.png")}" width="120"></div>'
                 f'<figcaption>{n}</figcaption></figure>'
                 for f, n, bg in [("theme-clair", "Thème clair (Android 13+)", "#F4F0FA"),
                                  ("theme-sombre", "Thème sombre (Android 13+)", "#15131C"),
                                  ("cercle", "Sans thème, fond sombre", "#15131C"), ("cercle", "Sans thème, fond clair", "#F4F0FA")])
    ecran = "".join(f'<div class="app">{generique(i, 54, "rond")}<span>Appli</span></div>' for i in range(3))
    tel = (f'<div class="tel"><div class="grid"><div class="app"><img src="{uri(CTRL / "masque-cercle.png")}" width="54">'
           f'<span>NexFleet</span></div>{ecran}</div></div>')
    corps = f'''<div class="rangA">
<figure><img src="{uri(CTRL / 'calques-zone-de-securite.png')}" width="300"><figcaption>108 dp · visible 72 dp (tirets crème) · sécurité 66 dp (tirets citron)</figcaption></figure>
<figure><img src="{uri(CTRL / 'calque-avant-plan.png')}" width="300" style="background:repeating-conic-gradient(#ddd 0 25%,#fff 0 50%) 0/24px 24px"><figcaption>Avant-plan (VectorDrawable)</figcaption></figure>
<figure><img src="{uri(CTRL / 'calque-monochrome.png')}" width="300" style="background:repeating-conic-gradient(#ddd 0 25%,#fff 0 50%) 0/24px 24px"><figcaption>Couche monochrome</figcaption></figure>
{tel}</div>
<div class="cap" style="margin:36px 0 14px">Masques des lanceurs (rendus depuis les XML livrés)</div><div class="rangB">{ms}</div>
<div class="cap" style="margin:36px 0 14px">Icônes à thème</div><div class="rangB">{th}</div>
<p style="margin-top:26px;max-width:1150px;color:#3a322b">Sur Android, c'est le lanceur qui découpe : la tuile asymétrique du bureau
devient un aplat indigo, et le glyphe (le même dessin, à l'identique) porte seul l'identité. Le glyphe est inscrit dans un cercle de
60 dp, 3 dp à l'intérieur de la zone de sécurité de 66 dp : rien n'est rogné, quel que soit le masque.</p>'''
    extra = '''.rangA { display:flex; gap: 30px; align-items:flex-start; } .rangB { display:flex; gap: 40px; }
figure { text-align:center; } figcaption { margin-top: 10px; font-weight:600; font-size: 13px; max-width: 300px; }
.fondth { width: 220px; height: 180px; border-radius: 22px; display:flex; align-items:center; justify-content:center; }
.tel { width: 300px; height: 300px; border-radius: 36px; background: linear-gradient(160deg,#2A1C8A,#120A3D); padding: 34px 22px; }
.grid { display:grid; grid-template-columns: repeat(4, 1fr); gap: 10px; }
.tel .app { display:flex; flex-direction:column; align-items:center; gap:6px; color:#fff; font: 600 11px NfInter; }'''
    return page("Android : icône adaptative", "Avant-plan 108 dp, arrière-plan indigo, couche monochrome. "
                "Contrôle par masque : cercle, squircle, carré arrondi, goutte.", corps, extra)


PLANCHES = [
    ("planche-01-pistes", planche_pistes),
    ("planche-02-icone-finale", planche_finale),
    ("planche-03-tailles-reelles", planche_tailles),
    ("planche-04-barre-des-taches-et-dock", planche_bureau),
    ("planche-05-android", planche_android),
]

if __name__ == "__main__":
    HTML.mkdir(parents=True, exist_ok=True)
    controles_android()
    seule = sys.argv[1:]
    with sync_playwright() as p:
        b = p.chromium.launch(channel="chrome")
        for nom, f in PLANCHES:
            if seule and nom not in seule:
                continue
            (HTML / f"{nom}.html").write_text(f())
            pg = b.new_page(viewport={"width": 1712, "height": 900}, device_scale_factor=1)
            erreurs = []
            pg.on("console", lambda m: erreurs.append(m.text) if m.type == "error" else None)
            pg.on("requestfailed", lambda r: erreurs.append("échec " + r.url))
            pg.goto((HTML / f"{nom}.html").as_uri())
            pg.evaluate("document.fonts.ready")
            pg.wait_for_timeout(250)
            pg.screenshot(path=str(PL / f"{nom}.png"), full_page=True)
            print(nom, "ok" if not erreurs else erreurs)
        b.close()
