package mindbrand.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Терминал в конце уровня: ОДНА панель на уровень (символ '1' в карте, у выхода).
 * Взаимодействие с ней открывает экран выбора: CONTINUE / SAVE / SAVE AND EXIT.
 * Двери (гейты и выход) не привязаны к панели — открываются кнопкой взаимодействия (E).
 */
public class PuzzleEngine {
    public final GameCore core;
    public final List<TileMap.Entity> panels = new ArrayList<>();

    public PuzzleEngine(TileMap map, GameCore core) {
        this.core = core;
        for (int i = 1; i <= 4; i++) {
            TileMap.Entity p = map.panel(i);
            if (p != null) panels.add(p);
        }
    }

    /** Игрок рядом с панелью-терминалом. */
    public boolean nearPanel(float px, float py) {
        for (TileMap.Entity p : panels) {
            if (GameCore.dist(px, py, p.x + 0.5f, p.y + 0.5f) <= LevelConfig.f("panel_radius", 1.6f)) return true;
        }
        return false;
    }
}
