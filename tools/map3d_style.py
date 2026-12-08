#!/usr/bin/env python3
"""Génère shared/map3d/style-camtel-nuit.js depuis le JSON (une page file:// ne peut pas fetch() un fichier local).
Usage : python3 tools/map3d_style.py [--check]"""
import json, sys
from pathlib import Path
d = Path(__file__).resolve().parent.parent / "shared/map3d"
style = json.loads((d / "style-camtel-nuit.json").read_text(encoding="utf-8"))
js = "/* Généré par tools/map3d_style.py depuis style-camtel-nuit.json — ne pas modifier à la main. */\nwindow.NF_STYLE = " + json.dumps(style, ensure_ascii=False) + ";\n"
out = d / "style-camtel-nuit.js"
if "--check" in sys.argv:
    ok = out.exists() and out.read_text(encoding="utf-8") == js
    print("style 3D synchronisé" if ok else "style-camtel-nuit.js périmé : lancer tools/map3d_style.py")
    sys.exit(0 if ok else 1)
out.write_text(js, encoding="utf-8")
print("écrit", out)
