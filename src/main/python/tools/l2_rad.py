from collections import deque
CONF = r"C:\Users\alena\OneDrive\Рабочий стол\LibGDX\project\Mind Brand Fractured Signal-Multiplayer\src\main\python\locate_2.conf"
rows=[]
for raw in open(CONF, encoding="utf-8"):
    s=raw.rstrip("\n").rstrip("\r")
    if s.startswith("#"): rows.append(s)
h=len(rows); w=max(len(r) for r in rows)
g=[list(r.ljust(w,"#")) for r in rows]
BLOCK=set("#thmkrlw")
doors=[(x,y) for y in range(h) for x in range(w) if g[y][x]=="D"]
S=[(x,y) for y in range(h) for x in range(w) if g[y][x]=="S"][0]
d=[[-1]*w for _ in range(h)]; d[S[1]][S[0]]=0; q=deque([S])
while q:
    cx,cy=q.popleft()
    for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)):
        nx,ny=cx+dx,cy+dy
        if 0<=nx<w and 0<=ny<h and d[ny][nx]<0 and g[ny][nx] not in BLOCK:
            d[ny][nx]=d[cy][cx]+1; q.append((nx,ny))
for R in (2,3,4,5,6):
    best=None
    for y in range(h):
        for x in range(w):
            if d[y][x]<0 or g[y][x]!=".": continue
            if any(abs(x-a)+abs(y-b)<=R for a,b in doors): continue
            if best is None or d[y][x]>best[0]: best=(d[y][x],x,y)
    print("R=%d ->"%R, best)
