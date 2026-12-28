package mindbrand.core;

import com.badlogic.gdx.Gdx;

/**
 * Сохранение прогресса: номер фрагмента, с которого продолжить (mb_save.cfg рядом с игрой).
 * Пишется панелью-терминалом в конце уровня: «сохранить» / «сохранить и выйти».
 */
public class SaveGame {
    private static final String FILE = "mb_save.cfg";

    public static void save(int nextLevel) {
        try {
            Gdx.files.local(FILE).writeString(String.valueOf(nextLevel), false);
            System.out.println("MB: saved next level = " + nextLevel);
        } catch (Throwable t) {
            System.out.println("MB: save failed: " + t);
        }
    }

    /** Следующий фрагмент из сохранения (1 — сохранения нет). */
    public static int load() {
        try {
            return Integer.parseInt(Gdx.files.local(FILE).readString().trim());
        } catch (Throwable t) {
            return 1;
        }
    }
}
