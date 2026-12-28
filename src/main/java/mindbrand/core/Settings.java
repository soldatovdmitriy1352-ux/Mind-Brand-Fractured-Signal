package mindbrand.core;

import com.badlogic.gdx.Gdx;

/** Настройки игры с сохранением в локальный файл mb_settings.cfg. */
public class Settings {
    public static Settings instance = new Settings();

    public float mouseSens = 1.0f;
    public float stickSens = 1.0f;
    public int resIdx = 2;
    public int fpsIdx = 1;           // 0: без ограничения, 30, 60, 144
    public boolean vsync = true;
    public boolean fullscreen = false;

    // биндинги геймпада: кнопка (0=A/Cross, 1=B/Circle, 2=X/Square, 3=Y/Triangle, 6=START …)
    // или 100+n — ось-триггер (104=L2, 105=R2). По умолчанию — раскладка как на PS:
    // крест прыжок, квадрат взаимодействие, круг скип, треугольник фонарик, R2 бег, START меню.
    public int gpJump = 0;           // Cross
    public int gpInteract = 2;       // Square
    public int gpSkip = 1;           // Circle
    public int gpFlash = 3;          // Triangle
    public int gpRun = 105;          // R2 (ось 5)
    public int gpMenu = 6;           // START

    /** Сброс биндингов геймпада к раскладке по умолчанию (PS). */
    public void resetGamepad() {
        gpJump = 0; gpInteract = 2; gpSkip = 1; gpFlash = 3; gpRun = 105; gpMenu = 6;
    }

    public static final int[][] RES = { {1280, 720}, {1366, 768}, {1600, 900}, {1920, 1080} };
    public static final int[] FPS = { 0, 30, 60, 144 };

    private static final String FILE = "mb_settings.cfg";

    public void save() {
        try {
            Gdx.files.local(FILE).writeString(
                    mouseSens + "\n" + stickSens + "\n" + resIdx + "\n" + fpsIdx + "\n"
                            + (vsync ? 1 : 0) + "\n" + (fullscreen ? 1 : 0) + "\n"
                            + gpJump + "\n" + gpInteract + "\n" + gpSkip + "\n" + gpFlash + "\n"
                    + gpRun + "\n" + gpMenu + "\n", false);
        } catch (Throwable ignored) {}
    }

    public static void load() {
        try {
            String[] p = Gdx.files.local(FILE).readString().trim().split("\n");
            if (p.length > 0) instance.mouseSens = clamp(Float.parseFloat(p[0].trim()), 0.2f, 3f);
            if (p.length > 1) instance.stickSens = clamp(Float.parseFloat(p[1].trim()), 0.2f, 3f);
            if (p.length > 2) instance.resIdx = clampI(Integer.parseInt(p[2].trim()), 0, RES.length - 1);
            if (p.length > 3) instance.fpsIdx = clampI(Integer.parseInt(p[3].trim()), 0, FPS.length - 1);
            if (p.length > 4) instance.vsync = Integer.parseInt(p[4].trim()) != 0;
            if (p.length > 5) instance.fullscreen = Integer.parseInt(p[5].trim()) != 0;
            // 12 строк = новый формат с 6 биндингами; старый (10 строк) — остаются PS-дефолты
            if (p.length >= 12) {
                instance.gpJump = Integer.parseInt(p[6].trim());
                instance.gpInteract = Integer.parseInt(p[7].trim());
                instance.gpSkip = Integer.parseInt(p[8].trim());
                instance.gpFlash = Integer.parseInt(p[9].trim());
                instance.gpRun = Integer.parseInt(p[10].trim());
                instance.gpMenu = Integer.parseInt(p[11].trim());
            }
        } catch (Throwable ignored) {}
    }

    public void apply() {
        try { Gdx.graphics.setVSync(vsync); } catch (Throwable ignored) {}
        try { Gdx.graphics.setForegroundFPS(FPS[fpsIdx] == 0 ? 1000 : FPS[fpsIdx]); } catch (Throwable ignored) {}
        try {
            if (fullscreen) Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
            else Gdx.graphics.setWindowedMode(RES[resIdx][0], RES[resIdx][1]);
        } catch (Throwable ignored) {}
    }

    public static float clamp(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }
    public static int clampI(int v, int a, float b) { return (int) Math.max(a, Math.min(b, v)); }
}
