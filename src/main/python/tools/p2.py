import io, os
base = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer"
files = [r"src\main\python\locate_1.conf", r"src\main\python\locate_2.conf",
         r"src\main\resources\levels\level_1.conf", r"src\main\resources\levels\level_2.conf"]
for f in files:
    p = os.path.join(base, f)
    s = io.open(p, encoding="utf-8", newline="").read()
    if "lamp_radius" in s:
        print("already", f); continue
    eol = "\r\n" if "\r\n" in s else "\n"
    old = "jump_gravity=14"
    i = s.find(old)
    assert i >= 0, f
    j = s.find(eol, i)
    add = eol + "lamp_radius=4.5" + eol + "lamp_intensity=3.2"
    s = s[:j] + add + s[j:]
    io.open(p, "w", encoding="utf-8", newline="").write(s)
    print("patched", f)
