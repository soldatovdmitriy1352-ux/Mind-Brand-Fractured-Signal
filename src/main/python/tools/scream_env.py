import wave, struct, math
p = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer\.agenthere\attachments\3cd67846\man-screaming-screaming-man.wav"
w = wave.open(p)
sr = w.getframerate(); ch = w.getnchannels(); n = w.getnframes()
data = w.readframes(n); w.close()
# моно-амплитуды (пик по каналам)
step = ch * 2
am = []
for i in range(0, len(data), step * 200):   # окно 200 сэмплов (~4.5 мс)
    mx = 0
    for j in range(i, min(i + step * 200, len(data)), step):
        v = int.from_bytes(data[j:j+2], 'little', signed=True)
        if abs(v) > mx: mx = abs(v)
    am.append(mx)
win = len(am) / (sr / 200.0)       # секунд в окне
# RMS по 100 мс
win100 = int(sr * 0.1 * 200 / 200) # hmm
import statistics
nchunks = int(sr * 0.1)
out = []
for k in range(0, n, int(sr*0.25)):
    seg = data[k*step : min(n, k + int(sr*0.25)) * step]
    s = 0; c = 0
    for j in range(0, len(seg), step):
        v = int.from_bytes(seg[j:j+2], 'little', signed=True)
        s += v * v; c += 1
    out.append(int(math.sqrt(s / max(1, c))))
print("sr", sr, "ch", ch, "dur", round(n / sr, 2))
for i, v in enumerate(out):
    print("%4.2fs %6d %s" % (i * 0.25, v, "#" * (v * 60 // 32768)))
