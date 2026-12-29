# -*- coding: utf-8 -*-
"""Атмосферные звуки Mind Brand: heartbeat (луп), shadow_step (тяжёлый шаг), creak1..3 (скрипы дома)."""
import math, random, wave, os

SR = 44100
OUT = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer\src\main\resources\audio"

def save(name, s, peak=0.85):
    m = max(1e-9, max(abs(x) for x in s))
    k = peak / m
    with wave.open(os.path.join(OUT, name), "w") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes(b"".join(int(max(-1, min(1, x * k)) * 32767).to_bytes(2, "little", signed=True) for x in s))
    print("%-18s %6.2f s" % (name, len(s) / SR))

# ---------- heartbeat: один цикл «тук-тук» (~0.9 с, для повтора в погоне) ----------
def gen_heartbeat():
    n = int(SR * 0.92); s = [0.0] * n
    def beat(t0, f0, amp, dec):
        for i in range(int(t0 * SR), min(n, int((t0 + 0.42) * SR))):
            t = i / SR - t0
            env = min(1.0, t / 0.010) * math.exp(-t * dec)
            s[i] += amp * math.sin(2 * math.pi * (f0 - 22 * t) * t) * env
            s[i] += amp * 0.25 * math.sin(2 * math.pi * (f0 * 2.1) * t) * env * env
    beat(0.015, 62, 1.0, 15)
    beat(0.290, 50, 0.70, 13)
    return s

# ---------- shadow_step: тяжёлый низкий шаг ----------
def gen_step():
    n = int(SR * 0.32); s = [0.0] * n; rng = random.Random(5); lp = 0.0
    for i in range(n):
        t = i / SR
        env = math.exp(-t * 15)
        s[i] += 0.9 * math.sin(2 * math.pi * (46 - 30 * t) * t) * env
        lp += 0.12 * (rng.uniform(-1, 1) - lp)
        s[i] += lp * 0.9 * math.exp(-t * 30)
    return s

# ---------- creak: скрип (резонансная пила с дрожью) ----------
def gen_creak(seed):
    rng = random.Random(seed)
    dur = rng.uniform(0.65, 1.15)
    n = int(SR * dur); s = [0.0] * n
    base = rng.uniform(110, 210)
    ph = 0.0; ph2 = 0.0
    for i in range(n):
        t = i / SR
        k = 1.0 - 0.45 * (t / dur)
        f = base * k * (1.0 + 0.10 * math.sin(2 * math.pi * 5.5 * t + seed))
        ph += 2 * math.pi * max(35.0, f) / SR
        saw = (ph % (2 * math.pi)) / math.pi - 1.0
        # «рваная» амплитуда — скрип идёт рывками
        gate = 0.35 + 0.65 * max(0.0, math.sin(2 * math.pi * (2.2 + 0.7 * seed) * t + 1.3))
        env = (min(1.0, t / 0.05) if t < 0.05 else 1.0) * min(1.0, (dur - t) / 0.18)
        s[i] += saw * gate * env * 0.5
        # высокий скрип-свист
        ph2 += 2 * math.pi * (f * 3.1 + 40 * math.sin(2 * math.pi * 0.8 * t)) / SR
        s[i] += 0.10 * math.sin(ph2) * gate * env
    return s

save("heartbeat.wav", gen_heartbeat())
save("shadow_step.wav", gen_step())
for k in (1, 2, 3):
    save("creak%d.wav" % k, gen_creak(k * 7))
print("DONE ->", OUT)
