package mindbrand.core;

import com.badlogic.gdx.Gdx;

/** Карта: сетка символов. '#' — стена, '.' — пол, 'D' — дверь, 'S' — спавн игрока,
 *  'X' — точка Тени, '1'..'4' — панели, 'f' — фрагмент, 'b' — батарея, 'C' — компаньон,
 *  'w' — шкаф-укрытие (можно спрятаться), 't h m k r l' — мебель (непроходима). */
public class TileMap {
    public static class Entity {
        public final int x, y;
        public final char type;
        public Entity(int x, int y, char type) { this.x = x; this.y = y; this.type = type; }
    }

    public int w, h;
    public char[][] grid;
    public final java.util.List<Entity> items = new java.util.ArrayList<>();
    public final java.util.List<Entity> panelsList = new java.util.ArrayList<>();
    public final java.util.List<Entity> doors = new java.util.ArrayList<>();   // все 'D' по порядку обхода (гейты 1..4, выход — последний)
    public final java.util.List<Entity> lockers = new java.util.ArrayList<>(); // шкафы-укрытия 'w'
    public final java.util.List<Entity> lamps = new java.util.ArrayList<>();   // потолочные лампы 'L' (свет в Assets3D)
    public final java.util.List<Entity> games = new java.util.ArrayList<>();   // точки мини-игр 'g' (комната = мини-игра)
    public Entity door;
    public int spawnX = 1, spawnY = 1;
    public int shadowX = 1, shadowY = 1;
    public boolean hasShadow = false;   // есть ли 'X' в карте (на первом фрагменте Тени нет)

    public static TileMap parse(String name) {
        try {
            String raw = Gdx.files.internal("maps/" + name).readString().replace("\r", "");
            String[] lines = raw.split("\n");
            return fromLines(lines);
        } catch (Throwable t) {
            System.out.println("MB: map not found (" + name + "), using built-in");
            return defaultMap();
        }
    }

    private static TileMap fromLines(String[] lines) {
        int h = lines.length;
        int w = 0;
        for (String s : lines) w = Math.max(w, s.length());
        char[][] g = new char[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                g[y][x] = x < lines[y].length() ? lines[y].charAt(x) : '#';
        return fromGrid(g);
    }

    private static TileMap fromGrid(char[][] g) {
        TileMap m = new TileMap();
        m.h = g.length;
        m.w = g[0].length;
        m.grid = g;
        m.scanEntities();
        return m;
    }

    private void scanEntities() {
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                char c = grid[y][x];
                switch (c) {
                    case 'S': spawnX = x; spawnY = y; grid[y][x] = '.'; break;
                    case 'X': shadowX = x; shadowY = y; hasShadow = true; grid[y][x] = '.'; break;
                    case 'D': door = new Entity(x, y, 'D'); doors.add(door); break;
                    case '1': case '2': case '3': case '4':
                        panelsList.add(new Entity(x, y, c)); break;
                    case 'f': case 'b': case 'C':
                        items.add(new Entity(x, y, c)); break;
                    case 'w':   // шкаф-укрытие: остаётся в сетке (непроходим)
                        lockers.add(new Entity(x, y, c)); break;
                    case 'L': case 'B':   // потолочные лампы ('L' тёплая, 'B' холодная): свет в Assets3D
                        lamps.add(new Entity(x, y, c)); break;
                    case 'g':   // точка мини-игры комнаты (проходима)
                        games.add(new Entity(x, y, c)); break;
                    default: break;
                }
            }
    }

    public static TileMap defaultMap() {
        int w = 32, h = 15;
        char[][] g = new char[h][w];
        for (char[] row : g) java.util.Arrays.fill(row, '.');
        for (int x = 0; x < w; x++) { g[0][x] = '#'; g[h - 1][x] = '#'; }
        for (int y = 0; y < h; y++) { g[y][0] = '#'; g[y][w - 1] = '#'; }
        for (int y = 3; y <= 5; y++) { g[y][6] = '#'; g[y][7] = '#'; }
        for (int x = 14; x <= 17; x++) g[4][x] = '#';
        for (int y = 8; y <= 11; y++) g[y][22] = '#';
        for (int x = 10; x <= 12; x++) g[10][x] = '#';
        for (int x = 26; x <= 28; x++) g[2][x] = '#';
        g[7][31] = 'D';
        g[1][1] = 'S';
        g[13][28] = 'X';
        g[2][12] = '1'; g[6][4] = '2'; g[9][26] = '3'; g[12][16] = '4';
        g[1][24] = 'f'; g[10][8] = 'f'; g[12][26] = 'f';
        g[3][20] = 'b'; g[9][3] = 'b'; g[13][22] = 'b';
        g[5][14] = 'C'; g[11][19] = 'C';
        return fromGrid(g);
    }

    public char at(int x, int y) {
        if (x < 0 || y < 0 || x >= w || y >= h) return '#';
        return grid[y][x];
    }

    public boolean wall(int x, int y) { return at(x, y) == '#'; }

    public Entity panel(int i) {
        for (Entity p : panelsList) if (p.type == (char) ('0' + i)) return p;
        return null;
    }

    public float[] spawnPoint() { return new float[] {spawnX + 0.5f, spawnY + 0.5f}; }
    public int doorX() { return door == null ? -1 : door.x; }
    public int doorY() { return door == null ? -1 : door.y; }

}
