import io
p = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer\src\main\python\locate_1.conf"
lines = open(p, encoding="utf-8").read().split("\n")
for i, ln in enumerate(lines):
    if len(ln) == 122 and "X" in ln:
        print("row", i, "col", ln.index("X"), "len", len(ln))
        print(ln)
