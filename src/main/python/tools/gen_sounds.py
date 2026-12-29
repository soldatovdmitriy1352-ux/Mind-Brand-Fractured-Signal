# -*- coding: utf-8 -*-
"""Синтез звуков Mind Brand: amb_server + события (без внешних библиотек)."""
import math, random, wave, os

SR = 44100
OUT = r"C:\Users\alena\AppData\Local\Temp\mb_sounds"
os.makedirs(OUT, exist_ok=True)

def save(name, s, peak=0.85):
    m = max(1e-9, max(abs(x) for x in s))
    k = peak / m
    with wave.open(os.path.join(OUT, name), "w") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes(b"".join(int(max(-1, min(1, x * k)) * 32767).to_bytes(2, "little", signed=True) for x in s))
    print("%-18s %6.2f s" % (name, len(s) / SR))

# ---------- amb_server: гул серверной (луп ~24 с) ----------
def gen_amb(dur=24.0):
    n = int(SR * dur)
    rng = random.Random(7)
    s = [0.0] * n
    for f, amp in ((50, 0.16), (100, 0.10), (150, 0.05), (200, 0.03)):
        ph = rng.random() * 6.28
        for i in range(n):
            t = i / SR
            s[i] += amp * math.sin(2 * math.pi * f * t + ph) * (0.75 + 0.25 * math.sin(2 * math.pi * t / 12.0))
    lp = 0.0
    for i in range(n):
        w = rng.uniform(-1, 1)
        lp += 0.07 * (w - lp)
        s[i] += lp * 2.0 * (0.8 + 0.2 * math.sin(2 * math.pi * (i / SR) / 8.0))
    # редкие далёкие цифровые писки
    for _ in range(14):
        t0 = rng.uniform(0.5, dur - 0.6)
        f = rng.choice((720, 880, 1180, 1560))
        for i in range(int(t0 * SR), min(n, int((t0 + 0.12) * SR))):
            t = i / SR - t0
            s[i] += 0.05 * math.sin(2 * math.pi * f * t) * math.exp(-t * 30)
    # бесшовность: последние 0.8 с кроссфейдим в начало
    m = int(0.8 * SR)
    for i in range(m):
        a = i / m
        s[i] = s[i] * a + s[n - m + i] * (1 - a)
    return s[: n - m]

# ---------- flash: щелчок фонаря ----------
def gen_flash():
    n = int(SR * 0.22); s = [0.0] * n; rng = random.Random(1)
    for i in range(n):
        t = i / SR
        if t < 0.012:
            s[i] += rng.uniform(-1, 1) * (1 - t / 0.012) * 0.8
        s[i] += math.sin(2 * math.pi * 2200 * t) * math.exp(-t * 90) * 0.5
        s[i] += math.sin(2 * math.pi * 150 * t) * math.exp(-t * 30) * 0.25
    return s

# ---------- fragment: подбор фрагмента (зловещий звон-аккорд) ----------
def gen_fragment():
    n = int(SR * 0.9); s = [0.0] * n
    for f, a in ((660, 0.35), (990, 0.22), (1320, 0.18), (1760, 0.10)):
        d = f * 1.004
        for i in range(n):
            t = i / SR
            s[i] += a * (math.sin(2 * math.pi * f * t) + 0.5 * math.sin(2 * math.pi * d * t)) * math.exp(-t * 3.2)
    return s

# ---------- battery: подбор батарейки (два восходящих бипа) ----------
def gen_battery():
    n = int(SR * 0.5); s = [0.0] * n
    for f, st in ((520, 0.0), (780, 0.11)):
        for i in range(int(st * SR), min(n, int((st + 0.30) * SR))):
            t = i / SR - st
            e = min(1.0, t / 0.004) * math.exp(-t * 16)
            s[i] += 0.45 * math.sin(2 * math.pi * f * t) * e
    return s

# ---------- companion: подбор компаньона (выдох-вздох) ----------
def gen_companion():
    n = int(SR * 0.8); s = [0.0] * n; rng = random.Random(5); lp = 0.0
    for i in range(n):
        t = i / SR
        w = rng.uniform(-1, 1); lp += 0.25 * (w - lp)
        e = math.sin(math.pi * min(1.0, t / 0.8)) ** 2
        s[i] += lp * e * 0.3
        f = 330 - 150 * t
        s[i] += 0.25 * math.sin(2 * math.pi * f * t) * e
    return s

# ---------- caught: поимка (стинг) ----------
def gen_caught():
    n = int(SR * 1.6); s = [0.0] * n; rng = random.Random(9); lp = 0.0
    for i in range(n):
        t = i / SR
        f = 60 * math.exp(-t * 1.2) + 26
        s[i] += 0.8 * math.sin(2 * math.pi * f * t) * math.exp(-t * 2.2)
        w = rng.uniform(-1, 1); lp += 0.05 * (w - lp)
        s[i] += lp * 2.6 * math.exp(-t * 3.0)
        s[i] += 0.12 * (math.sin(2 * math.pi * 910 * t) + math.sin(2 * math.pi * 933 * t)) * math.exp(-t * 3.5)
    return s

# ---------- battery_dead: батарея села (падающий тон) ----------
def gen_battery_dead():
    n = int(SR * 0.6); s = [0.0] * n; ph = 0.0
    for i in range(n):
        t = i / SR
        f = 900 * math.exp(-t * 3.2) + 90
        ph += 2 * math.pi * f / SR
        s[i] = (0.35 * math.sin(ph) + 0.1 * math.sin(2 * ph)) * math.exp(-t * 2.4)
    return s

# ---------- panel: активация панели (двухтональный бип) ----------
def gen_panel():
    n = int(SR * 0.34); s = [0.0] * n
    for f, st in ((880, 0.0), (1320, 0.10)):
        for i in range(int(st * SR), min(n, int((st + 0.16) * SR))):
            t = i / SR - st
            e = min(1.0, t / 0.003) * math.exp(-t * 24)
            s[i] += 0.4 * math.sin(2 * math.pi * f * t) * e + 0.12 * math.sin(2 * math.pi * 2 * f * t) * e
    return s

# ---------- door_open: дверь (сервопривод + глухой удар) ----------
def gen_door():
    n = int(SR * 1.15); s = [0.0] * n; rng = random.Random(3); ph = 0.0; lp = 0.0
    for i in range(n):
        t = i / SR
        f = 160 * math.exp(-t * 1.1) + 55
        ph += 2 * math.pi * f / SR
        saw = (ph % (2 * math.pi)) / math.pi - 1.0
        lp += 0.10 * (saw - lp)
        e = min(1.0, t / 0.05) * math.exp(-t * 1.6)
        s[i] += lp * 0.5 * e
        s[i] += rng.uniform(-1, 1) * 0.05 * e
    for i in range(int(0.85 * SR), min(n, int(1.05 * SR))):
        t = i / SR - 0.85
        s[i] += 0.6 * math.sin(2 * math.pi * 70 * t) * math.exp(-t * 22)
    return s

save("amb_server.wav", gen_amb())
save("flash.wav", gen_flash())
save("fragment.wav", gen_fragment())
save("battery.wav", gen_battery())
save("companion.wav", gen_companion())
save("caught.wav", gen_caught())
save("battery_dead.wav", gen_battery_dead())
save("panel.wav", gen_panel())
save("door_open.wav", gen_door())
print("DONE ->", OUT)
