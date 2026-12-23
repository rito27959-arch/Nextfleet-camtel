# Reproduit les instances statiques OFL de directions/<nom>/polices/ à partir des polices variables Google Fonts.
# Usage : pip install fonttools ; python3 -I instancier-polices.py <dossier des .ttf variables> <dossier de sortie>
# Sources : github.com/google/fonts — ofl/bricolagegrotesque/BricolageGrotesque[opsz,wdth,wght].ttf, ofl/inter/Inter[opsz,wght].ttf
# Renommage « NF … » : évite toute collision avec une Inter installée ; aucune « Reserved Font Name » dans ces deux licences OFL.
import sys
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
src, out = sys.argv[1], sys.argv[2]
B = f"{src}/bricolagegrotesque-BricolageGrotesque[opsz,wdth,wght].ttf"
I = f"{src}/inter-Inter[opsz,wght].ttf"
jobs = [
 (B, {"wdth": 75, "wght": 700, "opsz": 72}, "NF Bricolage Condensed", "Bold", 700, "nf_bricolage_condensed_bold"),
 (B, {"wdth": 75, "wght": 800, "opsz": 96}, "NF Bricolage Condensed", "ExtraBold", 800, "nf_bricolage_condensed_extrabold"),
 (I, {"opsz": 14, "wght": 400}, "NF Inter", "Regular", 400, "nf_inter_regular"),
 (I, {"opsz": 14, "wght": 500}, "NF Inter", "Medium", 500, "nf_inter_medium"),
 (I, {"opsz": 14, "wght": 600}, "NF Inter", "SemiBold", 600, "nf_inter_semibold"),
 (I, {"opsz": 14, "wght": 700}, "NF Inter", "Bold", 700, "nf_inter_bold"),
]
for f, axes, fam, style, w, fichier in jobs:
    t = instantiateVariableFont(TTFont(f), axes)
    for k in ("STAT",):
        if k in t: del t[k]
    name = t["name"]
    full = f"{fam} {style}"
    ps = (fam + "-" + style).replace(" ", "")
    # nameID 1/2 : famille par graisse (compatibilité), 16/17 : famille typographique
    legacy_fam = fam if style in ("Regular", "Bold") else full
    legacy_sub = style if style in ("Regular", "Bold") else "Regular"
    for rec in list(name.names):
        if rec.nameID in (1, 2, 3, 4, 6, 16, 17, 21, 22, 25) or rec.nameID >= 256:
            name.removeNames(nameID=rec.nameID)
    for nid, val in ((1, legacy_fam), (2, legacy_sub), (3, f"{ps};nexfleet-instance"), (4, full), (6, ps), (16, fam), (17, style)):
        name.setName(val, nid, 3, 1, 0x409)
    t["OS/2"].usWeightClass = w
    t["OS/2"].fsSelection = (t["OS/2"].fsSelection & ~0b1100001) | (0b100000 if style == "Bold" else 0b1000000)
    t["head"].macStyle = 1 if style == "Bold" else 0
    t.save(f"{out}/{fichier}.ttf")
    print(fichier, full)
