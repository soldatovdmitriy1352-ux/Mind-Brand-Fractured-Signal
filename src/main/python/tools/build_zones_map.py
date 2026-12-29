# -*- coding: utf-8 -*-
"""Зоновая карта Mind Brand v3: локация -> КОРИДОР С ГЕЙТОМ -> локация ...
Гейты 'D': панель i открывает гейт i (панели по одной на локацию: 1=Z1..4=Z4), выход — после всех."""
W, H = 122, 16
g = [['#'] * W for _ in range(H)]

def carve(x0, y0, x1, y1, ch='.'):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            g[y][x] = ch

# --- ЗОНЫ ---
ZONES = [
    ("Z1", "Приёмный узел (A02)",  1,  3, 20, 12, None),
    ("Z2", "Офис-призрак (A06)",  27,  2, 44, 13, "zw_a06.jpg"),
    ("Z3", "Детская комната (A07)", 51, 3, 66, 13, "zw_a07.jpg"),
    ("Z4", "Улица-петля (A08)",   73,  1, 92, 14, "zw_a08.jpg"),
    ("Z5", "Зал ядра (A09)",      99,  1, 120, 14, "zw_a09.jpg"),
]
for (_, _, x0, y0, x1, y1, _f) in ZONES:
    carve(x0, y0, x1, y1)

# --- КОРИДОРЫ: 1 клетка высотой (y=7), в начале — дверь-гейт 'D' ---
GATES = [(21, 26), (45, 50), (67, 72), (93, 98)]
for (gx0, gx1) in GATES:
    carve(gx0, 7, gx1, 7)
    g[7][gx0] = 'D'

# --- внутренние блоки-стены ---
carve(79, 5, 86, 10, '#')     # блок «улицы-петли»
carve(106, 5, 113, 10, '#')   # ядро зала

def put(x, y, ch):
    assert g[y][x] == '.', "(%d,%d) = %r — не пол, символ %s не поставлен" % (x, y, g[y][x], ch)
    g[y][x] = ch

# --- СИМВОЛЫ ---
put(2, 7, 'S')                  # спавн — Приёмный узел
put(58, 7, 'X')                 # Тень — Детская комната

# панели: по одной на локацию 1..4 (панель i открывает гейт i)
put(17, 4, '1')                 # Z1 Приёмный узел
put(42, 3, '2')                 # Z2 Офис
put(52, 4, '3')                 # Z3 Детская
put(90, 12, '4')                # Z4 Улица-петля

for (x, y) in [(17, 10), (29, 12), (64, 5), (75, 2), (118, 12)]:
    put(x, y, 'f')

for (x, y) in [(10, 4), (6, 11), (29, 3), (42, 12), (63, 12), (52, 12),
               (75, 13), (91, 2), (101, 13), (117, 3)]:
    put(x, y, 'b')

for (x, y) in [(37, 12), (60, 4), (85, 2), (105, 12)]:
    put(x, y, 'C')

# --- МЕБЕЛЬ ---
for (x, y) in [(30, 4), (32, 4), (34, 4), (39, 9), (41, 9)]:
    put(x, y, 'm')
for (x, y) in [(30, 5), (32, 5), (34, 5), (39, 10), (41, 10)]:
    put(x, y, 'h')
put(36, 8, 't'); put(36, 9, 'h')
put(55, 10, 'k'); put(55, 11, 'k')
put(61, 10, 'm'); put(61, 11, 'h')
put(59, 10, 't')
for (x, y) in [(76, 3), (76, 12), (89, 3), (89, 12)]:
    put(x, y, 'l')
for (x, y) in [(104, 6), (104, 9), (115, 6), (115, 9)]:
    put(x, y, 'r')

assert g[7][121] == '#'
g[7][121] = 'D'                 # выход: восточная стена зала ядра (последняя D)

# --- ПРОВЕРКИ ---
from collections import deque, Counter

BLOCKED = set('#D' + 'thmkrl')
PANELS = {(17, 4): 1, (42, 3): 2, (52, 4): 3, (90, 12): 4}
DOORS = [(21, 7), (45, 7), (67, 7), (93, 7), (121, 7)]   # гейты 1-4 + выход

def bfs(sx, sy, opened):
    seen = {(sx, sy)}
    q = deque([(sx, sy)])
    while q:
        x, y = q.popleft()
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, ny = x + dx, y + dy
            if not (0 <= nx < W and 0 <= ny < H) or (nx, ny) in seen:
                continue
            ch = g[ny][nx]
            if ch == '#':
                continue
            if ch == 'D' and (nx, ny) not in opened:
                continue
            if ch in 'thmkrl':
                continue
            seen.add((nx, ny)); q.append((nx, ny))
    return seen

opened = set(); nums_opened = set()
for _ in range(10):
    reach = bfs(2, 7, opened)
    changed = False
    for pos, num in PANELS.items():
        if pos in reach and num not in nums_opened:
            nums_opened.add(num)
            opened.add(DOORS[num - 1])
            changed = True
    if not changed:
        break
if len(nums_opened) == 4:
    opened.add(DOORS[4])   # выход после всех

reach = bfs(2, 7, opened)
bad = [(g[y][x], x, y) for y in range(H) for x in range(W)
       if g[y][x] in 'SX1234fbC' and (x, y) not in reach]
print("открыто панелей:", sorted(nums_opened), "| недостижимо после всех панелей:", bad if bad else "нет")
print("выход достижим:", (120, 7) in reach, "| клетка выхода (121,7) проходима:", (121, 7) in reach)

# до первой панели Z2 должна быть закрыта: проверим, что при пустом opened офис недостижим
r0 = bfs(2, 7, set())
print("до панели 1 офис недостижим:", (42, 3) not in r0)

cnt = Counter(ch for row in g for ch in row)
print("подсчёт:", dict(sorted(cnt.items())))
print("стен (боксов):", cnt['#'], "| лимит uint16 ~2730")
assert all(len(r) == W for r in g)
assert set(cnt) <= set('#.SXD1234fbCthmkrl'), set(cnt) - set('#.SXD1234fbCthmkrl')

# --- запись conf ---
proj = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer"
conf = proj + r"\src\main\python\locate_all.conf"
lines = []
lines.append("name=all")
lines.append("cell=1.0")
lines.append("wall_h=2.2")
lines.append("textures_dir=" + proj + r"\src\main\resources\assets\textures3d")
lines.append("output=level_all.glb")
lines.append("")
lines.append("; Зоны: прямоугольник локации + БЕСШОВНАЯ ТЕКСТУРА СТЕНЫ")
lines.append("; Гейты 'D' (x=21,45,67,93) открывает панель соответствующей зоны; выход D (121,7) — после всех")
lines.append("; Мебель: t стол, h стул, m стол+монитор, k кровать, r кресло, l фонарь")
for (tag, name, x0, y0, x1, y1, f) in ZONES:
    if f:
        lines.append("; %s %s: x %d..%d, y %d..%d" % (tag, name, x0, x1, y0, y1))
        lines.append("zone=%d %d %d %d %s" % (x0, y0, x1, y1, f))
lines.append("")
lines += ["".join(row) for row in g]
with open(conf, "w", encoding="utf-8", newline="\n") as fh:
    fh.write("\n".join(lines) + "\n")
print("conf written:", conf)
