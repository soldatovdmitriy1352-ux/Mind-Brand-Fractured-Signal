import wave, math, os
src = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer\.agenthere\attachments\3cd67846\man-screaming-screaming-man.wav"
outdir = r"C:\Users\alena\AppData\Local\Temp\mb_sounds"
w = wave.open(src); sr = w.getframerate(); ch = w.getnchannels(); n = w.getnframes()
raw = w.readframes(n); w.close()
# моно
mono = []
for i in range(0, len(raw), 2 * ch):
    s = 0
    for c in range(ch):
        s += int.from_bytes(raw[i + 2 * c:i + 2 * c + 2], "little", signed=True)
    mono.append(s // ch)
# границы звука
first = next(i for i, v in enumerate(mono) if abs(v) > 400)
last = next(i for i in range(len(mono) - 1, -1, -1) if abs(mono[i]) > 400)
a = max(0, first - int(sr * 0.03)); b = min(len(mono), last + int(sr * 0.25))
tr = mono[a:b]
# нормировка
m = max(abs(v) for v in tr)
tr = [v / m * 0.95 for v in tr]
# фейды
fi = int(sr * 0.015); fo = int(sr * 0.12)
for i in range(fi): tr[i] *= i / fi
for i in range(fo): tr[-1 - i] *= i / fo
def save(name, arr):
    with wave.open(os.path.join(outdir, name), "w") as ww:
        ww.setnchannels(1); ww.setsampwidth(2); ww.setframerate(sr)
        ww.writeframes(b"".join(int(max(-1, min(1, x)) * 32767).to_bytes(2, "little", signed=True) for x in arr))
    print(name, round(len(arr) / sr, 2), "s")
save("caught_scream.wav", tr)
# вариант с низким ударом в начале
nb = int(sr * 1.6)
boom = [0.0] * nb
for i in range(nb):
    t = i / sr
    f = 60 * math.exp(-1.2 * t) + 26
    boom[i] = math.sin(2 * math.pi * f * t) * math.exp(-t * 2.4) * 0.5
N = max(len(tr), nb)
mix = [0.0] * N
for i in range(len(tr)): mix[i] += tr[i]
for i in range(nb): mix[i] += boom[i]
mm = max(abs(v) for v in mix)
mix = [v / mm * 0.95 for v in mix]
save("caught_scream_boom.wav", mix)
