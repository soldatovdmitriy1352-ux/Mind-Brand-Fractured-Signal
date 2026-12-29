# -*- coding: utf-8 -*-
import io
for f in [r"src\main\resources\maps\locate_1_map.txt", r"src\main\resources\maps\locate_2_map.txt"]:
    s = io.open(f, encoding="utf-8").read()
    print(f, "panels:", {c: s.count(c) for c in "1234"}, "doors D:", s.count("D"), "lamps L:", s.count("L"), "lockers w:", s.count("w"), "S:", s.count("S"), "X:", s.count("X"))
