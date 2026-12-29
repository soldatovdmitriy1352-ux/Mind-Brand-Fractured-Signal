# -*- coding: utf-8 -*-
import bpy

bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.fbx(filepath=r"C:\Users\alena\Downloads\Drunk Walk.fbx")

for a in bpy.data.actions:
    print("ACTION", a.name)
    try:
        fcs = list(a.fcurves)
        print("  legacy fcurves:", len(fcs))
    except Exception as e:
        print("  no legacy fcurves:", e)
    try:
        layers = list(a.layers)
        print("  layers:", len(layers))
        for l in layers:
            for st in l.strips:
                print("   strip:", st.type_name if hasattr(st, 'type_name') else st.type)
                cbs = list(getattr(st, "channelbags", []))
                print("   channelbags:", len(cbs))
                for cb in cbs:
                    print("    fcurves:", len(cb.fcurves))
                    for fc in cb.fcurves:
                        if "Hips" in fc.data_path and "location" in fc.data_path:
                            r = fc.range()
                            print("     HIPS", fc.data_path, fc.array_index,
                                  "range", round(r[0], 1), round(r[1], 1),
                                  "first", round(fc.evaluate(r[0]), 4), "last", round(fc.evaluate(r[1]), 4))
    except Exception as e:
        print("  layers err:", e)
