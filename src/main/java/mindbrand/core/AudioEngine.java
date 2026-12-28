package mindbrand.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectSet;

/** Звук: эмбиент-луп, разовые события и атмосферный слой (шаги Тени, сердцебиение, скрипы). */
public class AudioEngine {
    private Music amb;
    private String ambName;
    private final ObjectMap<String, Sound> sounds = new ObjectMap<>();
    private final ObjectSet<String> missing = new ObjectSet<>();

    // атмосферный слой (update вызывается каждый кадр игры)
    private float stepTimer = 0f, heartTimer = 0f, creakTimer = 9f, glitchTimer = 15f;
    private boolean wasChasing = false;

    public void setAmbience(String name) {
        if (name == null) {
            if (amb != null) { amb.stop(); amb.dispose(); amb = null; ambName = null; }
            return;
        }
        if (name.equals(ambName) && amb != null) return;
        if (amb != null) { amb.stop(); amb.dispose(); amb = null; }
        try {
            amb = Gdx.audio.newMusic(Gdx.files.internal("audio/" + name + ".wav"));
            amb.setLooping(true);
            amb.setVolume(0.6f);
            amb.play();
            ambName = name;
        } catch (Throwable e) {
            System.out.println("MB: ambience not found: " + name);
            amb = null;
            ambName = null;
        }
    }

    public void setAmbienceVolume(float v) {
        if (amb != null) amb.setVolume(Math.max(0f, Math.min(1f, v)));
    }

    public void event(String name) {
        if (missing.contains(name)) return;
        Sound s = sounds.get(name);
        if (s == null) {
            try {
                s = Gdx.audio.newSound(Gdx.files.internal("audio/" + name + ".wav"));
                sounds.put(name, s);
            } catch (Throwable e) {
                missing.add(name);
                System.out.println("MB: sfx not found: " + name);
                return;
            }
        }
        s.play();
    }

    private void play(String name, float vol, float pitch) {
        if (missing.contains(name)) return;
        Sound s = sounds.get(name);
        if (s == null) {
            try {
                s = Gdx.audio.newSound(Gdx.files.internal("audio/" + name + ".wav"));
                sounds.put(name, s);
            } catch (Throwable e) {
                missing.add(name);
                System.out.println("MB: sfx not found: " + name);
                return;
            }
        }
        s.play(Math.max(0f, Math.min(1f, vol)), Math.max(0.5f, Math.min(2f, pitch)), 0f);
    }

    /**
     * Атмосферный слой звука (вызывать каждый кадр PLAY):
     *  - шаги Тени: слышно тем громче, чем она ближе (даже когда прячешься в шкафу);
     *  - сердцебиение: в погоне или при низком рассудке;
     *  - стинг при начале погони;
     *  - случайные скрипы дома (чаще при низком рассудке) и «глитч» на грани.
     */
    public void update(float dt, GameCore core) {
        if (core == null || core.caught || core.win) { wasChasing = false; return; }

        if (core.shadowChasing && !wasChasing) play("sting_shadow", 0.55f, 1f);
        wasChasing = core.shadowChasing;

        if (core.hasShadow) {
            float d = core.shadowRealDist;
            if (d < 16f && core.shadowMoving) {
                stepTimer -= dt;
                if (stepTimer <= 0f) {
                    float vol = Math.max(0.08f, 0.85f * (1f - d / 16f));
                    play("shadow_step", vol, core.shadowChasing ? 1.15f : 0.95f);
                    stepTimer = core.shadowChasing ? 0.40f : 0.66f;
                }
            } else {
                stepTimer = 0f;
            }
            float danger = 0f;
            if (core.shadowChasing) danger = 1f;
            else if (core.sanity < 40f) danger = 0.35f + 0.65f * (1f - core.sanity / 40f);
            if (danger > 0.05f) {
                heartTimer -= dt;
                if (heartTimer <= 0f) {
                    play("heartbeat", 0.35f + 0.45f * danger, 1f);
                    heartTimer = 0.62f + 0.5f * (1f - danger);
                }
            }
        }

        // случайные скрипы дома
        creakTimer -= dt;
        if (creakTimer <= 0f) {
            play("creak" + (1 + (int) (Math.random() * 3)),
                    0.25f + 0.30f * (float) Math.random(), 0.85f + 0.30f * (float) Math.random());
            creakTimer = 7f + 10f * (float) Math.random() - (core.sanity < 40f ? 4f : 0f);
        }

        // «глитч» на грани рассудка
        if (core.sanity < 25f) {
            glitchTimer -= dt;
            if (glitchTimer <= 0f) {
                play("glitch", 0.35f, 1f);
                glitchTimer = 5f + 8f * (float) Math.random();
            }
        }
    }

    public void dispose() {
        setAmbience(null);
        for (Sound s : sounds.values()) s.dispose();
        sounds.clear();
    }
}
