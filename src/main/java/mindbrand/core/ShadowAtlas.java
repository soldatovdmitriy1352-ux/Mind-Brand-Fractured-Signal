package mindbrand.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;

/** Builds a shadow Animation<TextureRegion> from a generated atlas. */
public class ShadowAtlas {

    public static Animation<TextureRegion> load(String atlasPath, float frameDuration) {
        try {
            TextureAtlas atlas = new TextureAtlas(Gdx.files.internal(atlasPath));
            return new Animation<>(frameDuration, atlas.getRegions());
        } catch (Exception e) {
            System.out.println("[shadow] atlas " + atlasPath + " not found, fallback to flat square");
            return null;
        }
    }
}
