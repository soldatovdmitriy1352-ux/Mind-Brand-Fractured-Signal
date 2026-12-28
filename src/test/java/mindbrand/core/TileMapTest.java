package mindbrand.core;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тесты карты: разбор формата, связность, корректность A*, линия видимости.
 * Ожидания считаются НЕЗАВИСИМО: тест сам парсит текст карты мини-парсером
 * и не верит TileMap на слово — сломанный парсер будет пойман.
 */
class TileMapTest {

    private static final String TINY =
        "######\n" +
        "#P..C#\n" +
        "#.##.#\n" +
        "#S,..#\n" +
        "#..b.#\n" +
        "######\n";

    private static final String A02 = "src/main/resources/maps/a02.txt";

    private TileMap fromString(String content) {
        try {
            Path p = Files.createTempFile("mb_map_", ".txt");
            Files.writeString(p, content);
            return new TileMap(p.toString());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    // ---------- независимый мини-парсер ----------

    private List<String> lines(String s) {
        List<String> out = new ArrayList<>();
        for (String line : s.split("\n", -1)) {
            if (!line.isEmpty()) out.add(line);
        }
        return out;
    }

    private boolean[][] freeGrid(List<String> ls) {
        int h = ls.size(), w = ls.get(0).length();
        boolean[][] f = new boolean[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                f[y][x] = ls.get(y).charAt(x) != '#';
        return f;
    }

    private List<int[]> findSpawns(List<String> ls, char ch) {
        List<int[]> out = new ArrayList<>();
        for (int y = 0; y < ls.size(); y++)
            for (int x = 0; x < ls.get(y).length(); x++)
                if (ls.get(y).charAt(x) == ch) out.add(new int[]{x, y});
        return out;
    }

    private boolean reachable(boolean[][] f, int sx, int sy, int tx, int ty) {
        int h = f.length, w = f[0].length;
        boolean[][] seen = new boolean[h][w];
        List<int[]> q = new ArrayList<>();
        q.add(new int[]{sx, sy});
        seen[sy][sx] = true;
        int[][] dirs = {{1,0},{-1,0},{0,1},{0,-1}};
        while (!q.isEmpty()) {
            int[] c = q.remove(0);
            if (c[0] == tx && c[1] == ty) return true;
            for (int[] d : dirs) {
                int nx = c[0] + d[0], ny = c[1] + d[1];
                if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
                if (f[ny][nx] && !seen[ny][nx]) {
                    seen[ny][nx] = true;
                    q.add(new int[]{nx, ny});
                }
            }
        }
        return false;
    }

    private List<int[]> allFree(boolean[][] f) {
        List<int[]> out = new ArrayList<>();
        for (int y = 0; y < f.length; y++)
            for (int x = 0; x < f[0].length; x++)
                if (f[y][x]) out.add(new int[]{x, y});
        return out;
    }

    // ---------- тесты ----------

    @Test
    void dimensionsMatchFile() throws IOException {
        TileMap tiny = fromString(TINY);
        List<String> ls = lines(TINY);
        assertEquals(ls.get(0).length(), tiny.width(), "ширина = длине строки файла");
        assertEquals(ls.size(), tiny.height(), "высота = числу строк файла");

        TileMap a02 = new TileMap(A02);
        List<String> a02ls = Files.readAllLines(Path.of(A02));
        assertEquals(a02ls.get(0).length(), a02.width(), "ширина a02");
        assertEquals(a02ls.size(), a02.height(), "высота a02 — 30 строк");
        assertEquals(48, a02.width(), "a02 — 48 колонок по спецификации");
    }

    @Test
    void tilesParsedCorrectly() {
        TileMap tiny = fromString(TINY);
        List<String> ls = lines(TINY);
        for (int y = 0; y < ls.size(); y++) {
            for (int x = 0; x < ls.get(y).length(); x++) {
                char expect = ls.get(y).charAt(x);
                if (expect == 'P' || expect == 'C' || expect == 'S' || expect == 'b') {
                    expect = '.'; // маркеры сущностей — это пол под ними
                }
                assertEquals(expect, tiny.tile(x, y),
                    "tile(" + x + "," + y + ") не совпал с файлом");
            }
        }
    }

    @Test
    void entityMarkersReadAsFreeFloor() {
        TileMap tiny = fromString(TINY);
        List<String> ls = lines(TINY);
        for (char ch : new char[]{'P', 'C', 'S', 'b'}) {
            for (int[] p : findSpawns(ls, ch)) {
                assertTrue(tiny.isFree(p[0], p[1]),
                    "'" + ch + "' должен считаться свободным тайлом");
                assertNotEquals('#', tiny.tile(p[0], p[1]),
                    "'" + ch + "' не должен затирать тайл стеной");
            }
        }
    }

    @Test
    void darkTilesRecognized() {
        TileMap tiny = fromString(TINY);
        List<String> ls = lines(TINY);
        for (int y = 0; y < ls.size(); y++)
            for (int x = 0; x < ls.get(y).length(); x++)
                assertEquals(ls.get(y).charAt(x) == ',', tiny.isDarkTile(x, y),
                    "isDarkTile(" + x + "," + y + ") не совпал с символом ','");
    }

    @Test
    void astarFindsPathEverywhereOnA02() throws IOException {
        TileMap map = new TileMap(A02);
        boolean[][] f = freeGrid(Files.readAllLines(Path.of(A02)));
        List<int[]> free = allFree(f);
        assertTrue(free.size() > 200, "на карте должно быть много свободных тайлов");

        Random rnd = new Random(42);
        int checked = 0;
        for (int tries = 0; tries < 300 && checked < 60; tries++) {
            int[] a = free.get(rnd.nextInt(free.size()));
            int[] b = free.get(rnd.nextInt(free.size()));
            if (!reachable(f, a[0], a[1], b[0], b[1])) continue;
            checked++;
            List<TileMap.Vec2> path = map.findPath(a[0], a[1], b[0], b[1]);
            assertFalse(path.isEmpty(),
                "путь должен существовать: " + a[0] + "," + a[1] + " -> " + b[0] + "," + b[1]);
            assertPathValid(path, a, b);
        }
        assertTrue(checked >= 50, "должны проверить минимум 50 пар, проверено: " + checked);
    }

    private void assertPathValid(List<TileMap.Vec2> path, int[] a, int[] b) {
        int lastX = Math.round(path.get(0).x);
        int lastY = Math.round(path.get(0).y);
        assertTrue(Math.abs(lastX - a[0]) <= 1 && Math.abs(lastY - a[1]) <= 1,
            "путь должен начинаться у старта");
        for (int i = 1; i < path.size(); i++) {
            int x = Math.round(path.get(i).x);
            int y = Math.round(path.get(i).y);
            int dx = Math.abs(x - lastX), dy = Math.abs(y - lastY);
            assertTrue(dx <= 1 && dy <= 1, "шаг пути больше 1 тайла: " + (i - 1) + "->" + i);
            assertTrue(dx + dy > 0, "путь стоит на месте на шаге " + i);
            lastX = x;
            lastY = y;
        }
        assertTrue(Math.abs(lastX - b[0]) <= 1 && Math.abs(lastY - b[1]) <= 1,
            "путь должен заканчиваться у цели");
    }

    @Test
    void astarAvoidsWalls() throws IOException {
        TileMap map = new TileMap(A02);
        boolean[][] f = freeGrid(Files.readAllLines(Path.of(A02)));
        List<int[]> free = allFree(f);
        Random rnd = new Random(7);
        int checked = 0;
        for (int tries = 0; tries < 300 && checked < 30; tries++) {
            int[] a = free.get(rnd.nextInt(free.size()));
            int[] b = free.get(rnd.nextInt(free.size()));
            if (!reachable(f, a[0], a[1], b[0], b[1])) continue;
            checked++;
            for (TileMap.Vec2 p : map.findPath(a[0], a[1], b[0], b[1])) {
                assertNotEquals('#', map.tile(Math.round(p.x), Math.round(p.y)),
                    "путь проходит сквозь стену в тайле " + Math.round(p.x) + "," + Math.round(p.y));
            }
        }
        assertTrue(checked >= 25, "должны проверить минимум 25 пар на прохождение стен");
    }

    @Test
    void losBlockedByWall() {
        TileMap tiny = fromString(TINY);
        // по чистому коридору видно
        assertTrue(tiny.hasLineOfSight(1.5f, 1.5f, 4.5f, 1.5f),
            "по чистому коридору линия видимости должна проходить");
        // диагональ через угол стены (2,2) — блокируется
        assertFalse(tiny.hasLineOfSight(1.5f, 1.5f, 2.5f, 4.5f),
            "через угол стены линия видимости должна блокироваться");
    }

    @Test
    void losSymmetricOnA02() throws IOException {
        TileMap map = new TileMap(A02);
        List<String> ls = Files.readAllLines(Path.of(A02));
        List<int[]> p = findSpawns(ls, 'P');
        List<int[]> s = findSpawns(ls, 'S');
        assertEquals(1, p.size(), "спавн игрока на карте один");
        assertEquals(1, s.size(), "спавн Тени на карте один");
        float px = p.get(0)[0] + 0.5f, py = p.get(0)[1] + 0.5f;
        float sx = s.get(0)[0] + 0.5f, sy = s.get(0)[1] + 0.5f;
        boolean visible = map.hasLineOfSight(px, py, sx, sy);
        assertEquals(visible, map.hasLineOfSight(sx, sy, px, py),
            "LOS должен быть симметричным");
    }

    @Test
    void unreachableIsDisconnectedOnA02() throws IOException {
        TileMap map = new TileMap(A02);
        boolean[][] f = freeGrid(Files.readAllLines(Path.of(A02)));
        List<int[]> free = allFree(f);
        for (int[] a : free) {
            for (int[] b : free) {
                if (!reachable(f, a[0], a[1], b[0], b[1])) {
                    assertTrue(map.findPath(a[0], a[1], b[0], b[1]).isEmpty(),
                        "для несвязной пары путь должен быть пуст");
                    return;
                }
            }
        }
        assertTrue(true); // карта полностью связна — тоже корректный исход
    }
}
