package mindbrand.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Attribute;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute;
import com.badlogic.gdx.graphics.g3d.environment.PointLight;
import com.badlogic.gdx.graphics.g3d.environment.SpotLight;
import com.badlogic.gdx.graphics.g3d.model.Animation;
import com.badlogic.gdx.graphics.g3d.utils.AnimationController;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

import net.mgsx.gltf.loaders.glb.GLBLoader;
import net.mgsx.gltf.scene3d.attributes.PBRColorAttribute;
import net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute;
import net.mgsx.gltf.scene3d.scene.Scene;
import net.mgsx.gltf.scene3d.scene.SceneAsset;

/**
 * 3D-ассеты локации. glb-сцена (если есть) + процедурные боксы как фолбэк.
 * Динамика (предметы, панели, дверь, Тень) строится всегда — на неё завязана логика игры.
 * ВАЖНО: материалы создаются только через настоящие PBR-фабрики
 * (createBaseColorTexture/createBaseColorFactor), а не через унаследованные
 * статические createDiffuse/createEmissive — те возвращают обычные атрибуты,
 * от которых PBR-шейдер падает с ClassCastException.
 */
public class Assets3D implements Disposable {

    // instance-поля (не static): при смене уровня конфиг перечитывается (LevelConfig.load)
    private final float CELL = LevelConfig.f("cell", 1.0f);
    private final float WALL_H = LevelConfig.f("wall_h", 2.2f);
    private static final float PICKUP_R = 0.7f;

    public final Environment env = new Environment();
    public final Array<ModelInstance> world = new Array<>();
    public final Array<ModelInstance> itemsVisible = new Array<>();
    public final Array<ModelInstance> panelsLit = new Array<>();
    public final Array<ModelInstance> panelsOff = new Array<>();

    // Анимированные двери: полотна по map.doors (гейты, последняя — выход), открываются поворотом на петле
    public final Array<ModelInstance> doorLeaves = new Array<>();
    private float[] doorK = new float[0];           // 0..1 — насколько открыта (плавно)
    private boolean[] doorAlongX = new boolean[0];  // проход вдоль X → полотно поперёк (широкое по Z)
    private static final float DOOR_H = 2.08f;      // высота полотна = пропорции текстуры двери (512×1066)
    public ModelInstance shadowInst;

    // Анимированная Тень (Mixamo «Drunk Walk», models/shadow_walk.glb)
    public Scene shadowScene;
    private SceneAsset shadowAsset;
    private AnimationController shadowAnim;
    private String shadowAnimId;
    private float shadowYaw = 0f;   // сглаженный поворот модели

    private final Array<Model> models = new Array<>();
    private final Array<Texture> textures = new Array<>();
    private SceneAsset gltfAsset;
    private final TileMap map;
    private final boolean glbLoaded;

    // Свет в игре — только потолочные лампы 'L' (факел игрока и фонарик убраны по решению: так атмосфернее)

    // Потолочные лампы 'L' из карты: тёплый PointLight + мерцание
    private final Array<PointLight> lampLights = new Array<>();
    private float[] lampBaseI = new float[0];
    private float[] lampOff = new float[0];
    private float[] lampNext = new float[0];
    private float lampTime = 0f;

    private static class ItemRef {
        ModelInstance inst; char type; float x, y; boolean taken;
    }
    private final Array<ItemRef> items = new Array<>();

    public Assets3D(TileMap map, String levelGlb) {
        this.map = map;

        // почти полная тьма: только силуэты читаются (основной свет — лампы)
        env.set(new ColorAttribute(ColorAttribute.AmbientLight, 0.06f, 0.055f, 0.075f, 1f));
        try {
            Texture brdf = new Texture(Gdx.files.classpath("net/mgsx/gltf/shaders/brdfLUT.png"));
            env.set(new PBRTextureAttribute(PBRTextureAttribute.BRDFLUTTexture, brdf));
            textures.add(brdf);
        } catch (Throwable t) {
            System.out.println("MB: brdfLUT not found, scene may be dark");
        }

        boolean loaded = false;
        try {
            gltfAsset = new GLBLoader().load(Gdx.files.internal(levelGlb));
            sanitizeMaterials(gltfAsset.scene.model);
            upgradeMaterialTextures(gltfAsset.scene.model);
            world.add(new ModelInstance(gltfAsset.scene.model));
            loaded = true;
            System.out.println("MB: gltf scene loaded, nodes=" + gltfAsset.scene.model.nodes.size);
        } catch (Throwable e) {
            System.out.println("MB: gltf load failed: " + e.getMessage());
        }
        glbLoaded = loaded;

        if (!glbLoaded) buildStaticFallback();
        buildDynamics();
        buildLamps();
        loadShadowModel();

        System.out.println("MB: READY, instances=" + world.size);
    }

    /** Анимированная модель Тени из models/shadow_walk.glb (Mixamo, ходьба, зациклена). */
    private void loadShadowModel() {
        try {
            shadowAsset = new GLBLoader().load(Gdx.files.internal("models/shadow_walk.glb"));
            sanitizeMaterials(shadowAsset.scene.model);
            upgradeMaterialTextures(shadowAsset.scene.model);
            shadowScene = new Scene(shadowAsset.scene);
            Array<Animation> anims = shadowScene.modelInstance.animations;
            if (anims.size == 0 && shadowAsset.animations != null) anims.addAll(shadowAsset.animations);
            if (anims.size > 0) {
                shadowAnimId = anims.first().id;
                shadowAnim = shadowScene.animationController != null
                        ? shadowScene.animationController : new AnimationController(shadowScene.modelInstance);
                shadowAnim.setAnimation(shadowAnimId, -1);
            }
            shadowScene.modelInstance.transform.setToTranslation(
                    (map.shadowX + 0.5f) * CELL, 0f, (map.shadowY + 0.5f) * CELL);
            System.out.println("MB: shadow model loaded: anims=" + anims.size + " id=" + shadowAnimId);
        } catch (Throwable e) {
            System.out.println("MB: shadow model not loaded: " + e);
            shadowScene = null;
        }
    }

    /** Страховка для glb: превращает стандартные текстурные атрибуты в PBR. */
    private void sanitizeMaterials(Model model) {
        for (Material m : model.materials) {
            Array<Attribute> bad = new Array<>();
            for (Attribute a : m)
                if (a instanceof TextureAttribute && !(a instanceof PBRTextureAttribute)) bad.add(a);
            for (Attribute a : bad) {
                TextureAttribute ta = (TextureAttribute) a;
                m.remove(a.type);
                if (a.type == TextureAttribute.Diffuse)
                    m.set(PBRTextureAttribute.createBaseColorTexture(ta.textureDescription.texture));
                else if (a.type == TextureAttribute.Emissive)
                    m.set(PBRTextureAttribute.createEmissiveTexture(ta.textureDescription.texture));
                System.out.println("MB: PBR fix applied to material: " + m.id);
            }
        }
    }

    /** Улучшение качества текстур GLB: mipmaps/фильтрация/анизотропия (особенно важно для спальни). */
    private void upgradeMaterialTextures(Model model) {
        for (Material m : model.materials) {
            for (Attribute a : m) {
                if (a instanceof TextureAttribute) {
                    TextureAttribute ta = (TextureAttribute) a;
                    if (ta.textureDescription != null && ta.textureDescription.texture != null) {
                        Texture t = ta.textureDescription.texture;
                        // GLB-текстуры часто загружаются без mipmaps; безопасно усиливаем фильтрацию.
                        try {
                            t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
                        } catch (Throwable ignored) {
                            t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
                        }
                        t.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
                        try { t.setAnisotropicFilter(8f); } catch (Throwable ignored) { /* не критично */ }
                    }
                }
            }
        }
    }

    private void buildStaticFallback() {
        Material wallMat  = texMat(loadTex("assets/textures3d/wall.png"));
        Material floorMat = texMat(loadTex("assets/textures3d/floor.png"));
        Material ceilMat  = texMat(loadTex("assets/textures3d/ceiling.png"));

        int w = map.w, h = map.h;
        box("Floor",   w * CELL, 0.1f, h * CELL, w * CELL / 2f, -0.05f,          h * CELL / 2f, floorMat);
        box("Ceiling", w * CELL, 0.1f, h * CELL, w * CELL / 2f, WALL_H + 0.05f, h * CELL / 2f, ceilMat);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if (map.at(x, y) == '#')
                    box("Wall_" + x + "_" + y, CELL, WALL_H, CELL,
                            (x + 0.5f) * CELL, WALL_H / 2f, (y + 0.5f) * CELL, wallMat);
    }

    private void buildDynamics() {
        Texture doorTex  = loadTex("assets/textures3d/door.png");
        Texture panelRefTex = loadTex("assets/textures3d/panel_ref.jpg");

        // Дверь: текстура-картинка двери (door.png, CC0 BMacZero) как есть, без подкраски
        Material doorMat     = texMat(doorTex, new Color(1f, 1f, 1f, 1f));
        // Панель-терминал: референс panel.jpg натянут на экранную грань (пропорции 16:9)
        Material panelFaceMat = texMat(panelRefTex, new Color(1f, 1f, 1f, 1f));
        Material panelMetalMat = colored(0.09f, 0.075f, 0.065f);

        float bump = glbLoaded ? 1.06f : 1f;

        // Двери — анимированные полотна: тонкий бокс (широкой гранью = картинка двери),
        // открываются поворотом вокруг петли в updateDoors()
        doorK = new float[map.doors.size()];
        doorAlongX = new boolean[map.doors.size()];
        for (int i = 0; i < map.doors.size(); i++) {
            TileMap.Entity d = map.doors.get(i);
            float x = (d.x + 0.5f) * CELL, z = (d.y + 0.5f) * CELL;
            boolean alongX = passableCell(d.x - 1, d.y) && passableCell(d.x + 1, d.y);   // проход вдоль X?
            doorAlongX[i] = alongX;
            ModelInstance leaf = alongX
                    ? box("Door", 0.06f * CELL, DOOR_H, 0.98f * CELL, x, DOOR_H / 2f, z, doorMat)
                    : box("Door", 0.98f * CELL, DOOR_H, 0.06f * CELL, x, DOOR_H / 2f, z, doorMat);
            doorLeaves.add(leaf);
        }
        updateDoorTransforms();   // расставить полотна по петлям (закрыты)

        // Панель-терминал по референсу panel.jpg: экран 1.6x0.9 (16:9) + корпус + стойка + основание; лицом на запад (-X)
        for (int i = 1; i <= 4; i++) {
            TileMap.Entity p = map.panel(i);
            if (p == null) continue;
            float x = (p.x + 0.5f) * CELL, z = (p.y + 0.5f) * CELL;
            ModelInstance face = box("PanelFace" + i, 0.08f, 0.9f, 1.6f, x - 0.02f, 1.25f, z, panelFaceMat);
            box("PanelBody" + i, 0.30f, 0.98f, 1.72f, x + 0.14f, 1.25f, z, panelMetalMat);
            box("PanelStand" + i, 0.16f, 0.78f, 0.16f, x + 0.14f, 0.39f, z, panelMetalMat);
            box("PanelBase" + i, 0.50f, 0.05f, 0.70f, x + 0.14f, 0.025f, z, panelMetalMat);
            panelsLit.add(face);
            System.out.println("MB: panel " + i + " built at " + x + "," + z);
        }

        Material fragMat = colored(0.20f, 0.80f, 1.00f); // фрагменты памяти — голубые
        Material battMat = colored(0.20f, 1.00f, 0.40f); // батареи — зелёные
        Material compMat = colored(0.70f, 0.40f, 1.00f); // компаньон — фиолетовый
        for (TileMap.Entity e : map.items) {
            float x = (e.x + 0.5f) * CELL, z = (e.y + 0.5f) * CELL;
            ModelInstance inst;
            switch (e.type) {
                case 'f': inst = box("Frag", 0.30f * bump, 0.30f * bump, 0.30f * bump, x, 0.30f, z, fragMat); break;
                case 'b': inst = box("Batt", 0.25f * bump, 0.25f * bump, 0.25f * bump, x, 0.25f, z, battMat); break;
                default:  inst = box("Comp", 0.45f * bump, 1.40f * bump, 0.45f * bump, x, 0.70f, z, compMat); break;
            }
            ItemRef ref = new ItemRef();
            ref.inst = inst; ref.type = e.type; ref.x = x; ref.y = z;
            items.add(ref);
        }

        box("Marker_Spawn", 0.4f, 0.02f, 0.4f,
                (map.spawnX + 0.5f) * CELL, 0.03f, (map.spawnY + 0.5f) * CELL, colored(0.10f, 0.90f, 0.20f));
        shadowInst = box("Marker_Shadow", 0.4f, 0.02f, 0.4f,
                (map.shadowX + 0.5f) * CELL, 0.03f, (map.shadowY + 0.5f) * CELL, colored(0.90f, 0.10f, 0.10f));
    }

    /** Потолочные лампы 'L' из карты: тёплый PointLight на каждую. */
    private void buildLamps() {
        int n = map.lamps.size();
        lampBaseI = new float[n];
        lampOff = new float[n];
        lampNext = new float[n];
        float base = LevelConfig.f("lamp_intensity", 3.2f);
        for (int i = 0; i < n; i++) {
            TileMap.Entity l = map.lamps.get(i);
            PointLight pl = new PointLight();
            pl.position.set((l.x + 0.5f) * CELL, WALL_H - 0.45f, (l.y + 0.5f) * CELL);
            if (l.type == 'B') pl.color.set(0.55f, 0.80f, 1.0f, 1f);   // холодный свет (спальня)
            else pl.color.set(1.0f, 0.80f, 0.52f, 1f);                  // тёплый
            pl.intensity = base;
            env.add(pl);
            lampLights.add(pl);
            lampBaseI[i] = base;
            lampNext[i] = 1.5f + (float) Math.random() * 6f;
        }
        System.out.println("MB: lamps=" + n);
    }

    /**
     * Мерцание ламп: редкие «моргания», чаще — в погоне и при низком рассудке.
     * Вызывать каждый кадр из PLAY (после updateLights).
     */
    public void updateLamps(float dt, GameCore core) {
        lampTime += dt;
        if (lampLights.size == 0) return;
        float stress = 0f;
        if (core.shadowChasing) stress = 1f;
        else if (core.sanity < 40f) stress = 0.5f;
        for (int i = 0; i < lampLights.size; i++) {
            float k;
            if (lampOff[i] > 0f) {
                lampOff[i] -= dt;
                k = 0.05f + 0.05f * (float) Math.sin(lampTime * 90f + i);   // еле тлеет
            } else {
                lampNext[i] -= dt * (1f + 2f * stress);
                if (lampNext[i] <= 0f) {
                    lampOff[i] = 0.04f + (float) Math.random() * (0.10f + 0.30f * stress);
                    lampNext[i] = 2.5f + (float) Math.random() * 9f;
                }
                k = 0.88f + 0.12f * (float) Math.sin(lampTime * (11f + i) + i * 1.7f);   // лёгкое дрожание
            }
            lampLights.get(i).intensity = lampBaseI[i] * k;
        }
    }

    private boolean passableCell(int x, int y) {
        char c = map.at(x, y);
        return c != '#' && "thmkrlw".indexOf(c) < 0;
    }

    /** Анимация дверей: открытые (core.doorsOpen[i]) плавно распахиваются на петле. */
    public void updateDoors(float dt, GameCore core) {
        boolean any = false;
        for (int i = 0; i < doorLeaves.size; i++) {
            boolean open = i < core.doorsOpen.length && core.doorsOpen[i];
            if (open && doorK[i] < 1f) { doorK[i] = Math.min(1f, doorK[i] + dt * 0.9f); any = true; }
        }
        if (any) updateDoorTransforms();
    }

    /** Трансформ полотна: петля у края проёма, поворот вокруг Y (smoothstep → 95°). */
    private void updateDoorTransforms() {
        for (int i = 0; i < doorLeaves.size; i++) {
            float k = doorK[i];
            float e = k * k * (3f - 2f * k);
            float ang = e * 95f;
            TileMap.Entity d = map.doors.get(i);
            float cx = (d.x + 0.5f) * CELL, cz = (d.y + 0.5f) * CELL;
            Matrix4 tr = doorLeaves.get(i).transform;
            tr.idt();
            if (doorAlongX[i]) {
                // проход вдоль X: петля — край проёма по Z (z = cz - 0.49); полотно висит в +Z,
                // при открытии поворачивается в +X (вглубь следующей локации)
                tr.translate(cx, 0f, cz - 0.49f);
                tr.rotate(Vector3.Y, ang);
                tr.translate(0f, DOOR_H / 2f, 0.49f);
            } else {
                tr.translate(cx - 0.49f, 0f, cz);
                tr.rotate(Vector3.Y, ang);
                tr.translate(0.49f, DOOR_H / 2f, 0f);
            }
        }
    }

    public void updateShadow(GameCore core, float aheadX, float aheadZ, float dt) {
        if (!core.hasShadow) return;   // на этом уровне Тени нет
        if (shadowInst != null)
            shadowInst.transform.setTranslation(
                    (map.shadowX + 0.5f) * CELL, 0.03f, (map.shadowY + 0.5f) * CELL);
        if (shadowScene != null) {
            float sx = core.shadow[0], sz = core.shadow[1];
            // смотрит по направлению шага; поворот — плавно (кратчайшая дуга)
            float target = (float) Math.toDegrees(Math.atan2(core.shadowFaceX, core.shadowFaceY));   // модель смотрит в +Z
            float diff = target - shadowYaw;
            while (diff > 180f) diff -= 360f;
            while (diff < -180f) diff += 360f;
            shadowYaw += diff * Math.min(1f, dt * 10f);
            shadowScene.modelInstance.transform.setToTranslation(sx, 0f, sz);
            shadowScene.modelInstance.transform.rotate(Vector3.Y, shadowYaw);
            // анимация ходьбы — только пока Тень реально двигается (в покое — замирает)
            if (shadowAnim != null && core.shadowMoving) shadowAnim.update(dt);
        }
    }

    public void syncItems(GameCore core) {
        float px = core.player[0], py = core.player[1];
        for (ItemRef it : items) {
            if (!it.taken && (it.type == 'f' || it.type == 'b')
                    && GameCore.dist(px, py, it.x, it.y) < PICKUP_R) {
                it.taken = true;
            }
        }
        itemsVisible.clear();
        for (ItemRef it : items)
            if (!it.taken) itemsVisible.add(it.inst);
    }

    // ------------------------------------------------------------------
    // Хелперы — только настоящие PBR-фабрики
    // ------------------------------------------------------------------

    private Material texMat(Texture t) {
        return new Material(PBRTextureAttribute.createBaseColorTexture(t));
    }

    /** Текстура, подкрашенная цветом: базовый цвет из glTF-модели умножается на фактор. */
    private Material texMat(Texture t, Color tint) {
        return new Material(
                PBRTextureAttribute.createBaseColorTexture(t),
                PBRColorAttribute.createBaseColorFactor(tint));
    }

    private Material colored(float r, float g, float b) {
        return new Material(PBRColorAttribute.createBaseColorFactor(new Color(r, g, b, 1f)));
    }

    private ModelInstance box(String name, float sx, float sy, float sz,
                              float x, float y, float z, Material mat) {
        ModelBuilder mb = new ModelBuilder();
        Model m = mb.createBox(sx, sy, sz, mat,
                Usage.Position | Usage.Normal | Usage.TextureCoordinates);
        models.add(m);
        ModelInstance mi = new ModelInstance(m);
        mi.transform.setTranslation(x, y, z);
        world.add(mi);
        return mi;
    }

    private Texture loadTex(String path) {
        if (Gdx.files.internal(path).exists()) {
            Texture t = new Texture(Gdx.files.internal(path), true); // mipmaps
            t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
            t.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
            try { t.setAnisotropicFilter(8f); } catch (Throwable ignored) { /* не критично */ }
            textures.add(t);
            return t;
        }
        System.out.println("MB: texture not found, placeholder: " + path);
        Pixmap pm = new Pixmap(2, 2, Pixmap.Format.RGBA8888);
        pm.setColor(0.35f, 0.35f, 0.40f, 1f);
        pm.fill();
        Texture t = new Texture(pm);
        pm.dispose();
        textures.add(t);
        return t;
    }

    @Override
    public void dispose() {
        if (gltfAsset != null) gltfAsset.dispose();
        if (shadowAsset != null) shadowAsset.dispose();
        for (Model m : models) m.dispose();
        for (Texture t : textures) t.dispose();
        world.clear();
        itemsVisible.clear();
        panelsLit.clear();
        panelsOff.clear();
        doorLeaves.clear();
        shadowInst = null;
    }
}
