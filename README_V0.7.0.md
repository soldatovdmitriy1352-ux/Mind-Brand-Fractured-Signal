# Mind Brand: Fractured Signal — v0.7.0 (assets, геймпад, головоломка)

> **АРХИВ. Не актуально для v0.8.1.** Это описание 2D-версии v0.7.0 (пазл «Порядок панелей» на карте `a03` 40×24,
> 4 панели 1→2→3→4, `MindBrandGame`, `Assets`, `InputController` в пакете `mindbrand`). В текущем коде этой механики
> и этих путей нет: терминал один (`1`), пазла из 4 панелей нет, классы лежат в `mindbrand.core`.
> Актуальная документация: `README.md`, `SPEC.md`, `TESTS.md`, `README_ASSETS.md`, `DEV-JOURNAL.md`.

## Что нового
1. **Настоящие ассеты** (в стиле референса): бетонный пол, кирпичная стена с кабелями,
   тёмный пол, панель управления с CRT-экраном, дверь с сигнальными полосами,
   персонажи и 4 кадра Тени из «статического» шума с красным неоновым ореолом.
2. **Головоломка «Порядок панелей»** (уровень a03): 4 панели в тёмных зонах.
   Номер панели светится только под фонарём. Активируй панели по порядку 1→2→3→4
   (клавиша **E** или кнопка **X** геймпада). Ошибка порядка — сброс всех ламп и звук сбоя.
   После решения открывается дверь (событие door_open) — дойди до неё, чтобы перейти дальше.
3. **Поддержка геймпада** (gdx-controllers 2.x): левый стик — движение, **RT** — бег,
   **A** — фонарь, **X** — взаимодействие. Клавиатура работает параллельно и приоритетнее.
4. **Уровень a03** (40×24): 4 тёмных кластера, 4 фрагмента, 6 батареек, 4 компаньона,
   дверь на юго-востоке. BFS-проверка достижимости выполнена.

## Установка
1. Распакуй содержимое `mindbrand_pkg/` в корень Maven-проекта **с заменой файлов**.
2. В **pom.xml** добавь две зависимости для геймпада (версию 2.2.5 сверь с актуальной
   на Maven Central; нужен libGDX 1.11+):

```xml
<dependency>
    <groupId>com.badlogicgames.gdx-controllers</groupId>
    <artifactId>gdx-controllers-core</artifactId>
    <version>2.2.5</version>
</dependency>
<dependency>
    <groupId>com.badlogicgames.gdx-controllers</groupId>
    <artifactId>gdx-controllers-desktop</artifactId>
    <version>2.2.5</version>
</dependency>
```

3. `mvn clean compile exec:java`

## Файлы
- `src/main/java/mindbrand/MindBrandGame.java` — уровни, HUD, пазл, геймпад, экран победы
- `src/main/java/mindbrand/core/PuzzleEngine.java` — логика панелей и двери
- `src/main/java/mindbrand/InputController.java` — клавиатура + геймпад
- `src/main/java/mindbrand/core/TileMap.java` — добавлены 'D' и '1'..'4'
- `src/main/java/mindbrand/core/Assets.java` — панели, дверь, номера
- `assets/textures/` — 15 новых PNG (64×64 тайлы, 128×128 спрайты, 128×192 Тень)
- `assets/audio/panel_ok.wav`, `panel_fail.wav`, `door_open.wav` — звуки пазла
- `assets/maps/a03.txt` — уровень с головоломкой

## Известные ограничения
- На a03 фрагменты — бонус, уровень завершается у двери (не по all_fragments).
- Кнопки геймпада заданы в XInput-нумерации: A=0, X=2; оси: стик 0/1, триггеры 4/5.
  Если у тебя другой контроллер — правь константы в InputController.poll().
