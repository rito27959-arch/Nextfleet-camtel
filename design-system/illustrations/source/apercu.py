"""Aperçu rapide de travail : les 8 scènes, clair et sombre, à 320 et 160 px."""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from scenes import SCENES
from svg import svg
from playwright.sync_api import sync_playwright

out = pathlib.Path("/tmp/illu-apercu")
out.mkdir(exist_ok=True)
cases = []
for nom, fn in SCENES.items():
    els = fn()
    for th, bg in (("clair", "#FBF4E8"), ("sombre", "#17120E")):
        s = svg(els, th)
        cases.append(f'<div style="background:{bg};padding:8px;display:flex;gap:8px;align-items:end">'
                     f'<div style="width:320px">{s}</div><div style="width:160px">{s.replace("width=\"320\" height=\"240\"", "width=\"160\" height=\"120\"")}</div>'
                     f'<span style="font:12px sans-serif;color:#888">{nom}</span></div>')
html = '<html><body style="margin:0;display:grid;grid-template-columns:1fr 1fr">' + "".join(cases) + "</body></html>"
(out / "a.html").write_text(html)
with sync_playwright() as p:
    b = p.chromium.launch(channel="chrome")
    pg = b.new_page(viewport={"width": 1240, "height": 400}, device_scale_factor=1)
    pg.goto((out / "a.html").as_uri())
    pg.screenshot(path=str(out / "a.png"), full_page=True)
    b.close()
print(out / "a.png")
