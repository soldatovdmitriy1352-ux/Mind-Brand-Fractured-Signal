import os, struct
d = r"src\main\resources\assets\textures3d"
def size(p):
    data = open(p, "rb").read()
    if data[:8] == b"\x89PNG\r\n\x1a\n":
        return struct.unpack(">II", data[16:24]) + ("PNG",)
    i = 2
    while i < len(data):
        if data[i] != 0xFF: i += 1; continue
        m = data[i+1]
        if m in (0xC0,0xC1,0xC2,0xC3,0xC5,0xC6,0xC7,0xC9,0xCA,0xCB,0xCD,0xCE,0xCF):
            h, w = struct.unpack(">HH", data[i+5:i+9]); return (w, h, "JPG")
        i += 2 + (int.from_bytes(data[i+2:i+4], "big") if m not in (0xD8,0xD9) and not (0xD0 <= m <= 0xD7) else 0)
    return (None, None, "?")
for f in sorted(os.listdir(d)):
    p = os.path.join(d, f)
    if not os.path.isfile(p): continue
    try: print("%-22s %-18s %8d bytes" % (f, size(p), os.path.getsize(p)))
    except Exception as e: print(f, "ERR", e)
