# Visual Logic — Stage 5B.5: аудит, отбор механик, сокращение объёма первого релиза

Этап проектно-аналитический. **Исходный код, id, ordinal, сохранения, правила Arcade/Career не менялись.** Изменены/созданы только документы.

## Git
- Старт: `feature/stage-b` = `ae4b03f`, `main` = `29a3362`, `backup/stage-b-before-5p1` = `2f4c4b1`, дерево чистое.
- `main` перенесён fast-forward `29a3362 → ae4b03f` (без force); проверено `git ls-remote`: `main` = `ae4b03f`.
- Резервная ветка не тронута. Результаты 5B.5 в `main` не переносились.

## Документы
Созданы: `VISUAL_LOGIC_STAGE_5B5_REPORT.md` (этот), `VISUAL_LOGIC_MECHANICS_AUDIT.md`, `VISUAL_LOGIC_VISUAL_REDESIGN_PLAN.md`, `VISUAL_LOGIC_SHADOW_PROJECTION_SPEC.md`, `FUTURE_CATEGORIES_ORIGINAL_MECHANICS.md`, `ARCADE_GAMEPLAY_POLICY_PROPOSAL.md`.
Обновлены: `VISUAL_LOGIC_IMPLEMENTATION_ROADMAP.md`, `VISUAL_LOGIC_GRAPHICS_STRATEGY.md`, `FUTURE_CATEGORY_STANDARD.md`.

## Главные выводы
1. **Механик:** 23 существующих семейства (1 классика + 13 `vg` + 9 `vi`; 438 заданий) и 11 новых (165 заданий) = 34 семейства, 603 задания. Активны в игре только 438; новые — лишь доменный слой (нет UI, анимаций, тест-режима, интеграции).
2. **Дубли (подтверждены кодом):** Cube Folding ⇄ `vg` CUBE_NET ⇄ `vi` CUBE_NET (3 копии); Shape Key ⇄ `vg` KEYHOLE; Perfect Fit ⇄ `vi` POLYOMINO; Dissection ⇄ `vi` DISSECTION/SILHOUETTE; Mosaic ⇄ `vi` MOSAIC; Shadow ⇄ `vg` SILHOUETTE; Perspective/Three Views ⇄ `vg` SPATIAL; Rush Hour ⇄ Klotski; MATRIX/ABSTRACT/SEQUENCE.
3. **Однообразие:** пиксельные `Figure` (8 семейств `vg`), клеточные поля `vi`, воксели (Shadow/Perspective/Three Views/Perfect Fit/Cube Folding). Окончательная оценка — по скриншотам владельца [не проверялось].
4. **Shadow:** текущее ядро — воксели + целочисленный косой свет, только ортографика. Для целевой концепции нужно **новое локальное ядро** (`shadow3d`, Canvas, без 3D-движка); старое остаётся как режим D1/эталон. Спецификация готова, реализация не начата.
5. **Mosaic:** подтверждены три однородные сетки (квадрат/треугольник/гекс), код ребра (символ|цвет|полярность), повороты, якоря, ложные детали; отражение — только `vx-mos-015`. **Смешанных многоугольников нет.** Даны 3 концепции (керамика, витраж, панно).
6. **HP в коде отсутствует** (только комментарии/баннер). Откат и «непройденное» также отсутствуют. Предложена центральная политика (`AttemptPolicy`, `AttemptTracker`, `DefeatPolicy`), классы механик A–E, риски.
7. **Mechanic Logic и Logic Quest:** первоначальные списки (~15–18 механик) **не найдены** ни в дереве, ни в истории всех веток; найдены лишь заглушки категорий (`52ce9b4`) и фиксация названий (`794d9ff`). Общий каталог найден **частично**: Word Logic №49, 56–60; Visual Logic №10, 12, 15, 16, 34–39, 41, 63–66. Остальные номера отсутствуют. Рекомендаций «10 из N» без исходного списка не даётся (только критерии).

## Статусы (предложения; ничего не применено)
- KEEP: `vl`, Cube Folding, Untangle, Tangram, Dissection, Rings (+ редизайн).
- VISUAL REDESIGN: Perspective, Three Views, Shape Key, Perfect Fit, Mosaic, `vg` ROTATION/ODD_ONE/FRAGMENT/COMPOSE, `vi` HEX/PARADOX/RUSH_HOUR/KLOTSKI.
- GAMEPLAY REDESIGN: Shadow.
- MERGE CANDIDATE: `vg` MATRIX/ABSTRACT/SEQUENCE, SILHOUETTE→Shadow, KEYHOLE→Shape Key, SPATIAL→Perspective/Three Views, CUBE_NET×2→Cube Folding, `vi` POLYOMINO→Perfect Fit, `vi` SILHOUETTE/DISSECTION→Dissection/Tangram.
- DEFER: Paper Folding, Mirror Geometry, Hidden Silhouettes, `vg` PAPER_FOLD/MIRROR (в связи с ними), Nonogram (→ Crosswords).

Полная таблица — `VISUAL_LOGIC_MECHANICS_AUDIT.md`.

## Обновлённая дорожная карта
5B.5 (аудит) → 5C (интерфейсы, группы: 5C.1 Размещение и формы — Tangram, Perfect Fit, Shape Key; 5C.2 Пространство — Shadow, Perspective, Three Views; 5C.3 Механизмы и узоры — Rings, Untangle, Mosaic; 5C.4 Развёртки и разрезы — Cube Folding, Dissection; 5C.5 Старые механики) → 5D (ограниченное наполнение, подсказки, 7 языков, интеграция) → 5E (финальная проверка, устройство). 5B.4 отложен.

**Минимальный объём релиза (предложение):** не считать 603 заданий пригодными автоматически; по 15 заданий на новую механику как стартовый пул; пересекающиеся старые семейства — кандидаты на слияние/временное исключение после утверждения; Shadow воксельный — переработать. Окончательные числа — после просмотра скриншотов.

## Performance Compliance (статический аудит)
| Требование | Статус |
|---|---|
| Lazy loading, нет массовой генерации при старте | `VisualDebugCatalog` строится из id без генерации [К]; `VisualExpansionCatalog` — ленивый, генерация по id [К по 5B.1–5B.3]; индекс каталога `PuzzleCatalogIndex.visual` вызывает `VisualCareer.levelAt` для `vg`-слотов — стоимость не измерена (существующий риск) |
| Ограниченные кэши, prefetch | `Prefetcher` готовит immutable-определения по id без влияния на XP/HP/прогресс [К]; кэш для новых механик — в 5C |
| UI-поток | Все новые домены — чистая математика; тяжёлые поиски обязаны идти в `Dispatchers.Default` (5C) |
| Recomposition/Canvas/ресурсы | Нет UI новых механик — проверить в 5C; правила в плане редизайна |
| Tangram | `SearchBudget` (узлы, мс, отмена), `requestHint(permit, budget)`: при остановке бюджета возвращается NOTHING_USEFUL **без списания подсказки**; подсказка для произвольного текущего состояния строится от предрасчитанного решения [К по 5B.3]. На десктопной JVM: полный поиск до 16 с, с бюджетом ≈0,2 с — **не доказательство для Android**. Обязательно фоновое выполнение в 5C. |
| Dissection | поиск подсказок с бюджетом; фаза разрезания `assemblable` (лимит 6000) пока **без бюджета** — устранить в 5C/5D |
| Слабые устройства (Redmi 13) | не измерялось |

## Готовность тест-режима
Существующие 438 заданий доступны в `VisualTestPanel` через `VisualDebugCatalog` (плитка на семейство, без влияния на XP/HP/прогресс) [К]. Для 11 новых механик тест-режим **отсутствует** (по условию — без фиктивных интерфейсов); нужно подключить в 5C по стандарту Word Logic. Скрытие в release — по `BuildConfig` (не проверялось сборкой).

## Локализация
Семь языков (en, uk, ru, it, es, de, fr), английский — fallback, китайский не возвращается. Новые механики Visual — языконезависимые данные (seed/символы). Оценка для Mechanic Logic / Logic Quest: ~35 строк на механику ×7 языков; для текстовых квестов — значительно больше.

## Известные ограничения
- Нет Android SDK/Gradle/устройства: Android-компиляция, Compose, снимки экрана, устройство — **не проверялись**.
- Оценки визуального однообразия, баланса D1–D5 по семействам и нагрузки на слабые устройства — предположения [П].
- Оригинальные списки Mechanic Logic / Logic Quest не найдены.
- Раздел «минимальный объём релиза» — предварительный.

## Тесты
Тесты **не запускались** на 5B.5: исходный код не менялся; последняя JVM-регрессия (5B.3, десктопная JVM) — 527 тестов успешно. Android-тесты не запускались никогда в этой среде.

## Список изменённых файлов
Только `docs/`: 6 новых, 3 обновлённых (см. выше). Проверка: `git diff --stat` не содержит файлов вне `docs/`.

## Дальше
Остановка. Ожидается утверждение: статусов (KEEP/REDESIGN/MERGE/DEFER), спецификации Shadow, состава Visual Logic для релиза, групп 5C и скриншотов существующих экранов.
