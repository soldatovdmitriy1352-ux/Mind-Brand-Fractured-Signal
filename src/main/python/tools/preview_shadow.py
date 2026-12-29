# -*- coding: utf-8 -*-
"""Превью модели Тени: 2 ракурса (спереди, сбоку) в workbench-рендере с текстурой."""
import bpy, math

GLB = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer\src\main\resources\models\shadow_walk.glb"
OUT = r"C:\Users\alena\AppData\Local\Temp\agenthere\preview_shadow.png"

bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.gltf(filepath=GLB)
scene = bpy.context.scene
scene.frame_set(1)
bpy.context.view_layer.update()

# bbox по world
xs, ys, zs = [], [], []
for o in bpy.data.objects:
    if o.type == "MESH":
        mw = o.matrix_world
        for v in o.data.vertices:
            w = mw @ v.co
            xs.append(w.x); ys.append(w.y); zs.append(w.z)
cx = (min(xs) + max(xs)) / 2
cy = (min(ys) + max(ys)) / 2
h = max(zs) - min(zs)
print("BBOX", round(min(xs), 3), round(max(xs), 3), round(min(ys), 3), round(max(ys), 3), round(min(zs), 3), round(max(zs), 3))

cam_data = bpy.data.cameras.new("cam")
cam_data.lens = 40
cam = bpy.data.objects.new("cam", cam_data)
scene.collection.objects.link(cam)
scene.camera = cam

scene.render.engine = "BLENDER_WORKBENCH"
sh = scene.display.shading
sh.light = "FLAT"
sh.color_type = "TEXTURE"
scene.render.resolution_x = 420
scene.render.resolution_y = 560
scene.render.film_transparent = False
scene.world = bpy.data.worlds.new("w") if scene.world is None else scene.world
scene.world.color = (0.15, 0.15, 0.2)

def shot(name, loc, rot):
    cam.location = loc
    cam.rotation_euler = rot
    scene.render.filepath = OUT.replace(".png", "_" + name + ".png")
    bpy.ops.render.render(write_still=True)

d = h * 1.6
# спереди (камера смотрит вдоль +Y)
shot("front", (cx, cy - d, h * 0.5), (math.radians(90), 0, 0))
# сбоку (камера справа смотрит вдоль -X)
shot("side", (cx + d, cy, h * 0.5), (math.radians(90), 0, math.radians(90)))
print("RENDERED")
