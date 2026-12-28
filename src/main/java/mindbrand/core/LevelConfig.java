package mindbrand.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.ObjectMap;

/**
 * Геймплейные параметры уровня из конфига (key=value): resources/levels/level_N.conf.
 * Тот же файл, что и locate_N.conf (python-генератор карты) — единый источник настроек.
 * Строки карты (без '=') и комментарии (; //) пропускаются; нечисловые значения игнорируются.
 */
public class LevelConfig {
    public static final LevelConfig instance = new LevelConfig();
    private final ObjectMap<String, Float> values = new ObjectMap<>();

    public static void load(String path) {
        instance.values.clear();
        try {
            if (!Gdx.files.internal(path).exists()) {
                System.out.println("MB: level config not found: " + path + " (используются значения по умолчанию)");
                return;
            }
            String raw = Gdx.files.internal(path).readString().replace("\r", "");
            for (String line : raw.split("\n")) {
                String s = line.trim();
                if (s.isEmpty() || s.startsWith(";") || s.startsWith("//")) continue;
                int eq = s.indexOf('=');
                if (eq <= 0) continue;                       // строки карты пропускаем
                String k = s.substring(0, eq).trim();
                String v = s.substring(eq + 1).trim();
                try {
                    instance.values.put(k, Float.parseFloat(v));
                } catch (NumberFormatException ignored) {
                    // нечисловые опции (name, textures_dir, output, zone) — не для игры
                }
            }
            System.out.println("MB: level config loaded: " + path + " (" + instance.values.size + " params)");
        } catch (Throwable t) {
            System.out.println("MB: level config error: " + t);
        }
    }

    public static float f(String key, float def) {
        Float v = instance.values.get(key);
        return v != null ? v : def;
    }

    public static int i(String key, int def) {
        return Math.round(f(key, def));
    }
}
