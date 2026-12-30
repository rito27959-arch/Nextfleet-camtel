#!/usr/bin/env python3
"""Styles « Haute tension » de la carte 3D (jour et sombre), générés depuis les jetons map.* du design system.

Sources : design-system/build/resolu/jetons-{clair,sombre}.json (couleurs) et style-camtel-nuit.json (sources de
tuiles, relief et attributions OpenStreetMap / OpenMapTiles / OpenFreeMap / Terrain Tiles, conservées telles quelles).
Aucune couleur n'est écrite ici en dur : chaque teinte est un jeton, éventuellement mélangé à un autre jeton.

Sorties : style-jour.json / style-jour.js et style-sombre.json / style-sombre.js (une page file:// ne peut pas
fetch() un fichier local : la page bureau charge les .js). Le style « CAMTEL nuit » reste inchangé (Android).

Usage : python3 shared/map3d/styles.py [--check]
"""
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
TOKENS = ROOT / "design-system/build/resolu"


def hexmix(a, b, t):
    """Mélange linéaire de deux couleurs #RRGGBB (t = part de b)."""
    pa = [int(a[i:i + 2], 16) for i in (1, 3, 5)]
    pb = [int(b[i:i + 2], 16) for i in (1, 3, 5)]
    return "#" + "".join(f"{round(x + (y - x) * t):02X}" for x, y in zip(pa, pb))


def rgba(h, alpha):
    r, g, b = (int(h[i:i + 2], 16) for i in (1, 3, 5))
    return f"rgba({r},{g},{b},{alpha})"


def palette(dark):
    t = json.loads((TOKENS / ("jetons-sombre.json" if dark else "jetons-clair.json")).read_text(encoding="utf-8"))
    land, water, road, label = t["color.map.land"], t["color.map.water"], t["color.map.road"], t["color.map.label"]
    bg, text = t["color.background"], t["color.text.primary"]
    return {
        "land": land,
        "land-out": hexmix(land, bg, 0.45),            # hors du pays et ciel lointain : la terre se fond dans le fond
        "wood": hexmix(land, water, 0.18),
        "urban": hexmix(land, label, 0.10 if not dark else 0.12),
        "water": water,
        "waterway": hexmix(water, label, 0.25),
        "road": road,
        "road-minor": hexmix(road, land, 0.35),
        "road-casing": hexmix(land, label, 0.30 if not dark else 0.12),
        "rail": hexmix(land, label, 0.45),
        "boundary": label,
        "building-low": hexmix(land, label, 0.18),
        "building-high": hexmix(land, label, 0.38),
        "label": label,
        "label-strong": text,
        "halo": hexmix(land, bg, 0.2),
        "shadow": hexmix(land, label, 0.55),
        "highlight": hexmix(land, road, 0.6),
        "sky": hexmix(land, bg, 0.65),
        "horizon": hexmix(land, road, 0.25),
        "route": t["color.map.route"],
        "vehicle": t["color.map.vehicle"],
        "outline": t["color.map.vehicle-outline"],
        "geofence": t["color.map.geofence"],
        "warning": t["color.status.warning.content"],
        "tag-bg": t["color.inverse.surface"],
        "tag-text": t["color.inverse.text"],
        "indigo": t["color.expressive.indigo"],
        "on-indigo": t["color.expressive.on-indigo"],
        "secondary": t["color.text.secondary"],
        "surface": t["color.surface-elevated"],
        "bg": bg,
    }


def zoomed(a, b, z0=5, z1=18):
    return ["interpolate", ["exponential", 1.5], ["zoom"], z0, a, z1, b]


NAME = ["coalesce", ["get", "name:fr"], ["get", "name:latin"], ["get", "name"]]


def style(dark):
    base = json.loads((HERE / "style-camtel-nuit.json").read_text(encoding="utf-8"))
    c = palette(dark)
    omt = "omt"
    layers = [
        {"id": "background", "type": "background", "paint": {"background-color": c["land-out"]}},
        {"id": "landcover-wood", "type": "fill", "source": omt, "source-layer": "landcover",
         "filter": ["==", ["get", "class"], "wood"], "paint": {"fill-color": c["wood"], "fill-opacity": 0.55}},
        {"id": "landuse-urban", "type": "fill", "source": omt, "source-layer": "landuse",
         "filter": ["in", ["get", "class"], ["literal", ["residential", "commercial", "industrial", "retail"]]],
         "paint": {"fill-color": c["urban"], "fill-opacity": 0.9}},
        {"id": "hillshade", "type": "hillshade", "source": "hillshade",
         "paint": {"hillshade-shadow-color": c["shadow"], "hillshade-highlight-color": c["highlight"],
                   "hillshade-accent-color": c["shadow"], "hillshade-exaggeration": 0.35}},
        {"id": "water", "type": "fill", "source": omt, "source-layer": "water", "paint": {"fill-color": c["water"]}},
        {"id": "waterway", "type": "line", "source": omt, "source-layer": "waterway",
         "paint": {"line-color": c["waterway"], "line-width": zoomed(0.6, 3, 8, 15)}},
        {"id": "boundary-region", "type": "line", "source": omt, "source-layer": "boundary",
         "filter": ["==", ["get", "admin_level"], 4],
         "paint": {"line-color": c["boundary"], "line-opacity": 0.25, "line-width": 1, "line-dasharray": [3, 3]}},
        {"id": "boundary-country", "type": "line", "source": omt, "source-layer": "boundary",
         "filter": ["all", ["==", ["get", "admin_level"], 2], ["!=", ["get", "maritime"], 1]],
         "paint": {"line-color": c["boundary"], "line-opacity": 0.55, "line-width": 1.4}},
        {"id": "road-minor", "type": "line", "source": omt, "source-layer": "transportation", "minzoom": 12,
         "filter": ["in", ["get", "class"], ["literal", ["minor", "service", "track"]]],
         "layout": {"line-cap": "round", "line-join": "round"},
         "paint": {"line-color": c["road-minor"], "line-width": zoomed(0.6, 9, 12, 18)}},
        {"id": "road-casing", "type": "line", "source": omt, "source-layer": "transportation", "minzoom": 5,
         "filter": ["in", ["get", "class"], ["literal", ["motorway", "trunk", "primary", "secondary", "tertiary"]]],
         "layout": {"line-cap": "round", "line-join": "round"},
         "paint": {"line-color": c["road-casing"], "line-opacity": 0.85, "line-width": zoomed(2.4, 19)}},
        {"id": "road-secondary", "type": "line", "source": omt, "source-layer": "transportation", "minzoom": 7,
         "filter": ["in", ["get", "class"], ["literal", ["secondary", "tertiary"]]],
         "layout": {"line-cap": "round", "line-join": "round"},
         "paint": {"line-color": c["road"], "line-width": zoomed(0.8, 12, 7, 18)}},
        {"id": "road-major", "type": "line", "source": omt, "source-layer": "transportation",
         "filter": ["in", ["get", "class"], ["literal", ["motorway", "trunk", "primary"]]],
         "layout": {"line-cap": "round", "line-join": "round"},
         "paint": {"line-color": c["road"], "line-width": zoomed(1.2, 15)}},
        {"id": "rail", "type": "line", "source": omt, "source-layer": "transportation", "minzoom": 10,
         "filter": ["==", ["get", "class"], "rail"],
         "paint": {"line-color": c["rail"], "line-width": 1, "line-dasharray": [2, 2]}},
        {"id": "building-3d", "type": "fill-extrusion", "source": omt, "source-layer": "building", "minzoom": 13,
         "paint": {"fill-extrusion-color": ["interpolate", ["linear"], ["coalesce", ["get", "render_height"], 6],
                                            0, c["building-low"], 40, c["building-high"]],
                   "fill-extrusion-height": ["interpolate", ["linear"], ["zoom"], 13, 0, 14.5,
                                             ["coalesce", ["get", "render_height"], 6]],
                   "fill-extrusion-base": ["coalesce", ["get", "render_min_height"], 0],
                   "fill-extrusion-opacity": 0.9, "fill-extrusion-vertical-gradient": True}},
        {"id": "road-label", "type": "symbol", "source": omt, "source-layer": "transportation_name", "minzoom": 13,
         "layout": {"symbol-placement": "line", "text-field": NAME, "text-font": ["Noto Sans Regular"], "text-size": 12},
         "paint": {"text-color": c["label"], "text-halo-color": c["halo"], "text-halo-width": 1.4}},
        {"id": "water-label", "type": "symbol", "source": omt, "source-layer": "water_name",
         "layout": {"text-field": NAME, "text-font": ["Noto Sans Italic"], "text-size": 12},
         "paint": {"text-color": c["waterway"], "text-halo-color": c["water"], "text-halo-width": 1}},
        {"id": "place-village", "type": "symbol", "source": omt, "source-layer": "place", "minzoom": 12.5,
         "filter": ["in", ["get", "class"], ["literal", ["village", "suburb", "neighbourhood", "quarter"]]],
         "layout": {"text-field": NAME, "text-font": ["Noto Sans Regular"], "text-size": zoomed(11, 13, 10, 15)},
         "paint": {"text-color": c["label"], "text-halo-color": c["halo"], "text-halo-width": 1.4}},
        {"id": "place-town", "type": "symbol", "source": omt, "source-layer": "place", "minzoom": 7.5,
         "filter": ["==", ["get", "class"], "town"],
         "layout": {"text-field": NAME, "text-font": ["Noto Sans Bold"], "text-size": zoomed(11, 15, 6, 14)},
         "paint": {"text-color": c["label"], "text-halo-color": c["halo"], "text-halo-width": 1.6}},
        {"id": "place-city", "type": "symbol", "source": omt, "source-layer": "place",
         "filter": ["==", ["get", "class"], "city"],
         "layout": {"text-field": NAME, "text-font": ["Noto Sans Bold"], "text-size": zoomed(12, 20, 4, 12)},
         "paint": {"text-color": c["label-strong"], "text-halo-color": c["halo"], "text-halo-width": 2}},
        {"id": "place-country", "type": "symbol", "source": omt, "source-layer": "place", "maxzoom": 7,
         "filter": ["==", ["get", "class"], "country"],
         "layout": {"text-field": NAME, "text-font": ["Noto Sans Bold"], "text-size": 13, "text-transform": "uppercase",
                    "text-letter-spacing": 0.2},
         "paint": {"text-color": c["label"], "text-halo-color": c["halo"], "text-halo-width": 1.5}},
    ]
    return {
        "version": 8,
        "name": "NexFleet — Haute tension " + ("sombre" if dark else "jour"),
        "metadata": {**base.get("metadata", {}),
                     "nexfleet:jetons": "design-system/build/resolu/" + ("jetons-sombre.json" if dark else "jetons-clair.json"),
                     # couleurs des surcouches (trajets, repères) lues par la page : mêmes jetons que la carte 2D
                     "nexfleet:surcouches": {k: c[k] for k in ("route", "vehicle", "outline", "geofence", "warning", "tag-bg",
                                                               "tag-text", "indigo", "on-indigo", "secondary", "surface", "bg",
                                                               "label", "halo")}},
        "glyphs": base["glyphs"],
        "sources": base["sources"],
        "sky": {"sky-color": c["sky"], "horizon-color": c["horizon"], "fog-color": c["land-out"],
                "sky-horizon-blend": 0.5, "horizon-fog-blend": 0.55, "fog-ground-blend": 0.4,
                "atmosphere-blend": ["interpolate", ["linear"], ["zoom"], 0, 0.6, 10, 0.3, 14, 0.1]},
        "light": {"anchor": "viewport", "color": c["road"], "intensity": 0.3 if not dark else 0.22, "position": [1.2, 200, 35]},
        "layers": layers,
    }


def outputs():
    out = {}
    for name, dark in (("jour", False), ("sombre", True)):
        s = style(dark)
        out[f"style-{name}.json"] = json.dumps(s, ensure_ascii=False, indent=1) + "\n"
        out[f"style-{name}.js"] = ("/* Généré par shared/map3d/styles.py depuis les jetons du design system — ne pas modifier à la main. */\n"
                                   f"window.NF_STYLES = window.NF_STYLES || {{}};\nwindow.NF_STYLES[{json.dumps(name)}] = "
                                   + json.dumps(s, ensure_ascii=False) + ";\n")
    return out


if __name__ == "__main__":
    files = outputs()
    if "--check" in sys.argv:
        stale = [n for n, txt in files.items() if not (HERE / n).exists() or (HERE / n).read_text(encoding="utf-8") != txt]
        print("styles 3D synchronisés" if not stale else "styles 3D périmés : " + ", ".join(stale) + " — lancer shared/map3d/styles.py")
        sys.exit(1 if stale else 0)
    for n, txt in files.items():
        (HERE / n).write_text(txt, encoding="utf-8")
        print("écrit", n)
