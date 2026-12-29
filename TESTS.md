# Тесты и проверка Mind Brand: Fractured Signal

## Текущее состояние автотестов (v0.8.1)

**Автотесты сейчас не работают.** `mvn test` / `mvn clean test-compile` падают:

- в `pom.xml` нет зависимости JUnit 5 и нет `maven-surefire-plugin`;
- файлы в `src/test/java/mindbrand/core/` написаны под старое 2D-ядро и обращаются к несуществующему API
  (`TileMap.Vec2`, `TileMap(String)`, `core.update(dt)`, `core.dead`, `core.ai`, `core.allies`, `shadow.state`,
  `VideoEngine`, `AIController`, `Bots`).

Фактическая проверка (JDK 21, Maven 3.10, офлайн):

- `mvn -o -q compile` — **OK**;
- `mvn -o clean test-compile` — **FAIL**: `package org.junit.jupiter.api does not exist`, `cannot find symbol: class Vec2`.

Нюанс: `mvn test-compile` **без** `clean` может завершиться «успешно», если в `target/test-classes/` остались старые
скомпилированные `.class` (Maven видит, что они свежее исходников) — это не значит, что тесты собираются.

Задача на исправление — **issue #21** («JUnit-тесты ядра + чистка старых 2D-тестов; сохранение прогресса по комнатам»).

## Что лежит в `src/test/java/mindbrand/core/` (легаси 2D-эпохи)

| Файл | Что проверял | Почему не подходит сейчас |
|---|---|---|
| `TileMapTest.java` | карта `a02` 48×30, маркеры `P/C/S/b`, тёмные тайлы, A*, линия видимости | карты `a02` — легаси; A* и LOS в текущем `TileMap` отсутствуют; `TileMap.Vec2` удалён |
| `GameCoreTest.java` | фонарик (~1.8 %/с), батарейка +35 %, Тень HUNTING, свет защищает, `mimic_voice`/`ally_cry`, выносливость | фонарика, батареи как заряда, `HUNTING`, союзников и мимикрии в текущем `GameCore` нет |
| `BalanceSimulationTest.java` + `Bots.java` | боты-плейтесты через `core.input`: careless/kiter/экономный свет | опирается на старый API и старую модель угрозы |
| `AIControllerTest.java` | паника и укрытия союзников, FOLLOW | класса `AIController` и союзников в текущем коде нет |
| `VideoEngineTest.java` | путь к видео (`VideoEngine.pathOf`) | `VideoEngine` отсутствует, видео не подключено (issue #20) |
| `TestKit.java` | рефлексия-обвязка для старого конструктора `GameCore` | не нужна для текущего `GameCore(TileMap)` |

`TESTS.md` прежней редакции описывал эти наборы как рабочие — это устарело. Не ориентируйтесь на него как на
актуальный API; исходники тестов оставлены до решения по issue #21 (переписать или удалить).

## Как восстановить автотесты (план, issue #21)

1. Добавить в `pom.xml`:
   - `org.junit.jupiter:junit-jupiter:5.11.x` (scope `test`);
   - `maven-surefire-plugin` 3.x.
2. Удалить или переписать легаси-файлы из таблицы выше (они не компилируются).
3. Учесть `Gdx.files` в тестируемых классах:
   - `TileMap.parse(...)` и `LevelConfig.load(...)` читают `Gdx.files.internal(...)`;
   - `SaveGame` и `Settings` пишут/читают `Gdx.files.local(...)`.
   Варианты: поднимать `HeadlessApplication` (gdx-backend-headless) в `@BeforeAll`, либо разделить парсинг и I/O
   (методы, принимающие строку/путь). `GameCore` и `PuzzleEngine` от `Gdx` не зависят, если `LevelConfig`
   уже загружен (или используются значения по умолчанию).
4. Минимальный набор тестов на текущий код:
   - **`TileMap`**: `locate_1_map` — 122×16, `S` (2,7), `X` нет (`hasShadow=false`), `D`×6, `w`×7, `g`×7,
     `L`×9 + `B`×1, `f`×7, `b`×7, `C`×1, панель `1` (118,7); `locate_2_map` — 76×16, `X` (74,14),
     `D`×3, `w`×5, `L`×7, `f`×3, `b`×6, `C`×2, `g` нет; `at()` за границей → `'#'`; отсутствие файла → `defaultMap()`.
   - **`GameCore`**: движение блокируется `#`, мебелью (`thmkrlw`) и закрытой `D`; после `doorsOpen[i]=true`
     дверь проходима; подбор `f` → `fragmentsCollected++`, `sanity += charge_shard`, элемент удалён;
     подбор `b` → `sanity += charge_pickup`; подбор `C` → `stamina = 100`; под лампой рассудок растёт,
     вдали от ламп падает; в шкафу (`enterHide`) Тень не ловит; `jump()` поднимает `jumpH` и возвращает в 0;
     при `hasShadow=false` поимка невозможна; на уровне 2 при сближении Тень переходит в погоню и ловит → `caught`.
   - **`PuzzleEngine.nearPanel`**: в радиусе `panel_radius` (1.6) — `true`, вне — `false`.
   - **`LevelConfig`**: числовые ключи читаются, нечисловые (`name`, `textures_dir`, `zone`) и строки карты
     игнорируются, отсутствующий ключ → `f(key, default)`.
   - **`SaveGame`**: `save(n)` → `load() == n`; нет файла / мусор → `1`.
   - **`Settings`**: сохранение/загрузка 12 строк; старый 10-строчный файл — биндинги остаются PS-дефолтами.
5. Прогон: `mvn test` → зелёный; отдельно `mvn -o -q compile`.

## Ручной чек-лист плейтеста v0.8.1

Сборка и запуск:

- [ ] `mvn clean compile` (JDK 21) → `BUILD SUCCESS`.
- [ ] `mvn compile exec:java` (или запуск `mindbrand.desktop.DesktopLauncher` из IDE) → окно 1280×720
      (или сохранённый режим из `mb_settings.cfg`), заголовок «Mind Brand: Fractured Signal 0.8.1».
- [ ] В логе нет `MB: INIT FAILED`, `gltf load failed`, `shadow model not loaded`, `texture not found`.

Меню и настройки:

- [ ] Фон меню — `a01.jpg`, заголовок «MIND BRAND: FRACTURED SIGNAL 0.8.1», кнопки START / SETTINGS / EXIT.
- [ ] START → заставка `v005.png` с «PRESS ANY KEY» → любая клавиша/клик → `PLAY` (курсор захвачен).
- [ ] SETTINGS: меняются чувствительность мыши/стика, разрешение, FPS-лимит, VSync, fullscreen;
      биндинги геймпада переназначаются кнопкой/триггером; RESET DEFAULTS возвращает PS-раскладку;
      ESC сохраняет в `mb_settings.cfg` и возвращает в меню.
- [ ] EXIT закрывает игру.

Уровень 1 (`locate_1_map.txt`, Тени нет):

- [ ] Спавн в BEDROOM (2,7); титры 7 зон по порядку: BEDROOM → OFFICE → SERVER CORRIDOR → FALSE CORRIDOR →
      LOOP STREET → RECEPTION NODE → CORE HALL (титр ~2.6 с, пропуск Enter/Space).
- [ ] Свет только от ламп (`L` тёплые, `B` холодная в спальне), лампы мерцают; фонарика нет (F ничего не делает).
- [ ] WASD + мышь, наклон камеры ограничен; Shift — бег, выносливость тратится и восстанавливается.
- [ ] Space — прыжок (камера поднимается и опускается), в шкафу прыжок недоступен.
- [ ] Подбор `f` (голубой куб), `b` (зелёный), `C` (фиолетовый): HUD `FRAGMENTS` и `SANITY` меняются;
      подобранные `f`/`b` исчезают с экрана (у `C` куб остаётся — известный баг).
- [ ] В темноте `SANITY` падает, под лампой растёт; при `< 40` экран темнеет и слышен шёпот; при `< 60` заметны
      искажения пост-шейдера.
- [ ] Шкаф `w`: подсказка `HIDE [E]`, вход/выход по E, экран «из щелей» с «HIDDEN - [E] LEAVE».
- [ ] Двери `D`: подсказка `OPEN DOOR [E]`, дверь открывается по E с анимацией и звуком.
- [ ] Точка `g` в BEDROOM: `PLAY [E]` → мини-игра «ROOM 1 — TUNE THE SIGNAL»; A/D — слайдер, W/S — значение;
      подбор 5 значений (средняя ошибка < 0.012) → тост «SIGNAL LOCKED (1/7)» и возврат в игру; Esc — выход.
- [ ] Точки `g` в остальных комнатах: тост «MINI-GAME n OF 7 - IN DEVELOPMENT», игра не запускается.
- [ ] Терминал `1` в CORE HALL: `USE PANEL [E]` → экран `FRAGMENT 1 COMPLETE` с CONTINUE / SAVE / SAVE AND EXIT;
      Esc — назад в игру.
- [ ] `SAVE` — надпись `SAVED`, в `mb_save.cfg` записано `2`; `SAVE AND EXIT` — сохранение и выход в меню;
      `CONTINUE` — загрузка уровня 2.

Уровень 2 (`locate_2_map.txt`, Тень есть) и финал:

- [ ] Спавн (2,7), титры 3 зон: FRACTURE → CHILD'S ROOM → CORE HALL.
- [ ] Тень (X на 74,14) видна и анимирована; при сближении (< 10) идёт погоня, слышны шаги и стинг,
      сердцебиение; поимка → экран `CAUGHT` (R — рестарт, Esc — меню).
- [ ] Шкаф `w` спасает от Тени; при выходе из шкафа Тень снова может догнать.
- [ ] Терминал в CORE HALL: `CONTINUE` → экран `WIN` «SIGNAL RESTORED» (R — рестарт, Esc — меню).

Звук:

- [ ] На титре зоны звучит `amb_server` и затихает вместе с титром; в `PLAY` постоянного эмбиента нет (известное ограничение).
- [ ] События: подбор (`fragment`, `battery`, `companion`), `door_open`, `caught`, `whisper`, решение мини-игры.
- [ ] Атмосферный слой: шаги Тени (слышны и в шкафу), сердцебиение (погоня/низкий рассудок), скрипы, глитч.

## Отладочные переменные и запуск при нехватке памяти

- `MB_LEVEL=2` — сразу загрузить уровень 2 и войти в `PLAY` (минуя меню).
- `MB_AT="x,y,yaw_deg"` — телепорт игрока в точку и вход в `PLAY`; **взгляд заморожен** (мышь не меняет yaw/pitch),
  удобно для проверки конкретной двери/терминала.
- `MB_DOORS=1` — открыть все двери на уровне.
- Пример из журнала: `MB_AT=118.4,7.5` → у терминала уровня 1, `E` → `CHOICE`.
- Если JVM падает с «There is insufficient memory» (issue #24):
  - запуск: `-Xmx384m -XX:ReservedCodeCacheSize=64m -XX:+UseSerialGC`;
  - сборка: `MAVEN_OPTS="-Xmx256m -XX:MaxMetaspaceSize=192m -XX:ReservedCodeCacheSize=64m -XX:+UseSerialGC"`;
  - закрывать запущенную игру перед сборкой.
- `mvn exec:java` не копирует изменённые ресурсы в `target/classes` — перед запуском после правки ассетов
  выполнять `mvn compile`.

## Известные пробелы покрытия

- Нет тестов на рендер, шейдеры, звук, ввод и экраны (`MindBrand3D`, `Assets3D`, `InputController`, `AudioEngine`)
  — они требуют GL-контекста/ручной проверки.
- Нет тестов на ИИ Тени с детерминированным `Math.random` (блуждание случайно; погоня детерминирована).
- Нет CI (GitHub Actions) — проверка только локальная.
- Сохранение по комнатам/собранным предметам не реализовано (issue #21) — тестируется только номер уровня.
