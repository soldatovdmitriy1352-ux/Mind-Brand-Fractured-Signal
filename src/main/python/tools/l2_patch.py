#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Правка locate_2.conf: шкафы 'w', убрать X (Тень ставится по shadow_spawn=far), новые параметры."""
import io

CONF = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer\src\main\python\locate_2.conf"

src = io.open(CONF, encoding="utf-8").read()
lines = src.split("\n")

# индексы строк карты (строки, начинающиеся с '#')
map_idx = [i for i, l in enumerate(lines) if l.startswith("#")]
print("map lines:", len(map_idx), "first:", map_idx[0], "last:", map_idx[-1])

grid = [list(lines[i]) for i in map_idx]
H = len(grid)
W = max(len(r) for r in grid)
for r in grid:
    while len(r) < W:
        r.append("#")

# 1) убрать X
found_x = []
for y in range(H):
    for x in range(W):
        if grid[y][x] == "X":
            found_x.append((x, y))
            grid[y][x] = "."
print("removed X:", found_x)

# 2) шкафы
LOCKERS = [(10, 3), (30, 3), (44, 12), (51, 1), (61, 11)]
for (x, y) in LOCKERS:
    assert grid[y][x] == ".", "cell %r not floor: %r" % ((x, y), grid[y][x])
    grid[y][x] = "w"
    print("locker at", (x, y))

for k, i in enumerate(map_idx):
    lines[i] = "".join(grid[k])

# 3) параметры
out = []
for l in lines:
    out.append(l)
    if l.strip() == "shadow_idle=1.0":
        out.append("shadow_spawn=far")
    elif l.strip() == "exit_radius=1.2":
        out.append("locker_radius=1.6")
        out.append("jump_vel=4.2")
        out.append("jump_gravity=14")

io.open(CONF, "w", encoding="utf-8", newline="\n").write("\n".join(out))
print("written", CONF)
