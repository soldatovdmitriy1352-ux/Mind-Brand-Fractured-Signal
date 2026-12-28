package mindbrand.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.junit.jupiter.api.Assertions.*;

/** ИИ союзников: личные мозги, крики паники, уход в темноту, следование. */
class AIControllerTest {

    private static mindbrand.core.GameCore newCoreWithAI() {
        mindbrand.core.GameCore core = TestKit.newCore(TestKit.a02());
        try {
            mindbrand.core.AIController ai = mindbrand.core.AIController.class.getConstructor(mindbrand.core.GameCore.class).newInstance(core);
            core.ai = ai;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(
                "Не удалось создать AIController(GameCore) или присвоить core.ai. "
                + "Пришли вывод mvn test — подгоню тест под реальную связку.", e);
        }
        return core;
    }

    private void tick(GameCore core, float dt) {
        core.ai.update(dt);
        core.update(dt);
    }

    @Test
    @Timeout(60)
    void panicIsPerAlly_notShared() {
        GameCore core = newCoreWithAI();
        assertTrue(core.allies.size() >= 2, "нужно минимум два союзника");

        core.allies.get(0).pos.set(core.shadow.pos.x + 1.5f, core.shadow.pos.y);
        core.player.pos.set(core.map.width() / 2.0f, core.map.height() / 2.0f);

        boolean firstPanicked = false;
        boolean otherPanicked = false;
        for (int i = 0; i < 100; i++) { // 5 секунд
            tick(core, 0.05f);
            for (int j = 0; j < core.allies.size(); j++) {
                String st = core.allies.get(j).state.toString();
                if ("PANIC".equals(st)) {
                    if (j == 0) firstPanicked = true;
                    else otherPanicked = true;
                }
            }
        }
        assertTrue(firstPanicked, "союзник рядом с Тенью должен запаниковать");
        assertFalse(otherPanicked,
            "дальний союзник не должен паниковать от чужого страха — мозги у каждого свои");
    }

    @Test
    @Timeout(60)
    void panickingAllyCriesPeriodically() {
        GameCore core = newCoreWithAI();
        core.allies.get(0).pos.set(core.shadow.pos.x + 1.5f, core.shadow.pos.y);

        int[] cursor = {0};
        int cries = 0;
        float lastCryAt = -1f;
        float minGap = Float.MAX_VALUE;
        float t = 0;
        while (t < 20f) {
            tick(core, 0.05f);
            for (String ev : TestKit.newEvents(core, cursor)) {
                if ("ally_cry".equals(ev)) {
                    cries++;
                    if (lastCryAt >= 0) minGap = Math.min(minGap, t - lastCryAt);
                    lastCryAt = t;
                }
            }
            t += 0.05f;
        }
        assertTrue(cries >= 2, "за 20 с паникующий союзник кричит минимум дважды: " + cries);
        if (minGap < Float.MAX_VALUE) {
            assertTrue(minGap >= 3.0f, "слишмо частый крик: пауза " + minGap + " с, норма 4-6 с");
            assertTrue(minGap <= 7.5f, "крик не должен пропадать дольше нормы");
        }
    }

    @Test
    @Timeout(90)
    void hiderEventuallyReachesDarkTile() {
        GameCore core = newCoreWithAI();
        core.allies.get(0).pos.set(core.shadow.pos.x + 1.5f, core.shadow.pos.y);
        core.player.pos.set(core.map.width() / 2.0f, core.map.height() / 2.0f);

        boolean hid = false;
        float t = 0;
        while (t < 60f && !hid) {
            tick(core, 0.05f);
            TileMap.Vec2 p = core.allies.get(0).pos;
            if (core.map.isDarkTile(core.map.tileX(p.x), core.map.tileY(p.y))) hid = true;
            t += 0.05f;
        }
        assertTrue(hid, "спрятавшийся союзник должен оказаться в тёмном тайле за 60 с");
    }

    @Test
    @Timeout(60)
    void alliesFollowPlayer() {
        GameCore core = newCoreWithAI();
        float t = 0;
        float maxDist = 0;
        while (t < 10f) {
            tick(core, 0.05f);
            for (var a : core.allies) {
                float d = dist(a.pos, core.player.pos);
                if (d > maxDist) maxDist = d;
            }
            t += 0.05f;
        }
        assertTrue(maxDist < 8.0f, "в FOLLOW союзники не должны отрываться дальше 8 м: " + maxDist);
    }

    private static float dist(TileMap.Vec2 a, TileMap.Vec2 b) {
        float dx = a.x - b.x, dy = a.y - b.y;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }
}
