# -*- coding: utf-8 -*-
import io, os
base = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer"

def patch(fn, new_panel):
    p = os.path.join(base, fn)
    lines = io.open(p, encoding="utf-8").read().split("\n")
    map_idx = [i for i, l in enumerate(lines) if l.startswith("#")]
    g = [list(lines[i]) for i in map_idx]
    H = len(g); W = max(len(r) for r in g)
    for r in g:
        while len(r) < W: r.append("#")
    old = [(x, y, g[y][x]) for y in range(H) for x in range(W) if g[y][x] in "1234"]
    print(fn, "panels:", old)
    for (x, y, _c) in old: g[y][x] = "."
    nx, ny = new_panel
    assert g[ny][nx] == ".", "target not floor: %r" % (g[ny][nx],)
    g[ny][nx] = "1"
    print("  -> new panel at", new_panel)
    for k, i in enumerate(map_idx):
        lines[i] = "".join(g[k])
    s = "\n".join(lines)
    if "door_radius" not in s:
        s = s.replace("lamp_intensity=3.2", "lamp_intensity=3.2\ndoor_radius=1.8")
    io.open(p, "w", encoding="utf-8", newline="\n").write(s)
    # print final rows near exit and panel
    print("  row %d: %s" % (ny, "".join(g[ny])))

patch(r"src\main\python\locate_2.conf", (72, 7))
patch(r"src\main\python\locate_1.conf", (119, 7))
