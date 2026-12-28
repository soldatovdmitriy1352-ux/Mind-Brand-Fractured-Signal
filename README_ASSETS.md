# Подключение ассетов в Mind Brand

## 1. Куда положить файлы

Архив содержит:

```
src/main/resources/audio/    — 9 файлов .wav (amb_duct, footstep, glitch, whisper,
                                shadow_near, ally_cry, mimic_voice, pickup, battery_dead)
src/main/resources/textures/ — 12 файлов .png
Assets.java                  — загрузчик/отрисовщик (в src/main/java/mindbrand/core/)
```

Распакуй `src/main/resources/...` в соответствующие папки проекта, `Assets.java` —
в `src/main/java/mindbrand/core/Assets.java`.

## 2. Подключение звуков — ничего делать не нужно

Имена файлов совпадают с маппингом AudioEngine (событие -> файл). Старые
процедурные файлы заменяются новыми при распаковке. Если у тебя в проекте имена
вида `sfx_cry.wav` — переименуй файлы, или скажи мне — перепишу маппинг.

## 3. Подключение текстур — в MindBrandGame.java

3.1. Поле и создание:

```java
private Assets assets;

// после создания ядра/аудио:
assets = new Assets();
assets.load();
```

3.2. В render(): замени рисование тайлов ShapeRenderer-ом на:

```java
batch.begin();
assets.drawTiles(batch, map, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
batch.end();
```

3.3. Сущности поверх тайлов (в batch.begin()/end()):

```java
batch.draw(assets.player, core.player.x*Assets.PPM - 12, core.player.y*Assets.PPM - 12);
// для каждого компаньона:
batch.draw(assets.ally, ally.x*Assets.PPM - 12, ally.y*Assets.PPM - 12);
// батарейки и фрагменты — по их позициям из ядра
// Тень:
assets.drawShadow(batch, core.shadow.pos, delta);
```

3.4. Свет фонарика (после темнотного оверлея, с включённым additive-блендингом):

```java
batch.enableBlending();
batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);  // additive
assets.drawLight(batch, core.player.pos, 6*Assets.PPM);   // радиус 6 м
batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
```

Имена полей ядра (`core.player`, `map`, `ally`, ...) сверяй со своим GameCore —
если у тебя они называются иначе, поправь только эти строки, не сам Assets.

## 4. Замена ассетов на записанные/купленные

Любой файл можно заменить своими — формат и размер фиксированы:

- тайлы: 64×64 RGB (PNG), tileable
- спрайты: PNG с альфой, размер любой (масштаб задаёт Assets.PPM)
- маска света: 256×256 RGBA, белый круг с прозрачностью к краю
- звуки: WAV PCM 16 бит, 44100 Гц, моно

## 5. Где взять «живые» звуки (CC0, бесплатно)

- Kenney Audio Packs — kenney.nl/assets (всё CC0, атрибуция не нужна)
- Freesound — freesound.org, фильтр лицензии CC0
- Sonniss GDC Bundle — gdc.sonniss.com (7+ ГБ студийных эффектов, лицензия для игр)
- OpenGameArt — opengameart.org, проверяй лицензию каждого файла
