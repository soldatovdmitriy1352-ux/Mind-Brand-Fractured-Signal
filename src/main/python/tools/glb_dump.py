import json, struct
p = r"src\main\resources\models\level_2.glb"
d = open(p, "rb").read()
clen, ctype = struct.unpack_from("<I4s", d, 12)
g = json.loads(d[20:20+clen])
print("materials:")
for i, m in enumerate(g["materials"]):
    pbr = m.get("pbrMetallicRoughness", {})
    print(" ", i, m.get("name"), "tex" if "baseColorTexture" in pbr else "color", pbr.get("baseColorFactor"), "emiss" if "emissiveFactor" in m else "")
print("images:", [im.get("mimeType") for im in g.get("images", [])])
print("nodes:", [n.get("name") for n in g["nodes"]])
