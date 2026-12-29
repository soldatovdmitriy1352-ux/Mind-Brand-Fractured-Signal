# -*- coding: utf-8 -*-
import bpy

bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.fbx(filepath=r"C:\Users\alena\Downloads\Drunk Walk.fbx")

print("=== OBJECTS ===")
for o in bpy.data.objects:
    print(o.name, "|", o.type, "| dims", tuple(round(x, 3) for x in o.dimensions),
          "| parent:", o.parent.name if o.parent else "-")
print("=== ACTIONS ===")
for a in bpy.data.actions:
    print(a.name, "| frames", tuple(a.frame_range))
sc = bpy.context.scene
print("=== SCENE ===", sc.frame_start, sc.frame_end, "fps", sc.render.fps)
print("=== MESHES ===")
for m in bpy.data.meshes:
    print(m.name, "verts", len(m.vertices), "polys", len(m.polygons), "uv", len(m.uv_layers))
print("=== ARMATURES ===")
for a in bpy.data.armatures:
    print(a.name, "bones", len(a.bones))
