"""Planches de présentation des illustrations d'états (HTML + PNG via Chrome / Playwright).

    python3 design-system/illustrations/source/planche.py

Sorties : illustrations/planches/planche.html et les PNG @2x de chaque section.
"""
import sys, copy, json, pathlib, html
from playwright.sync_api import sync_playwright

ICI = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(ICI))
from formes import P, G, ROLES
from scenes import SCENES
from svg import svg
from textes import TEXTES, EXEMPLES
from animations import ANIMATIONS

RAC = ICI.parent
OUT = RAC / "planches"
OUT.mkdir(exist_ok=True)
ORDRE = list(SCENES)
NOMS = {"hors-ligne": "Hors ligne", "serveur-injoignable": "Serveur injoignable", "synchro-en-attente": "Synchro en attente",
        "liste-vide": "Aucune mission", "aucun-message": "Aucun message", "recherche-vide": "Recherche sans résultat",
        "erreur-inattendue": "Erreur inattendue", "acces-refuse": "Accès non autorisé"}


def remplir(s):
    for k, v in EXEMPLES.items():
        s = s.replace("{" + k + "}", v)
    return html.escape(s)


def illu(i, theme, largeur=320):
    s = svg(SCENES[i](), theme, ids=False)
    return s.replace('width="320" height="240"', f'width="{largeur}" height="{largeur * 3 // 4}"', 1)


# ───────── animation : images à des instants donnés ─────────
def image_a(i, t_ms, theme="clair"):
    els = copy.deepcopy(SCENES[i]())
    anim = ANIMATIONS[i]
    def trouver(e, nom):
        if getattr(e, "name", None) == nom:
            return e
        if isinstance(e, G):
            for c in e.enfants:
                r = trouver(c, nom)
                if r:
                    return r
    for p in anim["pistes"]:
        v = p["f"](t_ms / 1000)
        for e in els:
            cible = trouver(e, p["cible"])
            if cible:
                break
        if p["propriete"] == "alpha":
            cible.alpha = v
        elif p["propriete"] == "echelle":
            cible.sx = cible.sy = v
        elif p["propriete"] == "translationY":
            cible.ty += v
        elif p["propriete"] == "rotation":
            cible.rot = v
    return svg(els, theme, ids=False).replace('width="320" height="240"', 'width="204" height="153"', 1)


# ───────── écrans Android ─────────
ICONES = {
    "Accueil": '<path d="M12 3 3 10.5V21h6v-6h6v6h6V10.5z"/>',
    "Missions": '<path d="M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"/>',
    "Messages": '<path d="M3 5h18v12H8l-5 4z"/>',
    "Profil": '<circle cx="12" cy="8" r="4"/><path d="M4 21c0-4.4 3.6-7 8-7s8 2.6 8 7z"/>',
}
CONTEXTE = {
    "hors-ligne": ("Accueil", "Mardi 22 décembre", "Bonjour Félix", "hors"),
    "serveur-injoignable": ("Missions", "Mardi 22 décembre", "Missions", None),
    "synchro-en-attente": ("Accueil", "Mardi 22 décembre", "Envois", None),
    "liste-vide": ("Missions", "Mardi 22 décembre", "Aujourd'hui", None),
    "aucun-message": ("Messages", "Gestionnaire et parc", "Messages", None),
    "recherche-vide": ("Missions", "Toutes les missions", "Rechercher", "champ"),
    "erreur-inattendue": ("Accueil", "Bon carburant", "Mon bon", None),
    "acces-refuse": ("Accueil", "Gestion du parc", "Validation", None),
}


def ecran(i, theme):
    tx = TEXTES[i]
    onglet, kicker, h1, extra = CONTEXTE[i]
    reseau = "— · 81 %" if i == "hors-ligne" else "4G · 81 %"
    chip = '<span class="chip"><i class="sq"></i>Hors ligne</span>' if extra == "hors" else ""
    champ = ('<div class="champ"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" '
             'stroke-width="2.6" stroke-linecap="round"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>'
             f'<span>{remplir(EXEMPLES["requete"])}</span><b>×</b></div>') if extra == "champ" else ""
    nav = "".join(f'<a class="{"on" if n == onglet else ""}"><svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor">{g}</svg>{n}</a>'
                  for n, g in ICONES.items())
    sec = tx["action_secondaire"]
    actions = f'<button class="txt">{remplir(sec["libelle"])}</button>' if sec else ""
    actions += f'<button class="pill">{remplir(tx["action"]["libelle"])}<span class="fl">→</span></button>'
    return f'''<div class="phone" data-theme="{'dark' if theme == 'sombre' else 'light'}">
  <div class="sb"><span>16:17</span><span>{reseau}<i class="bat"></i></span></div>
  <header class="top"><div><div class="kick">{kicker}</div><h1 class="disp">{h1}</h1></div>{chip}</header>
  {champ}
  <div class="corps"><div class="illu">{illu(i, theme, 353)}</div>
  <h2 class="disp titre">{remplir(tx["titre"])}</h2>
  <p class="aide">{remplir(tx["texte"])}</p></div>
  <div class="actions">{actions}</div>
  <nav class="nav">{nav}</nav>
</div>'''


# ───────── panneaux bureau ─────────
PAGE_BUREAU = {
    "hors-ligne": ("Suivi", "Carte de suivi"), "serveur-injoignable": ("Parc", "Véhicules"),
    "synchro-en-attente": ("Atelier", "Interventions"), "liste-vide": ("Planning", "Mardi 22 décembre"),
    "aucun-message": ("Messages", "Conversations"), "recherche-vide": ("Parc", "Rechercher un véhicule"),
    "erreur-inattendue": ("Coûts", "Décembre 2026"), "acces-refuse": ("Comptes", "Utilisateurs et rôles"),
}
DONNEES = [("CE 7302 RT", "Obala", "En mission", "16:38"), ("LT 5520 CE", "Mbalmayo", "À l'arrêt", "16:31"),
           ("CE 1184 AB", "Yaoundé", "En mission", "16:40"), ("OU 2207 BC", "Atelier", "Immobilisé", "15:12")]


def panneau(i, theme):
    tx = TEXTES[i]
    kicker, h1 = PAGE_BUREAU[i]
    rail = "".join(f'<i class="{"on" if k == 1 else ""}"></i>' for k in range(6))
    sec = tx["action_secondaire"]
    act = tx.get("texte_action_bureau", tx["action"]["libelle"])
    if i in ("hors-ligne", "serveur-injoignable"):
        lignes = "".join(f'<tr><td class="pl">{a}</td><td>{b}</td><td>{c}</td><td class="tn">{d}</td></tr>' for a, b, c, d in DONNEES)
        corps = f'''<div class="bandeau">
      <div class="bi">{illu(i, theme, 168)}</div>
      <div class="bt"><h3>{remplir(tx["titre"])}</h3><p>{remplir(tx["texte_bureau"])}</p></div>
      <button class="encre">{remplir(act)}</button>
    </div>
    <div class="vieux"><div class="cap">Dernières données connues · {EXEMPLES["heure"]}</div>
      <table><tr><th>Plaque</th><th>Dernier lieu</th><th>État</th><th>Signal</th></tr>{lignes}</table></div>'''
    else:
        boutons = f'<button class="pill sm">{remplir(act)}</button>'
        if sec:
            boutons += f'<button class="txt">{remplir(sec["libelle"])}</button>'
        champ = (f'<div class="champ b"><svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" '
                 f'stroke-linecap="round"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg><span>{EXEMPLES["requete"]}</span><b>×</b></div>'
                 if i == "recherche-vide" else "")
        corps = f'''{champ}<div class="vide">
      <div class="vi">{illu(i, theme, 320)}</div>
      <div class="vt"><h3 class="disp">{remplir(tx["titre"])}</h3><p>{remplir(tx["texte_bureau"])}</p><div class="acts">{boutons}</div></div>
    </div>'''
    return f'''<div class="desk" data-theme="{'dark' if theme == 'sombre' else 'light'}">
  <aside class="rail"><b class="disp">NF</b>{rail}</aside>
  <main><div class="kick">{kicker}</div><h1 class="disp">{h1}</h1>{corps}</main>
</div>'''


CSS = """
*{box-sizing:border-box;margin:0;padding:0}
body{background:#FBF4E8;font-family:var(--nf-font-family-text);-webkit-font-smoothing:antialiased;color:var(--nf-color-text-primary)}
.disp{font-family:var(--nf-font-family-display);font-weight:800;letter-spacing:-.5px;line-height:1.02}
section{padding:88px 72px 104px;width:1840px;background:var(--nf-color-background);color:var(--nf-color-text-primary)}
.sh{display:flex;justify-content:space-between;align-items:flex-end;margin-bottom:56px;gap:40px}
.sh .ey{font:700 15px/1 var(--nf-font-family-text);letter-spacing:.6px;text-transform:uppercase;color:var(--nf-color-text-secondary);margin-bottom:18px}
.sh h2{font-size:96px;letter-spacing:-2.5px;line-height:.95}
.sh p{max-width:520px;font:500 19px/1.5 var(--nf-font-family-text);color:var(--nf-color-text-secondary)}
/* ── couverture ── */
.cov{display:grid;grid-template-columns:1fr 720px;gap:64px;align-items:end;margin-bottom:96px}
.cov h1{font-size:150px;letter-spacing:-4px;line-height:.9}
.cov h1 em{font-style:normal;color:var(--nf-color-expressive-indigo)}
.cov .ey{font:700 15px/1 var(--nf-font-family-text);letter-spacing:.6px;text-transform:uppercase;color:var(--nf-color-text-secondary);margin-bottom:28px;display:flex;gap:12px;align-items:center}
.cov .ey i{width:10px;height:10px;background:currentColor;display:inline-block}
.cov p.l{font:500 22px/1.45 var(--nf-font-family-text);color:var(--nf-color-text-secondary);max-width:760px;margin-top:36px}
.grille{display:grid;grid-template-columns:repeat(4,1fr);gap:24px}
.carte{border-radius:28px 28px 64px 28px;padding:28px 28px 26px;background:var(--nf-color-surface);color:var(--nf-color-text-primary)}
.carte .n{display:flex;justify-content:space-between;align-items:baseline;margin-bottom:12px}
.carte .n b{font:800 40px/1 var(--nf-font-family-display);letter-spacing:-1px}
.carte .n span{font:700 13px/1 var(--nf-font-family-text);color:var(--nf-color-text-secondary)}
.carte svg{display:block;width:100%;height:auto}
.carte h4{font:700 19px/1.25 var(--nf-font-family-text);margin-top:14px}
.carte .acc{display:inline-flex;gap:8px;align-items:center;margin-top:8px;font:600 13px/1 var(--nf-font-family-text);color:var(--nf-color-text-secondary)}
.carte .acc i{width:14px;height:14px;border-radius:7px;box-shadow:inset 0 0 0 1.5px var(--nf-color-text-primary)}
.bande{margin-top:24px;border-radius:28px 28px 80px 28px;padding:40px;}
.petits{display:flex;gap:28px;align-items:end;flex-wrap:nowrap;margin-top:72px}
.petits figure{display:flex;flex-direction:column;gap:10px}
.petits figcaption{font:600 13px/1 var(--nf-font-family-text);color:var(--nf-color-text-secondary)}
.k{font:700 15px/1 var(--nf-font-family-text);letter-spacing:.6px;text-transform:uppercase;color:var(--nf-color-text-secondary);margin:88px 0 24px}
.film{display:grid;grid-template-columns:260px 1fr;gap:32px;align-items:center;padding:28px 0;border-top:1.5px solid var(--nf-color-separator)}
.film h4{font:800 40px/1 var(--nf-font-family-display);letter-spacing:-1px}
.film p{font:500 15px/1.45 var(--nf-font-family-text);color:var(--nf-color-text-secondary);margin-top:10px}
.imgs{display:flex;gap:14px}
.imgs figure{display:flex;flex-direction:column;gap:8px}
.imgs figcaption{font:600 13px/1 var(--nf-font-family-text);color:var(--nf-color-text-secondary);font-variant-numeric:tabular-nums}
.roles{display:grid;grid-template-columns:repeat(8,1fr);gap:14px}
.role{border-radius:20px;overflow:hidden;background:var(--nf-color-surface)}
.role .sw{height:84px;display:flex}
.role .sw i{flex:1;box-shadow:inset 0 0 0 1px rgba(23,18,14,.12)}
.role div.t{padding:14px 16px;font:600 13px/1.45 var(--nf-font-family-text);color:var(--nf-color-text-secondary)}
.role div.t b{display:block;font:700 15px/1.3 var(--nf-font-family-text);color:var(--nf-color-text-primary)}
/* ── Android ── */
.phones{display:grid;grid-template-columns:repeat(4,393px);gap:64px 40px;justify-content:space-between}
.cell figcaption{margin-top:18px;display:flex;justify-content:space-between;font:600 14px/1 var(--nf-font-family-text);color:var(--nf-color-text-secondary)}
.cell figcaption b{color:var(--nf-color-text-primary);font-weight:700}
.phone{width:393px;height:852px;border-radius:44px;background:var(--nf-color-background);color:var(--nf-color-text-primary);position:relative;overflow:hidden;display:flex;flex-direction:column;
  box-shadow:0 0 0 1.5px var(--nf-color-separator), var(--nf-elevation-3)}
.phone .sb{height:40px;padding:14px 28px 0;display:flex;justify-content:space-between;font:600 13px/1 var(--nf-font-family-text)}
.phone .bat{display:inline-block;width:16px;height:10px;border:1.6px solid currentColor;border-radius:3px;margin-left:6px;vertical-align:-1px;position:relative}
.phone .bat::after{content:"";position:absolute;inset:1px 4px 1px 1px;background:currentColor;border-radius:1px}
.phone .top{display:flex;justify-content:space-between;align-items:flex-end;padding:12px 20px 0}
.kick{font:500 13px/1.3 var(--nf-font-family-text);color:var(--nf-color-text-secondary)}
.phone h1{font-size:40px;letter-spacing:-1px;margin-top:4px}
.chip{display:inline-flex;align-items:center;gap:8px;height:32px;padding:0 13px;border-radius:999px;font:700 13px/1 var(--nf-font-family-text);background:var(--nf-color-surface-sunken);margin-bottom:4px}
.sq{width:10px;height:10px;background:currentColor;display:inline-block}
.champ{margin:14px 20px 0;height:48px;border-radius:999px;background:var(--nf-color-surface-sunken);display:flex;align-items:center;gap:10px;padding:0 18px;font:600 16px/1 var(--nf-font-family-text)}
.champ span{flex:1}
.champ b{width:26px;height:26px;border-radius:13px;background:var(--nf-color-text-primary);color:var(--nf-color-background);display:grid;place-items:center;font:700 16px/1 var(--nf-font-family-text)}
.phone .corps{flex:1;display:flex;flex-direction:column;justify-content:center;padding-bottom:8px}
.phone .illu{margin:0 20px 0}
.phone .illu svg{display:block;width:353px;height:auto}
.phone .titre{font-size:32px;letter-spacing:-.6px;padding:14px 20px 0;line-height:1.02}
.phone .aide{font:500 16px/1.45 var(--nf-font-family-text);color:var(--nf-color-text-secondary);padding:10px 20px 0}
.phone .actions{margin:0 20px 100px;display:flex;flex-direction:column;gap:4px;align-items:stretch}
.phone .actions .pill{flex:0 0 56px}
.phone .actions .txt{height:44px;max-width:none;align-self:center}
.pill{height:56px;border:0;border-radius:999px;background:var(--nf-color-expressive-mandarine);color:var(--nf-color-expressive-on-mandarine);font:700 17px/1 var(--nf-font-family-text);padding:0 8px 0 24px;display:flex;align-items:center;justify-content:space-between;gap:14px;flex:1}
.pill .fl{width:42px;height:42px;border-radius:21px;background:var(--nf-color-text-primary);color:var(--nf-color-expressive-mandarine);display:grid;place-items:center;font:700 20px/1 var(--nf-font-family-text)}
[data-theme="dark"] .pill .fl{background:#17120E}
.txt{height:56px;border:0;background:none;color:var(--nf-color-action-accent);font:700 15px/1.15 var(--nf-font-family-text);padding:0 10px;max-width:120px;text-align:center}
.nav{position:absolute;left:16px;right:16px;bottom:14px;height:68px;border-radius:999px;background:var(--nf-color-inverse-surface);display:flex;align-items:center;padding:6px;gap:4px}
.nav a{flex:1;height:56px;border-radius:999px;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:4px;color:#CFC4B6;font:600 12px/1 var(--nf-font-family-text)}
.nav a.on{background:var(--nf-color-background);color:var(--nf-color-text-primary)}
[data-theme="dark"] .nav{background:var(--nf-color-surface-elevated)}
[data-theme="dark"] .nav a{color:#A3978A}
/* ── bureau ── */
.desks{display:grid;grid-template-columns:repeat(2,1fr);gap:48px}
.desk{height:540px;border-radius:24px;display:flex;overflow:hidden;background:var(--nf-color-background);color:var(--nf-color-text-primary);
  box-shadow:0 0 0 1.5px var(--nf-color-separator), var(--nf-elevation-2)}
.rail{width:72px;background:#17120E;display:flex;flex-direction:column;align-items:center;padding:20px 0;gap:14px}
[data-theme="dark"] .rail{background:#0E0B08}
.rail b{width:44px;height:44px;border-radius:14px 14px 22px 14px;background:#FBF4E8;color:#17120E;display:grid;place-items:center;font-size:20px;margin-bottom:12px}
.rail i{width:40px;height:40px;border-radius:12px;background:#2D251F}
.rail i.on{background:#FBF4E8;opacity:.9;border-radius:999px}
.desk main{flex:1;padding:28px 36px;min-width:0;display:flex;flex-direction:column}
.desk h1{font-size:46px;letter-spacing:-1.2px;margin-top:4px}
.desk .champ.b{margin:16px 0 0;width:420px;height:44px;font-size:15px}
.vide{display:flex;gap:40px;align-items:center;flex:1;padding-bottom:24px}
.vi svg{display:block}
.vt h3{font-size:34px;letter-spacing:-.6px}
.vt p{font:500 15px/1.5 var(--nf-font-family-text);color:var(--nf-color-text-secondary);margin-top:12px;max-width:380px}
.acts{display:flex;gap:6px;align-items:center;margin-top:24px}
.pill.sm{height:44px;flex:0 0 auto;padding:0 22px;font-size:15px}
.acts .txt{height:44px;max-width:none;white-space:nowrap}
.bandeau{margin-top:22px;border-radius:24px 24px 48px 24px;background:var(--nf-color-status-danger-container);color:var(--nf-color-status-danger-on-container);display:flex;align-items:center;gap:22px;padding:14px 22px 14px 14px}
.bandeau .bi svg{display:block}
.bandeau .bt{flex:1}
.bandeau h3{font:700 19px/1.25 var(--nf-font-family-text)}
.bandeau p{font:500 14px/1.45 var(--nf-font-family-text);margin-top:6px}
.encre{height:44px;border:0;border-radius:999px;background:var(--nf-color-text-primary);color:var(--nf-color-background);font:700 15px/1 var(--nf-font-family-text);padding:0 22px;flex:0 0 auto}
[data-theme="dark"] .encre{background:#FBF4E8;color:#17120E}
.vieux{margin-top:18px;opacity:.5;filter:grayscale(1)}
.vieux .cap{font:700 12px/1 var(--nf-font-family-text);letter-spacing:.6px;text-transform:uppercase;color:var(--nf-color-text-secondary);margin-bottom:8px}
.vieux table{width:100%;border-collapse:collapse;font:500 14px/1 var(--nf-font-family-text)}
.vieux th{font:700 12px/1 var(--nf-font-family-text);letter-spacing:.6px;text-transform:uppercase;text-align:left;color:var(--nf-color-text-secondary);padding:8px 0}
.vieux td{padding:12px 0;border-top:1px solid var(--nf-color-separator)}
.vieux .pl{font-family:var(--nf-font-family-mono);letter-spacing:1px}
.vieux .tn{font-variant-numeric:tabular-nums}
.leg{display:flex;gap:28px;margin-top:40px;font:500 15px/1.4 var(--nf-font-family-text);color:var(--nf-color-text-secondary)}
.leg b{color:var(--nf-color-text-primary)}
"""


def couverture():
    cartes = {}
    for th in ("clair", "sombre"):
        c = ""
        for k, i in enumerate(ORDRE):
            acc = "citron" if "citron" in json.dumps([1]) else ""
            a = "citron" if i in ("hors-ligne", "synchro-en-attente", "liste-vide") else "rose"
            couleur = ROLES[a][0]
            c += (f'<div class="carte"><div class="n"><b>{k + 1:02d}</b><span>{i}</span></div>{illu(i, th)}'
                  f'<h4>{NOMS[i]}</h4><div class="acc"><i style="background:{couleur}"></i>Accent {a}</div></div>')
        cartes[th] = c
    petits = "".join(f'<figure>{illu(i, "clair", 160)}<figcaption>{k + 1:02d} · 160 px</figcaption></figure>' for k, i in enumerate(ORDRE))
    films = ""
    for i, a in ANIMATIONS.items():
        n = 6
        imgs = "".join(f'<figure>{image_a(i, a["duree_ms"] * k / n)}<figcaption>{int(a["duree_ms"] * k / n)} ms</figcaption></figure>'
                       for k in range(n))
        films += (f'<div class="film"><div><h4>{NOMS[i]}</h4><p>{html.escape(a["intention"])}</p>'
                  f'<p><b>Cycle {a["duree_ms"]} ms</b> · ressort {"gentle 0,8 / 200" if i.startswith("synchro") else "standard 0,8 / 380"} · '
                  f'coupé si « animations réduites », en conduite et hors écran.</p></div><div class="imgs">{imgs}</div></div>')
    roles = ""
    libelles = {"socle": "Socle", "masse": "Masse", "trait": "Trait, pointillés", "blanc": "Lumière",
                "indigo": "Héros", "route": "Route (recherche)", "rose": "Accent rose", "citron": "Accent citron"}
    from formes import JETONS
    for r in ROLES:
        roles += (f'<div class="role"><div class="sw"><i style="background:{ROLES[r][0]}"></i><i style="background:{ROLES[r][1]}"></i></div>'
                  f'<div class="t"><b>{libelles[r]}</b>{ROLES[r][0]} · {JETONS[r][0].replace("color.", "")}<br>{ROLES[r][1]} · {JETONS[r][1].replace("color.", "")}</div></div>')
    return f'''<section id="couverture" data-theme="light">
  <div class="cov">
    <div><div class="ey"><i></i>NexFleet · Design system · Illustrations d'états</div>
      <h1 class="disp">Un écran vide<br>n'est jamais <em>muet.</em></h1>
      <p class="l">Huit illustrations originales pour les moments où rien ne s'affiche. Un même socle à coins asymétriques, un objet héros en indigo et encre, un seul accent (citron ou rose), et la trajectoire pointillée, celle du GPS éteint, qui s'interrompt là où l'écran attend quelque chose.</p></div>
    <div>{illu("hors-ligne", "clair", 720)}</div>
  </div>
  <div class="grille">{cartes["clair"]}</div>
  <div class="bande" data-theme="dark" style="background:var(--nf-color-background)"><div class="grille">{cartes["sombre"]}</div></div>
  <div class="k">Lisibles à 160 px</div>
  <div class="petits">{petits}</div>
  <div class="k">Mouvement · deux animations seulement</div>
  {films}
  <div class="k">Rôles de couleur · clair / sombre · uniquement des jetons</div>
  <div class="roles">{roles}</div>
</section>'''


def section_android(th):
    cells = "".join(f'<figure class="cell">{ecran(i, th)}<figcaption><b>{k + 1:02d} · {NOMS[i]}</b><span>{i}</span></figcaption></figure>'
                    for k, i in enumerate(ORDRE))
    titre = "Android, clair" if th == "clair" else "Android, sombre"
    return f'''<section id="android-{th}" data-theme="{'dark' if th == 'sombre' else 'light'}">
  <div class="sh"><div><div class="ey">Compose · 393 × 852 dp · {th}</div><h2 class="disp">{titre}</h2></div>
  <p>Composition fixe : illustration à pleine largeur de colonne, titre en Bricolage condensé, phrase d'aide concrète, une seule pilule mandarine dans la zone du pouce. Quand l'illustration porte le citron, l'écran n'en a pas d'autre.</p></div>
  <div class="phones">{cells}</div>
</section>'''


def section_bureau(th):
    cells = "".join(f'<figure class="cell">{panneau(i, th)}<figcaption><b>{k + 1:02d} · {NOMS[i]}</b><span>{i}</span></figcaption></figure>'
                    for k, i in enumerate(ORDRE))
    titre = "Bureau, clair" if th == "clair" else "Bureau, sombre"
    return f'''<section id="bureau-{th}" data-theme="{'dark' if th == 'sombre' else 'light'}">
  <div class="sh"><div><div class="ey">JavaFX · panneaux de contenu · {th}</div><h2 class="disp">{titre}</h2></div>
  <p>Hors ligne et serveur injoignable ne vident jamais la page : un bandeau avec l'illustration à 168 px au-dessus des dernières données connues, grisées. Les autres états s'affichent en ligne, illustration à 320 px.</p></div>
  <div class="desks">{cells}</div>
</section>'''


def main():
    corps = couverture() + section_android("clair") + section_android("sombre") + section_bureau("clair") + section_bureau("sombre")
    page = (f'<!DOCTYPE html><html lang="fr"><head><meta charset="utf-8"><title>NexFleet · Illustrations d\'états</title>'
            f'<link rel="stylesheet" href="../../build/web/nexfleet-jetons.css"><style>{CSS}</style></head><body>{corps}</body></html>')
    f = OUT / "planche.html"
    f.write_text(page, encoding="utf-8")
    with sync_playwright() as p:
        b = p.chromium.launch(channel="chrome")
        pg = b.new_page(viewport={"width": 1840, "height": 1000}, device_scale_factor=2)
        msgs = []
        pg.on("console", lambda m: msgs.append(m.text))
        pg.goto(f.as_uri())
        pg.evaluate("document.fonts.ready")
        pg.wait_for_timeout(400)
        polices = pg.evaluate('[...document.fonts].filter(f=>f.status=="loaded").map(f=>f.family+" "+f.weight).join(", ")')
        for sid in ("couverture", "android-clair", "android-sombre", "bureau-clair", "bureau-sombre"):
            pg.locator(f"#{sid}").screenshot(path=str(OUT / f"planche-{sid}.png"))
        b.close()
    print("polices chargées :", polices)
    print("console :", msgs)


if __name__ == "__main__":
    main()
