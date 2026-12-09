"""Construit le guide PDF : rendus Blender PNG → JPEG, puis compilation Typst avec les polices Inter du dépôt."""
import pathlib
import sys

import typst
from PIL import Image

ICI = pathlib.Path(__file__).resolve().parent
for png in (ICI / "rendus").glob("*.png"):
    jpg = png.with_suffix(".jpg")
    if not jpg.exists() or jpg.stat().st_mtime < png.stat().st_mtime:
        Image.open(png).convert("RGB").save(jpg, quality=90, optimize=True, progressive=True)
sortie = ICI / f"NexFleet-Guide-utilisation-0.13.pdf"
typst.compile(str(ICI / "guide.typ"), output=str(sortie), root=str(ICI), font_paths=[str(ICI / "polices")])
print("PDF :", sortie, round(sortie.stat().st_size / 1e6, 1), "Mo")
