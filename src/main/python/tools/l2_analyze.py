#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Анализ карты уровня 2: где шкафы и куда встанет Тень при shadow_spawn=far."""
import sys
from collections import deque

CONF = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer\src\main\python\locate_2.conf"

def load_rows(path):
    rows = []
    for raw in open(path, encoding="utf-8"):
        s = raw.rstrip("\n").rstrip("\r")
        t = s.strip()
        if not t or t.startswith(";") or t.startswith("//"):
            continue
        if "=" in t:
            continue
        if t.startswith("#") or t.startswith("."):
            rows.append(s)
    return rows

def show(rows, title):
    print("=" * 20, title)
    w = max(len(r) for r in rows)
    print("    " + "".join(str(x % 10) for x in range(w)))
    print("    " + "".join(str(x // 10) if x % 10 == 0 else " " for x in range(w)))
    for y, r in enumerate(rows):
        print("%2d  %s" % (y, r))

rows = load_rows(CONF)
show(rows, "level 2 map")

h = len(rows); w = max(len(r) for r in rows)
grid = [list(r.ljust(w, "#")) for r in rows]

BLOCK = set("#thmkrlw")
def passable(x, y):
    return 0 <= x < w and 0 <= y < h and grid[y][x] not in BLOCK

sx = sy = -1
doors = []
for y in range(h):
    for x in range(w):
        if grid[y][x] == "S": sx, sy = x, y
        if grid[y][x] == "D": doors.append((x, y))
print("S =", (sx, sy), "doors:", doors)

def bfs(start):
    dist = [[-1] * w for _ in range(h)]
    dist[start[1]][start[0]] = 0
    q = deque([start])
    while q:
        cx, cy = q.popleft()
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, ny = cx + dx, cy + dy
            if passable(nx, ny) and dist[ny][nx] < 0:
                dist[ny][nx] = dist[cy][cx] + 1
                q.append((nx, ny))
    return dist

base = bfs((sx, sy))
reach = sum(1 for y in range(h) for x in range(w) if base[y][x] >= 0)
print("reachable from S:", reach)

# --- куда встанет X при shadow_spawn=far (клетка '.' не ближе 3 к двери) ---
best = None
for y in range(h):
    for x in range(w):
        if base[y][x] < 0 or grid[y][x] != ".":
            continue
        if any(abs(x - a) + abs(y - b) <= 2 for a, b in doors):
            continue
        if best is None or base[y][x] > best[0]:
            best = (base[y][x], x, y)
mx = max(base[y][x] for y in range(h) for x in range(w))
print("far X candidate:", best, " max dist:", mx)

# топ-10 дальних клеток '.'
cand = sorted(((base[y][x], x, y) for y in range(h) for x in range(w)
               if base[y][x] >= 0 and grid[y][x] == "."), reverse=True)[:14]
print("top cells:", cand)

# --- кандидаты в шкафы: проверяем, что клетка '.', рядом стена, не режет связность ---
def try_cell(x, y):
    if grid[y][x] != ".":
        return "не '.' (%r)" % grid[y][x]
    near_wall = any(0 <= x + dx < w and 0 <= y + dy < h and grid[y + dy][x + dx] == "#"
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
    if not near_wall:
        return "не у стены"
    grid[y][x] = "w"
    d2 = bfs((sx, sy))
    r2 = sum(1 for yy in range(h) for xx in range(w) if d2[yy][xx] >= 0)
    grid[y][x] = "."
    if r2 < reach - 1:
        return "режет путь (reach %d -> %d)" % (reach, r2)
    return "OK"

cands = [(10, 3), (1, 12), (30, 3), (43, 13), (51, 1), (73, 14), (44, 12), (61, 11), (73, 1), (52, 1), (29, 12), (44, 3), (30, 12), (53, 13), (66, 11), (66, 3), (52, 6), (1, 3)]
for c in cands:
    print(c, repr(grid[c[1]][c[0]]), try_cell(*c))

