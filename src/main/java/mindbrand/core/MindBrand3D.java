package mindbrand.core;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Align;
import net.mgsx.gltf.scene3d.shaders.PBRShaderConfig;
import net.mgsx.gltf.scene3d.shaders.PBRShaderProvider;

public class MindBrand3D extends ApplicationAdapter {
    enum St { MENU, SETTINGS, CUTSCENE, PLAY, CAUGHT, WIN, ZONE, CHOICE, MINIGAME }

    // Уровни = фрагменты сознания: чем дальше — тем глубже
    private static final int MAX_LEVEL = 2;
    private static final String[][] ZONE_NAMES_BY_LEVEL = {
            { "BEDROOM", "OFFICE", "SERVER CORRIDOR", "FALSE CORRIDOR", "LOOP STREET", "RECEPTION NODE", "CORE HALL" },
            { "FRACTURE", "CHILD'S ROOM", "CORE HALL" } };
    private static final int[][][] ZONE_RECTS_BY_LEVEL = {
            { {1, 2, 14, 13}, {16, 2, 29, 13}, {31, 2, 50, 13}, {52, 2, 65, 13}, {67, 2, 84, 13}, {86, 2, 99, 13}, {101, 2, 120, 13} },
            { {1, 2, 22, 13}, {29, 3, 44, 13}, {51, 1, 74, 14} } };
    private int level = 1;
    private String[] ZONE_NAMES = ZONE_NAMES_BY_LEVEL[0];
    private int[][] ZONE_RECTS = ZONE_RECTS_BY_LEVEL[0];
    private int curZone = -1;
    private float zoneTimer = 0f;
    private boolean[] zoneSeen = new boolean[5];

    private TileMap map;
    private GameCore core;
    private PuzzleEngine puzzle;
    private Assets3D assets;
    private InputController input;
    private AudioEngine audio;

    private PerspectiveCamera camera;
    private ModelBatch modelBatch;
    private SpriteBatch batch;
    private BitmapFont font;
    private Texture solid;

    private St state = St.MENU;
    private final PanoramaNode[] panos = new PanoramaNode[4];
    private PanoramaNode menuPano;
    private Throwable initError;
    private float logTimer = 0f;
    private boolean sizeLogged = false;
    private int menuSel = 0;
    private int sel = 0;
    private int choiceSel = 0;        // выбор на панели-терминале (0 CONTINUE, 1 SAVE, 2 SAVE AND EXIT)
    private float savedFlash = 0f;    // таймер надписи SAVED

    // ---- мини-игра комнаты 1 «Настройка волны»: 5 слайдеров, красная волна на экране ----
    private static final int WAVE_N = 5;
    private final float[] waveVal = new float[WAVE_N];
    private final float[] waveTgt = new float[WAVE_N];
    private int waveSel = 0;
    private float waveT = 0f;
    private boolean[] roomSolved = new boolean[7];
    private float toastT = 0f;
    private String toast = "";

    private static final String[] PANOS = {
            "assets/pano/v00.png", "assets/pano/v005.png",
            "assets/pano/win.png", "assets/pano/caught.png"};

    // ---- пост-обработка кадра (виньетка, зерно, аберрация, волна при низком рассудке) ----
    private FrameBuffer fb;
    private ShaderProgram postShader;
    private float animTime = 0f;
    private float bobT = 0f;          // фаза покачивания камеры при ходьбе

    private static final String POST_VS =
            "attribute vec4 a_position;\n" +
            "attribute vec4 a_color;\n" +
            "attribute vec2 a_texCoord0;\n" +
            "uniform mat4 u_projTrans;\n" +
            "varying vec4 v_color;\n" +
            "varying vec2 v_texCoords;\n" +
            "void main() {\n" +
            "  v_color = a_color;\n" +
            "  v_texCoords = a_texCoord0;\n" +
            "  gl_Position = u_projTrans * a_position;\n" +
            "}\n";

    private static final String POST_FS =
            "#ifdef GL_ES\nprecision mediump float;\n#endif\n" +
            "varying vec4 v_color;\n" +
            "varying vec2 v_texCoords;\n" +
            "uniform sampler2D u_texture;\n" +
            "uniform float u_time;\n" +
            "uniform float u_insanity;\n" +
            "uniform float u_pulse;\n" +
            "float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }\n" +
            "void main() {\n" +
            "  vec2 uv = v_texCoords;\n" +
            "  vec2 d = uv - 0.5;\n" +
            "  float wv = u_insanity * 0.005;\n" +
            "  uv.x += sin(uv.y * 36.0 + u_time * 2.1) * wv;\n" +
            "  uv.y += cos(uv.x * 29.0 + u_time * 1.6) * wv;\n" +
            "  float ab = 0.0012 + 0.010 * u_insanity + 0.004 * u_pulse;\n" +
            "  vec2 off = d * ab;\n" +
            "  vec3 c;\n" +
            "  c.r = texture2D(u_texture, uv + off).r;\n" +
            "  c.g = texture2D(u_texture, uv).g;\n" +
            "  c.b = texture2D(u_texture, uv - off).b;\n" +
            "  float r = length(d * vec2(1.0, 0.8));\n" +
            "  float vig = smoothstep(0.85, 0.30, r);\n" +
            "  float vk = 0.35 + 0.25 * u_insanity + 0.25 * u_pulse;\n" +
            "  c *= mix(1.0, vig, vk);\n" +
            "  float n = hash(uv * vec2(1280.0, 720.0) + vec2(fract(u_time) * 61.0, fract(u_time * 1.7) * 37.0));\n" +
            "  c += (n - 0.5) * (0.028 + 0.09 * u_insanity);\n" +
            "  gl_FragColor = vec4(c, 1.0) * v_color;\n" +
            "}\n";

    @Override public void create() {
        try {
            Settings.load();
            Settings.instance.apply();
            camera = new PerspectiveCamera(70f, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
            camera.near = 0.1f;
            camera.far = 100f;
            PBRShaderConfig cfg = new PBRShaderConfig();
            cfg.numPointLights = 12;       // факел игрока + потолочные лампы (до 11)
            cfg.numSpotLights = 2;         // фонарик + запас
            cfg.numDirectionalLights = 1;
            cfg.numBones = 65;             // модель Тени (Mixamo): 65 костей, по умолчанию 12
            modelBatch = new ModelBatch(new PBRShaderProvider(cfg));

            batch = new SpriteBatch();
            try {
                postShader = new ShaderProgram(POST_VS, POST_FS);
                if (!postShader.isCompiled()) {
                    System.out.println("MB: post shader failed: " + postShader.getLog());
                    postShader = null;
                }
            } catch (Throwable t) {
                postShader = null;
                System.out.println("MB: post shader error: " + t);
            }
            font = new BitmapFont();
            font.setColor(Color.WHITE);
            font.getData().setScale(1.5f);
            Pixmap pm = new Pixmap(8, 8, Pixmap.Format.RGBA8888);
            pm.setColor(1f, 1f, 1f, 1f);
            pm.fill();
            solid = new Texture(pm);
            pm.dispose();
            audio = new AudioEngine();
            menuPano = new PanoramaNode("assets/pano/a01.jpg");
            loadLevel(1);                        // конфиг + карта + модель (LevelConfig грузится тут)
            int sv = SaveGame.load();            // «сохранить и выйти» пишет сюда следующий фрагмент
            if (sv > 1 && sv <= MAX_LEVEL) loadLevel(sv);
            input = new InputController();       // после LevelConfig.load (look_mouse/look_stick)
            // dev-старт сразу с нужного фрагмента: переменная окружения MB_LEVEL=2 (для проверки уровней)
            String mbLv = System.getenv("MB_LEVEL");
            if (mbLv != null && !mbLv.trim().isEmpty()) {
                try { loadLevel(Integer.parseInt(mbLv.trim())); enterPlay(); }
                catch (Throwable t) { System.out.println("MB: MB_LEVEL skip: " + t); }
            }
            // dev-телепорт для проверки: MB_AT="x,y,yaw_deg" (позиция игрока и поворот), MB_DOORS=1 — все двери открыты
            String mbAt = System.getenv("MB_AT");
            if (mbAt != null && !mbAt.trim().isEmpty()) {
                try {
                    String[] pp = mbAt.split(",");
                    core.player[0] = Float.parseFloat(pp[0].trim());
                    core.player[1] = Float.parseFloat(pp[1].trim());
                    if (pp.length > 2) input.yaw = (float) Math.toRadians(Float.parseFloat(pp[2].trim()));
                    enterPlay();
                    System.out.println("MB: MB_AT -> " + core.player[0] + "," + core.player[1] + " yaw=" + input.yaw);
                } catch (Throwable t) { System.out.println("MB: MB_AT skip: " + t); }
            }
            if ("1".equals(System.getenv("MB_DOORS"))) {
                for (int i = 0; i < core.doorsOpen.length; i++) core.doorsOpen[i] = true;
                System.out.println("MB: MB_DOORS -> all open");
            }
        } catch (Throwable t) {
            initError = t;
            System.out.println("MB: INIT FAILED");
            t.printStackTrace();
        }
    }

    private void build() {
        core = new GameCore(map);
        puzzle = new PuzzleEngine(map, core);
        curZone = -1;
        zoneSeen = new boolean[ZONE_NAMES.length];
        zoneTimer = 0f;
        roomSolved = new boolean[7];
        toastT = 0f;
        if (assets != null) assets.dispose();
        assets = new Assets3D(map, "models/level_" + level + ".glb");
        assets.syncItems(core);
        state = St.MENU;
        audio.setAmbience(null);
        try { Gdx.input.setCursorCatched(false); } catch (Throwable ignored) {}
        System.out.println("MB: READY, instances=" + assets.world.size);
    }

    /** Загрузить фрагмент-уровень n: конфиг параметров + карта + (build) модель и состояние. */
    private void loadLevel(int n) {
        level = Math.max(1, Math.min(MAX_LEVEL, n));
        ZONE_NAMES = ZONE_NAMES_BY_LEVEL[level - 1];
        ZONE_RECTS = ZONE_RECTS_BY_LEVEL[level - 1];
        LevelConfig.load("levels/level_" + level + ".conf");
        map = TileMap.parse("locate_" + level + "_map.txt");
        build();
        System.out.println("MB: level " + level + " loaded, zones=" + ZONE_NAMES.length);
    }

    @Override public void render() {
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        if (initError != null) return;

        float dt = Gdx.graphics.getDeltaTime();
        int w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();
        // Fullscreen из create() меняет окно до инициализации слушателя — libGDX пропускает колбэк
        // размера кадра (glViewport/resize), и картинка остаётся в старом маленьком viewport
        // (четверть экрана) до ручного переключения FULLSCREEN. Синхронизируем каждый кадр.
        Gdx.gl.glViewport(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        if (camera != null && ((int) camera.viewportWidth != w || (int) camera.viewportHeight != h)) resize(w, h);
        if (!sizeLogged) {
            sizeLogged = true;
            System.out.println("MB: window=" + w + "x" + h + " backbuffer="
                    + Gdx.graphics.getBackBufferWidth() + "x" + Gdx.graphics.getBackBufferHeight());
        }
        if (input != null) input.update();

        logTimer += dt;
        if (logTimer > 1f) {
            logTimer = 0f;
            System.out.println("MB: state=" + state + " inst=" + (assets == null ? -1 : assets.world.size)
                    + (core != null ? " pos=" + Math.round(core.player[0] * 10) / 10f + "," + Math.round(core.player[1] * 10) / 10f
                    + " yaw=" + (input != null ? Math.round(input.yaw * 100) / 100f : 0f) : ""));
        }

        switch (state) {
            case MENU: menuFrame(w, h); break;
            case SETTINGS: settingsFrame(w, h); break;
            case CUTSCENE:
                batch.begin();
                pano(1).render(batch, w, h);
                font.draw(batch, "PRESS ANY KEY", 0, 60, w, Align.center, false);
                batch.end();
                if (anyKey() || input.skip || input.padConfirm) enterPlay();
                break;
            case PLAY: playFrame(dt, w, h); break;
            case ZONE: zoneFrame(dt, w, h); break;
            case CHOICE: choiceFrame(dt, w, h); break;
            case MINIGAME: miniFrame(dt, w, h); break;
            case CAUGHT:
                batch.begin();
                pano(3).render(batch, w, h);
                font.draw(batch, "CAUGHT. [R] RESTART, [ESC] MENU", 0, h - 60, w, Align.center, false);
                batch.end();
                if (Gdx.input.isKeyJustPressed(Input.Keys.R)) { build(); enterPlay(); }
                if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) { audio.setAmbience(null); state = St.MENU; }
                break;
            case WIN:
                batch.begin();
                pano(2).render(batch, w, h);
                font.draw(batch, level < MAX_LEVEL
                        ? "FRAGMENT " + level + " COMPLETE.  [R] NEXT FRAGMENT,  [ESC] MENU"
                        : "SIGNAL RESTORED.  [R] RESTART,  [ESC] MENU", 0, h - 60, w, Align.center, false);
                batch.end();
                if (Gdx.input.isKeyJustPressed(Input.Keys.R)) {
                    if (level < MAX_LEVEL) loadLevel(level + 1);   // следующий фрагмент — глубже
                    else build();                                   // последний пройден — заново
                    enterPlay();
                }
                if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) { audio.setAmbience(null); state = St.MENU; }
                break;
        }
    }

    // ---------- ГЛАВНОЕ МЕНЮ ----------

    private void menuFrame(int w, int h) {
        float bw = 280f, bh = 78f;
        float bx = w / 2f - bw / 2f;
        float by0 = h * 0.16f;
        String[] labels = { "START", "SETTINGS", "EXIT" };

        int mx = Gdx.input.getX(), my = h - Gdx.input.getY();
        boolean click = Gdx.input.justTouched();

        batch.begin();
        menuPano.render(batch, w, h);
        for (int i = 0; i < 3; i++) {
            float y = by0 + (2 - i) * (bh + 30f);
            boolean hov = mx >= bx && mx <= bx + bw && my >= y && my <= y + bh;
            if (hov) menuSel = i;
            boolean active = hov || menuSel == i;
            drawTv(bx, y, bw, bh, active);
            font.setColor(active ? new Color(0.55f, 0.92f, 1f, 1f) : new Color(0.7f, 0.7f, 0.8f, 1f));
            font.draw(batch, labels[i], bx, y + bh / 2f + 12f, bw, Align.center, false);
            if (hov && click) menuActivate(i);
        }
        font.setColor(Color.WHITE);
        font.draw(batch, "MIND BRAND: FRACTURED SIGNAL 0.8.1", 0, h - 36, w, Align.center, false);
        batch.end();

        if (Gdx.input.isKeyJustPressed(Input.Keys.UP) || Gdx.input.isKeyJustPressed(Input.Keys.W) || input.padUp)
            menuSel = (menuSel + 2) % 3;
        if (Gdx.input.isKeyJustPressed(Input.Keys.DOWN) || Gdx.input.isKeyJustPressed(Input.Keys.S) || input.padDown)
            menuSel = (menuSel + 1) % 3;
        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) || Gdx.input.isKeyJustPressed(Input.Keys.SPACE)
                || input.padConfirm) menuActivate(menuSel);
    }

    private void menuActivate(int i) {
        if (i == 0) state = St.CUTSCENE;
        else if (i == 1) { sel = 0; state = St.SETTINGS; }
        else Gdx.app.exit();
    }

    private void drawTv(float x, float y, float w, float h, boolean active) {
        batch.setColor(0.02f, 0.03f, 0.07f, 0.9f);
        batch.draw(solid, x, y, w, h);
        batch.setColor(active ? new Color(0.35f, 0.85f, 1f, 1f) : new Color(0.4f, 0.38f, 0.5f, 1f));
        float t = 4f;
        batch.draw(solid, x, y, w, t);
        batch.draw(solid, x, y + h - t, w, t);
        batch.draw(solid, x, y, t, h);
        batch.draw(solid, x + w - t, y, t, h);
        batch.setColor(1f, 1f, 1f, 1f);
    }

    // ---------- НАСТРОЙКИ ----------

    private static final String[] SET_NAMES = {
            "MOUSE SENS", "STICK SENS", "RESOLUTION", "FPS LIMIT", "VSYNC", "FULLSCREEN",
            "PAD: JUMP", "PAD: INTERACT", "PAD: SKIP CUTSCENE", "PAD: FLASHLIGHT", "PAD: RUN (HOLD)", "PAD: MENU",
            "PAD: RESET DEFAULTS", "BACK"};
    private static final int SET_COUNT = 14;

    private void settingsFrame(int w, int h) {
        Settings s = Settings.instance;

        if (InputController.bindingAction >= 0) {
            batch.begin();
            menuPano.render(batch, w, h);
            font.setColor(new Color(0.55f, 0.92f, 1f, 1f));
            font.draw(batch, "PRESS A BUTTON OR TRIGGER ON THE GAMEPAD...", 0, h * 0.5f, w, Align.center, false);
            font.setColor(0.55f, 0.55f, 0.7f, 1f);
            font.draw(batch, "ESC CANCEL", 0, h * 0.5f - 40, w, Align.center, false);
            batch.end();
            font.setColor(Color.WHITE);
            if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) InputController.bindingAction = -1;
            return;
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE) || input.padBack) { s.save(); state = St.MENU; return; }
        if (Gdx.input.isKeyJustPressed(Input.Keys.UP) || Gdx.input.isKeyJustPressed(Input.Keys.W) || input.padUp)
            sel = (sel + SET_COUNT - 1) % SET_COUNT;
        if (Gdx.input.isKeyJustPressed(Input.Keys.DOWN) || Gdx.input.isKeyJustPressed(Input.Keys.S) || input.padDown)
            sel = (sel + 1) % SET_COUNT;
        boolean dec = Gdx.input.isKeyJustPressed(Input.Keys.LEFT) || Gdx.input.isKeyJustPressed(Input.Keys.A) || input.padLeft;
        boolean inc = Gdx.input.isKeyJustPressed(Input.Keys.RIGHT) || Gdx.input.isKeyJustPressed(Input.Keys.D) || input.padRight;
        boolean confirm = Gdx.input.isKeyJustPressed(Input.Keys.ENTER) || Gdx.input.isKeyJustPressed(Input.Keys.SPACE) || input.padConfirm;

        int mx = Gdx.input.getX(), my = h - Gdx.input.getY();
        boolean click = Gdx.input.justTouched();

        batch.begin();
        menuPano.render(batch, w, h);
        font.setColor(Color.WHITE);
        font.draw(batch, "SETTINGS", 0, h - 50, w, Align.center, false);

        float iy = h * 0.74f;
        for (int i = 0; i < SET_COUNT; i++) {
            boolean active = sel == i;
            font.setColor(active ? new Color(0.55f, 0.92f, 1f, 1f) : new Color(0.7f, 0.7f, 0.8f, 1f));
            String val = settingValue(i);
            String line = SET_NAMES[i] + (val.isEmpty() ? "" : "   < " + val + " >");
            font.draw(batch, line, w * 0.28f, iy, w * 0.44f, Align.center, false);
            if (mx >= w * 0.2f && mx <= w * 0.8f && my >= iy - 32 && my <= iy + 6) {
                sel = i;
                if (click) { if (i >= 6 && i <= 11) changeSetting(0); else changeSetting(1); }
            }
            iy -= 42f;
        }

        if (inc) changeSetting(1);
        if (dec) changeSetting(-1);
        if (confirm) { if (sel >= 6 && sel <= 11) changeSetting(0); else changeSetting(1); }

        font.setColor(0.55f, 0.55f, 0.7f, 1f);
        float cy = 30f;
        font.draw(batch, "GAMEPAD: L-STICK MOVE, R-STICK LOOK, A CONFIRM, B BACK", w * 0.1f, cy);
        font.draw(batch, "W/S SELECT, A/D CHANGE, ENTER BIND/CHANGE, ESC SAVE+BACK", w * 0.1f, cy - 24);
        batch.end();
        font.setColor(Color.WHITE);
    }

    private String settingValue(int i) {
        Settings s = Settings.instance;
        switch (i) {
            case 0: return "x" + String.format("%.1f", s.mouseSens);
            case 1: return "x" + String.format("%.1f", s.stickSens);
            case 2: return s.RES[s.resIdx][0] + "x" + s.RES[s.resIdx][1];
            case 3: return s.FPS[s.fpsIdx] == 0 ? "UNLIMITED" : String.valueOf(s.FPS[s.fpsIdx]);
            case 4: return s.vsync ? "ON" : "OFF";
            case 5: return s.fullscreen ? "ON" : "OFF";
            case 6: case 7: case 8: case 9: case 10: case 11:
                return InputController.bindingName(
                        InputController.binding(InputController.Action.values()[i - 6]));
            default: return "";
        }
    }

    private void changeSetting(int dir) {
        Settings s = Settings.instance;
        switch (sel) {
            case 0: s.mouseSens = Settings.clamp(s.mouseSens + dir * 0.1f, 0.2f, 3f); break;
            case 1: s.stickSens = Settings.clamp(s.stickSens + dir * 0.1f, 0.2f, 3f); break;
            case 2: s.resIdx = (s.resIdx + dir + s.RES.length) % s.RES.length; s.apply(); break;
            case 3: s.fpsIdx = (s.fpsIdx + dir + s.FPS.length) % s.FPS.length; s.apply(); break;
            case 4: s.vsync = !s.vsync; s.apply(); break;
            case 5: s.fullscreen = !s.fullscreen; s.apply(); break;
            case 6: case 7: case 8: case 9: case 10: case 11:
                // 6..11 = строки биндингов: ordinal Action = sel - 6 (JUMP, INTERACT, SKIP, FLASHLIGHT, RUN, MENU)
                InputController.bindingAction = sel - 6;
                InputController.bindingDone = false;
                break;
            case 12:
                s.resetGamepad();
                s.save();
                break;
            case 13: s.save(); state = St.MENU; break;
        }
    }

    // ---------- ИГРА ----------

    private void enterPlay() {
        state = St.PLAY;
        try { Gdx.input.setCursorCatched(true); } catch (Throwable ignored) {}
    }

    private void playFrame(float dt, int w, int h) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE) || input.menu) {
            audio.setAmbience(null);
            try { Gdx.input.setCursorCatched(false); } catch (Throwable ignored) {}
            state = St.MENU;
            return;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.R)) { build(); enterPlay(); return; }

        if (toastT > 0f) toastT -= dt;
        animTime += dt;
        core.tick(dt, input.dx, input.dy, input.run, input.flashToggle);
        for (String ev : core.events) audio.event(ev);
        audio.update(dt, core);
        if (input.jump) core.jump();

        if (input.interact) {
            if (core.hidden) {
                core.leaveHide();                       // выйти из шкафа
            } else {
                int li = core.nearestLocker(LevelConfig.f("locker_radius", 1.6f));
                if (li >= 0) {
                    core.enterHide(li);                 // спрятаться в шкаф
                } else if (core.nearestGame(LevelConfig.f("game_radius", 1.8f)) >= 0) {
                    startMini();                        // комната = мини-игра
                    if (state == St.MINIGAME) return;
                } else if (puzzle.nearPanel(core.player[0], core.player[1])) {
                    // терминал в конце уровня: выбор «продолжить / сохранить / сохранить и выйти»
                    choiceSel = 0; savedFlash = 0f;
                    try { Gdx.input.setCursorCatched(false); } catch (Throwable ignored) {}
                    state = St.CHOICE;
                    System.out.println("MB: panel interact -> CHOICE");
                    return;
                } else {
                    int di = core.nearestClosedDoor(LevelConfig.f("door_radius", 1.8f));
                    if (di >= 0) {                      // двери открываются просто кнопкой взаимодействия
                        core.doorsOpen[di] = true;
                        audio.event("door_open");
                    }
                }
            }
        }
        if (core.caught) {
            audio.setAmbience(null);
            state = St.CAUGHT;
            return;
        }

        float cp = (float) Math.cos(input.pitch), sp = (float) Math.sin(input.pitch);
        float dirX = (float) Math.cos(input.yaw) * cp, dirZ = (float) Math.sin(input.yaw) * cp;
        if (core.hidden) {
            // из шкафа смотрим в сторону, откуда пришли (камера — в центре шкафа)
            dirX = core.hideDir[0]; sp = 0f; dirZ = core.hideDir[1];
        }
        // покачивание камеры при ходьбе (лёгкий head-bob)
        float mv = (float) Math.hypot(input.dx, input.dy);
        if (!core.hidden && mv > 0.05f && core.jumpH <= 0.001f) bobT += dt * (input.run ? 10.5f : 7.5f);
        float bobY = core.hidden ? 0f : (float) Math.sin(bobT) * (input.run ? 0.035f : 0.022f);

        camera.position.set(core.player[0], LevelConfig.f("eye_height", 1.6f) + core.jumpH + bobY, core.player[1]);
        camera.direction.set(dirX, sp, dirZ);
        camera.update();

        assets.updateLamps(dt, core);
        assets.updateDoors(dt, core);
        assets.updateShadow(core, core.player[0] + dirX, core.player[1] + dirZ, dt);
        assets.syncItems(core);

        // 3D-сцена идёт в FBO, затем на экран — через пост-шейдер (виньетка/зерно/искажения)
        boolean usePost = postShader != null;
        if (usePost) {
            if (fb == null || fb.getWidth() != w || fb.getHeight() != h) {
                if (fb != null) fb.dispose();
                fb = new FrameBuffer(Pixmap.Format.RGBA8888, w, h, true);
            }
            fb.begin();
            Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        }
        modelBatch.begin(camera);
        modelBatch.render(assets.world, assets.env);
        modelBatch.render(assets.itemsVisible, assets.env);
        for (int i = 0; i < assets.panelsLit.size; i++)   // панель-терминал всегда светится (маяк в конце уровня)
            modelBatch.render(assets.panelsLit.get(i), assets.env);
        for (int i = 0; i < assets.doorLeaves.size; i++)
            modelBatch.render(assets.doorLeaves.get(i), assets.env);
        if (core.hasShadow) {
            if (assets.shadowScene != null) modelBatch.render(assets.shadowScene, assets.env);
            else if (assets.shadowInst != null) modelBatch.render(assets.shadowInst, assets.env);
        }
        modelBatch.end();
        if (usePost) fb.end();

        batch.begin();
        if (usePost) {
            float ins = Math.max(0f, Math.min(1f, (60f - core.sanity) / 60f));
            float pulse = core.shadowChasing ? Math.max(0f, 0.55f + 0.45f * (float) Math.sin(animTime * 7.5f)) : 0f;
            batch.setShader(postShader);
            postShader.setUniformf("u_time", animTime);
            postShader.setUniformf("u_insanity", ins);
            postShader.setUniformf("u_pulse", pulse);
            batch.draw(fb.getColorBufferTexture(), 0, 0, w, h, 0, 0, fb.getWidth(), fb.getHeight(), false, true);
            batch.setShader(null);
        }
        // низкий рассудок — экран темнеет
        if (core.sanity < 40f) {
            float k = 1f - core.sanity / 40f;
            batch.setColor(0f, 0f, 0f, 0.45f * k);
            batch.draw(solid, 0, 0, w, h);
            batch.setColor(1f, 1f, 1f, 1f);
        }
        // спрятался в шкафу — почти чёрный экран с щелями
        if (core.hidden) {
            batch.setColor(0f, 0f, 0f, 0.86f);
            batch.draw(solid, 0, 0, w, h);
            batch.setColor(0.75f, 0.78f, 0.9f, 0.18f);
            batch.draw(solid, w * 0.30f, h * 0.56f, w * 0.40f, 6);
            batch.draw(solid, w * 0.30f, h * 0.62f, w * 0.40f, 6);
            batch.draw(solid, w * 0.30f, h * 0.68f, w * 0.40f, 6);
            batch.setColor(1f, 1f, 1f, 1f);
            font.draw(batch, "HIDDEN  -  [E] LEAVE", 0, h * 0.30f, w, Align.center, false);
        }
        font.draw(batch, "STAMINA " + (int) core.stamina + "%", 20, h - 20);
        font.draw(batch, "SANITY " + (int) core.sanity + "%", 20, h - 46);
        font.draw(batch, "FRAGMENTS " + core.fragmentsCollected + "/" + core.fragmentsTotal, 20, h - 72);
        if (!core.hidden) {
            if (core.nearestLocker(LevelConfig.f("locker_radius", 1.6f)) >= 0)
                font.draw(batch, "HIDE [E]", 0, h * 0.5f, w, Align.center, false);
            else if (core.nearestGame(LevelConfig.f("game_radius", 1.8f)) >= 0)
                font.draw(batch, "PLAY [E]", 0, h * 0.5f, w, Align.center, false);
            else if (puzzle.nearPanel(core.player[0], core.player[1]))
                font.draw(batch, "USE PANEL [E]", 0, h * 0.5f, w, Align.center, false);
            else if (core.nearestClosedDoor(LevelConfig.f("door_radius", 1.8f)) >= 0)
                font.draw(batch, "OPEN DOOR [E]", 0, h * 0.5f, w, Align.center, false);
        }
        if (toastT > 0f) {
            font.setColor(0.55f, 0.92f, 1f, 1f);
            font.draw(batch, toast, 0, h * 0.42f, w, Align.center, false);
            font.setColor(Color.WHITE);
        }
        batch.end();

        // вход в новую локацию — титр с названием
        int z = zoneIndexAt(core.player[0], core.player[1]);
        if (z >= 0 && z != curZone) {
            curZone = z;
            if (!zoneSeen[z]) {
                zoneSeen[z] = true;
                state = St.ZONE;
                zoneTimer = 0f;
                audio.setAmbience("amb_server");   // шум звучит ровно на время титра локации
            }
        }
    }

    private int zoneIndexAt(float x, float y) {
        for (int i = 0; i < ZONE_RECTS.length; i++) {
            int[] r = ZONE_RECTS[i];
            if (x >= r[0] && x <= r[2] + 1 && y >= r[1] && y <= r[3] + 1) return i;
        }
        return -1;
    }

    /** Титр локации: затемнение + название (~2.6 с, ENTER/SPACE — пропустить). */
    private void zoneFrame(float dt, int w, int h) {
        zoneTimer += dt;
        final float T = LevelConfig.f("title_time", 2.6f);
        if (zoneTimer >= T || (zoneTimer > 0.4f && (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)
                || Gdx.input.isKeyJustPressed(Input.Keys.SPACE) || input.padConfirm || input.skip))) {
            audio.setAmbience(null);   // титр закончился — шум стоп
            state = St.PLAY;
            return;
        }
        float a = 1f;
        if (zoneTimer < 0.4f) a = zoneTimer / 0.4f;
        else if (zoneTimer > T - 0.5f) a = (T - zoneTimer) / 0.5f;
        a = Math.max(0f, Math.min(1f, a));
        audio.setAmbienceVolume(0.6f * a);   // шум затихает вместе с титром
        int zi = Math.max(0, Math.min(ZONE_NAMES.length - 1, curZone));
        batch.begin();
        batch.setColor(0.01f, 0.01f, 0.03f, a);
        batch.draw(solid, 0, 0, w, h);
        font.getData().setScale(1.5f);
        font.setColor(0.55f, 0.55f, 0.75f, a);
        font.draw(batch, "LEVEL " + level + "  -  LOCATION " + (zi + 1) + " / " + ZONE_NAMES.length, 0, h * 0.56f, w, Align.center, false);
        font.getData().setScale(3.4f);
        font.setColor(0.85f, 0.9f, 1f, a);
        font.draw(batch, ZONE_NAMES[zi], 0, h * 0.5f, w, Align.center, false);
        font.getData().setScale(1.5f);
        font.setColor(Color.WHITE);
        batch.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    // ---------- МИНИ-ИГРА КОМНАТЫ 1 «Настройка волны» (5 слайдеров + экран с красной волной) ----------

    private void startMini() {
        int zi = zoneIndexAt(core.player[0], core.player[1]);
        if (zi < 0) zi = 0;
        if (zi >= roomSolved.length) zi = roomSolved.length - 1;
        if (roomSolved[zi]) { toast = "THIS ROOM IS ALREADY SOLVED"; toastT = 2.2f; return; }
        if (zi != 0) { toast = "MINI-GAME " + (zi + 1) + " OF 7 - IN DEVELOPMENT"; toastT = 2.2f; return; }
        for (int i = 0; i < WAVE_N; i++) {
            waveVal[i] = 0.5f;
            waveTgt[i] = 0.15f + (float) Math.random() * 0.7f;
        }
        waveSel = 0; waveT = 0f;
        try { Gdx.input.setCursorCatched(false); } catch (Throwable ignored) {}
        state = St.MINIGAME;
        System.out.println("MB: minigame wave start");
    }

    private void miniFrame(float dt, int w, int h) {
        waveT += dt;
        float err = 0f;
        for (int i = 0; i < WAVE_N; i++) err += Math.abs(waveVal[i] - waveTgt[i]);
        err /= WAVE_N;
        float clean = Math.max(0f, Math.min(1f, 1f - err / 0.12f));   // 1 — волна чистая

        if (Gdx.input.isKeyJustPressed(Input.Keys.LEFT) || Gdx.input.isKeyJustPressed(Input.Keys.A) || input.padLeft)
            waveSel = (waveSel + WAVE_N - 1) % WAVE_N;
        if (Gdx.input.isKeyJustPressed(Input.Keys.RIGHT) || Gdx.input.isKeyJustPressed(Input.Keys.D) || input.padRight)
            waveSel = (waveSel + 1) % WAVE_N;
        float dir = 0f;
        if (Gdx.input.isKeyPressed(Input.Keys.UP) || Gdx.input.isKeyPressed(Input.Keys.W)) dir += 1f;
        if (Gdx.input.isKeyPressed(Input.Keys.DOWN) || Gdx.input.isKeyPressed(Input.Keys.S)) dir -= 1f;
        waveVal[waveSel] = Math.max(0f, Math.min(1f, waveVal[waveSel] + dir * dt * 0.6f));
        if (input.padUp) waveVal[waveSel] = Math.min(1f, waveVal[waveSel] + 0.06f);
        if (input.padDown) waveVal[waveSel] = Math.max(0f, waveVal[waveSel] - 0.06f);

        batch.begin();
        batch.setColor(0.015f, 0.015f, 0.03f, 1f);
        batch.draw(solid, 0, 0, w, h);
        batch.setColor(1f, 1f, 1f, 1f);
        font.getData().setScale(1.5f);
        font.setColor(0.55f, 0.55f, 0.75f, 1f);
        font.draw(batch, "ROOM 1 - TUNE THE SIGNAL", 0, h * 0.87f, w, Align.center, false);
        font.setColor(Color.WHITE);

        // корпус панели
        float pw = w * 0.60f, ph = h * 0.52f;
        float px0 = w * 0.5f - pw / 2f, py0 = h * 0.17f;
        batch.setColor(0.11f, 0.075f, 0.05f, 1f);
        batch.draw(solid, px0, py0, pw, ph);
        batch.setColor(1f, 1f, 1f, 1f);

        // 5 слайдеров
        float sh = ph * 0.60f, sy = py0 + ph * 0.22f;
        float sx0 = px0 + pw * 0.07f;
        float step = pw * 0.072f;
        for (int i = 0; i < WAVE_N; i++) {
            float x = sx0 + i * step;
            batch.setColor(0.03f, 0.03f, 0.04f, 1f);
            batch.draw(solid, x, sy, 16, sh);
            batch.setColor(i == waveSel ? 0.55f : 0.26f, i == waveSel ? 0.55f : 0.40f, 0.62f, 1f);
            batch.draw(solid, x, sy, 16, sh * waveVal[i]);
            batch.setColor(0.9f, 0.9f, 0.95f, 1f);
            batch.draw(solid, x - 5, sy + sh * waveVal[i] - 4, 26, 8);
        }

        // экран-осциллограф (красная волна)
        float ex = px0 + pw * 0.50f, ew = pw * 0.44f;
        batch.setColor(0.02f, 0.10f, 0.04f, 1f);
        batch.draw(solid, ex, sy, ew, sh);
        int N = 60;
        float amp = 1f - clean;
        for (int k = 0; k < N; k++) {
            float tx = k / (float) N;
            float sig = (float) Math.sin(tx * 18f + waveT * 5f) * 0.55f;
            float chaos = (float) (Math.random() * 2f - 1f) * 1.1f * amp;
            float vy = sig * clean + chaos * (0.3f + 0.7f * amp);
            float yy = sy + sh * 0.5f + vy * sh * 0.30f;
            float xx = ex + tx * ew;
            batch.setColor(0.9f, 0.15f, 0.15f, 1f);
            batch.draw(solid, xx, yy - 1.5f, 5, 3);
        }
        batch.setColor(1f, 1f, 1f, 1f);
        font.setColor(0.55f, 0.8f, 0.6f, 1f);
        font.draw(batch, "A/D - SELECT    W/S - TUNE    ESC - BACK", 0, h * 0.09f, w, Align.center, false);
        font.setColor(Color.WHITE);
        batch.end();

        if (err < 0.012f) {
            roomSolved[0] = true;
            audio.event("fragment");
            toast = "SIGNAL LOCKED  (1/7)";
            toastT = 2.5f;
            System.out.println("MB: minigame wave solved");
            try { Gdx.input.setCursorCatched(true); } catch (Throwable ignored) {}
            state = St.PLAY;
            return;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE) || input.padBack) {
            try { Gdx.input.setCursorCatched(true); } catch (Throwable ignored) {}
            state = St.PLAY;
        }
    }

    // ---------- ПАНЕЛЬ-ТЕРМИНАЛ: выбор в конце уровня ----------

    private static final String[] CHOICE_NAMES = { "CONTINUE", "SAVE", "SAVE AND EXIT" };

    private void choiceFrame(float dt, int w, int h) {
        if (savedFlash > 0f) savedFlash -= dt;
        int mx = Gdx.input.getX(), my = h - Gdx.input.getY();
        boolean click = Gdx.input.justTouched();
        float bw = 360f, bh = 64f;
        float bx = w / 2f - bw / 2f;
        float by0 = h * 0.30f;

        batch.begin();
        batch.setColor(0.01f, 0.01f, 0.03f, 1f);
        batch.draw(solid, 0, 0, w, h);
        batch.setColor(1f, 1f, 1f, 1f);
        font.getData().setScale(1.5f);
        font.setColor(0.55f, 0.55f, 0.75f, 1f);
        font.draw(batch, "FRAGMENT " + level + " COMPLETE", 0, h * 0.70f, w, Align.center, false);
        font.setColor(Color.WHITE);
        for (int i = 0; i < 3; i++) {
            float y = by0 + (2 - i) * (bh + 20f);
            boolean hov = mx >= bx && mx <= bx + bw && my >= y && my <= y + bh;
            if (hov) choiceSel = i;
            boolean active = hov || choiceSel == i;
            drawTv(bx, y, bw, bh, active);
            font.setColor(active ? new Color(0.55f, 0.92f, 1f, 1f) : new Color(0.7f, 0.7f, 0.8f, 1f));
            font.draw(batch, CHOICE_NAMES[i], bx, y + bh / 2f + 12f, bw, Align.center, false);
            if (hov && click) { System.out.println("MB: choice by click i=" + i + " mx=" + mx + " my=" + my); choiceActivate(i); batch.end(); return; }
        }
        if (savedFlash > 0f) {
            font.setColor(0.55f, 1f, 0.7f, 1f);
            font.draw(batch, "SAVED", 0, h * 0.20f, w, Align.center, false);
        }
        font.setColor(Color.WHITE);
        batch.end();

        if (Gdx.input.isKeyJustPressed(Input.Keys.UP) || Gdx.input.isKeyJustPressed(Input.Keys.W) || input.padUp)
            choiceSel = (choiceSel + 2) % 3;
        if (Gdx.input.isKeyJustPressed(Input.Keys.DOWN) || Gdx.input.isKeyJustPressed(Input.Keys.S) || input.padDown)
            choiceSel = (choiceSel + 1) % 3;
        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) || Gdx.input.isKeyJustPressed(Input.Keys.SPACE) || input.padConfirm) {
            System.out.println("MB: choice by confirm key (ENTER=" + Gdx.input.isKeyJustPressed(Input.Keys.ENTER)
                    + " SPACE=" + Gdx.input.isKeyJustPressed(Input.Keys.SPACE) + " pad=" + input.padConfirm + ")");
            choiceActivate(choiceSel);
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE) || input.padBack) {
            try { Gdx.input.setCursorCatched(true); } catch (Throwable ignored) {}
            state = St.PLAY;   // вернуться к игре, ничего не меняя
        }
    }

    private void choiceActivate(int i) {
        System.out.println("MB: choiceActivate " + (i >= 0 && i < CHOICE_NAMES.length ? CHOICE_NAMES[i] : String.valueOf(i)) + " level=" + level);
        if (i == 0) {                            // CONTINUE — следующий фрагмент (на последнем — финал)
            if (level < MAX_LEVEL) { loadLevel(level + 1); enterPlay(); }
            else { core.win = true; audio.setAmbience(null); state = St.WIN; }
        } else if (i == 1) {                     // SAVE — сохранить и остаться
            SaveGame.save(Math.min(MAX_LEVEL, level + 1));
            savedFlash = 1.8f;
        } else {                                 // SAVE AND EXIT — сохранить и выйти в меню
            SaveGame.save(Math.min(MAX_LEVEL, level + 1));
            audio.setAmbience(null);
            try { Gdx.input.setCursorCatched(false); } catch (Throwable ignored) {}
            state = St.MENU;
        }
    }

    private boolean anyKey() {
        if (Gdx.input.justTouched()) return true;
        int[] keys = {Input.Keys.W, Input.Keys.A, Input.Keys.S, Input.Keys.D, Input.Keys.E,
                Input.Keys.SPACE, Input.Keys.ENTER, Input.Keys.F};
        for (int k : keys) if (Gdx.input.isKeyJustPressed(k)) return true;
        return false;
    }

    private PanoramaNode pano(int i) {
        if (panos[i] == null) panos[i] = new PanoramaNode(PANOS[i]);
        return panos[i];
    }

    @Override public void resize(int width, int height) {
        if (camera != null) { camera.viewportWidth = width; camera.viewportHeight = height; camera.update(); }
        if (batch != null) batch.getProjectionMatrix().setToOrtho2D(0, 0, width, height);
    }

    @Override public void dispose() {
        if (fb != null) fb.dispose();
        if (postShader != null) postShader.dispose();
        if (modelBatch != null) modelBatch.dispose();
        if (batch != null) batch.dispose();
        if (font != null) font.dispose();
        if (solid != null) solid.dispose();
        if (assets != null) assets.dispose();
        if (audio != null) audio.dispose();
        if (menuPano != null) menuPano.dispose();
        for (PanoramaNode p : panos) if (p != null) p.dispose();
    }
}
