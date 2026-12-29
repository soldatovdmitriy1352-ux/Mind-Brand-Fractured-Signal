# -*- coding: utf-8 -*-
"""УРОВЕНЬ 2 (ФРАГМЕНТ 2) — «глубже в подсознание».
Зоны: FRACTURE (A04, раскол: чистая/испорченная половины) -> CHILD'S ROOM (A07) -> CORE HALL (A09).
Гейты 'D': панель i открывает гейт i; после всех (3 панели) — выход (последняя D). Тень (X) — в Детской."""
W, H = 76, 16
g = [['#'] * W for _ in range(H)]

def carve(x0, y0, x1, y1, ch='.'):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            g[y][x] = ch

ZONES = [
    ("Z1", "FRACTURE (A04)",   1,  2, 22, 13, "zw_a04.jpg"),
    ("Z2", "CHILD'S ROOM (A07)", 29, 3, 44, 13, "zw_a07.jpg"),
    ("Z3", "CORE HALL (A09)",  51,  1, 74, 14, "zw_a09.jpg"),
]
for (_, _, x0, y0, x1, y1, _f) in ZONES:
    carve(x0, y0, x1, y1)

# «Раскол»: перегородка x=11, проходы сверху (y=4,5) и снизу (y=10,11)
for y in range(2, 14):
    if y not in (4, 5, 10, 11):
        g[y][11] = '#'

# коридоры 1-клеточные с гейтом в начале
carve(23, 7, 28, 7); g[7][23] = 'D'      # Z1 -> Z2
carve(45, 7, 50, 7); g[7][45] = 'D'      # Z2 -> Z3

# ядро в зале
carve(58, 5, 65, 10, '#')

def put(x, y, ch):
    assert g[y][x] == '.', "(%d,%d)=%r — не пол, %s не поставлен" % (x, y, g[y][x], ch)
    g[y][x] = ch

put(2, 7, 'S')
put(37, 8, 'X')                 # Тень — Детская (уровень 2: она возвращается)

put(18, 7, '1')                 # панель 1 — Раскол (правая, «испорченная» половина)
put(31, 4, '2')                 # панель 2 — Детская
put(54, 2, '3')                 # панель 3 — Зал ядра

for (x, y) in [(4, 4), (42, 4), (72, 12)]:
    put(x, y, 'f')
for (x, y) in [(18, 11), (7, 3), (42, 12), (31, 12), (53, 13), (71, 3)]:
    put(x, y, 'b')
for (x, y) in [(35, 12), (60, 12)]:
    put(x, y, 'C')

# мебель (Детская)
put(33, 10, 'k'); put(33, 11, 'k')
put(40, 10, 'm'); put(40, 11, 'h')
put(38, 9, 't')
# кресла (Зал ядра)
for (x, y) in [(56, 6), (56, 9), (67, 6), (67, 9)]:
    put(x, y, 'r')

assert g[7][75] == '#'
g[7][75] = 'D'                  # выход (последняя D)

# ---- проверки ----
from collections import deque, Counter

PANELS = {(18, 7): 1, (31, 4): 2, (54, 2): 3}
DOORS = [(23, 7), (45, 7), (75, 7)]

def bfs(sx, sy, opened):
    seen = {(sx, sy)}; q = deque([(sx, sy)])
    while q:
        x, y = q.popleft()
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, ny = x + dx, y + dy
            if not (0 <= nx < W and 0 <= ny < H) or (nx, ny) in seen: continue
            ch = g[ny][nx]
            if ch == '#': continue
            if ch == 'D' and (nx, ny) not in opened: continue
            if ch in 'thmkrl': continue
            seen.add((nx, ny)); q.append((nx, ny))
    return seen

opened = set(); nums = set()
for _ in range(10):
    reach = bfs(2, 7, opened); changed = False
    for pos, num in PANELS.items():
        if pos in reach and num not in nums:
            nums.add(num); opened.add(DOORS[num - 1]); changed = True
    if not changed: break
if len(nums) == len(PANELS):
    opened.add(DOORS[-1])          # выход после всех панелей
reach = bfs(2, 7, opened)
bad = [(g[y][x], x, y) for y in range(H) for x in range(W)
       if g[y][x] in 'SX1234fbC' and (x, y) not in reach]
print("панели открыты:", sorted(nums), "| недостижимо:", bad if bad else "нет")
r0 = bfs(2, 7, set())
print("до панели 1 Детская недостижима:", (31, 4) not in r0)
cnt = Counter(ch for row in g for ch in row)
print("подсчёт:", dict(sorted(cnt.items())))
assert all(len(r) == W for r in g)
assert set(cnt) <= set('#.SXD1234fbCthmkrl'), set(cnt)

# ---- запись conf ----
proj = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer"
conf = proj + r"\src\main\python\locate_2.conf"
lines = []
lines.append("; УРОВЕНЬ 2 (ФРАГМЕНТ 2) — ГЛУБЖЕ В ПОДСОЗНАНИЕ: Раскол -> Детская -> Зал ядра")
lines.append("name=2")
lines.append("cell=1.0")
lines.append("wall_h=3.5")
lines.append("textures_dir=" + proj + r"\src\main\resources\assets\textures3d")
lines.append("output=level_2.glb")
lines.append("")
lines.append("; ====== ГЕЙМПЛЕЙ УРОВНЯ (читает игра: LevelConfig) — ГЛУБЖЕ: Тень злее, ресурсов меньше ======")
for kv in ["walk_speed=3.2", "run_speed=5.4", "stamina_drain=22", "stamina_regen=10", "stamina_min_run=1",
           "charge_drain=1.1", "charge_light_mult=2.2", "charge_pickup=30", "charge_shard=6",
           "sanity_light=1.5", "sanity_dark=2", "sanity_shadow=5",
           "sanity_whisper_min=40", "sanity_whisper_every=7",
           "pickup_radius=0.6", "player_radius=0.35",
           "aggro_radius=10", "catch_radius=1.2",
           "shadow_speed=3.0", "shadow_wander=1.6", "shadow_repath=0.35", "shadow_idle=1.0",
           "wander_min_dist=4", "panel_radius=1.6", "exit_radius=1.2",
           "title_time=2.6", "eye_height=1.6", "look_mouse=0.0022", "look_stick=2.6"]:
    lines.append(kv)
lines.append("")
lines.append("; Зоны (текстуры стен) + зона/гейты")
for (tag, name, x0, y0, x1, y1, f) in ZONES:
    lines.append("; %s %s: x %d..%d, y %d..%d" % (tag, name, x0, x1, y0, y1))
    lines.append("zone=%d %d %d %d %s" % (x0, y0, x1, y1, f))
lines.append("")
lines += ["".join(row) for row in g]
with open(conf, "w", encoding="utf-8", newline="\n") as fh:
    fh.write("\n".join(lines) + "\n")
print("conf written:", conf)
for row in g:
    print("".join(row))
