package mindbrand.core;

import java.util.List;

/**
 * Игровые боты для автотестов: ведут игрока как человек — через core.input,
 * ровно по тому же пути, что и клавиатура в MindBrandGame.
 */
final class Bots {

    private Bots() {}

    static void apply(GameCore core, boolean up, boolean down, boolean left, boolean right, boolean run) {
        core.input.up = up;
        core.input.down = down;
        core.input.left = left;
        core.input.right = right;
        core.input.run = run;
    }

    /** Бездумный бегун: жмёт вперёд и бежит, не смотрит по сторонам. */
    static void careless(GameCore core) {
        apply(core, true, false, false, false, true);
    }

    static void idle(GameCore core) {
        apply(core, false, false, false, false, false);
    }

    /**
     * Осторожный бегун: держится вне опасности, а при угрозе убегает
     * в свободный тайл, максимально далёкий от Тени — через поиск пути,
     * поэтому не запирается в углах.
     */
    static void kiter(GameCore core, TileMap map) {
        TileMap.Vec2 p = core.player.pos;
        TileMap.Vec2 s = core.shadow.pos;
        float ddx = p.x - s.x, ddy = p.y - s.y;
        float dist = (float) Math.sqrt(ddx * ddx + ddy * ddy);
        if (dist >= 6.0f) {
            apply(core, false, false, false, false, false); // вне опасности — не шумим
            return;
        }

        int ptX = map.tileX(p.x), ptY = map.tileY(p.y);
        int R = 6;
        int bestX = -1, bestY = -1;
        float bestScore = -Float.MAX_VALUE;
        for (int ty = Math.max(0, ptY - R); ty <= Math.min(map.height() - 1, ptY + R); ty++) {
            for (int tx = Math.max(0, ptX - R); tx <= Math.min(map.width() - 1, ptX + R); tx++) {
                if (!map.isFree(tx, ty)) continue;
                if (tx == ptX && ty == ptY) continue;
                float d = (float) Math.hypot(tx + 0.5f - s.x, ty + 0.5f - s.y);
                if (d > bestScore) {
                    bestScore = d;
                    bestX = tx;
                    bestY = ty;
                }
            }
        }
        if (bestX < 0) {
            // заперт со всех сторон — жмём от Тени напрямик
            apply(core, ddy > 0, ddy < 0, ddx < 0, ddx > 0, true);
            return;
        }
        List<TileMap.Vec2> path = map.findPath(ptX, ptY, bestX, bestY);
        if (path.size() < 2) {
            apply(core, false, false, false, false, false);
            return;
        }
        TileMap.Vec2 step = path.get(1);
        float wx = step.x + 0.5f - p.x;
        float wy = step.y + 0.5f - p.y;
        apply(core, wy > 0.2f, wy < -0.2f, wx < -0.2f, wx > 0.2f, true);
    }
}
