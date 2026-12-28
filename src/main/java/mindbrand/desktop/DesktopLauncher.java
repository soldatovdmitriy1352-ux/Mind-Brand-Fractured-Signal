package mindbrand.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import mindbrand.core.MindBrand3D;

public class DesktopLauncher {
    public static void main(String[] arg) {
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Mind Brand: Fractured Signal 0.8.1");
        config.setWindowedMode(1280, 720);
        config.setIdleFPS(60);
        config.useVsync(true);
        new Lwjgl3Application(new MindBrand3D(), config);
    }
}
