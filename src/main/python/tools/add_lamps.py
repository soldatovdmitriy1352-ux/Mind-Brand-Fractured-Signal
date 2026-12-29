# -*- coding: utf-8 -*-
"""Добавляет потолочные лампы 'L' в карты locate_1.conf и locate_2.conf (клетки '.')."""
import io

BASE = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer\src\main\python"

def patch(fname, cells):
    p = BASE + "\\" + fname
    lines = io.open(p, encoding="utf-8").read().split("\n")
    map_idx = [i for i, l in enumerate(lines) if l.startswith("#")]
    grid = [list(lines[i]) for i in map_idx]
    W = max(len(r) for r in grid)
    for r in grid:
        while len(r) < W:
            r.append("#")
    ok = []
    for (x, y) in cells:
        if grid[y][x] == ".":
            grid[y][x] = "L"
            ok.append((x, y))
        else:
            print("  skip", fname, (x, y), "->", repr(grid[y][x]))
    for k, i in enumerate(map_idx):
        lines[i] = "".join(grid[k])
    io.open(p, "w", encoding="utf-8", newline="\n").write("\n".join(lines))
    print("patched", fname, "lamps:", ok)

patch("locate_2.conf", [(5, 7), (16, 5), (36, 4), (36, 11), (53, 7), (70, 3), (58, 13)])

# --- уровень 1: сначала посмотрим карту и подберём клетки ---
p1 = BASE + r"\locate_1.conf"
rows = [l for l in io.open(p1, encoding="utf-8").read().split("\n") if l.startswith("#")]
print("L1 map", len(rows), "x", max(len(r) for r in rows))
for y in range(0, min(16, len(rows))):
    print("%2d %s" % (y, rows[y][:122]))
