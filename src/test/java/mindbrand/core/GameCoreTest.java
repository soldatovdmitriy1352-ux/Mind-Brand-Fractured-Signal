package mindbrand.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Механики ядра без окна: батарея, батарейки, состояния Тени, мимикрия,
 * крики союзников, выносливость. Каждый тест воспроизводит дизайн-инвариант.
 */
class GameCoreTest {

    @Test
    @Timeout(60)
    void flashlightOffDoesNotDrainBattery() {
        GameCore core = TestKit.newCore(TestKit.a02());
        core.flashOn = false;
        float before = core.battery;
        for (int i = 0; i < 100; i++) core.update(0.1f); // 10 секунд
        assertEquals(before, core.battery, 0.01f, "при выключенном фонаре батарея не тратится");
    }

    @Test
    @Timeout(60)
    void batteryDrainsAbout1_8PerSecondWhenLit() {
        GameCore core = TestKit.newCore(TestKit.a02());
        core.flashOn = true;
        float before = core.battery;
        for (int i = 0; i < 100; i++) core.update(0.1f); // 10 секунд
        float drained = before - core.battery;
        assertEquals(18.0f, drained, 1.2f,
            "расход ~1.8 %/с: за 10 с должно уйти ~18 %, ушло " + drained);
    }

    @Test
    @Timeout(60)
    void batteryDeadTurnsFlashlightOffWithoutNegativeCharge() {
        GameCore core = TestKit.newCore(TestKit.a02());
        core.battery = 1.0f;
        core.flashOn = true;
        boolean turnedOff = false;
        for (int i = 0; i < 60 && !turnedOff; i++) {
            core.update(0.1f);
            if (core.flashOn == false) turnedOff = true;
        }
        assertTrue(turnedOff, "при пустой батарее фонарь должен погаснуть сам");
        assertTrue(core.battery >= -0.001f, "батарея не уходит в минус");
    }

    @Test
    @Timeout(60)
    void pickupAdds35PercentOnce() {
        GameCore core = TestKit.newCore(TestKit.a02());
        assertTrue(core.batteries != null && !core.batteries.isEmpty(),
            "на карте должны быть батарейки");
        TileMap.Vec2 b = core.batteries.get(0);
        core.player.pos.set(b.x, b.y);
        core.battery = 20.0f;
        core.update(0.05f);
        assertEquals(55.0f, core.battery, 0.6f, "подбор даёт +35 %");
        core.update(0.05f);
        assertEquals(55.0f, core.battery, 0.6f, "батарейка не собирается дважды");
    }

    @Test
    @Timeout(60)
    void shadowHuntsWhenVeryClose() {
        GameCore core = TestKit.newCore(TestKit.a02());
        float sx = core.shadow.pos.x, sy = core.shadow.pos.y;
        core.player.pos.set(sx + 1.5f, sy);
        core.update(0.05f);
        assertEquals("HUNTING", TestKit.shadowState(core),
            "ближе 1.8 м Тень обязана перейти в охоту");
    }

    @Test
    @Timeout(90)
    void carelessRunnerDiesWithin60s() {
        GameCore core = TestKit.newCore(TestKit.a02());
        float t = 0;
        while (!core.dead && t < 60f) {
            Bots.careless(core);
            core.update(0.05f);
            t += 0.05f;
        }
        assertTrue(core.dead, "бегущий без оглядки должен быть пойман за 60 с (прошло " + t + " с)");
        assertTrue(t < 45f, "пойман слишком поздно для бездумного бегуна: " + t + " с");
    }

    @Test
    @Timeout(60)
    void flashlightProtectsIdlerWhileBatteryAlive() {
        // стоящий игрок со включённым светом переживает как минимум 54 с
        GameCore core = TestKit.newCore(TestKit.a02());
        core.flashOn = true;
        float t = 0;
        while (t < 54f && !core.dead) {
            Bots.idle(core);
            core.update(0.1f);
            t += 0.1f;
        }
        assertFalse(core.dead, "с живой батареей фонарь должен защищать стоячего игрока");
    }

    @Test
    @Timeout(120)
    void mimicOnlyWhenStalking() {
        GameCore core = TestKit.newCore(TestKit.a02());
        int[] cursor = {0};
        float t = 0;
        boolean mimicSeen = false;
        while (t < 300f) {
            Bots.idle(core);
            core.update(0.1f);
            for (String ev : TestKit.newEvents(core, cursor)) {
                if ("mimic_voice".equals(ev)) {
                    mimicSeen = true;
                    assertEquals("STALKING", TestKit.shadowState(core),
                        "мимикрия издаётся только в STALKING, т=" + t);
                }
            }
            t += 0.1f;
        }
        assertTrue(mimicSeen, "за 300 с мимикрия обязана прозвучать хотя бы раз (интервал 7-18 с)");
    }

    @Test
    @Timeout(60)
    void panicCryEmitsEventAndAttractsShadow() {
        GameCore core = TestKit.newCore(TestKit.a02());
        assertTrue(!core.allies.isEmpty(), "должен быть хотя бы один союзник");

        // игрока — на его спавн, союзника — рядом с Тенью
        TileMap map = core.map;
        int[] spawn = null;
        for (int y = 0; y < map.height() && spawn == null; y++)
            for (int x = 0; x < map.width() && spawn == null; x++)
                if (map.tile(x, y) == 'P') spawn = new int[]{x, y};
        if (spawn != null) core.player.pos.set(spawn[0] + 0.5f, spawn[1] + 0.5f);

        var ally = core.allies.get(0);
        ally.pos.set(core.shadow.pos.x + 2.0f, core.shadow.pos.y + 2.0f);

        int[] cursor = {0};
        float t = 0;
        boolean cryHeard = false;
        float distBefore = dist(core.shadow.pos, ally.pos);
        while (t < 6f && !cryHeard) {
            Bots.idle(core);
            core.update(0.1f);
            for (String ev : TestKit.newEvents(core, cursor)) {
                if ("ally_cry".equals(ev)) cryHeard = true;
            }
            t += 0.1f;
        }
        assertTrue(cryHeard, "союзник в панике рядом с Тенью должен кричать за 6 с");

        float distAfter = dist(core.shadow.pos, ally.pos);
        assertTrue(distAfter < distBefore - 0.3f,
            "после крика Тень должна приблизиться к источнику: было "
            + distBefore + ", стало " + distAfter);
    }

    @Test
    @Timeout(30)
    void staminaDrainsWhileRunningAndRegeneratesWhileIdle() {
        GameCore core = TestKit.newCore(TestKit.a02());
        Bots.careless(core);
        for (int i = 0; i < 100; i++) core.update(0.1f);
        assertTrue(core.player.stamina < 100.0f, "бег должен расходовать выносливость");
        Bots.idle(core);
        float low = core.player.stamina;
        for (int i = 0; i < 100; i++) core.update(0.1f);
        assertTrue(core.player.stamina > low, "в покое выносливость должна восстанавливаться");
    }

    private static float dist(TileMap.Vec2 a, TileMap.Vec2 b) {
        float dx = a.x - b.x, dy = a.y - b.y;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }
}
