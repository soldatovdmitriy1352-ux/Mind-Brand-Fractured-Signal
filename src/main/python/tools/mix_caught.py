import wave, math, os
d = r"C:\Users\alena\AppData\Local\Temp\mb_sounds"

def read(path):
    w = wave.open(path); n = w.getnframes(); sr = w.getframerate()
    data = w.readframes(n); w.close()
    return [int.from_bytes(data[i:i+2], "little", signed=True) / 32768.0 for i in range(0, len(data), 2)], sr

sc, sr = read(os.path.join(d, "scream_tts.wav"))
m = max(abs(x) for x in sc)
sc = [x / m * 0.9 for x in sc]
# низкий удар
nb = int(sr * 1.8)
boom = [0.0] * nb
for i in range(nb):
    t = i / sr
    f = 60 * math.exp(-1.2 * t) + 26
    boom[i] = math.sin(2 * math.pi * f * t) * math.exp(-t * 2.2)
N = max(len(sc), nb)
out = [0.0] * N
for i in range(len(sc)): out[i] += sc[i]
for i in range(nb): out[i] += 0.55 * boom[i]
mm = max(abs(x) for x in out)
out = [max(-1, min(1, x / mm * 0.92)) for x in out]
# бэкап прежнего caught (без крика)
old = os.path.join(d, "caught.wav")
if os.path.exists(old) and not os.path.exists(os.path.join(d, "caught_boom.wav")):
    os.rename(old, os.path.join(d, "caught_boom.wav"))
with wave.open(os.path.join(d, "caught.wav"), "w") as w:
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(sr)
    w.writeframes(b"".join(int(x * 32767).to_bytes(2, "little", signed=True) for x in out))
print("caught.wav (scream+boom):", round(N / sr, 2), "s")
