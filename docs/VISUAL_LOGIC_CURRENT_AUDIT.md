> **Архив / исторический документ.** Перечни механик ниже отражают состояние на момент написания. Актуальный каталог: `docs/GLOBAL_PUZZLE_HELP_SYSTEM_REPORT.md` (таблица покрытия). Abstraction, Silhouette, Mirror и Rotation как самостоятельные механики удалены и не возвращаются.

# Visual Logic — аудит текущего состояния (Stage 5A)

Источник: исходный код ветки `feature/stage-b` на коммите `744e4b5`. Числа получены анализом кода (формулы расписания) и **не** подтверждены запуском: в среде аудита нет Android SDK и Gradle-кэша (см. «Ограничения»).

## 1. Количество заданий

| Группа | Префикс id | Кол-во | Источник |
|---|---|---|---|
| Классические (ручные правила) | `vl-01…vl-12` | 12 | `VisualPacks` |
| Сгенерированные выборы (13 семейств × 12 блоков) | `vg-001…vg-156` | 156 | `VisualCareer`, `GeoGenerators` |
| Интерактивные (9 семейств × 30 раундов) | `vi-001…vi-270` | 270 | `VisualMix`, `PlaceGenerators`, `SlideSolver`, `CubeNets` |
| **Всего** | | **438** | `VisualMix.total` |

Число 438 из ранней документации подтверждено. Все 438 активны (механики `visual.*` в `MechanicClassification` имеют `ready = true`). Порядок прохождения Career: паттерн `ICIICIIICI` — 7 интерактивных и 3 выбора из 10 уровней; после исчерпания интерактивных (270) идут оставшиеся выборы.

### Распределение по нативной сложности (1–5)

| Группа | D1 | D2 | D3 | D4 | D5 |
|---|---|---|---|---|---|
| `vl` | 3 | 5 | 4 | 0 | 0 |
| `vg` | 39 | 26 | 39 | 26 | 26 |
| `vi` | 72 | 63 | 63 | 63 | 9 |
| **Итого** | **114** | **94** | **106** | **89** | **35** |

Нативная сложность затем переводится в единую шкалу D1–D5 профилем механики (`MechanicProfile.unify`). D5 в `vi` — только последний раунд (9 заданий): верх шкалы почти пуст.

## 2. Существующие механики

**Выбор ответа (168):**
- `vl` — 7 правил `VisualRule` (SHAPE, COUNT, ROTATION, COLOR, POSITION, COMBINED, MATRIX), ряд/матрица с пропуском, 4 варианта.
- `vg` — 13 семейств `GeoFamily`: MATRIX, ROTATION, MIRROR, SILHOUETTE, ABSTRACT, KEYHOLE, FRAGMENT, SPATIAL, PAPER_FOLD, CUBE_NET, COMPOSE, ODD_ONE, SEQUENCE. Фигуры — целочисленные пиксельные `Figure` (w×h, значения 0..3 + маркеры), все преобразования точные (rot90/flip/dihedral).

**Интерактивные (270)** — 9 семейств `InteractiveFamily`:
- `PlaceFamily` (решётка квадратная/гексагональная, `PlaceGame`): POLYOMINO, SILHOUETTE (разрезанный прямоугольник → новый контур, с отражением), DISSECTION (то же без отражения), MOSAIC (заполнение с целевыми цветами), HEX, PARADOX (парадоксы площади, 2 фигуры, перебором).
- `SlideGame`: RUSH_HOUR, KLOTSKI (BFS-решатель `SlideSolver`, лимит 400 000 состояний).
- `NetGame`: CUBE_NET (выбрать клетку, достраивающую развёртку куба до валидной).

## 3. Генерация и проверка

- Choice: `GeoGenerators.generate(family, difficulty, seed, id)` + `GeoValidator.problems` (ровно один верный из 4, варианты различимы). Сид `0xA11CE000 + i·31`.
- Place: генерация от известного разбиения (решение всегда существует и хранится для подсказок), проверка игры — по покрытию, не по сравнению с эталоном (альтернативные решения принимаются).
- Slide: BFS; Net: перебор допустимых клеток `CubeNets.completions`.
- Расписание: `shuffled(Random(seed))` блоками по числу семейств; **id→содержимое зависит от `InteractiveFamily.entries`/`GeoFamily.entries` и их числа** (см. риски).

## 4. Игровые экраны и состояние

`VisualScreen` + `HandsUi` (палитры по семействам) + `PlaceBoard` (drag из лотка, выбор, привязка; `rememberUpdatedState`, `pointerInput(puzzle.id, wPx)`) + `SlideNetBoards` (drag блоков, тап по клеткам развёртки). `VisualViewModel` держит `VisualUiState` с отдельным nullable-полем на каждый тип игры (`game/geo/place/slide/net`).

Сохранение: ключ `visual_logic_v2` (legacy `visual_logic`) + id задания; формат у каждой игры свой (`h<hints>|…`). Победа очищает состояние, XP начисляется через `games.complete(...)` один раз; восстановление не подменяет задание (по id).

## 5. Подсказки

- `VisualGame`: 1-я подсказка — текст правила, далее каждая убирает один неверный вариант. `GeoGame`: убирает неверный вариант. Счётчик сохраняется при Restart.
- `PlaceGame.hint()`: **ставит одну деталь на эталонное место** (меняет поле). `SlideGame.hint()`: первый шаг решения. `NetGame` (hint в `VisualViewModel.handsHint`): **сам ставит верную клетку и завершает задание.**
- `HintPermit` для Visual отсутствует (он есть только в `domain/wordlogic/engine/WordSession.kt`).

## 6. Интеграция

`PuzzleCatalogIndex.visual` строит `PuzzleRef` с механиками `visual.choice | visual.geo | visual.place | visual.slide | visual.cube_net`; профили (диапазон D, `mastery`, `minLevel`) — в `MechanicClassification`. Career/Arcade: `PuzzleAssignments.open/next/solved`, Arcade через `monetization.arcade.activeFor(VISUAL_LOGIC)`. Аналитика: `analytics.puzzleStarted/hintUsed/completed`.

## 7. Тесты и локализация

JVM-тесты: `VisualLogicTest` (6), `GeoVisualTest` (17), `PlaceTest` (12) — 35. Нет Compose-тестов, нет тестов ViewModel/интеграции Career. Строки: 33 ключа `vi_/vl_/vg_` во всех 7 языках (en, ru, uk, it, es, de, fr), китайского нет.

## 8. Известные ограничения и потенциальные ошибки

1. Нет тестовой панели Visual (только Word Logic: `BuildConfig.WORD_LOGIC_DEBUG`, и Number Logic через `-PnumberLogicVisualTest`).
2. Подсказки `PlaceGame`/`NetGame` решают за игрока — расходятся со стандартом `FUTURE_CATEGORY_STANDARD.md` («never auto-solving»). Не менять без решения владельца (Q12).
3. `NetGame` не сохраняет выбранную клетку; сохраняются только `hints` и `attempts`.
4. Расписание `VisualMix`/`VisualCareer` использует `shuffled(Random(seed))` и `entries.size`: добавление значения в `InteractiveFamily`/`GeoFamily` **переставит содержимое существующих `vi-`/`vg-` id** (ломает сохранения). Новые механики нельзя добавлять в эти enum.
5. `VisualUiState` — «по полю на тип»; для 15 новых механик масштабируется плохо.
6. `PuzzleCatalogIndex.visual` вызывает `VisualCareer.levelAt` для каждого `vg`-слота (генерация); цена построения индекса не измерена.
7. Стабильность `shuffled(Random)` между версиями Kotlin формально не гарантируется (на практике стабильна).
8. Дублирования с новыми механиками — см. `VISUAL_LOGIC_EXPANSION_ARCHITECTURE.md` §2.

## 9. Ограничения аудита

Gradle/Android SDK недоступны (`ANDROID_HOME` не задан, `~/.gradle` отсутствует, JDK 27 вместо ожидаемого проектом 17). Компиляция и тесты **не запускались**; всё выше — статический анализ кода.
