# Standard for new categories (Visual Logic, Mechanic Logic, Logic Quest)

Based on Number Logic and Word Logic.

- **Languages:** exactly seven — en, uk, ru, it, es, de, fr. English is the fallback for any other system locale. No Chinese.
- **Difficulty:** five levels, mapped to the global difficulty scale.
- **IDs:** stable, never renumbered; parsed by `PuzzleId`. A saved id that no longer exists is skipped without HP/XP loss.
- **Integration:** Career and Arcade via `PuzzleDirector` / `PuzzleSelectionEngine`; only active content is selectable; existing safe fallback when a language has none. No category opens empty.
- **State:** multi-step puzzles persist the exact board; Undo/Reset keep the used-hint count; restoring never swaps in a random puzzle; a win is rewarded once.
- **Hints:** up to three useful hints (concrete → substantial → large, never auto-solving); no charge when nothing useful exists; guarded against rapid taps; no XP for hints; `HintPermit` stays the hook for a future Rewarded Video.
- **UI:** light and dark theme, selected background, premium style, tap targets, whole-word wrapping, adaptive layout instead of smaller fonts. In Compose, handlers must read current state (`rememberUpdatedState` / keyed `pointerInput`); prefer taps.
- **Graphics:** licensed professional vector assets for static pictures (record licence per resource); programmatic graphics for interactive objects; no hand-drawn primitives where a proper asset exists; fully offline, no runtime image loading.
- **Test mode:** isolated debug panel (mechanic, difficulty, id, prev/next, restart, hint reset); no XP/HP/stats/achievement effects; gated by `BuildConfig.<CATEGORY>_DEBUG` (true in debug, false in release); works with a plain Run, no special Gradle flags.
- **Content:** automatic validation (unique ids, checksums, answers, explanations, hints, solvability, assets present, licences); statuses VERIFIED / REVIEW_REQUIRED / REJECTED; REVIEW_REQUIRED never enters the normal pool; never claim native review that did not happen.
- **Tests:** JVM tests for domain/catalog; regression tests for every fixed bug; list separately what was run, what was only audited statically, and what needs a device.
- **Original content must work fully offline.**
- **Performance:** follow [PERFORMANCE_STANDARD.md](PERFORMANCE_STANDARD.md) (lazy catalogs, per-language loading, sized images, bounded caches, lifecycle-aware animations).

## Performance Compliance (обязательный раздел для каждой новой механики)

Перед приёмкой механики в отчёте должно быть подтверждено (см. `PERFORMANCE_STANDARD.md`, п. 1–19):

- [ ] id и сложность задания доступны без запуска генератора; тест «индекс == сгенерированное».
- [ ] Генератор детерминирован, с ограничением попыток; валидация — в тестах.
- [ ] Определение задания готовится через `Prefetcher`/`BoundedCache`; прогноз — только `PuzzleAssignments.peekNext`.
- [ ] Завершение задания идёт через `CompletionGate` (`finish(scope, settle) { … }`), слот директора закрывается в `settle`.
- [ ] Подсказки ограничены через `HintPolicy` на уровне модели (кнопка не обходит лимит).
- [ ] Статическая геометрия кэшируется (`drawWithCache`/`remember`); нет бесконечных анимаций без учёта жизненного цикла.
- [ ] Крупные растры — через `SizedImage`.
- [ ] Запись в DataStore — только по логическим событиям.
- [ ] Для debug-режима используется общий принцип: без XP/HP/прогресса/сохранений.
- [ ] Тест масштабируемости каталога (по образцу `CatalogScalabilityTest`).
- [ ] Термин в интерфейсе: «Задание/Puzzle…», «Уровень» — только для уровня игрока.

## Единый стандарт тестовых режимов (обязателен)

Все существующие и будущие тестовые режимы игровых категорий имеют единый интерфейс и одинаковую логику управления. **Эталон — тестовый режим Word Logic** (`WordMechanicScreen.DebugPanel`); реализация Visual Logic (`VisualTestPanel`) повторяет его: плитки `WordTile`/`TileFlow`, `ActionButton`, `InfoNote`.

Обязательные возможности:

- Список всех механик категории (плитки) и выбор конкретной механики.
- Выбор сложности (все / 1–5).
- Выбор конкретного задания (плитки с номерами и/или ввод ID).
- Отображение ID открытого задания.
- «Предыдущее»/«Следующее» — только внутри выбранной механики (и выбранной сложности), не по общему каталогу.
- Перезапуск задания (с обнулением подсказок).
- Возврат к списку механик.
- Прямой доступ к любому заданию без решения предыдущих.

Ограничения: доступен при обычном Run (`BuildConfig.DEBUG`/`<CATEGORY>_DEBUG`), отсутствует в release; не начисляет XP, не расходует HP, не меняет прогресс, статистику, сохранения, Career/Arcade, директор и аналитику; не создаёт полные модели всех заданий сразу (индекс по id/механике/сложности, модель — только при открытии).

Применяется к Visual Logic, Mechanic Logic, Logic Quest и всем будущим категориям. Каждая новая механика появляется в тестовом режиме сразу после реализации её игрового интерфейса. Отдельные варианты тестовых режимов без объективной технической необходимости не создаются; общие UI-компоненты переиспользуются. (Number Logic пока использует прежнюю панель с фильтром по механике; приведение к эталону — отдельная задача.)
