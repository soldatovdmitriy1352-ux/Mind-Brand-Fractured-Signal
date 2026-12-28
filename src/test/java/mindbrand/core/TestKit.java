package mindbrand.core;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

/**
 * Общие помощники тестов: создание GameCore без окна libGDX и работа с очередью событий.
 * GameCore создаётся через рефлексию, чтобы тесты не падали на компиляции
 * из-за вариаций конструктора (с аудио или без). Если ни один вариант не подошёл —
 * тест падает с ясным сообщением вместо тихой ошибки.
 */
final class TestKit {

    static final String A02 = "src/main/resources/maps/a02.txt";

    private TestKit() {}

    static TileMap a02() {
        try {
            return new TileMap(A02);
        } catch (Exception e) {
            throw new RuntimeException("Не удалось загрузить карту " + A02, e);
        }
    }

    static GameCore newCore(TileMap map) {
        for (Constructor<?> c : GameCore.class.getConstructors()) {
            Class<?>[] ps = c.getParameterTypes();
            try {
                if (ps.length == 1 && ps[0] == TileMap.class) {
                    c.setAccessible(true);
                    return (GameCore) c.newInstance(map);
                }
                if (ps.length == 2 && ps[0] == TileMap.class) {
                    Object audio = stubAudio(ps[1]);
                    c.setAccessible(true);
                    return (GameCore) c.newInstance(map, audio);
                }
            } catch (InvocationTargetException e) {
                // этот конструктор не подошёл — пробуем следующий
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException("Не удалось создать GameCore: " + e, e);
            }
        }
        throw new AssertionError(
            "Не найден конструктор GameCore(TileMap[, audio]). "
            + "Пришли вывод mvn test — подгоню тесты под реальный конструктор.");
    }

    /** Заглушка аудио: интерфейс — динамический no-op, класс — пустой конструктор, иначе null. */
    private static Object stubAudio(Class<?> type) {
        try {
            if (type.isInterface()) {
                return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                        (proxy, method, args) -> null);
            }
            return type.getDeclaredConstructor().newInstance();
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Только события, опубликованные с последнего вызова. Работает и с накопителем
     * (список растёт), и с очередью-на-тик (список очищается самим ядром).
     */
    static List<String> newEvents(GameCore core, int[] cursor) {
        List<String> evs = core.events;
        if (evs == null) return List.of();
        if (evs.size() < cursor[0]) cursor[0] = 0;
        List<String> fresh = evs.subList(cursor[0], evs.size());
        cursor[0] = evs.size();
        return new ArrayList<>(fresh);
    }

    static String shadowState(GameCore core) {
        return core.shadow.state.toString();
    }
}
