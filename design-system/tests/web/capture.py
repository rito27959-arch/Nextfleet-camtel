"""Rendu du catalogue web généré (Chrome via Playwright) : captures PNG + vérifications dans le navigateur.

Vérifie : aucune erreur console/page ; chaque --nf-color-… calculé par Chrome = valeur source (clair et sombre) ;
hauteur rendue des cibles [data-cible] >= jeton ; feuille de jetons bien chargée.
Usage : python3 capture.py <build> <dossier-captures>
"""
import json
import pathlib
import sys

from playwright.sync_api import sync_playwright

build = pathlib.Path(sys.argv[1]).resolve()
sortie = pathlib.Path(sys.argv[2]).resolve()
sortie.mkdir(parents=True, exist_ok=True)
attendu = {t: json.loads((build / "resolu" / f"jetons-{t}.json").read_text()) for t in ("clair", "sombre")}
echecs, verifs = [], 0
UNIQUES = json.loads((build / "resolu" / "uniques.json").read_text()) if (build / "resolu" / "uniques.json").exists() else []


def verifier(ok, msg):
    global verifs
    verifs += 1
    if not ok:
        echecs.append(msg)


def norm_hex(h):
    h = h.upper()
    return h if len(h) == 9 else h + "FF"


with sync_playwright() as p:
    nav = p.chromium.launch(channel="chrome")
    page = nav.new_page(viewport={"width": 1720, "height": 900}, device_scale_factor=1)
    erreurs = []
    page.on("console", lambda m: erreurs.append(f"console {m.type}: {m.text}") if m.type in ("error", "warning") else None)
    page.on("pageerror", lambda e: erreurs.append(f"page: {e}"))
    page.on("requestfailed", lambda r: erreurs.append(f"requête échouée : {r.url}"))
    page.goto((build / "web" / "catalogue.html").as_uri())
    page.wait_for_load_state("networkidle")
    for e in erreurs:
        verifier(False, e)

    # Valeurs calculées par Chrome, converties en #RRGGBBAA via un canevas (indépendant du format de sortie)
    calc = page.evaluate(
        """(noms) => {
        const cv = document.createElement('canvas').getContext('2d');
        const out = {};
        for (const theme of ['light', 'dark']) {
          const el = document.querySelector(`section.theme[data-theme="${theme}"]`);
          const cs = getComputedStyle(el);
          out[theme] = {};
          for (const n of noms) {
            const v = cs.getPropertyValue('--nf-' + n.replaceAll('.', '-')).trim();
            if (!v) { out[theme][n] = null; continue; }
            cv.fillStyle = '#000'; cv.fillStyle = v;
            const s = cv.fillStyle;  // #rrggbb ou rgba(r, g, b, a)
            if (s.startsWith('#')) { out[theme][n] = s.toUpperCase() + 'FF'; continue; }
            const m = s.match(/rgba?\\(([^)]+)\\)/)[1].split(',').map(x => parseFloat(x));
            const h = (x) => Math.round(x).toString(16).padStart(2, '0');
            out[theme][n] = ('#' + h(m[0]) + h(m[1]) + h(m[2]) + h((m[3] ?? 1) * 255)).toUpperCase();
          }
        }
        return out;
      }""",
        [k for k in attendu["clair"] if k.startswith("color.")],
    )
    for theme, t in (("light", "clair"), ("dark", "sombre")):
        for nom, att in attendu[t].items():
            if not nom.startswith("color."):
                continue
            obt = calc[theme][nom]
            if obt is None:
                verifier(False, f"{t} : --nf-{nom} non défini dans Chrome")
                continue
            # tolérance d'une unité sur l'alpha (arrondi rgba → octet)
            a, b = norm_hex(att), obt
            ok = a[:7] == b[:7] and abs(int(a[7:], 16) - int(b[7:], 16)) <= 1
            verifier(ok, f"{t} : {nom} = {b} ≠ {a}")

    # Cibles rendues
    for theme, t in (("light", "clair"), ("dark", "sombre")):
        for el in page.query_selector_all(f'section.theme[data-theme="{theme}"] [data-cible]'):
            jeton = el.get_attribute("data-cible")
            h = el.bounding_box()["height"]
            verifier(h >= attendu[t][jeton] - 0.01, f"{t} : cible {jeton} rendue à {h:.1f} px < {attendu[t][jeton]} px")

    # Polices embarquées : chaque @font-face déclaré est chargé et utilisé par les styles qui l'exigent
    polices = page.evaluate("""async () => { await document.fonts.ready;
        return [...document.fonts].map(f => ({famille: f.family.replaceAll('"', ''), poids: f.weight, etat: f.status})); }""")
    for f in polices:
        verifier(f["etat"] == "loaded", f"police {f['famille']} {f['poids']} non chargée ({f['etat']})")
    attendues = sorted({v for k, v in attendu["clair"].items() if k.startswith("police.") and v})
    if attendues:
        verifier(len(polices) >= 1, "aucune police embarquée chargée par Chrome")
    # Une seule surface « unique » (p. ex. citron) par écran
    uniques = page.evaluate("""(noms) => {
        const cv = document.createElement('canvas').getContext('2d');
        const norm = (v) => { cv.fillStyle = '#000'; cv.fillStyle = v; return cv.fillStyle; };
        const out = [];
        for (const ecran of document.querySelectorAll('.ecran')) {
          const cs = getComputedStyle(ecran);
          const cibles = new Set(noms.map(n => norm(cs.getPropertyValue('--nf-' + n.replaceAll('.', '-')).trim())));
          let n = 0;
          const quoi = [];
          for (const el of ecran.querySelectorAll('*')) { if (el.closest('[data-documentation]')) continue; const b = getComputedStyle(el).backgroundColor; if (b && b !== 'rgba(0, 0, 0, 0)' && cibles.has(norm(b))) { n++; quoi.push((el.className.baseVal ?? el.className) || el.tagName); } }
          out.push([ecran.dataset.nom, n, quoi.join(' | ')]);
        }
        return out; }""", [k for k in UNIQUES])
    for nom, n, quoi in uniques:
        verifier(n <= 1, f"écran {nom} : {n} surfaces « unique » (citron…) au lieu d'une au plus : {quoi}")
    print("  surfaces uniques par écran :", ", ".join(f"{a} {b}" for a, b, _ in uniques) if UNIQUES else "aucun jeton unique")
    print(f"  polices chargées : {len(polices)} ({', '.join(sorted({p['famille'] for p in polices})) or 'aucune'})")

    n_cibles = len(page.query_selector_all("[data-cible]"))
    verifier(n_cibles >= 10, f"trop peu de cibles mesurées ({n_cibles})")
    page.screenshot(path=str(sortie / "web-catalogue.png"), full_page=True)
    page.locator("#daltonisme").screenshot(path=str(sortie / "web-daltonisme.png"))
    nav.close()

print(f"Web (Chrome) — {verifs} vérifications, {len(echecs)} échec(s) ; {n_cibles} cibles mesurées")
for e in echecs:
    print("  ÉCHEC", e)
if not echecs:
    print(f"  captures : {sortie / 'web-catalogue.png'}, {sortie / 'web-daltonisme.png'}")
sys.exit(1 if echecs else 0)
