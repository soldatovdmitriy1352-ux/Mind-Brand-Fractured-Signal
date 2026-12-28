package mindbrand.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Чистые тесты маппинга имён видео: без Gdx, запускаются всегда. */
class VideoEngineTest {

    @Test
    void pathOfMapsIdsToWebm() {
        assertEquals("video/v00.webm", VideoEngine.pathOf("V00"));
        assertEquals("video/v05.webm", VideoEngine.pathOf("V05"));
        assertEquals("video/v11.webm", VideoEngine.pathOf("V11"));
        assertEquals("video/v03.webm", VideoEngine.pathOf("V03"));
    }

    @Test
    void pathOfIsCaseInsensitive() {
        assertEquals("video/v05.webm", VideoEngine.pathOf("v05"));
    }

    @Test
    void allScreenVideosDeclared() {
        assertNotNull(VideoEngine.pathOf("V00"), "фон меню");
        assertNotNull(VideoEngine.pathOf("V05"), "кат-сцена отслоения памяти");
        assertNotNull(VideoEngine.pathOf("V11"), "кат-сцена Разрыва");
    }
}
