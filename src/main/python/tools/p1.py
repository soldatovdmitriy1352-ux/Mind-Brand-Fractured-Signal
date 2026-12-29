import io
for p in [r"src\main\python\locate_1.conf", r"src\main\resources\levels\level_1.conf"]:
    s = io.open(p, encoding="utf-8", newline="").read()
    if "locker_radius" in s:
        print("already", p); continue
    eol = "\r\n" if "\r\n" in s else "\n"
    old = "exit_radius=1.2"
    i = s.find(old)
    assert i >= 0, p
    j = s.find(eol, i)
    add = eol + "locker_radius=1.6" + eol + "jump_vel=4.2" + eol + "jump_gravity=14"
    s = s[:j] + add + s[j:]
    io.open(p, "w", encoding="utf-8", newline="").write(s)
    print("patched", p, "eol=", repr(eol))
