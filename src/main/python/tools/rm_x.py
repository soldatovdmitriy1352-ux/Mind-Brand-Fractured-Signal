p = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer\src\main\python\locate_1.conf"
lines = open(p, encoding="utf-8").read().split("\n")
changed = 0
for i, ln in enumerate(lines):
    if len(ln) == 122 and "X" in ln:
        lines[i] = ln.replace("X", ".")
        changed += 1
open(p, "w", encoding="utf-8", newline="\n").write("\n".join(lines))
print("replaced X in rows:", changed)
