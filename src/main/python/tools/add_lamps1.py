# -*- coding: utf-8 -*-
import io
p = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer\src\main\python\locate_1.conf"
lines = io.open(p, encoding="utf-8").read().split("\n")
map_idx = [i for i, l in enumerate(lines) if l.startswith("#")]
g = [list(lines[i]) for i in map_idx]
H = len(g); W = max(len(r) for r in g)
for r in g:
    while len(r) < W: r.append("#")
# свободные клетки в открытых местах (соседи: сверху/слева/справа свободны)
def free(x, y):
    return 0 <= y < H and 0 <= x < W and g[y][x] == "." and g[y-1][x] != "#" and g[y+1][x] != "#" and g[y][x-1] == "." and g[y][x+1] == "."
zones = [(1, 20), (27, 44), (51, 66), (73, 92), (99, 120)]
targets = []
for (x0, x1) in zones:
    xs = [x0 + (x1 - x0) * k // 3 for k in (1, 2)]
    for xt in xs:
        best = None
        for x in range(x0, x1 + 1):
            for y in range(3, 13):
                if free(x, y):
                    d = abs(x - xt)
                    if best is None or d < best[0]:
                        best = (d, x, y)
        if best: targets.append((best[1], best[2]))
print("lamps L1:", targets)
for (x, y) in targets:
    g[y][x] = "L"
for k, i in enumerate(map_idx):
    lines[i] = "".join(g[k])
io.open(p, "w", encoding="utf-8", newline="\n").write("\n".join(lines))
print("patched locate_1.conf")
