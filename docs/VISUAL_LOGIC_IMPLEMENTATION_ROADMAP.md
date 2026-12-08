# Visual Logic — дорожная карта реализации (Stage 5A → 5E)

Правило: все изменения — только в `feature/stage-b`; после каждого подэтапа — тесты, commit, push в `origin/feature/stage-b`, отчёт, остановка до согласования. Перенос в `main` — только по разрешению владельца.

## Предложение: перегруппировка (Q15)

Исходная группировка (5C.1 Spatial / 5C.2 Interactive Geometry / 5C.3 Transformations) смешивает механики с разными ядрами и способами ввода: в 5C.1 пять механик на трёх разных ядрах, в 5C.2 — Untangle/Rings без общего с Tangram/Perfect Fit. Предлагаю группировать по **общему ядру и типу ввода**, чтобы не писать одну инфраструктуру дважды:

| Подэтап | Состав | Общее ядро / ввод |
|---|---|---|
| **5B.0 Kernel** | `VisualSession`, `HintPermit` (общий), каталог `vx-`, сериализация, `VISUAL_LOGIC_DEBUG`-каркас, запись профилей `ready=false` | — |
| **5B.1 Voxel** | Shadow, Perspective, Three Views, Cube Folding (домен+генераторы+тесты) | `Voxel3`, `Rot24`; ввод: тап (выбор) |
| **5B.2 Grid** | Mirror, Paper Folding, Mosaic, Hidden Silhouettes (Nonogram исключён в 5B.3 → Crosswords) | `Figure`/`Lattice`; ввод: тап/drag по клеткам |
| **5B.3 Continuous** | Tangram, Dissection, Perfect Fit, Shape Key | `ExactGeo`, `Piece/Placement`; ввод: drag + тап |
| **5B.4 Graph/Rings** | Untangle, Ancient Rings | `GraphKit`, состояние колец; ввод: drag/тап |
| **5C.1** UI Voxel | 4 доски + `IsoRenderer` + тест-панель этих механик | |
| **5C.2** UI Grid | 5 досок | |
| **5C.3** UI Continuous | 4 доски (самый рискованный drag) | |
| **5C.4** UI Graph/Rings | 2 доски | |
| **5D** | Каталоги, подсказки, локализация (7 языков), сохранения, Career/Arcade (`ready=true` по механике), статистика | |
| **5E** | Аудит, регрессия, Galaxy S25 | |

Обоснование: домен-генераторы (5B) чисто JVM-тестируемы в среде ИИ без Android; UI (5C) требует Android-сборки и проверки на устройстве, поэтому отделён и идёт малыми группами по типу жестов. Если владелец предпочитает исходную группировку, она применима без технических препятствий (стоимость — повторная инфраструктура ввода).

Порядок механик внутри 5B/5C учитывает блокирующие вопросы: механики без открытых вопросов (Shadow, Perspective, Three Views, Rings, Untangle, Mirror(A/C)) идут первыми; Tangram, Perfect Fit, Mosaic, Dissection, Shape Key — после ответов Q3–Q7.

## Критерии приёмки каждого подэтапа

- JVM-тесты нового кода зелёные (запуск требует Gradle; при недоступности — прямо указать ограничение).
- Нет изменений в существующих `vl/vg/vi` id, `InteractiveFamily`, `GeoFamily`, `VisualMix`, `VisualCareer`.
- Незавершённые механики `ready=false`, в пул не попадают.
- Подсказки не меняют поле; XP за них нет.
- Проверка на устройстве — отдельный отчёт владельца (5C/5E).

## Что в 5A не делается

Игровые интерфейсы, каталоги, подключение графических библиотек, изменение баланса/XP/HP/Firebase/Backend/Website/рекламы.

## Фактический ход Stage 5B (обновлено в 5B.3)

Всего новых механик Visual Logic: **14** (Nonogram #63 исключён решением владельца и перенесён в Crosswords; ordinal `VxMechanic.NONOGRAM` не менялся).

| Подэтап | Механики | Статус |
|---|---|---|
| 5B.0 | Общее ядро (`VxKernel`, `VxSession`, `VisualExpansionCatalog`) | готово |
| 5B.1 | Shadow, Perspective, Three Views, Cube Folding | готово (60 заданий) |
| 5B.2 | Tangram, Shape Key, Perfect Fit, Dissection | готово (60 заданий) |
| 5B.3 | Ancient Rings, Untangle, Mosaic; ограничение времени поиска подсказок Tangram | готово (45 заданий, всего 165 для 11 механик) |
| 5B.4 | Mirror Geometry, Paper Folding, Hidden Silhouettes | впереди (3 механики; не начат) |

Перед UI (Stage 5C) обязательно отдельно утвердить визуальные концепции (см. `VISUAL_LOGIC_GRAPHICS_STRATEGY.md`, раздел «Визуальное разнообразие»).
