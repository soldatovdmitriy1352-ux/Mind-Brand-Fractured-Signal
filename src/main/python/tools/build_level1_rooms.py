# -*- coding: utf-8 -*-
"""УРОВЕНЬ 1 (СЛУХОВОЙ ОСТРОВ) — 7 КОМНАТ-МИНИ-ИГР ПОДРЯД.
Комната 1 BEDROOM -> OFFICE -> SERVER CORRIDOR -> FALSE CORRIDOR -> LOOP STREET -> RECEPTION NODE -> CORE HALL.
Между комнатами дверь 'D' (открывается E). В каждой комнате точка мини-игры 'g'.
В зале ядра — панель-терминал '1' в конце."""
from collections import deque, Counter

ROOMS = [
    ("BEDROOM",        14, "zw_bedroom.jpg"),
    ("OFFICE",         14, "zw_a06.jpg"),
    ("SERVER CORRIDOR",20, "zw_a09.jpg"),
    ("FALSE CORRIDOR", 14, "zw_a04.jpg"),
    ("LOOP STREET",    18, "zw_a08.jpg"),
    ("RECEPTION NODE", 14, "wall.png"),
    ("CORE HALL",      20, "zw_a09.jpg"),
]

H = 16
# ширины: комнаты + 6 дверей-перегородок + 2 борта
W = 2 + sum(w for _, w, _ in ROOMS) + (len(ROOMS) - 1)
g = [['#'] * W for _ in range(H)]

def carve(x0, y0, x1, y1, ch='.'):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            g[y][x] = ch

rects = []
x = 1
for i, (name, w, tex) in enumerate(ROOMS):
    x0, x1 = x, x + w - 1
    carve(x0, 2, x1, 13)
    rects.append((name, x0, x1, tex))
    x = x1 + 1
    if i < len(ROOMS) - 1:
        g[7][x] = 'D'          # дверь между комнатами
        x += 1
assert x == W - 1, (x, W)

def put(x, y, ch):
    assert g[y][x] == '.', "(%d,%d)=%r - cannot place %r" % (x, y, g[y][x], ch)
    g[y][x] = ch

R = [r[1] for r in rects]   # x0 каждой комнаты

# ---------- комната 1: BEDROOM (спальня) ----------
x0 = R[0]
put(x0 + 1, 7, 'S'); put(x0 + 4, 4, 'g')
put(x0 + 11, 3, 'k'); put(x0 + 11, 4, 'k')
put(x0 + 12, 9, 'm'); put(x0 + 12, 10, 'm'); put(x0 + 11, 9, 'h')
put(x0 + 13, 12, 'w')
put(x0 + 7, 6, 'B')
put(x0 + 6, 11, 'c'); put(x0 + 9, 3, 'c'); put(x0 + 2, 5, 'c')
put(x0 + 2, 11, 'b'); put(x0 + 3, 2, 'f'); put(x0 + 10, 12, 'C')

# ---------- комната 2: OFFICE (кабинет) ----------
x0 = R[1]
put(x0 + 3, 4, 'g')
put(x0 + 3, 9, 'm'); put(x0 + 4, 9, 'h')
put(x0 + 10, 4, 'm'); put(x0 + 9, 4, 'h')
put(x0 + 7, 7, 't')
put(x0 + 13, 3, 'w')
put(x0 + 6, 10, 'L')
put(x0 + 1, 10, 'b'); put(x0 + 11, 12, 'f')

# ---------- комната 3: SERVER CORRIDOR ----------
x0 = R[2]
put(x0 + 2, 7, 'g')
for dx in (5, 9, 13, 17):
    put(x0 + dx, 3, 'm'); put(x0 + dx, 12, 'm')
put(x0 + 6, 6, 'L'); put(x0 + 14, 6, 'L')
put(x0 + 18, 12, 'w')
put(x0 + 3, 12, 'b'); put(x0 + 18, 3, 'f')

# ---------- комната 4: FALSE CORRIDOR ----------
x0 = R[3]
put(x0 + 11, 7, 'g')
put(x0 + 1, 3, 'w')
put(x0 + 6, 5, 'L')
put(x0 + 7, 11, 'r'); put(x0 + 11, 3, 'r')
put(x0 + 2, 12, 'f'); put(x0 + 12, 12, 'b')

# ---------- комната 5: LOOP STREET ----------
x0 = R[4]
put(x0 + 13, 10, 'g')
put(x0 + 4, 4, 'l'); put(x0 + 9, 10, 'l')
put(x0 + 7, 6, 'L')
put(x0 + 15, 4, 'r'); put(x0 + 2, 12, 'r')
put(x0 + 1, 12, 'w')
put(x0 + 6, 3, 'b'); put(x0 + 16, 12, 'f')

# ---------- комната 6: RECEPTION NODE ----------
x0 = R[5]
put(x0 + 3, 5, 'g')
put(x0 + 8, 3, 'm'); put(x0 + 10, 3, 'm')
put(x0 + 9, 4, 't')
put(x0 + 12, 12, 'w')
put(x0 + 6, 8, 'L')
put(x0 + 1, 12, 'b'); put(x0 + 11, 12, 'f')

# ---------- комната 7: CORE HALL ----------
x0 = R[6]
carve(x0 + 8, 5, x0 + 11, 10, '#')      # блок-ядро
put(x0 + 3, 7, 'g')
put(x0 + 16, 7, 'L')                     # лампа над терминалом (чтобы панель была видна)
put(x0 + 17, 7, '1')                     # панель-терминал в конце
put(x0 + 6, 5, 'r'); put(x0 + 6, 9, 'r')
put(x0 + 13, 5, 'r'); put(x0 + 13, 9, 'r')
put(x0 + 4, 3, 'L'); put(x0 + 15, 12, 'L')
put(x0 + 1, 12, 'w')
put(x0 + 2, 3, 'b'); put(x0 + 18, 12, 'f')

# ---------- проверки ----------
from collections import deque

def bfs(sx, sy, doors_open=True):
    seen = {(sx, sy)}; q = deque([(sx, sy)])
    while q:
        cx, cy = q.popleft()
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, ny = cx + dx, cy + dy
            if not (0 <= nx < W and 0 <= ny < H) or (nx, ny) in seen: continue
            ch = g[ny][nx]
            if ch == '#': continue
            if ch == 'D' and not doors_open: continue
            if ch in 'thmkrlw': continue
            seen.add((nx, ny)); q.append((nx, ny))
    return seen

sx, sy = next((x, y) for y in range(H) for x in range(W) if g[y][x] == 'S')
reach = bfs(sx, sy, True)
need = [(x, y) for y in range(H) for x in range(W) if g[y][x] in 'g1fbC']
bad = [(g[y][x], x, y) for (x, y) in need if (x, y) not in reach]
print("недостижимо:", bad if bad else "нет")
cnt = Counter(ch for row in g for ch in row)
print("подсчёт:", dict(sorted(cnt.items())))
assert all(len(r) == W for r in g)
assert set(cnt) <= set('#.SDX1234fbCLlgtwhmkrBc'), set(cnt)
assert not bad

# ---------- запись conf ----------
proj = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer"
conf = proj + r"\src\main\python\locate_1.conf"
lines = []
lines.append("; УРОВЕНЬ 1 (СЛУХОВОЙ ОСТРОВ) - 7 комнат-мини-игр: BEDROOM -> OFFICE -> SERVER -> FALSE -> LOOP -> RECEPTION -> CORE")
lines.append("name=1")
lines.append("cell=1.0")
lines.append("wall_h=3.5")
lines.append("textures_dir=" + proj + r"\src\main\resources\assets\textures3d")
lines.append("output=level_1.glb")
lines.append("")
lines.append("; ====== ГЕЙМПЛЕЙ УРОВНЯ (читает игра: LevelConfig) ======")
for kv in ["walk_speed=3.2", "run_speed=5.4", "stamina_drain=22", "stamina_regen=10", "stamina_min_run=1",
           "charge_drain=0.9", "charge_light_mult=2.2", "charge_pickup=35", "charge_shard=8",
           "sanity_light=2", "sanity_dark=1.5",
           "sanity_whisper_min=40", "sanity_whisper_every=9",
           "pickup_radius=0.6", "player_radius=0.35",
           "aggro_radius=9", "catch_radius=1.15",
           "shadow_speed=2.6", "shadow_wander=1.4", "shadow_repath=0.4", "shadow_idle=1.2",
           "wander_min_dist=4", "panel_radius=1.6", "exit_radius=1.2",
           "title_time=2.6", "eye_height=1.6", "look_mouse=0.0022", "look_stick=2.6",
           "locker_radius=1.6", "jump_vel=4.2", "jump_gravity=14",
           "lamp_radius=4.5", "lamp_intensity=3.2", "door_radius=1.8", "game_radius=1.8"]:
    lines.append(kv)
lines.append("")
lines.append("; Зоны (текстуры стен комнат)")
for (name, x0, x1, tex) in rects:
    lines.append("; %s: x %d..%d, y 2..13" % (name, x0, x1))
    lines.append("zone=%d 2 %d 13 %s" % (x0, x1, tex))
lines.append("")
lines += ["".join(row) for row in g]
with open(conf, "w", encoding="utf-8", newline="\n") as fh:
    fh.write("\n".join(lines) + "\n")
print("conf written:", conf, "W=%d H=%d" % (W, H))
for (name, x0, x1, tex) in rects:
    print("  rect {%d, 2, %d, 13}  %s" % (x0, x1, name))
for row in g:
    print("".join(row))
