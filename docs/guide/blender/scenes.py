"""
NexFleet — scènes Blender du guide d'utilisation (rendu Cycles, CPU).

Tout est modélisé ici, sans modèle 3D externe ni marque : un ordinateur portable générique, un téléphone générique,
un pick-up de flotte générique et des bandeaux de matière (verre, aluminium brossé) pour les en-têtes et pieds de page.
Les écrans affichent les VRAIES captures de NexFleet (données de démonstration fictives).

Utilisation :
  blender -b --python docs/guide/blender/scenes.py -- <scene> <sortie.png> [capture.png ...] [--samples N] [--size LxH]
  scènes : laptop, phone, duo, truck, header, footer
"""
import math
import sys

import bpy
from mathutils import Vector

ARGS = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
SCENE = ARGS[0] if ARGS else "laptop"
OUT = ARGS[1] if len(ARGS) > 1 else "/tmp/out.png"
SHOTS = [a for a in ARGS[2:] if a.endswith(".png") and not a.startswith("--")]
SAMPLES = int(ARGS[ARGS.index("--samples") + 1]) if "--samples" in ARGS else 96
SIZE = ARGS[ARGS.index("--size") + 1] if "--size" in ARGS else "2000x1300"

CAMTEL_CYAN = (0.0, 0.682, 0.937)       # #00AEEF (logo CAMTEL)
CAMTEL_BLUE = (0.0, 0.341, 0.722)       # #0057B8


def srgb(c):
    """Couleur sRGB → linéaire (Blender travaille en linéaire)."""
    return tuple(((x + 0.055) / 1.055) ** 2.4 if x > 0.04045 else x / 12.92 for x in c)


# ---------------------------------------------------------------- base de scène

def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    sc = bpy.context.scene
    sc.render.engine = "CYCLES"
    sc.cycles.device = "CPU"
    sc.cycles.samples = SAMPLES
    sc.cycles.use_adaptive_sampling = True
    sc.cycles.adaptive_threshold = 0.02
    try:
        sc.cycles.use_denoising = True
        sc.cycles.denoiser = "OPENIMAGEDENOISE"
    except Exception:
        pass
    sc.cycles.max_bounces = 6
    sc.cycles.glossy_bounces = 3
    sc.cycles.transmission_bounces = 4
    sc.cycles.caustics_reflective = False
    sc.cycles.caustics_refractive = False
    w, h = (int(v) for v in SIZE.split("x"))
    sc.render.resolution_x, sc.render.resolution_y = w, h
    sc.render.resolution_percentage = 100
    sc.render.film_transparent = False
    # « Khronos PBR Neutral » garde les couleurs exactes des captures à l'écran ; AgX sinon
    for vt in ("Khronos PBR Neutral", "AgX", "Filmic"):
        try:
            sc.view_settings.view_transform = vt
            break
        except TypeError:
            continue
    sc.render.image_settings.file_format = "PNG"
    sc.render.image_settings.color_mode = "RGB"
    return sc


def world(top=(0.93, 0.95, 0.98), strength=0.55):
    wd = bpy.data.worlds.new("Monde")
    bpy.context.scene.world = wd
    wd.use_nodes = True
    nt = wd.node_tree
    bg = nt.nodes["Background"]
    bg.inputs[0].default_value = (*srgb(top), 1)
    bg.inputs[1].default_value = strength


def mat(name, color, rough=0.4, metal=0.0, coat=0.0, emit=None, emit_strength=0.0, transmission=0.0, ior=1.45, aniso=0.0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes["Principled BSDF"]
    b.inputs["Base Color"].default_value = (*srgb(color), 1)
    b.inputs["Roughness"].default_value = rough
    b.inputs["Metallic"].default_value = metal
    for key in ("Coat Weight", "Clearcoat"):
        if key in b.inputs:
            b.inputs[key].default_value = coat
    if "Anisotropic" in b.inputs:
        b.inputs["Anisotropic"].default_value = aniso
    for key in ("Transmission Weight", "Transmission"):
        if key in b.inputs:
            b.inputs[key].default_value = transmission
    b.inputs["IOR"].default_value = ior
    if emit:
        for key in ("Emission Color", "Emission"):
            if key in b.inputs:
                b.inputs[key].default_value = (*srgb(emit), 1)
        b.inputs["Emission Strength"].default_value = emit_strength
    return m


def screen_mat(name, image_path, strength=0.95):
    """Écran : la capture en émission + une fine réflexion vitrée (verre glossy par-dessus)."""
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree
    for n in list(nt.nodes):
        nt.nodes.remove(n)
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    tex = nt.nodes.new("ShaderNodeTexImage")
    tex.image = bpy.data.images.load(image_path)
    tex.interpolation = "Cubic"
    em = nt.nodes.new("ShaderNodeEmission")
    em.inputs[1].default_value = strength
    gl = nt.nodes.new("ShaderNodeBsdfGlossy")
    gl.inputs[1].default_value = 0.04
    fr = nt.nodes.new("ShaderNodeFresnel")
    fr.inputs[0].default_value = 1.5
    mix = nt.nodes.new("ShaderNodeMixShader")
    nt.links.new(tex.outputs[0], em.inputs[0])
    mul = nt.nodes.new("ShaderNodeMath")
    mul.operation = "MULTIPLY"
    mul.inputs[1].default_value = 0.14          # reflet discret : on lit l'écran, on devine la vitre
    nt.links.new(fr.outputs[0], mul.inputs[0])
    nt.links.new(mul.outputs[0], mix.inputs[0])
    nt.links.new(em.outputs[0], mix.inputs[1])
    nt.links.new(gl.outputs[0], mix.inputs[2])
    nt.links.new(mix.outputs[0], out.inputs[0])
    return m, tex.image.size[0], tex.image.size[1]


def rounded_box(name, size, radius, segments=8, material=None, location=(0, 0, 0)):
    bpy.ops.mesh.primitive_cube_add(size=1, location=location)
    o = bpy.context.active_object
    o.name = name
    o.scale = size
    bpy.ops.object.transform_apply(scale=True)
    bv = o.modifiers.new("Arrondi", "BEVEL")
    bv.width = radius
    bv.segments = segments
    bv.limit_method = "ANGLE"
    bv.harden_normals = True
    bpy.ops.object.shade_smooth()
    try:
        o.data.use_auto_smooth = True
    except Exception:
        pass
    if material:
        o.data.materials.append(material)
    return o


def plane(name, w, h, material, location=(0, 0, 0), rotation=(0, 0, 0)):
    bpy.ops.mesh.primitive_plane_add(size=1, location=location, rotation=rotation)
    o = bpy.context.active_object
    o.name = name
    o.scale = (w, h, 1)
    bpy.ops.object.transform_apply(scale=True)
    o.data.materials.append(material)
    return o


def studio(floor=(0.955, 0.962, 0.975), cyc=True, size=40):
    """Fond « cyclorama » : sol qui remonte en arrondi, aucune ligne d'horizon."""
    m = mat("Studio", floor, rough=0.55)
    bpy.ops.mesh.primitive_plane_add(size=size, location=(0, 0, 0))
    fl = bpy.context.active_object
    fl.data.materials.append(m)
    if cyc:
        bpy.ops.object.mode_set(mode="EDIT")
        bpy.ops.mesh.select_all(action="DESELECT")
        bpy.ops.object.mode_set(mode="OBJECT")
        for v in fl.data.vertices:
            v.select = v.co.y > size / 2 - 1
        bpy.ops.object.mode_set(mode="EDIT")
        bpy.ops.mesh.extrude_region_move(TRANSFORM_OT_translate={"value": (0, 0, size / 2)})
        bpy.ops.object.mode_set(mode="OBJECT")
        bv = fl.modifiers.new("Courbe", "BEVEL")
        bv.width = 6
        bv.segments = 24
        bpy.ops.object.shade_smooth()
        fl.location.y = -size / 4
    return fl


def area(name, loc, target, size, energy, color=(1, 1, 1), shape="RECTANGLE", size_y=None):
    bpy.ops.object.light_add(type="AREA", location=loc)
    l = bpy.context.active_object
    l.name = name
    l.data.energy = energy
    l.data.color = color
    l.data.shape = shape
    l.data.size = size
    if size_y:
        l.data.size_y = size_y
    d = Vector(target) - Vector(loc)
    l.rotation_euler = d.to_track_quat("-Z", "Y").to_euler()
    return l


def camera(loc, target, lens=50, dof=None, fstop=4.0):
    bpy.ops.object.camera_add(location=loc)
    c = bpy.context.active_object
    d = Vector(target) - Vector(loc)
    c.rotation_euler = d.to_track_quat("-Z", "Y").to_euler()
    c.data.lens = lens
    c.data.sensor_width = 36
    if dof:
        c.data.dof.use_dof = True
        c.data.dof.focus_distance = dof
        c.data.dof.aperture_fstop = fstop
    bpy.context.scene.camera = c
    return c


def lights_studio(key=900, fill=260, rim=700):
    area("Clé", (-3.2, -3.0, 4.2), (0, 0, 0.4), 3.2, key)
    area("Remplissage", (3.8, -2.2, 2.2), (0, 0, 0.4), 4.0, fill, color=(0.92, 0.96, 1.0))
    area("Contre-jour", (0.6, 3.6, 3.4), (0, 0, 0.6), 2.4, rim, color=(0.85, 0.95, 1.0))


# ---------------------------------------------------------------- objets génériques

def laptop(shot, location=(0, 0, 0), rot_z=0.0, open_deg=108):
    """Ordinateur portable générique (aucune marque) : châssis aluminium, clavier, pavé tactile, écran 16:10."""
    alu = mat("Aluminium", (0.74, 0.76, 0.79), rough=0.32, metal=1.0, aniso=0.5)
    dark = mat("Bordure", (0.03, 0.035, 0.045), rough=0.25)
    keys = mat("Touches", (0.08, 0.085, 0.095), rough=0.6)
    W, D = 3.1, 2.12
    base = rounded_box("Châssis", (W, D, 0.075), 0.035, 6, alu, (0, 0, 0.0375))
    # creux du clavier + touches
    kb = rounded_box("Plateau clavier", (W * 0.86, D * 0.40, 0.006), 0.02, 4, dark, (0, 0.27, 0.076))
    rows, cols = 6, 14
    kw = (W * 0.84) / cols
    kh = (D * 0.38) / rows
    parts = [base, kb]
    for r in range(rows):
        for c in range(cols):
            x = -W * 0.42 + kw * (c + 0.5)
            y = 0.27 + D * 0.19 - kh * (r + 0.5)
            k = rounded_box(f"Touche{r}{c}", (kw * 0.84, kh * 0.80, 0.012), 0.012, 3, keys, (x, y, 0.082))
            parts.append(k)
    tp = rounded_box("Pavé tactile", (W * 0.36, D * 0.25, 0.003), 0.03, 6,
                     mat("Pavé", (0.70, 0.72, 0.75), rough=0.22, metal=1.0), (0, -0.55, 0.0755))
    parts.append(tp)
    # couvercle
    lid_pivot = bpy.data.objects.new("Charnière", None)
    bpy.context.collection.objects.link(lid_pivot)
    lid_pivot.location = (0, D / 2 - 0.02, 0.075)
    lid = rounded_box("Couvercle", (W, D * 0.985, 0.03), 0.03, 6, alu, (0, 0, 0))
    bez = rounded_box("Cadre écran", (W * 0.985, D * 0.965, 0.004), 0.028, 6, dark, (0, 0, -0.017))
    sm, iw, ih = screen_mat("Écran", shot)
    sw = W * 0.94
    sh = sw * ih / iw
    scr = plane("Dalle", sw, sh, sm, (0, 0.012, -0.0195), (math.pi, 0, 0))
    for o in (lid, bez, scr):
        o.parent = lid_pivot
        o.location.y -= D / 2 - 0.02
        o.location.y += 0
    lid.location = (0, -(D * 0.985) / 2, 0.0)
    bez.location = (0, -(D * 0.985) / 2, -0.017)
    scr.location = (0, -(D * 0.985) / 2 + 0.03, -0.0195)
    lid_pivot.rotation_euler = (math.radians(180 - open_deg) + math.pi, 0, 0)
    root = bpy.data.objects.new("Portable", None)
    bpy.context.collection.objects.link(root)
    for o in parts:
        o.parent = root
    lid_pivot.parent = root
    root.location = location
    root.rotation_euler = (0, 0, rot_z)
    return root


def rounded_screen(path, radius_ratio=0.075):
    """Copie de la capture aux coins arrondis (comme une dalle OLED), coins noirs."""
    from PIL import Image, ImageDraw
    im = Image.open(path).convert("RGB")
    w, h = im.size
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w - 1, h - 1), radius=int(w * radius_ratio * 1.6), fill=255)
    out = Image.new("RGB", (w, h), (0, 0, 0))
    out.paste(im, (0, 0), mask)
    # caméra frontale (poinçon)
    d = ImageDraw.Draw(out)
    r = int(w * 0.022)
    d.ellipse((w // 2 - r, int(h * 0.016) - r + r, w // 2 + r, int(h * 0.016) + r + r), fill=(0, 0, 0))
    dst = path.rsplit(".", 1)[0] + ".arrondi.png"
    import os, tempfile
    dst = os.path.join(tempfile.gettempdir(), os.path.basename(dst))
    out.save(dst)
    return dst


def phone(shot, location=(0, 0, 0), rot=(0, 0, 0), scale=1.0):
    """Téléphone générique : cadre métal, dos verre teinté, écran OLED bord à bord avec la capture Android."""
    frame = mat("Cadre", (0.62, 0.65, 0.70), rough=0.18, metal=1.0)
    back = mat("Dos", (0.06, 0.12, 0.22), rough=0.15, coat=1.0)
    black = mat("Verre noir", (0.005, 0.006, 0.008), rough=0.05)
    W, H, T = 0.74, 1.6, 0.078
    body = rounded_box("Téléphone", (W, H, T), 0.11, 12, frame, (0, 0, 0))
    bk = rounded_box("Dos verre", (W * 0.985, H * 0.99, 0.004), 0.105, 10, back, (0, 0, -T / 2 - 0.001))
    fr = rounded_box("Face", (W * 0.985, H * 0.993, 0.004), 0.105, 10, black, (0, 0, T / 2 + 0.001))
    sm, iw, ih = screen_mat("Écran tél", rounded_screen(shot), 1.0)
    sh = H * 0.965
    sw = sh * iw / ih
    scr = plane("Écran OLED", sw, sh, sm, (0, 0, T / 2 + 0.0035))
    cam = rounded_box("Module photo", (0.26, 0.26, 0.018), 0.07, 8, back, (-W * 0.22, H * 0.34, -T / 2 - 0.01))
    root = bpy.data.objects.new("Téléphone (racine)", None)
    bpy.context.collection.objects.link(root)
    for o in (body, bk, fr, scr, cam):
        o.parent = root
    root.location = location
    root.rotation_euler = rot
    root.scale = (scale, scale, scale)
    return root


def wheel(x, y, r=0.36, w=0.27):
    tire = mat("Pneu", (0.03, 0.03, 0.033), rough=0.75)
    rim = mat("Jante", (0.55, 0.57, 0.6), rough=0.25, metal=1.0)
    bpy.ops.mesh.primitive_cylinder_add(vertices=64, radius=r, depth=w, location=(x, y, r), rotation=(math.pi / 2, 0, 0))
    t = bpy.context.active_object
    bv = t.modifiers.new("Flanc", "BEVEL")
    bv.width = 0.07
    bv.segments = 8
    bpy.ops.object.shade_smooth()
    t.data.materials.append(tire)
    side = 1 if y > 0 else -1
    bpy.ops.mesh.primitive_cylinder_add(vertices=48, radius=r * 0.62, depth=0.03, location=(x, y + side * (w / 2 + 0.002), r),
                                        rotation=(math.pi / 2, 0, 0))
    j = bpy.context.active_object
    bv = j.modifiers.new("Bord", "BEVEL")
    bv.width = 0.02
    bv.segments = 4
    bpy.ops.object.shade_smooth()
    j.data.materials.append(rim)
    # rayons
    for i in range(6):
        a = i * math.pi / 3
        bpy.ops.mesh.primitive_cube_add(size=1, location=(x + math.cos(a) * r * 0.32, y + side * (w / 2 + 0.012), r + math.sin(a) * r * 0.32))
        s = bpy.context.active_object
        s.scale = (r * 0.5, 0.02, 0.05)
        s.rotation_euler = (0, -a, 0)
        s.data.materials.append(rim)
    return t


def extrude_profile(name, pts, width, material, y0=0.0, bevel=0.05, segs=4):
    """Profil latéral (x, z) extrudé sur la largeur (y) : silhouette de carrosserie."""
    import bmesh
    me = bpy.data.meshes.new(name)
    o = bpy.data.objects.new(name, me)
    bpy.context.collection.objects.link(o)
    bm = bmesh.new()
    vs = [bm.verts.new((x, y0 - width / 2, z)) for x, z in pts]
    f = bm.faces.new(vs)
    bmesh.ops.recalc_face_normals(bm, faces=[f])
    r = bmesh.ops.extrude_face_region(bm, geom=[f])
    moved = [e for e in r["geom"] if isinstance(e, bmesh.types.BMVert)]
    bmesh.ops.translate(bm, verts=moved, vec=(0, width, 0))
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces[:])
    bm.to_mesh(me)
    bm.free()
    bpy.context.view_layer.objects.active = o
    o.select_set(True)
    if bevel:
        bv = o.modifiers.new("Arrondi", "BEVEL")
        bv.width = bevel
        bv.segments = segs
        bv.limit_method = "ANGLE"
        bv.harden_normals = True
    bpy.ops.object.shade_smooth()
    o.data.materials.append(material)
    return o


def cut(target, cutter):
    m = target.modifiers.new("Découpe", "BOOLEAN")
    m.object = cutter
    m.operation = "DIFFERENCE"
    m.solver = "EXACT"
    cutter.hide_render = True
    cutter.hide_viewport = True
    # le biseau doit s'appliquer après la découpe
    if "Arrondi" in target.modifiers:
        target.modifiers.move(target.modifiers.find("Découpe"), 0)


def truck(location=(0, 0, 0), rot_z=0.0):
    """Pick-up double cabine générique : profil de carrosserie extrudé, vitrage continu, montants, benne creuse,
    passages de roue découpés, peinture blanche vernie et liseré cyan CAMTEL. Aucune marque ni calandre de constructeur."""
    paint = mat("Peinture", (0.94, 0.95, 0.96), rough=0.18, coat=1.0)
    glass = mat("Vitrage", (0.015, 0.02, 0.03), rough=0.03, metal=0.3)
    trim = mat("Plastiques", (0.045, 0.05, 0.055), rough=0.6)
    stripe = mat("Liseré", CAMTEL_CYAN, rough=0.25, coat=1.0)
    chrome = mat("Chrome", (0.82, 0.84, 0.87), rough=0.07, metal=1.0)
    light = mat("Feux", (1, 1, 1), rough=0.05, emit=(1.0, 0.98, 0.95), emit_strength=8)
    red = mat("Feux AR", (0.5, 0.02, 0.02), rough=0.1, emit=(1, 0.04, 0.03), emit_strength=3)
    W = 1.86
    lower = extrude_profile("Carrosserie", [(2.72, 0.42), (2.78, 0.7), (2.74, 0.98), (2.45, 1.08), (1.32, 1.16),
                                           (-0.95, 1.16), (-0.95, 1.13), (-2.70, 1.13), (-2.74, 0.95), (-2.70, 0.42)],
                            W, paint, bevel=0.07, segs=5)
    # benne creuse
    bpy.ops.mesh.primitive_cube_add(size=1, location=(-1.86, 0, 1.18))
    bed = bpy.context.active_object
    bed.scale = (1.6, W - 0.16, 0.5)
    cut(lower, bed)
    # passages de roue
    for x in (1.72, -1.78):
        bpy.ops.mesh.primitive_cylinder_add(vertices=64, radius=0.5, depth=W + 0.4, location=(x, 0, 0.42), rotation=(math.pi / 2, 0, 0))
        cut(lower, bpy.context.active_object)
    # vitrage continu (pare-brise, vitres latérales, lunette arrière)
    green = extrude_profile("Vitrage", [(1.36, 1.15), (0.66, 1.74), (-0.82, 1.76), (-0.92, 1.15)], W - 0.08, glass, bevel=0.06, segs=4)
    # pavillon et montants peints
    roof = extrude_profile("Pavillon", [(0.70, 1.72), (0.62, 1.80), (-0.84, 1.82), (-0.86, 1.74)], W - 0.06, paint, bevel=0.04, segs=4)
    parts = [lower, green, roof]
    for side in (1, -1):
        ya = side * (W / 2 - 0.035)
        for x0, z0, x1, z1 in ((1.36, 1.16, 0.66, 1.75), (0.05, 1.16, 0.0, 1.78), (-0.9, 1.16, -0.86, 1.76)):
            bpy.ops.mesh.primitive_cube_add(size=1, location=((x0 + x1) / 2, ya, (z0 + z1) / 2))
            p = bpy.context.active_object
            L = math.hypot(x1 - x0, z1 - z0)
            p.scale = (0.07, 0.02, L)
            p.rotation_euler = (0, math.atan2(x1 - x0, z1 - z0) * -1 + 0, 0)
            p.rotation_euler = (0, -math.atan2(z1 - z0, x1 - x0) + math.pi / 2, 0)
            p.data.materials.append(paint if x0 > 1 or x0 < -0.5 else trim)
            parts.append(p)
        parts.append(rounded_box("Liseré", (5.0, 0.012, 0.045), 0.01, 2, stripe, (-0.02, side * (W / 2 + 0.003), 0.92)))
        parts.append(rounded_box("Bas de caisse", (2.2, 0.06, 0.1), 0.03, 3, trim, (0.0, side * (W / 2 + 0.01), 0.46)))
        parts.append(rounded_box("Rétroviseur", (0.1, 0.22, 0.15), 0.05, 5, trim, (1.2, side * (W / 2 + 0.11), 1.28)))
        parts.append(rounded_box("Phare", (0.08, 0.36, 0.11), 0.04, 5, light, (2.72, side * 0.62, 0.96)))
        parts.append(rounded_box("Feu arrière", (0.05, 0.13, 0.34), 0.03, 4, red, (-2.73, side * 0.8, 0.92)))
        parts.append(rounded_box("Poignée", (0.18, 0.02, 0.035), 0.012, 3, trim, (0.55, side * (W / 2 + 0.004), 1.06)))
        parts.append(rounded_box("Poignée AR", (0.18, 0.02, 0.035), 0.012, 3, trim, (-0.45, side * (W / 2 + 0.004), 1.06)))
        parts.append(rounded_box("Élargisseur AV", (1.1, 0.05, 0.08), 0.03, 3, trim, (1.72, side * (W / 2 + 0.012), 0.92)))
        parts.append(rounded_box("Élargisseur AR", (1.1, 0.05, 0.08), 0.03, 3, trim, (-1.78, side * (W / 2 + 0.012), 0.92)))
        for x in (1.72, -1.78):
            parts.append(wheel(x, side * (W / 2 - 0.12)))
    parts.append(rounded_box("Calandre", (0.05, 1.1, 0.24), 0.03, 4, trim, (2.765, 0, 0.84)))
    for k in range(4):
        parts.append(rounded_box("Barre", (0.02, 1.0, 0.02), 0.008, 2, chrome, (2.79, 0, 0.76 + k * 0.055)))
    parts.append(rounded_box("Pare-chocs AV", (0.2, W * 0.98, 0.2), 0.07, 6, trim, (2.76, 0, 0.5)))
    parts.append(rounded_box("Pare-chocs AR", (0.18, W * 0.98, 0.16), 0.05, 6, chrome, (-2.74, 0, 0.5)))
    parts.append(rounded_box("Antenne", (0.012, 0.012, 0.5), 0.005, 2, trim, (0.4, 0.75, 2.05)))
    root = bpy.data.objects.new("Pick-up", None)
    bpy.context.collection.objects.link(root)
    for o in bpy.context.scene.objects:
        if o.type == "MESH" and o.parent is None and not o.name.startswith(("Plane", "Studio")) and o.data.materials \
                and o.data.materials[0].name != "Studio":
            o.parent = root
    root.location = location
    root.rotation_euler = (0, 0, rot_z)
    return root


# ---------------------------------------------------------------- scènes

def scene_laptop():
    reset()
    world((0.94, 0.95, 0.97), 0.35)
    studio()
    laptop(SHOTS[0], (0, 0.1, 0), math.radians(-12))
    lights_studio()
    camera((3.0, -6.1, 2.55), (0.05, 0.4, 0.82), lens=56, dof=7.0, fstop=5.6)


def scene_phone():
    reset()
    world((0.94, 0.95, 0.97), 0.35)
    studio()
    phone(SHOTS[0], (0, 0, 0.8), (math.radians(84), 0, math.radians(-14)))
    if len(SHOTS) > 1:
        phone(SHOTS[1], (1.05, 0.55, 0.8), (math.radians(84), 0, math.radians(-24)), 0.98)
    lights_studio(700, 220, 600)
    camera((1.1, -4.8, 1.3), (0.45, 0.2, 0.86), lens=62, dof=4.9, fstop=4)


def scene_duo():
    reset()
    world((0.94, 0.95, 0.97), 0.35)
    studio()
    laptop(SHOTS[0], (-0.55, 0.25, 0), math.radians(-8))
    # téléphone posé debout contre un petit support invisible, devant à droite
    phone(SHOTS[1], (1.95, -0.65, 0.79), (math.radians(80), 0, math.radians(-26)), 1.0)
    lights_studio()
    camera((2.9, -6.6, 2.4), (0.45, 0.2, 0.9), lens=56, dof=7.0, fstop=6.3)


def scene_truck():
    reset()
    world((0.05, 0.08, 0.13), 0.6)
    # sol sombre et légèrement réfléchissant (asphalte de studio), fond qui remonte loin derrière le véhicule
    floor = studio((0.11, 0.13, 0.17), size=120)
    floor.data.materials[0].node_tree.nodes["Principled BSDF"].inputs["Roughness"].default_value = 0.35
    truck((0, 0, 0), math.radians(32))
    area("Bandeau haut", (0, 0, 7.5), (0, 0, 0), 9.0, 1600, size_y=2.4)
    area("Clé", (-6, -5, 3.5), (0, 0, 1), 4.0, 1300, color=(1, 0.97, 0.92))
    area("Lueur CAMTEL", (5.5, 3.5, 1.6), (0, 0, 0.9), 3.0, 900, color=srgb(CAMTEL_CYAN))
    area("Contre-jour", (-1, 7, 3), (0, 0, 1), 6.0, 900, color=(0.8, 0.9, 1.0))
    camera((8.6, -6.4, 1.75), (0.0, 0.2, 0.95), lens=55, dof=10.6, fstop=8)


def scene_cover():
    """Couverture (format A4 portrait) : studio encre, appareils en bas à droite, grand vide en haut pour le titre,
    contre-jour cyan CAMTEL qui découpe les silhouettes."""
    reset()
    world((0.02, 0.035, 0.06), 0.5)
    floor = studio((0.035, 0.05, 0.08), size=80)
    floor.data.materials[0].node_tree.nodes["Principled BSDF"].inputs["Roughness"].default_value = 0.28
    laptop(SHOTS[0], (0.35, 0.55, 0), math.radians(-24))
    phone(SHOTS[1], (2.05, -0.55, 0.79), (math.radians(80), 0, math.radians(-30)), 1.0)
    area("Clé", (-3.5, -3.2, 3.6), (0.5, 0.2, 0.6), 2.6, 420, color=(1.0, 0.97, 0.93))
    area("Contre-jour cyan", (1.5, 4.5, 2.2), (0.8, 0.2, 0.7), 3.5, 1300, color=srgb(CAMTEL_CYAN))
    area("Rasant bleu", (6, -1, 0.8), (0.8, 0, 0.6), 2.0, 500, color=srgb(CAMTEL_BLUE))
    area("Douche", (0.8, 0.3, 6.5), (0.8, 0.3, 0), 3.0, 260)
    camera((2.2, -7.2, 3.3), (0.95, 0.2, 1.75), lens=50, dof=7.5, fstop=4.5)


def scene_band(top=True):
    """En-tête / pied de page : vue rasante sur une tranche d'aluminium anodisé (encre pour l'en-tête, argent pour le
    pied), usinée d'une gorge où court un filet de lumière cyan CAMTEL. Le texte de la page se pose dessus."""
    reset()
    world((0.01, 0.02, 0.04) if top else (0.90, 0.92, 0.95), 0.2 if top else 0.5)
    body = mat("Anodisé", (0.035, 0.07, 0.13) if top else (0.86, 0.88, 0.91), rough=0.34, metal=1.0, aniso=0.9)
    edge = mat("Chanfrein", (0.75, 0.78, 0.82), rough=0.18, metal=1.0, aniso=0.6)
    glow = mat("Filet", CAMTEL_CYAN, rough=0.2, emit=CAMTEL_CYAN, emit_strength=14 if top else 7)
    # profilé : face plane + chanfrein poli le long du bord bas + gorge lumineuse juste au-dessus
    face = rounded_box("Face", (40.0, 2.0, 0.2), 0.0, 1, body, (0, 0, 0))
    bpy.ops.mesh.primitive_cube_add(size=1, location=(0, -1.02, -0.03))
    ch = bpy.context.active_object
    ch.scale = (40.0, 0.08, 0.14)
    ch.rotation_euler = (math.radians(-35), 0, 0)
    ch.data.materials.append(edge)
    groove = rounded_box("Gorge", (40.0, 0.035, 0.02), 0.008, 2, glow, (0, -0.82 if top else 0.5, 0.105))
    area("Bandeau", (0, 0.5, 4.0), (0, 0, 0), 40.0, 900 if top else 1300, size_y=1.6)
    area("Rasant", (-14, -2.5, 0.8), (0, -0.5, 0), 3.0, 1400, color=(0.85, 0.93, 1.0))
    area("Contre", (14, 2.5, 0.8), (0, 0.5, 0), 3.0, 700, color=(0.9, 0.96, 1.0))
    # caméra orthogonale légèrement inclinée : le brossé capte la lumière en reflets étirés
    bpy.ops.object.camera_add(location=(0, -0.45 if top else 0.45, 6), rotation=(math.radians(4 if top else -4), 0, 0))
    c = bpy.context.active_object
    c.data.type = "ORTHO"
    c.data.ortho_scale = 22.0
    bpy.context.scene.camera = c


if SCENE == "laptop":
    scene_laptop()
elif SCENE == "phone":
    scene_phone()
elif SCENE == "duo":
    scene_duo()
elif SCENE == "cover":
    scene_cover()
elif SCENE == "truck":
    scene_truck()
elif SCENE == "header":
    scene_band(True)
elif SCENE == "footer":
    scene_band(False)

bpy.context.scene.render.filepath = OUT
bpy.ops.render.render(write_still=True)
print("RENDU", SCENE, OUT)
