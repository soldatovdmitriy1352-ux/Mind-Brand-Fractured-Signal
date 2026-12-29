# Mind Brand: Fractured Signal — v0.6.0 (полная согласованная сборка)

> **АРХИВ. Не актуально для v0.8.1.** Это инструкция по сборке 2D-версии v0.6.0 (классы `MindBrandGame`,
> `Assets`, `AIController`, `VideoEngine`, карта `a02` 48×30, фонарик на батарейке, 4 фрагмента). В текущем коде
> этих классов и механик нет. Актуальная документация: `README.md`, `SPEC.md`, `TESTS.md`, `README_ASSETS.md`,
> `DEV-JOURNAL.md`.

## Почему этот архив
Прошлые сборки падали, потому что MindBrandGame был написан против API, которого нет
в твоём GameCore. Теперь ВСЕ классы в архиве написаны друг под друга и проверены
скриптом перекрёстных вызовов. Твой рабочий TileMap.java сохранён как основа
(добавлены только Vec2.set, парсинг 'f' и hasLOS).

## Установка (важен порядок!)

1. **Удали дубликат файла.** Судя по логам ошибок, у тебя могло оказаться ДВА файла
   MindBrandGame.java: в `mindbrand/MindBrandGame.java` и в
   `mindbrand/core/MindBrandGame.java`. Оставь ровно один — тот, что из этого архива
   (`src/main/java/mindbrand/MindBrandGame.java`). Второй удали обязательно:
   два класса с одинаковым именем не скомпилируются.

2. **НЕ заменяй pom.xml.** В архиве его нет — твой уже настроен (включая gdx-video).

3. Распакуй содержимое папки `mindbrand_pkg/` в корень проекта с заменой:
   - `src/main/java/mindbrand/core/*`  — все 8 классов ядра
   - `src/main/java/mindbrand/MindBrandGame.java`
   - `src/main/resources/maps/a02.txt` — карта 48x30 (проверена BFS: все точки достижимы)
   - `src/main/resources/assets/textures/*` — 12 текстур
   - `src/main/resources/assets/audio/*` — 14 звуков

4. Запуск:
       mvn clean compile exec:java

5. Если по пути раскомпилируется старый jar в target/ — `mvn clean` это уже решает.

## Управление
- WASD — движение, Shift — бег (тратит выносливость), F — фонарь (тратит батарею),
  Space — пропуск видео-интро (если файл существует).
- Цель: собрать 4 фрагмента истины. Тень охотится по путям BFS и видит игрока
  только при прямой линии видимости: 14 м при включённом фонаре, 6 м в темноте.

## Согласованный API (для будущих правок)
- GameCore(TileMap) | core.tick(dt) | core.events -> audio.event(name)
- core.player: TileMap.Vec2 (x,y напрямую) | core.player.flashOn/battery/stamina —
  НЕТ, эти поля в самом GameCore: core.flashOn, core.battery, core.stamina
- TileMap: w, h, solid[], dark[], findPath, slideMove, hasLOS, isSolid, isDarkTile
- AudioEngine: setAmbience(name), playLoop(name), event(name), dispose()
- VideoEngine: active, playCutscene(path), playLoop(path), play(FileHandle),
  update(), render(batch,int,int), render(batch,float), stop(), dispose()
- Assets: load(), drawTiles(batch, map), drawPickups, drawCompanions,
  drawShadow(batch, core, dt), drawPlayer, drawLighting(batch, camera, core), dispose()

## Если в gdx-video не найдётся setLooping/isPlaying
Твои прошлые ошибки показывают, что версия gdx-video достаточно свежая (API
с load+play+update+getTexture). Методы setLooping/isLooping/isPlaying есть в
актуальном интерфейсе VideoPlayer. Если вдруг компилятор их не найдёт — напиши
мне вывод ошибки, это правится заменой двух строк на ручной перезапуск.
