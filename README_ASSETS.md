# Ассеты Mind Brand: Fractured Signal — структура, замена и генерация

Игра читает ресурсы из **classpath**, то есть из `src/main/resources/` (Maven копирует их в `target/classes`).
Папка `assets/` в корне репозитория и подпапки `src/main/resources/assets/{audio,sounds,sprites,textures,tiles,maps,fx}`
— **легаси 2D-эпохи**, текущий код их не использует.

> После правки `src/main/resources` выполните `mvn compile`: `mvn exec:java` сам ресурсы не перекопирует.

## 1. Что реально загружает игра

| Путь в `src/main/resources/` | Кто использует | Назначение |
|---|---|---|
| `models/level_1.glb`, `models/level_2.glb` | `Assets3D` | статика уровня: стены с текстурами зон, пол, потолок, плинтусы/карнизы, мебель, лампы, кабели, шкафы; генерируется Python-скриптом |
| `models/shadow_walk.glb` | `Assets3D.loadShadowModel()` | анимированная Тень (Mixamo «Drunk Walk», 1 анимация ходьбы, 65 костей) |
| `models/shadow_tex.png` | — (рантайм) | исходная текстура Тени для сборки GLB, в игре не загружается |
| `maps/locate_1_map.txt`, `maps/locate_2_map.txt` | `TileMap.parse("locate_N_map.txt")` | ASCII-карта уровня (спавн, зоны, двери, предметы, лампы, мебель, `g`, `1`) |
| `levels/level_1.conf`, `levels/level_2.conf` | `LevelConfig.load(...)`, генератор | геймплейные параметры (`key=value`), строки `zone=`, настройки генератора, ASCII-карта (для генератора; `LevelConfig` строки без `=` пропускает) |
| `audio/amb_server.wav` | `AudioEngine.setAmbience` | шум серверной на время титра зоны (`ZONE`) |
| `audio/whisper.wav`, `fragment.wav`, `battery.wav`, `companion.wav`, `caught.wav`, `door_open.wav` | `AudioEngine.event` | события из `GameCore.events`, открытие двери, решение мини-игры (`fragment`) |
| `audio/sting_shadow.wav`, `shadow_step.wav`, `heartbeat.wav`, `creak1..3.wav`, `glitch.wav` | `AudioEngine.update` | атмосферный слой: стинг погони, шаги Тени, сердцебиение, скрипы, глитч при низком рассудке |
| `assets/pano/a01.jpg` | `MindBrand3D` | фон главного меню |
| `assets/pano/v005.png` | `MindBrand3D` | заставка после `START` (`CUTSCENE`) |
| `assets/pano/win.png`, `assets/pano/caught.png` | `MindBrand3D` | экраны `WIN` и `CAUGHT` |
| `assets/textures3d/door.png` | `Assets3D.buildDynamics` | текстура полотна двери (анимированные створки) |
| `assets/textures3d/panel_ref.jpg` | `Assets3D.buildDynamics` | экран терминала (из `levels/комнаты/panel.jpg`, 16:9) |
| `assets/textures3d/wall.png`, `floor.png`, `ceiling.png` | `Assets3D.buildStaticFallback` | fallback-стены/пол/потолок, если GLB уровня не загрузился |

**Не используются в рантайме (легаси / резерв):**

- `assets/pano/v00.png` — в меню сейчас `a01.jpg`;
- `assets/textures3d/`: `zw_bedroom.jpg`, `zw_a04.jpg`, `zw_a06.jpg`, `zw_a07.jpg`, `zw_a08.jpg`, `zw_a09.jpg` —
  исходники для генератора (вшиваются в `level_N.glb`); `door_lit.png`, `panel.png`, `shadow.png`, `glow.png`,
  `floor_alt_BONUS.png`, `refs/*` — старые материалы;
- `audio/`: `ally_cry.wav`, `amb_duct.wav`, `amb_duct_loop.wav`, `battery_dead.wav`, `flash.wav`, `footstep.wav`,
  `mimic_voice.wav`, `panel.wav`, `pickup.wav`, `sfx_*.wav` (8 файлов), `shadow_near.wav`, `sting_caught.wav` —
  от 2D-версии и ранних 3D-итераций;
- `video/v00.webm` … `v11.webm`, `v14.webm` (13 заставок) — `gdx-video` не подключён (issue #20);
- `models/level_server.glb`, `models/shadow_tex.png`; `maps/a02.txt`, `maps/a03.txt`, `maps/locate_server_map.txt`;
- `src/main/resources/assets/{audio,sounds,sprites,textures,tiles,maps,fx}` (2D-ассеты) и `assets/` в корне репозитория;
- `levels/комнаты/` (`panel.jpg`, `комната_1..7.jpg/png`) — референсы для художников/генерации, не рантайм.

## 2. Замена ассетов

**Модели уровней.** Перегенерировать GLB из `locate_N.conf` (см. раздел 3) или подменить `models/level_N.glb`
своим GLB (glTF 2.0 binary). Динамические объекты (двери, терминал, предметы, Тень, источники света) всё равно
строятся кодом `Assets3D` по карте.

**Карты.** `maps/locate_N_map.txt` — обычный текст, ширина/высота берутся из файла. Символы:

| Символ | Значение | Проходим игроком/Тенью |
|---|---|---|
| `#` `.` | стена / пол | нет / да |
| `S` | спавн игрока | — |
| `X` | спавн Тени (нет `X` — Тени на уровне нет) | — |
| `D` | дверь (открывается `E`) | пока закрыта — нет |
| `1`..`4` | панель-терминал (в текущих картах только `1`) | да |
| `f` `b` `C` | фрагмент / «батарейка» / компаньон | да |
| `w` | шкаф-укрытие | нет |
| `g` | точка мини-игры комнаты (комната = мини-игра) | да |
| `L` `B` | потолочная тёплая / холодная лампа | да |
| `c` | свисающие кабели (декор) | да |
| `t h m k r l` | мебель: стол, стул, стол+монитор, кровать, кресло, фонарь | нет |

**Звук.** WAV-файлы с теми же именами в `src/main/resources/audio/`; события вызываются по имени без расширения.
`amb_server.wav` идёт через `Music` (луп), остальные — через `Sound`.

**Панорамы.** `a01.jpg`, `v005.png`, `win.png`, `caught.png` — PNG/JPG; `PanoramaNode` масштабирует картинку
с запасом 1.6× и центрирует, так что подойдут обои 16:9 и шире. Отсутствующий файл заменяется тёмной заглушкой.

**Текстуры.** Меняются в `src/main/resources/assets/textures3d/`; после замены `zw_*.jpg`/`wall.png` нужно
перегенерировать `level_N.glb` (текстуры зон вшиваются в GLB). `door.png` и `panel_ref.jpg` читаются на старте
напрямую.

## 3. Пайплайн генерации уровня (Python)

`src/main/python/glb_level_generator.py` — чистый Python 3 без внешних зависимостей (Blender не нужен).

```bash
cd src/main/python
python glb_level_generator.py locate_1.conf
python glb_level_generator.py locate_2.conf
```

Что делает скрипт:

1. читает `locate_N.conf`: `key=value` (`name`, `cell`, `wall_h`, `textures_dir`, `output`, `zone=x0 y0 x1 y1 файл`,
   `shadow_spawn=far`), затем строки ASCII-карты; при отсутствии конфига берёт встроенную `FALLBACK_MAP`;
2. `shadow_spawn=far` — функция `place_shadow_far` переставляет `X` в дальнюю от `S` и дверей клетку;
3. строит геометрию (боксы) по символам: `#` стены (высота `wall_h`, текстура зоны или `wall.png`), `D` — проём
   с перекладиной над дверью (само полотно — в игре), `1..4` — ничего (терминал строит `Assets3D`), `f b C S X` —
   маркеры (в игре предметы/спавн/Тень рисуются отдельно), `t h m k r l` — мебель, `L`/`B` — плафоны ламп,
   `c` — кабели, `w` — шкаф, `g` — ничего; добавляет плинтусы и карнизы;
4. пишет `level_<name>.glb` и `locate_<name>_map.txt` **в каталог `src/main/python/`** и запускает
   самопроверку `validate_glb`.

Чтобы изменения попали в игру, скопируйте:

- `src/main/python/level_N.glb` → `src/main/resources/models/level_N.glb`;
- `src/main/python/locate_N_map.txt` → `src/main/resources/maps/locate_N_map.txt`;
- конфиг — в `src/main/resources/levels/level_N.conf` (сейчас `src/main/python/locate_N.conf` и
  `src/main/resources/levels/level_N.conf` идентичны: один файл служит и генератору, и игре).

Затем `mvn compile` и запуск.

**Важно:**

- `textures_dir` в обоих конфигах — абсолютный локальный путь
  (`C:\Users\alena\OneDrive\...\src\main\resources\assets\textures3d`); на другой машине его нужно поправить.
- Генератор использует 16-битные индексы (glTF `UNSIGNED_SHORT`) — при сильном разрастании карты можно упереться
  в лимит ~65 535 вершин (в журнале есть заметка про запас; для больших карт нужен uint32).
- Валидации связности карты (BFS) в генераторе нет — проверяйте достижимость дверей/предметов отдельно.
- `src/main/python/tools/` — рабочие скрипты прошлых сессий (сборка карт, звук, анализ, патчи) с абсолютными путями;
  для штатной генерации не требуются.

## 4. Источники и лицензии (по записям в `DEV-JOURNAL.md` в ветке `main`)

- `assets/textures3d/door.png` — текстура двери из OpenGameArt «Door Textures» (автор Brian MacIntosh / BMacZero),
  CC0; исходник `sign_browndoor.png` → 512×1066.
- `models/shadow_walk.glb` — Mixamo «Drunk Walk.fbx», обработан в Blender (снят root motion, UV под текстуру);
  текстура `models/shadow_tex.png` сделана из спрайт-листа пользователя (`чел.jpg`).
- Текстуры стен `zw_*.jpg`, `wall.png`, `zw_bedroom.jpg` — сгенерированы (Kling) по референсам и приведены к
  бесшовным тайлам 512×512/1024×1024; `panel_ref.jpg` — из `levels/комнаты/panel.jpg` (референс пользователя).
- Звуки `src/main/resources/audio/` — синтез Python-скриптами (`gen_sounds.py`, `gen_atmos.py` в `tools/`);
  `caught.wav` — пользовательский крик (обрезан и смикширован); точные лицензии сторонних сэмплов не фиксировались.
- `trailer/mind_brand_maretu_320.mp3` (MARETU — Mind Brand) — только для трейлера, в игре не используется,
  в git не входит (`trailer/` в `.gitignore`).

## 5. Что почистить (рекомендация)

- Удалить/заархивировать легаси 2D-ассеты в `src/main/resources/assets/{audio,sounds,sprites,textures,tiles,maps,fx}`
  и корневой `assets/` (сверив, что ничего не используется).
- Убрать неиспользуемые `audio/*` (список в разделе 1) или явно пометить их как резерв.
- Решить судьбу `video/*.webm` (подключить по issue #20 или убрать из репозитория) и `models/level_server.glb`,
  `maps/a02–a03`, `locate_server_map.txt`.
- Сделать `textures_dir` относительным (от папки скрипта/ресурсов) — генератор станет переносимым.
