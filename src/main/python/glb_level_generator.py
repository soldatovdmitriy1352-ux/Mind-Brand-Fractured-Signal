#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Mind Brand: генератор уровней в формате glb (glTF 2.0), чистый Python, без Blender.

Запуск:
    python glb_level_generator.py locate_server.conf
или без аргумента — найдёт первый locate_*.conf рядом.

Выход: level_<имя>.glb (геометрия+текстуры внутри) и locate_<имя>_map.txt
(карта для игровой логики TileMap).
"""

import json
import os
import struct
import sys

FALLBACK_MAP = [
    "################",
    "#S...f......#X.#",
    "#..........#...#",
    "#.###.####..#..#",
    "#.........D...1#",
    "#..2........f..#",
    "####.......#####",
    "#..#...#.....b.#",
    "#..#...#..3....#",
    "#..b...#.....#C#",
    "#.....4........#",
    "#.....#...b..#.#",
    "#####D#########",
    "################",
]

MAP_SYMBOLS = "#.SDX1234fbC"

FALLBACK_COLORS = {
    "wall":    (0.25, 0.24, 0.35),
    "floor":   (0.15, 0.14, 0.20),
    "ceiling": (0.10, 0.10, 0.14),
    "door":    (0.50, 0.45, 0.20),
    "panel1":  (0.20, 0.60, 0.90),
    "panel2":  (0.20, 0.70, 0.90),
    "panel3":  (0.25, 0.75, 0.90),
    "panel4":  (0.30, 0.80, 0.95),
    "frag":    (0.20, 0.80, 1.00),
    "batt":    (0.20, 1.00, 0.40),
    "comp":    (0.70, 0.40, 1.00),
    "spawn":   (0.10, 0.90, 0.20),
    "shadow":  (0.90, 0.10, 0.10),
}

def log(msg):
    print("[MB] " + str(msg))

# ----------------------------- разбор conf -----------------------------

def find_config(argv):
    if len(argv) > 1:
        return argv[1]
    base = os.path.dirname(os.path.abspath(__file__))
    for d in (base, os.getcwd(), os.path.join(base, "maps")):
        if os.path.isdir(d):
            cands = sorted(f for f in os.listdir(d)
                           if f.startswith("locate_") and f.endswith(".conf"))
            if cands:
                return os.path.join(d, cands[0])
    return None

def parse_conf(path):
    opts, rows = {}, []
    with open(path, encoding="utf-8") as f:
        for raw in f:
            s = raw.strip()
            if not s or s.startswith(";") or s.startswith("//"):
                continue
            head = s.split("=", 1)[0]
            if "=" in s and not any(ch in MAP_SYMBOLS for ch in head):
                k, v = s.split("=", 1)
                k = k.strip().lower()
                if k == "zone":
                    opts.setdefault("zone", []).append(v.strip())
                else:
                    opts[k] = v.strip()
            else:
                if any(ch in MAP_SYMBOLS for ch in s):
                    rows.append(s)
    return opts, rows

# ----------------------------- геометрия -----------------------------

def cross3(a, b):
    return (a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0])

def add_quad(mb, p0, p1, p2, p3, n, uv0, uv1, uv2, uv3):
    base = mb[0]
    for p, u in ((p0, uv0), (p1, uv1), (p2, uv2), (p3, uv3)):
        mb[1].extend(p)
        mb[2].extend(n)
        mb[3].extend(u)
    mb[4].extend((base, base + 1, base + 2, base, base + 2, base + 3))
    mb[0] += 4

def add_box(mb, cx, cy, cz, sx, sy, sz, upright=False, uvk=None):
    """Бокс с центром (cx,cy,cz) и габаритами (sx,sy,sz).
    UV = мировые координаты вдоль граней: текстура тайлится 1 раз на метр
    (семплер с wrapS/T = REPEAT).
    upright=True — для референс-картинок: на боковых гранях V = мировая высота,
    U = вдоль стены; uvk=(ku,kv) масштабирует UV под пропорции картинки."""
    hx, hy, hz = sx / 2.0, sy / 2.0, sz / 2.0
    x0, x1 = cx - hx, cx + hx
    y0, y1 = cy - hy, cy + hy
    z0, z1 = cz - hz, cz + hz
    # (t, b, центр грани, полуразмер вдоль t, полуразмер вдоль b); нормаль = t x b
    faces = [
        ((0, 1, 0), (0, 0, 1), (x1, cy, cz), hy, hz),   # +X: u=y, v=z
        ((0, -1, 0), (0, 0, 1), (x0, cy, cz), hy, hz),  # -X: u=y, v=z
        ((0, 0, 1), (1, 0, 0), (cx, y1, cz), hz, hx),   # +Y: u=z, v=x
        ((1, 0, 0), (0, 0, 1), (cx, y0, cz), hx, hz),   # -Y: u=x, v=z
        ((1, 0, 0), (0, 1, 0), (cx, cy, z1), hx, hy),   # +Z: u=x, v=y
        ((0, 1, 0), (1, 0, 0), (cx, cy, z0), hy, hx),   # -Z: u=y, v=x
    ]
    for t, b, f, h1, h2 in faces:
        n = cross3(t, b)
        p = []
        for st, sb in ((-1, -1), (+1, -1), (+1, +1), (-1, +1)):
            p.append((f[0] + st * h1 * t[0] + sb * h2 * b[0],
                      f[1] + st * h1 * t[1] + sb * h2 * b[1],
                      f[2] + st * h1 * t[2] + sb * h2 * b[2]))
        side = upright and abs(n[1]) < 0.5
        if side:
            # боковая грань: картинка «стоит» (V = высота мира, U = вдоль стены)
            uvs = [(q[0] if abs(n[2]) > 0.5 else q[2], q[1]) for q in p]
        else:
            uvs = [(q[0] * t[0] + q[1] * t[1] + q[2] * t[2],
                    q[0] * b[0] + q[1] * b[1] + q[2] * b[2]) for q in p]
        if uvk:
            ku, kv = uvk
            # в glTF V=0 — верх картинки: переворачиваем, чтобы низ картинки был у пола
            uvs = [(u * ku, (1.0 - v * kv) if side else v * kv) for (u, v) in uvs]
        add_quad(mb, p[0], p[1], p[2], p[3], n, uvs[0], uvs[1], uvs[2], uvs[3])


def image_size(data):
    """Размер картинки из байтов PNG/JPEG без внешних библиотек: (ширина, высота)."""
    if data[:8] == b"\x89PNG\r\n\x1a\n":
        return int.from_bytes(data[16:20], "big"), int.from_bytes(data[20:24], "big")
    i, n = 2, len(data)
    while i + 9 < n:
        if data[i] != 0xFF:
            i += 1
            continue
        m = data[i + 1]
        if m in (0xC0, 0xC1, 0xC2, 0xC3, 0xC5, 0xC6, 0xC7, 0xC9, 0xCA, 0xCB, 0xCD, 0xCE, 0xCF):
            return int.from_bytes(data[i + 7:i + 9], "big"), int.from_bytes(data[i + 5:i + 7], "big")
        if m in (0xD8, 0xD9) or 0xD0 <= m <= 0xD7:
            i += 2
            continue
        i += 2 + int.from_bytes(data[i + 2:i + 4], "big")
    return 1, 1

# ----------------------------- сборка сцены -----------------------------

def build(opts, rows):
    cell = float(opts.get("cell", 1.0))
    wall_h = float(opts.get("wall_h", 2.2))
    tdir = opts.get("textures_dir", "")

    def _resolve_textures_dir(raw, conf_path=None):
        candidates = []
        if raw:
            candidates.append(raw)
            # Частый случай: в conf абсолютный путь другой машины/пользователя.
            # Пробуем интерпретировать как путь относительно корня репо/конфига.
            normalized = raw.replace("\\", "/")
            marker = "src/main/resources/assets/textures3d"
            if marker in normalized:
                tail = normalized.split(marker, 1)[1].lstrip("/")
                base = os.getcwd()
                candidates.append(os.path.join(base, marker, tail) if tail else os.path.join(base, marker))
        # Фоллбек: рядом с конфигом и стандартный путь проекта.
        if conf_path:
            cdir = os.path.dirname(os.path.abspath(conf_path))
            candidates.append(os.path.normpath(os.path.join(cdir, "..", "assets", "textures3d")))
        candidates.append(os.path.join(os.getcwd(), "src", "main", "resources", "assets", "textures3d"))
        for c in candidates:
            if c and os.path.isdir(c):
                return c
        return raw

    tdir = _resolve_textures_dir(tdir, opts.get("__conf_path__"))

    def tex(fname):
        if not tdir:
            return None
        p = os.path.join(tdir, fname)
        if os.path.isfile(p):
            with open(p, "rb") as f:
                return f.read()
        return None

    def textured(key, png):
        return {"key": key, "color": FALLBACK_COLORS[key], "png": png, "mime": "image/png", "emissive": False}

    def emissive(key):
        return {"key": key, "color": FALLBACK_COLORS[key], "png": None, "mime": "image/png", "emissive": True}

    mats = {
        "wall":    textured("wall", tex("wall.png")),
        "floor":   textured("floor", tex("floor.png")),
        "ceiling": textured("ceiling", tex("ceiling.png")),
        "door":    textured("door", tex("door.png")),
        "frag":    emissive("frag"),
        "batt":    emissive("batt"),
        "comp":    emissive("comp"),
        "spawn":   emissive("spawn"),
        "shadow":  emissive("shadow"),
    }
    # Мебель — отдельные объекты (символы карты: t h m k r l)
    furn = {
        "furn_table":    ((0.32, 0.22, 0.14), False),
        "furn_chair":    ((0.20, 0.15, 0.11), False),
        "furn_monitor":  ((0.12, 0.45, 0.45), True),
        "furn_bed":      ((0.40, 0.36, 0.44), False),
        "furn_armchair": ((0.24, 0.21, 0.26), False),
        "furn_lamp":     ((0.60, 0.50, 0.30), False),
        "furn_wardrobe": ((0.17, 0.13, 0.10), False),   # шкаф-укрытие (w)
        "furn_door":     ((0.26, 0.20, 0.15), False),   # дверцы/ручки шкафа
        "furn_screen":   ((0.25, 0.55, 0.65), True),    # экран монитора (светится)
        "furn_bedtop":   ((0.46, 0.42, 0.50), False),   # матрас
        "furn_pillow":   ((0.62, 0.58, 0.62), False),   # подушка
        "trim":          ((0.06, 0.055, 0.06), False),  # плинтусы, карнизы
        "lamp_body":     ((0.09, 0.09, 0.10), False),   # корпус потолочной лампы (L)
        "lamp_glow":     ((1.00, 0.86, 0.60), True),    # плафон тёплой лампы (светится)
        "lamp_glow_cold":((0.55, 0.80, 1.00), True),    # плафон холодной лампы (B)
        "cable":         ((0.03, 0.03, 0.04), False),   # свисающие кабели (c)
    }
    for fk, (fcol, fem) in furn.items():
        mats[fk] = {"key": fk, "color": fcol, "png": None, "mime": "image/png", "emissive": fem}
    base_panel = tex("panel.png")
    for i in range(1, 5):
        mats["panel%d" % i] = textured("panel%d" % i, tex("panel%d.png" % i) or base_panel)

    # Зоны: строки конфига «zone=x0 y0 x1 y1 файл» — прямоугольник локации (координаты
    # клеток, включительно) + картинка-референс. Стены внутри прямоугольника (+1 клетка
    # по периметру) получают материал зоны: референс высотой в стену (wall_h), без искажения
    # пропорций, по ширине тайлится (REPEAT).
    zones = []
    for zi, spec in enumerate(opts.get("zone", [])):
        parts = spec.replace(",", " ").split()
        if len(parts) < 4:
            log("zone: плохая строка: " + spec)
            continue
        zx0, zy0, zx1, zy1 = (int(p) for p in parts[:4])
        fname = parts[4] if len(parts) > 4 else ""
        data = tex(fname) if fname else None
        if data is None:
            log("zone: текстура не найдена: %r" % fname)
            continue
        key = "zone%d" % (zi + 1)
        iw, ih = image_size(data)
        aspect = float(iw) / float(ih) if ih else 1.0
        mats[key] = {"key": key, "color": (0.5, 0.5, 0.55), "png": data,
                     "mime": "image/jpeg" if fname.lower().endswith((".jpg", ".jpeg")) else "image/png",
                     "emissive": False}
        zones.append({"key": key, "x0": zx0, "y0": zy0, "x1": zx1, "y1": zy1,
                      "uvk": (1.0 / (wall_h * aspect), 1.0 / wall_h)})
        log("zone %s: %s %dx%d -> стены x %d..%d, y %d..%d, повтор по ширине %.2f м"
            % (key, fname, iw, ih, zx0, zx1, zy0, zy1, wall_h * aspect))

    def zone_at(x, y):
        for z in zones:
            if z["x0"] - 1 <= x <= z["x1"] + 1 and z["y0"] - 1 <= y <= z["y1"] + 1:
                return z
        return None

    groups = {k: [0, [], [], [], []] for k in mats}  # [vcount, pos, nrm, uv, idx]

    h = len(rows)
    w = max(len(r) for r in rows)

    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == " ":
                continue
            px, pz = (x + 0.5) * cell, (y + 0.5) * cell
            if ch == "#":
                z = zone_at(x, y)
                if z is not None:
                    add_box(groups[z["key"]], px, wall_h / 2, pz, cell, wall_h, cell, True, z["uvk"])
                else:
                    add_box(groups["wall"], px, wall_h / 2, pz, cell, wall_h, cell)
            elif ch == "D":
                # Дверное полотно — динамическое и анимированное (Assets3D, текстура door.png).
                # В GLB тут только стена НАД проёмом (высота проёма 2.08 м — как у текстуры двери).
                dh = 2.08
                z = zone_at(x, y)
                if z is not None:
                    add_box(groups[z["key"]], px, (dh + wall_h) / 2, pz, cell, wall_h - dh, cell, True, z["uvk"])
                else:
                    add_box(groups["wall"], px, (dh + wall_h) / 2, pz, cell, wall_h - dh, cell)
            elif ch in "1234":
                pass   # панель-терминал — динамическая модель в Assets3D (панель по референсу panel.jpg)
            elif ch == "f":
                add_box(groups["frag"], px, 0.3, pz, 0.3, 0.3, 0.3)
            elif ch == "b":
                add_box(groups["batt"], px, 0.25, pz, 0.25, 0.25, 0.25)
            elif ch == "C":
                add_box(groups["comp"], px, 0.7, pz, 0.45, 1.4, 0.45)
            elif ch == "S":
                add_box(groups["spawn"], px, 0.02, pz, 0.4, 0.02, 0.4)
            elif ch == "X":
                add_box(groups["shadow"], px, 0.02, pz, 0.4, 0.02, 0.4)
            elif ch == "t":   # стол: столешница + 4 ножки
                add_box(groups["furn_table"], px, 0.72, pz, 0.90, 0.06, 0.60)
                for lx in (-0.39, 0.39):
                    for lz in (-0.24, 0.24):
                        add_box(groups["furn_table"], px + lx, 0.36, pz + lz, 0.06, 0.72, 0.06)
            elif ch == "h":   # стул: сиденье + спинка + 4 ножки
                add_box(groups["furn_chair"], px, 0.45, pz, 0.45, 0.05, 0.45)
                add_box(groups["furn_chair"], px, 0.70, pz + 0.20, 0.45, 0.45, 0.05)
                for lx in (-0.18, 0.18):
                    for lz in (-0.18, 0.18):
                        add_box(groups["furn_chair"], px + lx, 0.225, pz + lz, 0.05, 0.45, 0.05)
            elif ch == "m":   # стол + монитор: подставка, корпус, светящийся экран
                add_box(groups["furn_table"], px, 0.72, pz, 0.90, 0.06, 0.60)
                for lx in (-0.39, 0.39):
                    for lz in (-0.24, 0.24):
                        add_box(groups["furn_table"], px + lx, 0.36, pz + lz, 0.06, 0.72, 0.06)
                add_box(groups["furn_chair"], px, 0.80, pz, 0.10, 0.10, 0.10)
                add_box(groups["furn_monitor"], px, 1.02, pz, 0.50, 0.36, 0.06)
                add_box(groups["furn_screen"], px, 1.02, pz + 0.035, 0.42, 0.28, 0.02)
            elif ch == "k":   # кровать: каркас + матрас + подушка + изголовье
                add_box(groups["furn_bed"], px, 0.15, pz, 0.95, 0.30, 1.00)
                add_box(groups["furn_bedtop"], px, 0.36, pz, 0.85, 0.14, 0.90)
                add_box(groups["furn_pillow"], px, 0.47, pz - 0.28, 0.60, 0.08, 0.25)
                add_box(groups["furn_bed"], px, 0.45, pz - 0.47, 0.95, 0.60, 0.06)
            elif ch == "r":   # кресло: сиденье + спинка + подлокотники
                add_box(groups["furn_armchair"], px, 0.30, pz, 0.80, 0.40, 0.80)
                add_box(groups["furn_armchair"], px, 0.62, pz + 0.33, 0.80, 0.65, 0.14)
                add_box(groups["furn_armchair"], px - 0.33, 0.45, pz, 0.14, 0.30, 0.80)
                add_box(groups["furn_armchair"], px + 0.33, 0.45, pz, 0.14, 0.30, 0.80)
            elif ch == "l":   # фонарь
                add_box(groups["furn_lamp"], px, 1.1, pz, 0.12, 2.2, 0.12)
                add_box(groups["furn_lamp"], px, 2.16, pz, 0.4, 0.1, 0.4)
            elif ch == "L":   # потолочная лампа (тёплая): корпус + светящийся плафон (свет в игре — Assets3D)
                add_box(groups["lamp_body"], px, wall_h - 0.07, pz, 0.72, 0.06, 0.72)
                add_box(groups["lamp_glow"], px, wall_h - 0.14, pz, 0.46, 0.08, 0.46)
            elif ch == "B":   # потолочная лампа (холодная, синеватая — для спальни)
                add_box(groups["lamp_body"], px, wall_h - 0.07, pz, 0.72, 0.06, 0.72)
                add_box(groups["lamp_glow_cold"], px, wall_h - 0.14, pz, 0.46, 0.08, 0.46)
            elif ch == "c":   # свисающие с потолка кабели (декор, клетка проходима)
                add_box(groups["cable"], px - 0.15, wall_h - 0.9, pz - 0.1, 0.05, 1.8, 0.05)
                add_box(groups["cable"], px + 0.10, wall_h - 1.25, pz + 0.05, 0.05, 2.5, 0.05)
                add_box(groups["cable"], px + 0.02, wall_h - 0.7, pz + 0.18, 0.05, 1.4, 0.05)
            elif ch == "w":   # шкаф-укрытие: корпус + дверцы и ручки с двух сторон
                add_box(groups["furn_wardrobe"], px, 1.05, pz, 0.86, 2.10, 0.80)
                add_box(groups["furn_door"], px, 1.05, pz + 0.42, 0.78, 1.98, 0.04)
                add_box(groups["furn_door"], px, 1.05, pz - 0.42, 0.78, 1.98, 0.04)
                add_box(groups["furn_door"], px + 0.22, 1.05, pz + 0.46, 0.05, 0.28, 0.04)
                add_box(groups["furn_door"], px + 0.22, 1.05, pz - 0.46, 0.05, 0.28, 0.04)

    # ---- плинтусы и потолочные карнизы на стыках стен с полом/потолком (детализация) ----
    tr = groups["trim"]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != "#":
                continue
            px, pz = (x + 0.5) * cell, (y + 0.5) * cell
            for dx2, dy2 in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx2, y + dy2
                nb = rows[ny][nx] if 0 <= ny < h and 0 <= nx < len(rows[ny]) else "#"
                if nb == "#":
                    continue
                if dx2 != 0:
                    ex = px + dx2 * (cell / 2.0 + 0.017)
                    add_box(tr, ex, 0.07, pz, 0.034, 0.14, cell)          # плинтус
                    add_box(tr, ex, wall_h - 0.05, pz, 0.05, 0.10, cell)   # карниз
                else:
                    ez = pz + dy2 * (cell / 2.0 + 0.017)
                    add_box(tr, px, 0.07, ez, cell, 0.14, 0.034)
                    add_box(tr, px, wall_h - 0.05, ez, cell, 0.10, 0.05)

    add_box(groups["floor"], w * cell / 2, -0.05, h * cell / 2, w * cell, 0.1, h * cell)
    add_box(groups["ceiling"], w * cell / 2, wall_h + 0.05, h * cell / 2, w * cell, 0.1, h * cell)

    groups = {k: v for k, v in groups.items() if v[0] > 0}
    log("Готово: материалов=%d, вершин=%d, карта=%dx%d" %
        (len(groups), sum(v[0] for v in groups.values()), w, h))
    return groups, mats, w, h

# ----------------------------- запись GLB -----------------------------

def build_glb(groups, mats):
    bin_data = bytearray()
    bufferViews, accessors, meshes, nodes = [], [], [], []
    materials, textures, images = [], [], []

    def add_view(data, target=None):
        off = len(bin_data)
        bin_data.extend(data)
        while len(bin_data) % 4:
            bin_data.append(0)
        vw = {"buffer": 0, "byteOffset": off, "byteLength": len(data)}
        if target:
            vw["target"] = target
        bufferViews.append(vw)
        return len(bufferViews) - 1

    tex_index_cache = {}
    def material_index(m):
        key = m["key"]
        if key not in tex_index_cache:
            ti = None
            if m["png"] is not None:
                vi = add_view(m["png"])
                images.append({"bufferView": vi, "mimeType": m.get("mime", "image/png")})
                textures.append({"sampler": 0, "source": len(images) - 1})
                ti = len(textures) - 1
            mat = {"name": key, "pbrMetallicRoughness": {"metallicFactor": 0.0, "roughnessFactor": 1.0}}
            r, g, b = m["color"]
            if ti is not None:
                mat["pbrMetallicRoughness"]["baseColorTexture"] = {"index": ti}
            else:
                mat["pbrMetallicRoughness"]["baseColorFactor"] = [r, g, b, 1.0]
            if m["emissive"]:
                mat["emissiveFactor"] = [r, g, b]
            tex_index_cache[key] = len(materials)
            materials.append(mat)
        return tex_index_cache[key]

    def pack_f(vals):
        return struct.pack("<%df" % len(vals), *vals)

    for key, (vcount, pos, nrm, uv, idx) in groups.items():
        vi = add_view(pack_f(pos), 34962)
        mn = [min(pos[i::3]) for i in range(3)]
        mx = [max(pos[i::3]) for i in range(3)]
        ai = len(accessors)
        accessors.append({"bufferView": vi, "componentType": 5126, "count": vcount,
                          "type": "VEC3", "min": mn, "max": mx})
        ni = len(accessors)
        accessors.append({"bufferView": add_view(pack_f(nrm), 34962),
                          "componentType": 5126, "count": vcount, "type": "VEC3"})
        ui = len(accessors)
        accessors.append({"bufferView": add_view(pack_f(uv), 34962),
                          "componentType": 5126, "count": vcount, "type": "VEC2"})
        ii = len(accessors)
        accessors.append({"bufferView": add_view(struct.pack("<%dH" % len(idx), *idx), 34963),
                          "componentType": 5123, "count": len(idx), "type": "SCALAR"})
        mi = material_index(mats[key])
        meshes.append({"name": key, "primitives": [{
            "attributes": {"POSITION": ai, "NORMAL": ni, "TEXCOORD_0": ui},
            "indices": ii, "material": mi, "mode": 4}]})
        nodes.append({"mesh": len(meshes) - 1, "name": key})

    gltf = {
        "asset": {"version": "2.0", "generator": "MindBrand level generator"},
        "scene": 0,
        "scenes": [{"name": "level", "nodes": list(range(len(nodes)))}],
        "nodes": nodes,
        "meshes": meshes,
        "materials": materials,
        "samplers": [{"magFilter": 9729, "minFilter": 9729, "wrapS": 10497, "wrapT": 10497}],
        "buffers": [{"byteLength": len(bin_data)}],
        "bufferViews": bufferViews,
        "accessors": accessors,
    }
    if images:
        gltf["images"] = images
        gltf["textures"] = textures
    return gltf, bytes(bin_data)

def write_glb(path, gltf, bin_data):
    j = json.dumps(gltf, separators=(",", ":")).encode("utf-8")
    j += b" " * ((4 - len(j) % 4) % 4)
    b = bin_data + b"\x00" * ((4 - len(bin_data) % 4) % 4)
    total = 12 + 8 + len(j) + 8 + len(b)
    with open(path, "wb") as f:
        f.write(struct.pack("<III", 0x46546C67, 2, total))
        f.write(struct.pack("<I4s", len(j), b"JSON"))
        f.write(j)
        f.write(struct.pack("<I4s", len(b), b"BIN\x00"))
        f.write(b)

# ----------------------------- самопроверка -----------------------------

def validate_glb(path):
    """Перечитывает файл и проверяет структуру по спецификации glTF 2.0."""
    data = open(path, "rb").read()
    magic, ver, total = struct.unpack_from("<III", data, 0)
    assert magic == 0x46546C67, "magic"
    assert ver == 2, "version"
    assert total == len(data), "total length %d != file size %d" % (total, len(data))
    off, json_txt, bin_data = 12, None, None
    while off < total:
        clen, ctype = struct.unpack_from("<I4s", data, off)
        assert off + 8 + clen <= total, "chunk out of range"
        if ctype == b"JSON":
            json_txt = data[off + 8:off + 8 + clen]
        elif ctype == b"BIN\x00":
            bin_data = data[off + 8:off + 8 + clen]
        else:
            raise AssertionError("unknown chunk type: %r" % ctype)
        off += 8 + clen
    assert json_txt is not None, "JSON chunk not found"
    g = json.loads(json_txt)
    assert g["buffers"][0].get("uri") is None, "GLB buffer must not have uri"
    assert g["buffers"][0]["byteLength"] <= len(bin_data), "buffer overflows bin chunk"
    sizes = {5120: 1, 5121: 1, 5122: 2, 5123: 2, 5125: 4, 5126: 4}
    ncomp = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4}
    for vw in g["bufferViews"]:
        assert vw["buffer"] == 0
        assert vw["byteOffset"] % 4 == 0, "bufferView offset not 4-aligned"
        assert vw["byteOffset"] + vw["byteLength"] <= len(bin_data), "bufferView out of bounds"
    for a in g["accessors"]:
        vw = g["bufferViews"][a["bufferView"]]
        csz = sizes[a["componentType"]]
        nbytes = a["count"] * csz * ncomp[a["type"]]
        assert a.get("byteOffset", 0) + nbytes <= vw["byteLength"], "accessor out of view bounds"
        assert a.get("byteOffset", 0) % csz == 0, "accessor alignment"
    for im in g.get("images", []):
        assert "bufferView" in im, "image must be embedded"
    for sc in g["scenes"]:
        for n in sc["nodes"]:
            assert 0 <= n < len(g["nodes"])
    for m in g["meshes"]:
        for pr in m["primitives"]:
            assert 0 <= pr["material"] < len(g["materials"])
            for k, v in pr["attributes"].items():
                assert 0 <= v < len(g["accessors"])
    print("[MB] Валидация glb: OK (чанки, смещения, доступы, материалы, индексы)")

# ----------------------------- спавн Тени -----------------------------

def place_shadow_far(opts, rows):
    """shadow_spawn=far в конфиге: ставит 'X' (Тень) в почти самую дальнюю от S
    достижимую клетку (BFS; двери D считаются проходимыми, мебель — нет).
    Клетки ближе 5 шагов к любой двери не рассматриваются. Старый 'X' убирается."""
    val = str(opts.get("shadow_spawn", "")).strip().lower()
    if val not in ("far", "1", "true", "yes"):
        return rows
    grid = [list(r) for r in rows]
    h = len(grid)
    w = max(len(r) for r in grid) if grid else 0
    for r in grid:
        while len(r) < w:
            r.append("#")
    sx = sy = -1
    doors = []
    for y in range(h):
        for x in range(w):
            c = grid[y][x]
            if c == "S":
                sx, sy = x, y
            elif c == "X":
                grid[y][x] = "."
            elif c == "D":
                doors.append((x, y))
    if sx < 0:
        log("shadow_spawn: в карте нет S — X не перемещён")
        return ["".join(r) for r in grid]
    block = set("#thmkrlw")
    dist = [[-1] * w for _ in range(h)]
    dist[sy][sx] = 0
    q = [(sx, sy)]
    qi = 0
    while qi < len(q):
        cx, cy = q[qi]
        qi += 1
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, ny = cx + dx, cy + dy
            if 0 <= nx < w and 0 <= ny < h and dist[ny][nx] < 0 and grid[ny][nx] not in block:
                dist[ny][nx] = dist[cy][cx] + 1
                q.append((nx, ny))
    best = None
    for y in range(h):
        for x in range(w):
            if dist[y][x] < 0 or grid[y][x] != ".":
                continue
            if any(abs(x - a) + abs(y - b) <= 4 for a, b in doors):   # «почти»: не в дверях и не у выхода
                continue
            if best is None or dist[y][x] > best[0]:
                best = (dist[y][x], x, y)
    if best is None:
        log("shadow_spawn: не нашлось клетки для X")
        return ["".join(r) for r in grid]
    grid[best[2]][best[1]] = "X"
    log("shadow_spawn=far: Тень -> (%d,%d), путь от S = %d клеток" % (best[1], best[2], best[0]))
    return ["".join(r) for r in grid]

# ----------------------------- main -----------------------------

def main():
    conf = find_config(sys.argv)
    if conf and os.path.isfile(conf):
        log("Конфиг: " + conf)
        opts, rows = parse_conf(conf)
        opts["__conf_path__"] = conf
    else:
        log("Конфиг locate_*.conf не найден — беру встроенную карту-пример")
        opts, rows = {}, list(FALLBACK_MAP)
    if not rows:
        log("В конфиге нет строк карты — беру встроенную карту-пример")
        rows = list(FALLBACK_MAP)

    rows = place_shadow_far(opts, rows)

    groups, mats, w, h = build(opts, rows)
    gltf, bin_data = build_glb(groups, mats)

    base = os.path.dirname(os.path.abspath(__file__))
    name = opts.get("name", "level")
    out_glb = opts.get("output") or os.path.join(base, "level_%s.glb" % name)
    if not os.path.isabs(out_glb):
        out_glb = os.path.join(base, out_glb)
    write_glb(out_glb, gltf, bin_data)
    log("Экспорт: " + out_glb)
    validate_glb(out_glb)

    map_path = os.path.join(base, "locate_%s_map.txt" % name)
    with open(map_path, "w", encoding="utf-8") as f:
        f.write("\n".join(rows) + "\n")
    log("Карта для игры: " + map_path)

if __name__ == "__main__":
    main()
    log("Скрипт завершён успешно")
