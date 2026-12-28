package mindbrand.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** Панорама со скроллом мышью. Отсутствующий файл заменяется тёмной заглушкой. */
public class PanoramaNode {
    public final Texture tex;
    private float offset = 0f;

    public PanoramaNode(String path) {
        Texture t;
        try {
            t = new Texture(Gdx.files.internal(path));
        } catch (Throwable e) {
            System.out.println("MB: panorama not found, using placeholder: " + path);
            Pixmap pm = new Pixmap(4, 4, Pixmap.Format.RGBA8888);
            pm.setColor(0.05f, 0.04f, 0.09f, 1f);
            pm.fill();
            t = new Texture(pm);
            pm.dispose();
        }
        this.tex = t;
        tex.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.ClampToEdge);
    }

    public PanoramaNode(Texture texture) {
        this.tex = texture;
        tex.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.ClampToEdge);
    }

    public void update(float dt, float scrollDx) {
        offset -= scrollDx * 0.0006f;
        if (offset < -0.75f) offset = -0.75f;
        if (offset > 0.75f) offset = 0.75f;
    }

    public void render(SpriteBatch batch, int w, int h) { render(batch, w, h, 1f); }

    public void render(SpriteBatch batch, int w, int h, float alpha) {
        float k = (float) tex.getHeight() / tex.getWidth();
        float dw = w * 1.6f, dh = dw * k;
        if (dh < h * 1.6f) { dh = h * 1.6f; dw = dh / k; }
        float x = (w - dw) / 2f + offset * w;
        float y = (h - dh) / 2f;
        batch.setColor(1f, 1f, 1f, alpha);
        batch.draw(tex, x, y, dw, dh);
        batch.setColor(1f, 1f, 1f, 1f);
    }

    public void dispose() { tex.dispose(); }
}
