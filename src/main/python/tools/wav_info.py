import wave, os, glob
d = r"src\main\resources\audio"
for f in sorted(glob.glob(os.path.join(d, "*.wav"))):
    try:
        w = wave.open(f)
        n = w.getnframes(); sr = w.getframerate(); ch = w.getnchannels(); sw = w.getsampwidth()
        print("%-22s %5.2fs  sr=%d ch=%d" % (os.path.basename(f), n / sr, sr, ch))
        w.close()
    except Exception as e:
        print(os.path.basename(f), "ERR", e)
