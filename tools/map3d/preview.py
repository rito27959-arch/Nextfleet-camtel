#!/usr/bin/env python3
"""Captures de la carte 3D (shared/map3d) dans Chromium headless (WebGL logiciel SwiftShader).
Usage : python3 tools/map3d/preview.py DOSSIER_SORTIE"""
import asyncio, sys
from pathlib import Path
from playwright.async_api import async_playwright

ROOT = Path(__file__).resolve().parents[2] / "shared/map3d/index.html"
OUT = Path(sys.argv[1]); OUT.mkdir(parents=True, exist_ok=True)
VEH = """nf.setVehicles([
 {id:'a',registration:'LT 5520 CE',lat:3.8667,lon:11.5167,speed:29,bearing:200,state:'EN_MOUVEMENT',stateLabel:'En mouvement'},
 {id:'b',registration:'CE 4210 MK',lat:4.0483,lon:9.7043,speed:0,state:'ARRET',stateLabel:"A l'arret"},
 {id:'c',registration:'BK 7280 LT',lat:5.4778,lon:10.4176,speed:54,bearing:30,state:'EN_MOUVEMENT',stateLabel:'En mouvement'}]);
 nf.setTrail('a',[[3.905,11.505],[3.895,11.51],[3.885,11.512],[3.875,11.515],[3.8667,11.5167]]);"""
SHOTS = [  # nom, lat, lon, zoom, pitch, bearing
    ("01-cameroun", 6.0, 12.3, 5.6, 50, -10),
    ("02-yaounde-centre", 3.8667, 11.5167, 15.8, 64, -25),
    ("03-douala-port", 4.0483, 9.7043, 15.2, 60, 35),
    ("04-yaounde-relief", 3.88, 11.50, 12.6, 70, 60),
    ("05-ouest-relief", 5.45, 10.25, 10.5, 72, 20),
]

async def main():
    async with async_playwright() as p:
        b = await p.chromium.launch(args=["--use-gl=angle", "--use-angle=swiftshader", "--enable-unsafe-swiftshader", "--ignore-gpu-blocklist"])
        pg = await b.new_page(viewport={"width": 1440, "height": 900})
        pg.on("pageerror", lambda e: print("pageerror:", e))
        await pg.goto(ROOT.as_uri() + "?still=1")
        await pg.wait_for_function("window.nf && nf.isReady()", timeout=60000)
        await pg.evaluate(VEH)
        for name, lat, lon, z, pitch, bearing in SHOTS:
            await pg.evaluate(f"nf.setView({lat},{lon},{z},{pitch},{bearing}); nf.select('a', false)")
            try:
                await pg.wait_for_function("nfMap.loaded() && nfMap.areTilesLoaded()", timeout=90000)
            except Exception:
                print("tuiles incomplètes pour", name)
            await pg.wait_for_timeout(2500)
            await pg.screenshot(path=str(OUT / f"{name}.png"))
            print("capture", name)
        await b.close()

asyncio.run(main())
