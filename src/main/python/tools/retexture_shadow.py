# -*- coding: utf-8 -*-
"""Натянуть спрайт (кадр из листа чел.jpg -> shadow_tex.png) на модель Тени и экспортировать GLB."""
import bpy

FBX = r"C:\Users\alena\Downloads\Drunk Walk.fbx"
TEX = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer\src\main\resources\models\shadow_tex.png"
OUT = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer\src\main\resources\models\shadow_walk.glb"

bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.fbx(filepath=FBX)
bpy.context.view_layer.update()

# --- убрать root motion: линейный дрейф Hips.location за цикл (иначе на зацикливании отпрыгивает назад) ---
for a in bpy.data.actions:
    for l in a.layers:
        for st in l.strips:
            for cb in st.channelbags:
                for fc in cb.fcurves:
                    if "Hips" in fc.data_path and "location" in fc.data_path:
                        r = fc.range()
                        x0, x1 = r[0], r[1]
                        drift = fc.evaluate(x1) - fc.evaluate(x0)
                        if abs(drift) > 1e-4 and x1 > x0:
                            for kp in fc.keyframe_points:
                                t = (kp.co[0] - x0) / (x1 - x0)
                                kp.co[1] -= drift * t
                                kp.handle_left[1] -= drift * ((kp.handle_left[0] - x0) / (x1 - x0))
                                kp.handle_right[1] -= drift * ((kp.handle_right[0] - x0) / (x1 - x0))
                            fc.update()
                            print("DRIFT removed: idx", fc.array_index, "=", round(drift, 3))
bpy.context.view_layer.update()

meshes = [o for o in bpy.data.objects if o.type == "MESH"]
print("MESHES:", [o.name for o in meshes])

# Поза ходьбы (frame 1): берём координаты ПОСЛЕ арматурной деформации,
# т.к. rest pose — T-поза (руки в стороны) и проекция растянулась бы.
bpy.context.scene.frame_set(1)
dg = bpy.context.evaluated_depsgraph_get()
evco = {}
xs, ys, zs = [], [], []
for o in meshes:
    oe = o.evaluated_get(dg)
    mev = oe.to_mesh()
    mw = oe.matrix_world
    coords = [mw @ v.co for v in mev.vertices]
    oe.to_mesh_clear()
    evco[o.name] = coords
    for w in coords:
        xs.append(w.x); ys.append(w.y); zs.append(w.z)
minx, maxx = min(xs), max(xs)
miny, maxy = min(ys), max(ys)
minz, maxz = min(zs), max(zs)
print("POSED BBOX x", round(minx, 3), round(maxx, 3), "y", round(miny, 3), round(maxy, 3),
      "z", round(minz, 3), round(maxz, 3))

use_z = (maxz - minz) >= (maxy - miny)
h0, h1 = (minz, maxz) if use_z else (miny, maxy)
hs = h1 - h0
print("HEIGHT AXIS:", "Z" if use_z else "Y", "h=", round(hs, 3), "width=", round(maxx - minx, 3))

# центр и полуширина «тела» (выпады рук/ног не должны раздувать bbox)
allc = [c for arr in evco.values() for c in arr]
body = [c for c in allc if h0 + 0.45 * hs <= (c.z if use_z else c.y) <= h0 + 0.80 * hs]
bcx = sum(c.x for c in body) / len(body)
bhw = max(abs(c.x - bcx) for c in body)
print("BODY cx", round(bcx, 3), "halfwidth", round(bhw, 3))

# Кадр: строки 11..154 (тело без нимба), 155 строк всего
ROW_TOP, ROW_BOT, ROWS = 11.0, 154.0, 155.0

# UV: фронтальная проекция на кадр: u центрирован по телу, v — высота тела
for o in meshes:
    me = o.data
    if not me.uv_layers:
        me.uv_layers.new(name="UVMap")
    uv = me.uv_layers.active.data
    coords = evco[o.name]
    for poly in me.polygons:
        for li in poly.loop_indices:
            vi = me.loops[li].vertex_index
            w = coords[vi]
            un = 0.5 + (w.x - bcx) / (bhw * 2.2)
            un = min(1.0, max(0.0, un))
            hv = (w.z if use_z else w.y) - h0
            vn = hv / hs if hs > 0 else 0.0
            row = ROW_BOT - vn * (ROW_BOT - ROW_TOP)
            uv[li].uv = (un, 1.0 - row / ROWS)

img = bpy.data.images.load(TEX)
mat = bpy.data.materials.new("ShadowMat")
mat.use_nodes = True
nt = mat.node_tree
bsdf = next(n for n in nt.nodes if n.type == "BSDF_PRINCIPLED")
tex = nt.nodes.new("ShaderNodeTexImage")
tex.image = img
nt.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
em_in = bsdf.inputs.get("Emission Color") or bsdf.inputs.get("Emission")
if em_in is not None:
    nt.links.new(tex.outputs["Color"], em_in)
es = bsdf.inputs.get("Emission Strength")
if es is not None:
    es.default_value = 0.6
# альфу не подключаем — текстура непрозрачная (фон тёмный, без «дыр»)
bsdf.inputs["Roughness"].default_value = 0.9

for o in meshes:
    o.data.materials.clear()
    o.data.materials.append(mat)

bpy.ops.export_scene.gltf(filepath=OUT, export_format="GLB", export_animations=True,
                          export_skins=True, export_yup=True)
print("EXPORTED", OUT)
