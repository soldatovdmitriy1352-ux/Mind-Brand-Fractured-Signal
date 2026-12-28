package mindbrand.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Автоматический "плейтест": сценарии, ради которых раньше пришлось бы играть руками.
 * Каждый сценарий — бот с понятной тактикой + проверка дизайн-цели баланса.
 * Упал тест — сломался не код, а баланс или цикл Тени.
 */
class BalanceSimulationTest {

    private static final float DT = 0.05f;

    @Test
    @Timeout(120)
    void carelessRunnerDiesFast_shadowPunishesNoise() {
        GameCore core = TestKit.newCore(TestKit.a02());
        float t = 0;
        while (!core.dead && t < 60f) {
            Bots.careless(core);
            core.update(DT);
            t += DT;
        }
        assertTrue(core.dead, "бегун должен погибнуть, а не выжить");
        assertTrue(t >= 15f, "гибель раньше 15 с — Тень слишком быстрая: " + t + " с");
        assertTrue(t <= 45f, "гибель позже 45 с — Тень слишком медленная: " + t + " с");
    }

    @Test
    @Timeout(180)
    void kiterSurvives60s_seesHuntAndRetreatCycle() {
        GameCore core = TestKit.newCore(TestKit.a02());
        boolean sawHunting = false, sawReceding = false;
        float t = 0;
        while (!core.dead && t < 60f) {
            Bots.kiter(core, core.map);
            core.update(DT);
            String st = TestKit.shadowState(core);
            if ("HUNTING".equals(st)) sawHunting = true;
            if ("RECEDING".equals(st)) sawReceding = true;
            t += DT;
        }
        assertFalse(core.dead, "осторожный бот с обходом стен должен пережить 60 с");
        assertTrue(sawHunting, "за 60 с должна случиться охота — иначе игра пустая");
        assertTrue(sawReceding, "после охоты Тень обязана отступать — иначе её не спугнуть");
    }

    @Test
    @Timeout(120)
    void batteryEconomy_lightAlwaysOnIsNotViable() {
        GameCore core = TestKit.newCore(TestKit.a02());
        core.flashOn = true;
        float t = 0;
        boolean wentDark = false;
        while (t < 90f) {
            Bots.idle(core);
            core.update(DT);
            if (core.flashOn == false || core.battery <= 0.001f) { wentDark = true; break; }
            t += DT;
        }
        assertTrue(wentDark, "постоянный свет должен сесть за 90 с");
        assertTrue(t >= 50f, "батарея села слишком быстро: " + t + " с");
        assertTrue(t <= 62f, "батарея живёт слишком долго: " + t + " с");
    }

    @Test
    @Timeout(180)
    void flashlightSaverStrategyOutlives120s() {
        GameCore core = TestKit.newCore(TestKit.a02());
        float t = 0;
        while (t < 120f) {
            TileMap.Vec2 p = core.player.pos;
            TileMap.Vec2 s = core.shadow.pos;
            float dx = p.x - s.x, dy = p.y - s.y;
            float dist = (float) Math.sqrt(dx * dx + dy * dy);
            boolean need = dist < 6.0f
                || core.map.isDarkTile(core.map.tileX(p.x), core.map.tileY(p.y));
            core.flashOn = need && core.battery > 5f;
            Bots.kiter(core, core.map);
            core.update(DT);
            if (core.dead) break;
            t += DT;
        }
        assertFalse(core.dead, "экономный бот должен пережить 120 с");
    }

    @Test
    @Timeout(120)
    void batteryRespawns_soLightEconomyDoesNotRunDry() {
        GameCore core = TestKit.newCore(TestKit.a02());
        int before = core.batteries.size();
        assertTrue(before > 0, "батарейки должны быть на карте");
        for (int i = 0; i < 600; i++) { // 60 секунд
            Bots.idle(core);
            core.update(DT);
        }
        assertTrue(core.batteries.size() >= before,
            "за 60 с батарейки должны отреспавниться: было " + before
            + ", стало " + core.batteries.size());
    }

    @Test
    @Timeout(240)
    void eventsFireIn5MinutesSoGameIsAlive() {
        GameCore core = TestKit.newCore(TestKit.a02());
        int[] cursor = {0};
        Set<String> seen = new HashSet<>();
        float t = 0;
        while (t < 300f && !core.dead) {
            Bots.idle(core);
            core.update(DT);
            for (String ev : TestKit.newEvents(core, cursor)) {
                seen.add(ev);
            }
            t += DT;
        }
        assertTrue(seen.contains("shadow_near"), "за 5 мин должно прозвучать shadow_near");
        assertTrue(seen.contains("whisper"), "за 5 мин должен прозвучать whisper");
        assertTrue(seen.contains("glitch"), "за 5 мин должен прозвучать glitch");
    }
}
