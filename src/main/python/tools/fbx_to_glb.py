# -*- coding: utf-8 -*-
import bpy

FBX = r"C:\Users\alena\Downloads\Drunk Walk.fbx"
OUT = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer\src\main\resources\models\shadow_walk.glb"

bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.fbx(filepath=FBX)

for o in bpy.data.objects:
    print("OBJ", o.name, o.type, "dims", tuple(round(x, 3) for x in o.dimensions), "rot", tuple(round(x, 3) for x in o.rotation_euler))

bpy.ops.export_scene.gltf(
    filepath=OUT,
    export_format="GLB",
    export_animations=True,
    export_skins=True,
    export_yup=True,
)
print("EXPORTED:", OUT)
