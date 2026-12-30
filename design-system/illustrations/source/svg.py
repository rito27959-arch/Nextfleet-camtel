"""Sortie SVG (clair / sombre) depuis le modèle de formes."""
from formes import P, G, ROLES, W, H, f


def _tr(g):
    parts = []
    if g.tx or g.ty:
        parts.append(f"translate({f(g.tx)} {f(g.ty)})")
    if g.rot or g.sx != 1 or g.sy != 1:
        if g.px or g.py:
            parts.append(f"translate({f(g.px)} {f(g.py)})")
        if g.rot:
            parts.append(f"rotate({f(g.rot)})")
        if g.sx != 1 or g.sy != 1:
            parts.append(f"scale({f(g.sx)} {f(g.sy)})")
        if g.px or g.py:
            parts.append(f"translate({f(-g.px)} {f(-g.py)})")
    return " ".join(parts)


def _el(e, t, ind, ids):
    pad = "  " * ind
    if isinstance(e, G):
        tr = _tr(e)
        attrs = (f' id="{e.name}"' if e.name and ids else "") + (f' transform="{tr}"' if tr else "")
        inner = "".join(_el(c, t, ind + 1, ids) for c in e.enfants)
        return f"{pad}<g{attrs}>\n{inner}{pad}</g>\n"
    a = [f'd="{e.d}"']
    a.append(f'fill="{ROLES[e.fill][t]}"' if e.fill else 'fill="none"')
    if e.evenodd:
        a.append('fill-rule="evenodd"')
    if e.alpha != 1:
        a.append(f'opacity="{f(e.alpha)}"')
    if e.stroke:
        a.append(f'stroke="{ROLES[e.stroke][t]}" stroke-width="{f(e.sw)}" stroke-linecap="round" stroke-linejoin="round"')
    if e.name and ids:
        a.insert(0, f'id="{e.name}"')
    return f"{pad}<path {' '.join(a)}/>\n"


def svg(elements, theme, titre="", ids=True):
    t = 0 if theme == "clair" else 1
    corps = "".join(_el(e, t, 1, ids) for e in elements)
    tt = f"  <title>{titre}</title>\n" if titre else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}" '
            f'role="img" aria-hidden="true">\n{tt}{corps}</svg>\n')
