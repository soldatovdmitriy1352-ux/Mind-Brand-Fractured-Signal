package mindbrand.core;

import java.util.ArrayList;
import java.util.List;

/** Состояние игры: игрок, Тень, ресурсы, подбор предметов, события. */
public class GameCore {
    public final TileMap map;
    public final float[] player = new float[2];
    public final float[] shadow = new float[2];

    public float battery = 100f;
    public float stamina = 100f;
    public float sanity = 100f;   // рассудок: тьма и Тень истощают, свет фонаря возвращает
    public boolean flashOn = false;
    public boolean caught = false;
    public boolean win = false;
    public final boolean[] doorsOpen;   // состояние каждой 'D' (открывается кнопкой взаимодействия E)
    public final boolean hasShadow;     // есть ли Тень на уровне (символ X в карте; на 1-м фрагменте — нет)
    public boolean shadowMoving = false;   // Тень шагает в этом кадре (для анимации)
    public float shadowFaceX = 0f, shadowFaceY = 1f;   // куда повёрнута Тень (последнее направление шага)
    public boolean shadowChasing = false;              // Тень гонится за игроком в этом кадре (для света/звука)
    public float shadowRealDist = 999f;                // честная дистанция до Тени (для звука шагов, даже в шкафу)

    // ---- Укрытие (шкафы 'w'): спрятался — Тень не видит и не ловит; прыжок (высота камеры) ----
    public boolean hidden = false;
    public final float[] hideDir = { 0f, 1f };   // куда смотрит игрок из шкафа (горизонтальное направление)
    private float hideBackX, hideBackY;          // куда встать после выхода из шкафа
    public float jumpH = 0f;                     // подъём камеры при прыжке (0 — на полу)
    private float jumpVel = 0f;

    // --- ИИ Тени: блуждание по карте (BFS-путь) + погоня за игроком ---
    private static final int[] DX4 = {1, -1, 0, 0};
    private static final int[] DY4 = {0, 0, 1, -1};
    private java.util.List<int[]> shadowPath = null;
    private int shadowPathIdx = 0;
    private float shadowRepathTimer = 0f;
    private float shadowLookTimer = 0f;    // таймер сглаживания пути (срез углов)
    private float shadowIdleTimer = 1.2f;  // пауза между целями блуждания
    private float whisperTimer = 6f;       // таймер шёпота при низком рассудке
    private int shadowTargetX = -1, shadowTargetY = -1;

    public final List<TileMap.Entity> fragments = new ArrayList<>();
    public final List<TileMap.Entity> batteries = new ArrayList<>();
    public final List<TileMap.Entity> companions = new ArrayList<>();
    public int fragmentsCollected = 0;
    public final int fragmentsTotal;

    public final List<String> events = new ArrayList<>();

    // Все геймплейные параметры читаются из конфига уровня (LevelConfig):
    // walk_speed, run_speed, stamina_*, charge_*, pickup_radius, player_radius,
    // aggro_radius, catch_radius, shadow_speed, shadow_wander, shadow_repath, shadow_idle, wander_min_dist

    public GameCore(TileMap map) {
        this.map = map;
        this.doorsOpen = new boolean[map.doors.size()];
        this.hasShadow = map.hasShadow;
        float[] sp = map.spawnPoint();
        player[0] = sp[0];
        player[1] = sp[1];
        shadow[0] = map.shadowX + 0.5f;
        shadow[1] = map.shadowY + 0.5f;
        for (TileMap.Entity e : map.items) {
            if (e.type == 'f') fragments.add(e);
            else if (e.type == 'b') batteries.add(e);
            else if (e.type == 'C') companions.add(e);
        }
        fragmentsTotal = fragments.size();
    }

    public static float dist(float x1, float y1, float x2, float y2) {
        return (float) Math.hypot(x1 - x2, y1 - y2);
    }

    // ---------- Шкаф-укрытие и прыжок ----------

    /** Индекс шкафа в радиусе r от игрока (-1 — рядом нет). */
    public int nearestLocker(float r) {
        int best = -1;
        float bd = r;
        for (int i = 0; i < map.lockers.size(); i++) {
            TileMap.Entity l = map.lockers.get(i);
            float d = dist(player[0], player[1], l.x + 0.5f, l.y + 0.5f);
            if (d <= bd) { bd = d; best = i; }
        }
        return best;
    }

    /** Индекс ближайшей точки мини-игры 'g' в радиусе r от игрока (-1 — рядом нет). */
    public int nearestGame(float r) {
        int best = -1;
        float bd = r;
        for (int i = 0; i < map.games.size(); i++) {
            TileMap.Entity gg = map.games.get(i);
            float dd = dist(player[0], player[1], gg.x + 0.5f, gg.y + 0.5f);
            if (dd <= bd) { bd = dd; best = i; }
        }
        return best;
    }

    /** Индекс ближайшей ЗАКРЫТОЙ двери в радиусе r от игрока (-1 — рядом нет). */
    public int nearestClosedDoor(float r) {
        int best = -1;
        float bd = r;
        for (int i = 0; i < map.doors.size(); i++) {
            if (i < doorsOpen.length && doorsOpen[i]) continue;
            TileMap.Entity d = map.doors.get(i);
            float dd = dist(player[0], player[1], d.x + 0.5f, d.y + 0.5f);
            if (dd <= bd) { bd = dd; best = i; }
        }
        return best;
    }

    /** Спрятаться в шкафу idx: запомнить точку входа, смотреть из шкафа наружу. */
    public void enterHide(int idx) {
        TileMap.Entity l = map.lockers.get(idx);
        hideBackX = player[0]; hideBackY = player[1];
        float cx = l.x + 0.5f, cy = l.y + 0.5f;
        float dx = hideBackX - cx, dy = hideBackY - cy;
        float len = (float) Math.hypot(dx, dy);
        if (len < 1e-3f) { dx = 0f; dy = 1f; len = 1f; }
        hideDir[0] = dx / len; hideDir[1] = dy / len;
        player[0] = cx; player[1] = cy;
        hidden = true;
        jumpH = 0f; jumpVel = 0f;
    }

    /** Выйти из шкафа — обратно на точку входа. */
    public void leaveHide() {
        if (!hidden) return;
        hidden = false;
        player[0] = hideBackX; player[1] = hideBackY;
    }

    /** Прыжок (только с пола и не из шкафа). */
    public void jump() {
        if (!hidden && jumpH <= 0f && jumpVel == 0f) jumpVel = LevelConfig.f("jump_vel", 4.2f);
    }

    /** Игрок в пятне света потолочной лампы (ближайшая лампа не дальше r). */
    public boolean nearLamp(float r) {
        for (int i = 0; i < map.lamps.size(); i++) {
            TileMap.Entity l = map.lamps.get(i);
            if (dist(player[0], player[1], l.x + 0.5f, l.y + 0.5f) <= r) return true;
        }
        return false;
    }

    public void tick(float dt, float dx, float dy, boolean run, boolean flashToggle) {
        events.clear();
        if (caught || win) return;

        // Свет в игре — только потолочные лампы: фонарика нет (flashOn всегда false)

        // прыжок: вертикальная скорость + гравитация (пол ровный — поднимаем только камеру)
        if (jumpH > 0f || jumpVel > 0f) {
            jumpH += jumpVel * dt;
            jumpVel -= LevelConfig.f("jump_gravity", 14f) * dt;
            if (jumpH <= 0f) { jumpH = 0f; jumpVel = 0f; }
        }

        // в шкафу игрок не ходит и не бежит
        boolean running = !hidden && run && stamina > LevelConfig.f("stamina_min_run", 1f)
                && (Math.abs(dx) + Math.abs(dy)) > 0.05f;
        if (running) stamina = Math.max(0f, stamina - LevelConfig.f("stamina_drain", 22f) * dt);
        else stamina = Math.min(100f, stamina + LevelConfig.f("stamina_regen", 10f) * dt);
        if (!hidden) {
            float speed = running ? LevelConfig.f("run_speed", 5.4f) : LevelConfig.f("walk_speed", 3.2f);
            move(dx * speed * dt, dy * speed * dt);
        }

        // ---- Рассудок (SANITY): под лампой (пятно света) растёт, в темноте падает, рядом с Тенью — быстрее ----
        // В шкафу Тень «не видит» игрока: дистанция до неё для всех правил = бесконечность.
        shadowRealDist = hasShadow ? dist(player[0], player[1], shadow[0], shadow[1]) : 999f;
        float dShadow = (hasShadow && !hidden) ? shadowRealDist : 999f;
        if (nearLamp(LevelConfig.f("lamp_radius", 4.5f)))
            sanity = Math.min(100f, sanity + LevelConfig.f("sanity_light", 2f) * dt);
        else sanity = Math.max(0f, sanity - LevelConfig.f("sanity_dark", 1.5f) * dt);
        if (dShadow < LevelConfig.f("aggro_radius", 9f))
            sanity = Math.max(0f, sanity - LevelConfig.f("sanity_shadow", 4f) * dt);
        whisperTimer -= dt;
        if (sanity < LevelConfig.f("sanity_whisper_min", 40f) && whisperTimer <= 0f) {
            events.add("whisper");    // при низком рассудке — шёпот
            whisperTimer = LevelConfig.f("sanity_whisper_every", 9f);
        }

        if (!hidden) {
            float pickup = LevelConfig.f("pickup_radius", 0.6f);
            for (TileMap.Entity e : new ArrayList<>(fragments)) {
                if (dist(player[0], player[1], e.x + 0.5f, e.y + 0.5f) < pickup) {
                    fragments.remove(e);
                    fragmentsCollected++;
                    sanity = Math.min(100f, sanity + LevelConfig.f("charge_shard", 8f));   // фрагмент возвращает рассудок
                    events.add("fragment");
                }
            }
            for (TileMap.Entity e : new ArrayList<>(batteries)) {
                if (dist(player[0], player[1], e.x + 0.5f, e.y + 0.5f) < pickup) {
                    batteries.remove(e);
                    sanity = Math.min(100f, sanity + LevelConfig.f("charge_pickup", 35f));   // «батарейка» — запас рассудка
                    events.add("battery");
                }
            }
            for (TileMap.Entity e : new ArrayList<>(companions)) {
                if (dist(player[0], player[1], e.x + 0.5f, e.y + 0.5f) < pickup) {
                    companions.remove(e);
                    stamina = 100f;
                    events.add("companion");
                }
            }
        }

        // ---- Тень: ИИ — сама бродит по локациям, гонится, если игрок ближе aggro_radius ----
        // На первом фрагменте Тени нет (в карте нет 'X' → hasShadow=false) — блок пропускается.
        shadowMoving = false;
        shadowChasing = false;
        if (hasShadow) {
            float d = dShadow;
            if (d < LevelConfig.f("aggro_radius", 9f)) {
                shadowChasing = true;
                // погоня: путь до игрока (пересчёт раз в shadow_repath с или при смене его клетки)
                int pcx = (int) Math.floor(player[0]), pcy = (int) Math.floor(player[1]);
                shadowRepathTimer -= dt;
                if (shadowPath == null || shadowRepathTimer <= 0f
                        || pcx != shadowTargetX || pcy != shadowTargetY) {
                    shadowRepathTimer = LevelConfig.f("shadow_repath", 0.4f);
                    shadowTargetX = pcx; shadowTargetY = pcy;
                    shadowPath = findPath((int) Math.floor(shadow[0]), (int) Math.floor(shadow[1]), pcx, pcy);
                    shadowPathIdx = 1;
                }
                float chaseSpeed = LevelConfig.f("shadow_speed", 2.6f);
                if (!followPath(dt, chaseSpeed)) {
                    // пути нет (или уже в клетке игрока) — идти напрямую
                    moveShadowDirect(player[0], player[1], chaseSpeed * dt);
                }
            } else {
                // блуждание: цель — случайная клетка, идём по пути; дошли — пауза, потом новая цель
                shadowRepathTimer = 0f;
                shadowTargetX = -1; shadowTargetY = -1;
                if (shadowPath == null || shadowPathIdx >= shadowPath.size()) {
                    shadowIdleTimer -= dt;
                    if (shadowIdleTimer <= 0f) {
                        pickWanderTarget();
                        if (shadowPath == null) shadowIdleTimer = 0.4f;
                    }
                } else {
                    shadowIdleTimer = LevelConfig.f("shadow_idle", 1.2f);
                    followPath(dt, LevelConfig.f("shadow_wander", 1.4f));
                }
            }
            if (!hidden && dist(player[0], player[1], shadow[0], shadow[1]) < LevelConfig.f("catch_radius", 1.15f)) {
                caught = true;
                events.add("caught");
            }
        }
    }

    // ---------- ИИ Тени: клетки, путь, движение ----------

    private boolean shadowWalkable(int x, int y) {
        char c = map.at(x, y);
        if (c == '#') return false;
        if (c == 'D') {
            int di = doorIndexAt(x, y);
            return di >= 0 && doorsOpen[di];
        }
        return "thmkrlw".indexOf(c) < 0;   // мебель и шкафы непроходимы
    }

    private int doorIndexAt(int cx, int cy) {
        for (int i = 0; i < map.doors.size(); i++) {
            TileMap.Entity d = map.doors.get(i);
            if (d.x == cx && d.y == cy) return i;
        }
        return -1;
    }

    /** BFS-путь по клеткам от (sx,sy) до (tx,ty); null — если пути нет. */
    private java.util.List<int[]> findPath(int sx, int sy, int tx, int ty) {
        if (!shadowWalkable(tx, ty) || !shadowWalkable(sx, sy)) return null;
        int w = map.w, h = map.h;
        int start = sy * w + sx, tgt = ty * w + tx;
        int[] prev = new int[w * h];
        java.util.Arrays.fill(prev, -1);
        java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
        prev[start] = start;
        q.add(start);
        while (!q.isEmpty()) {
            int cur = q.poll();
            if (cur == tgt) break;
            int cx = cur % w, cy = cur / w;
            for (int k = 0; k < 4; k++) {
                int nx = cx + DX4[k], ny = cy + DY4[k];
                if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
                int ni = ny * w + nx;
                if (prev[ni] != -1 || !shadowWalkable(nx, ny)) continue;
                prev[ni] = cur;
                q.add(ni);
            }
        }
        if (prev[tgt] == -1) return null;
        java.util.LinkedList<int[]> path = new java.util.LinkedList<>();
        int cur = tgt;
        while (cur != start) {
            path.addFirst(new int[] {cur % w, cur / w});
            cur = prev[cur];
        }
        path.addFirst(new int[] {sx, sy});
        return path;
    }

    /** Прямая видимость по клеткам (для сглаживания пути). */
    private boolean clearLine(float x0, float y0, float x1, float y1) {
        float dx = x1 - x0, dy = y1 - y0;
        float len = (float) Math.hypot(dx, dy);
        int steps = Math.max(1, (int) (len / 0.15f));
        for (int i = 1; i <= steps; i++) {
            float t = i / (float) steps;
            if (!shadowWalkable((int) Math.floor(x0 + dx * t), (int) Math.floor(y0 + dy * t))) return false;
        }
        return true;
    }

    /** Идти по клеткам пути (плавно, за кадр speed*dt). true — если сдвинулась. */
    private boolean followPath(float dt, float speed) {
        if (shadowPath == null || shadowPathIdx >= shadowPath.size()) return false;
        // сглаживание: если до дальней точки пути есть прямая — срезаем угол
        shadowLookTimer -= dt;
        if (shadowLookTimer <= 0f) {
            shadowLookTimer = 0.12f;
            for (int j = shadowPath.size() - 1; j > shadowPathIdx; j--) {
                int[] c = shadowPath.get(j);
                if (clearLine(shadow[0], shadow[1], c[0] + 0.5f, c[1] + 0.5f)) {
                    shadowPathIdx = j;
                    break;
                }
            }
        }
        float remaining = speed * dt;
        boolean moved = false;
        while (remaining > 1e-5f && shadowPathIdx < shadowPath.size()) {
            int[] wp = shadowPath.get(shadowPathIdx);
            float tx = wp[0] + 0.5f, ty = wp[1] + 0.5f;
            float dx = tx - shadow[0], dy = ty - shadow[1];
            float l = (float) Math.hypot(dx, dy);
            if (l <= remaining) {
                if (l > 1e-4f) {
                    shadow[0] = tx; shadow[1] = ty;
                    shadowFaceX = dx / l; shadowFaceY = dy / l;
                    moved = true;
                }
                remaining -= l;
                shadowPathIdx++;
            } else {
                shadow[0] += dx / l * remaining;
                shadow[1] += dy / l * remaining;
                shadowFaceX = dx / l; shadowFaceY = dy / l;
                moved = true;
                remaining = 0f;
            }
        }
        if (moved) shadowMoving = true;
        return moved;
    }

    private void moveShadowDirect(float tx, float ty, float step) {
        float dx = tx - shadow[0], dy = ty - shadow[1];
        float l = (float) Math.hypot(dx, dy);
        if (l < 1e-4f) return;
        float s = Math.min(step, l);
        float nx = shadow[0] + dx / l * s, ny = shadow[1] + dy / l * s;
        if (!blocked(nx, shadow[1])) { shadow[0] = nx; shadowMoving = true; }
        if (!blocked(shadow[0], ny)) { shadow[1] = ny; shadowMoving = true; }
        shadowFaceX = dx / l; shadowFaceY = dy / l;
    }

    /** Случайная цель блуждания по всей карте + путь до неё. */
    private void pickWanderTarget() {
        int sx = (int) Math.floor(shadow[0]), sy = (int) Math.floor(shadow[1]);
        for (int tries = 0; tries < 40; tries++) {
            int tx = (int) (Math.random() * map.w);
            int ty = (int) (Math.random() * map.h);
            if (!shadowWalkable(tx, ty)) continue;
            if (Math.abs(tx - sx) + Math.abs(ty - sy) < LevelConfig.f("wander_min_dist", 4f)) continue;
            java.util.List<int[]> p = findPath(sx, sy, tx, ty);
            if (p != null && p.size() > 3) {
                shadowPath = p;
                shadowPathIdx = 1;
                return;
            }
        }
        shadowPath = null;
    }

    private void move(float mx, float my) {
        if (Math.abs(mx) < 1e-6f && Math.abs(my) < 1e-6f) return;
        float nx = player[0] + mx;
        if (!blocked(nx, player[1])) player[0] = nx;
        float ny = player[1] + my;
        if (!blocked(player[0], ny)) player[1] = ny;
        player[0] = Math.min(map.w - 0.05f, Math.max(0.05f, player[0]));
        player[1] = Math.min(map.h - 0.05f, Math.max(0.05f, player[1]));
    }

    private boolean blocked(float x, float y) {
        float R = LevelConfig.f("player_radius", 0.35f);
        int x0 = (int) Math.floor(x - R), x1 = (int) Math.floor(x + R);
        int y0 = (int) Math.floor(y - R), y1 = (int) Math.floor(y + R);
        for (int cy = y0; cy <= y1; cy++)
            for (int cx = x0; cx <= x1; cx++) {
                char c = map.at(cx, cy);
                if (c == '#') return true;
                if (c == 'D') {
                    int di = doorIndexAt(cx, cy);
                    if (di < 0 || !doorsOpen[di]) return true;   // дверь закрыта (гейт открывает панель)
                }
                if ("thmkrlw".indexOf(c) >= 0) return true;   // мебель (стол, стул, монитор, кровать, кресло, фонарь) и шкафы
            }
        return false;
    }
}
