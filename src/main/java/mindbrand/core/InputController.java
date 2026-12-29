package mindbrand.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.controllers.Controller;
import com.badlogic.gdx.controllers.ControllerAdapter;
import com.badlogic.gdx.controllers.Controllers;

import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * Ввод: клавиатура + мышь + геймпад (SDL-раскладка: PS / Xbox / любой совместимый).
 *
 * Все игровые действия — таблица Action → биндинг. Биндинг — это кнопка (0..99, порядок SDL/Jamepad:
 * 0 — Cross/A, 1 — Circle/B, 2 — Square/X, 3 — Triangle/Y, 6 — START, 11..14 — D-pad) или
 * ось-триггер (100+n: 104 — L2, 105 — R2). Биндинг меняется в настройках (SETTINGS → PAD: …):
 * нажми кнопку или триггер.
 *
 * Раскладка по умолчанию — как на PS-контроллере:
 *   КРЕСТ (Cross/A)        → JUMP        прыжок
 *   КВАДРАТ (Square/X)     → INTERACT    взаимодействие (панель, шкаф, подбор)
 *   КРУГ (Circle/B)        → SKIP        пропустить заставку/титр локации
 *   ТРЕУГОЛЬНИК (Triangle) → FLASHLIGHT  фонарик
 *   R2 (ось 5)             → RUN         бег (удержание)
 *   START                   → MENU        меню/пауза
 * В меню: Cross — подтвердить, Circle — назад (фиксировано, не привязано к действиям).
 * Клавиатура работает параллельно: WASD, мышь, E, F, SHIFT, SPACE (прыжок), ESC.
 */
public class InputController {
    public enum Action { JUMP, INTERACT, SKIP, FLASHLIGHT, RUN, MENU }

    /** Подписи строк для экрана настроек (индекс = ordinal Action). */
    public static final String[] ACTION_LABELS = {
            "PAD: JUMP", "PAD: INTERACT", "PAD: SKIP CUTSCENE", "PAD: FLASHLIGHT", "PAD: RUN (HOLD)", "PAD: MENU" };

    /** Биндинг — ось: AXIS_BASE + номер оси (0/1 — левый стик, 2/3 — правый, 4 — L2, 5 — R2). */
    public static final int AXIS_BASE = 100;

    // ---------- состояние текущего кадра ----------
    public float dx, dy;          // направление движения в мировых осях (уже с учётом yaw)
    public float yaw = 0f, pitch = 0f;
    public boolean run;           // бег (удержание)
    public boolean jump;          // прыжок (фронт нажатия)
    public boolean interact;      // взаимодействие (фронт)
    public boolean flashToggle;   // фонарик вкл/выкл (фронт)
    public boolean skip;          // пропустить заставку/титр (фронт)
    public boolean menu;          // пауза/меню (фронт)

    // навигация по меню (фиксированные кнопки: Cross — подтвердить, Circle — назад, D-pad/стик)
    public boolean padConfirm, padBack;
    public boolean padUp, padDown, padLeft, padRight;

    // ---------- переназначение кнопок (настройки) ----------
    public static int bindingAction = -1;   // ordinal Action, для которого ждём нажатие; -1 — выкл
    public static boolean bindingDone = false;
    public static int bindingCaptured = -1;

    private Controller pad;
    private final ArrayDeque<Integer> btnQueue = new ArrayDeque<>();
    private final float[] axisIdle = new float[8];      // значение оси в покое (триггеры: 0 или -1 — зависит от пада)
    private final boolean[] axisIdleSet = new boolean[8];

    private boolean pJump, pInteract, pFlash, pSkip, pMenu, pBack, pConfirm;
    private float navTimer = 0f;

    private static final float DEAD = 0.15f;
    private static final float PITCH_LIMIT = 1.35f;   // ~77 градусов вверх/вниз
    private static final float MOUSE_SENS = LevelConfig.f("look_mouse", 0.0022f);
    private static final float STICK_SENS = LevelConfig.f("look_stick", 2.6f);
    private static final float NAV_REPEAT = 0.3f;
    private static final float AXIS_ON = 0.5f;        // порог триггера: отклонение от покоя

    private float fx(float v) { return Math.abs(v) < DEAD ? 0f : v; }

    public InputController() {
        try {
            Controllers.addListener(new ControllerAdapter() {
                @Override public void connected(Controller c) {
                    pad = c;
                    java.util.Arrays.fill(axisIdleSet, false);
                    captureIdle(c);
                    System.out.println("MB: controller connected: " + c.getName());
                }
                @Override public void disconnected(Controller c) {
                    if (c == pad) { pad = null; java.util.Arrays.fill(axisIdleSet, false); }
                }
                @Override public boolean buttonDown(Controller c, int code) {
                    synchronized (btnQueue) { btnQueue.add(code); }
                    return false;
                }
            });
            if (Controllers.getControllers().size > 0) {
                pad = Controllers.getControllers().first();
                captureIdle(pad);
                System.out.println("MB: pad at start: " + pad.getName());
            } else {
                System.out.println("MB: no pad at start");
            }
        } catch (Throwable ignored) {}
    }

    // ---------- биндинги: таблица Action → кнопка/ось ----------

    /** Биндинг по умолчанию — PS-раскладка: крест прыжок, квадрат взаимодействие, круг скип, треугольник фонарик, R2 бег, START меню. */
    public static int defaultBinding(Action a) {
        switch (a) {
            case JUMP: return 0;               // Крест (Cross / A)
            case INTERACT: return 2;           // Квадрат (Square / X)
            case SKIP: return 1;               // Круг (Circle / B)
            case FLASHLIGHT: return 3;         // Треугольник (Triangle / Y)
            case RUN: return AXIS_BASE + 5;    // R2 (ось 5)
            default: return 6;                 // START (Options)
        }
    }

    /** Текущий биндинг действия (из настроек). */
    public static int binding(Action a) {
        Settings s = Settings.instance;
        switch (a) {
            case JUMP: return s.gpJump;
            case INTERACT: return s.gpInteract;
            case SKIP: return s.gpSkip;
            case FLASHLIGHT: return s.gpFlash;
            case RUN: return s.gpRun;
            default: return s.gpMenu;
        }
    }

    private static void setBinding(Action a, int code) {
        Settings s = Settings.instance;
        switch (a) {
            case JUMP: s.gpJump = code; break;
            case INTERACT: s.gpInteract = code; break;
            case SKIP: s.gpSkip = code; break;
            case FLASHLIGHT: s.gpFlash = code; break;
            case RUN: s.gpRun = code; break;
            case MENU: s.gpMenu = code; break;
        }
        s.save();
        System.out.println("MB: bound " + a + " -> " + bindingName(code));
    }

    /** Человеческое имя биндинга (для экрана настроек). */
    public static String bindingName(int code) {
        if (code >= AXIS_BASE) {
            switch (code - AXIS_BASE) {
                case 0: return "L-STICK X";
                case 1: return "L-STICK Y";
                case 2: return "R-STICK X";
                case 3: return "R-STICK Y";
                case 4: return "L2";
                case 5: return "R2";
                default: return "AXIS " + (code - AXIS_BASE);
            }
        }
        switch (code) {
            case 0: return "CROSS (A)";
            case 1: return "CIRCLE (B)";
            case 2: return "SQUARE (X)";
            case 3: return "TRIANGLE (Y)";
            case 4: return "SHARE (BACK)";
            case 5: return "GUIDE";
            case 6: return "START";
            case 7: return "L3";
            case 8: return "R3";
            case 9: return "L1";
            case 10: return "R1";
            case 11: return "D-PAD UP";
            case 12: return "D-PAD DOWN";
            case 13: return "D-PAD LEFT";
            case 14: return "D-PAD RIGHT";
            default: return "BTN " + code;
        }
    }

    private Controller current() {
        if (pad == null) {
            try {
                if (Controllers.getControllers().size > 0) pad = Controllers.getControllers().first();
            } catch (Throwable ignored) {}
        }
        return pad;
    }

    /** Запоминает «покой» осей при первом обращении: триггеры у разных падов в покое 0 или -1. */
    private void captureIdle(Controller c) {
        if (c == null) return;
        for (int i = 0; i < 6; i++) {
            if (axisIdleSet[i]) continue;
            try { axisIdle[i] = c.getAxis(i); axisIdleSet[i] = true; } catch (Throwable ignored) {}
        }
    }

    /** Нажато ли действие: кнопка или триггер (порог — отклонение оси от покоя). */
    private boolean held(Controller c, int bind) {
        if (c == null || bind < 0) return false;
        try {
            if (bind >= AXIS_BASE) {
                int ax = bind - AXIS_BASE;
                if (ax < 0 || ax >= 6) return false;
                float idle = axisIdleSet[ax] ? axisIdle[ax] : 0f;
                return Math.abs(c.getAxis(ax) - idle) > AXIS_ON;
            }
            return c.getButton(bind);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public void update() {
        jump = false; interact = false; flashToggle = false; skip = false; menu = false;
        padConfirm = false; padBack = false;
        padUp = false; padDown = false; padLeft = false; padRight = false;

        Settings s = Settings.instance;
        Controller c = current();
        captureIdle(c);

        // ---- режим переназначения: ждём нажатие кнопки или триггера ----
        if (bindingAction >= 0) {
            Integer cap = null;
            synchronized (btnQueue) {
                Iterator<Integer> it = btnQueue.iterator();
                if (it.hasNext()) cap = it.next();
                btnQueue.clear();
            }
            if (cap == null && c != null) {
                try {
                    for (int ax = 4; ax <= 5; ax++) {   // триггеры L2/R2 биндятся как ось
                        float idle = axisIdleSet[ax] ? axisIdle[ax] : 0f;
                        if (Math.abs(c.getAxis(ax) - idle) > AXIS_ON) { cap = AXIS_BASE + ax; break; }
                    }
                } catch (Throwable ignored) {}
            }
            if (cap != null) {
                Action[] all = Action.values();
                setBinding(all[Math.max(0, Math.min(all.length - 1, bindingAction))], cap);
                bindingCaptured = cap;
                bindingAction = -1;
                bindingDone = true;
            }
            dx = 0; dy = 0;
            return;
        }

        // камера: мышь + правый стик (ось 2 — влево/вправо, ось 3 — вверх/вниз)
        // (при дев-телепорте MB_AT взгляд заморожен — чтобы курсор не сбивал yaw)
        if (System.getenv("MB_AT") == null) {
            yaw += Gdx.input.getDeltaX() * MOUSE_SENS * s.mouseSens;
            pitch -= Gdx.input.getDeltaY() * MOUSE_SENS * s.mouseSens;
            if (c != null) {
                try {
                    yaw += fx(c.getAxis(2)) * STICK_SENS * s.stickSens * Gdx.graphics.getDeltaTime();
                    pitch -= fx(c.getAxis(3)) * STICK_SENS * s.stickSens * Gdx.graphics.getDeltaTime();
                } catch (Throwable ignored) {}
            }
        }
        pitch = Math.max(-PITCH_LIMIT, Math.min(PITCH_LIMIT, pitch));

        // ходьба: WASD + левый стик
        float mx = 0, my = 0;
        if (Gdx.input.isKeyPressed(Input.Keys.W)) my += 1;
        if (Gdx.input.isKeyPressed(Input.Keys.S)) my -= 1;
        if (Gdx.input.isKeyPressed(Input.Keys.A)) mx -= 1;
        if (Gdx.input.isKeyPressed(Input.Keys.D)) mx += 1;
        if (c != null) {
            try {
                mx += fx(c.getAxis(0));
                my -= fx(c.getAxis(1));
            } catch (Throwable ignored) {}
        }
        float len = (float) Math.hypot(mx, my);
        if (len > 1f) { mx /= len; my /= len; }
        float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
        dx = cos * my - sin * mx;
        dy = sin * my + cos * mx;

        // ---- действия: клавиатура + биндинги геймпада ----
        boolean nowJump = Gdx.input.isKeyJustPressed(Input.Keys.SPACE);
        boolean nowInteract = Gdx.input.isKeyJustPressed(Input.Keys.E);
        boolean nowFlash = Gdx.input.isKeyJustPressed(Input.Keys.F);
        boolean holdRun = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
        boolean nowSkip = false, nowMenu = false, nowBack = false, nowConfirm = false;
        if (c != null) {
            try {
                nowJump |= held(c, s.gpJump);
                nowInteract |= held(c, s.gpInteract);
                nowSkip |= held(c, s.gpSkip);
                nowFlash |= held(c, s.gpFlash);
                holdRun |= held(c, s.gpRun);
                nowMenu |= held(c, s.gpMenu);
                nowBack = c.getButton(1);      // Circle — «назад» в меню
                nowConfirm = c.getButton(0);   // Cross — «подтвердить» в меню
                // крестовина (SDL/Jamepad): 11 вверх, 12 вниз, 13 влево, 14 вправо
                padUp |= c.getButton(11);
                padDown |= c.getButton(12);
                padLeft |= c.getButton(13);
                padRight |= c.getButton(14);
            } catch (Throwable ignored) {}
        }
        run = holdRun;

        jump = nowJump && !pJump; pJump = nowJump;
        interact = nowInteract && !pInteract; pInteract = nowInteract;
        flashToggle = nowFlash && !pFlash; pFlash = nowFlash;
        skip = nowSkip && !pSkip; pSkip = nowSkip;
        menu = nowMenu && !pMenu; pMenu = nowMenu;
        padBack = nowBack && !pBack; pBack = nowBack;
        padConfirm = nowConfirm && !pConfirm; pConfirm = nowConfirm;

        // навигация левым стиком с задержкой повтора
        float navX = 0, navY = 0;
        if (c != null) {
            try { navX = fx(c.getAxis(0)); navY = -fx(c.getAxis(1)); }
            catch (Throwable ignored) {}
        }
        navTimer -= Gdx.graphics.getDeltaTime();
        if (navTimer <= 0f && (Math.abs(navX) > 0.6f || Math.abs(navY) > 0.6f)) {
            navTimer = NAV_REPEAT;
            if (navY > 0.6f) padUp = true;
            if (navY < -0.6f) padDown = true;
            if (navX < -0.6f) padLeft = true;
            if (navX > 0.6f) padRight = true;
        }
    }
}
