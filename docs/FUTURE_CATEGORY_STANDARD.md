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


## Визуальное разнообразие механик (обязательный стандарт)

**Унификация программной инфраструктуры не должна приводить к унификации самих игр.**

Единое во всех категориях: премиальный стиль LogicMIX, навигация, кнопки, типографика, системы XP/HP/подсказок, тестовые режимы, общие математические и программные компоненты. Индивидуальное для каждой механики: игровое поле, игровые объекты, композиция, способ взаимодействия, характер анимаций, визуальная обратная связь. Один универсальный интерфейс перемещения квадратных плиток для всех механик недопустим. Переиспользование Canvas, алгоритмов и обработчиков жестов приветствуется. Перед реализацией интерфейсов механики её визуальная концепция отдельно проверяется (Visual Logic — Stage 5C; концепции: `VISUAL_LOGIC_GRAPHICS_STRATEGY.md`).

## План Crosswords: Nonogram

Nonogram (бывш. механика №63 Visual Logic) перенесён в категорию Crosswords решением владельца (Stage 5B.3). Сохранённое описание для будущего этапа:

- **Принцип.** Японский кроссворд: числа по строкам и столбцам, клетки пусто/заливка/крест.
- **Модель.** Бит-маска сетки; подсказки строк (блоки); состояние клетки ∈ {EMPTY, FILLED, CROSS}.
- **Генерация.** Рисунок (симметричные глифы или карточки) → подсказки → `LineSolver` + DFS считает решения (≤ 2); принимается только единственное решение; плотность 40–65%; ограничение узлов поиска (`SearchBudget`).
- **Проверка.** `rows(state) == clues` и `cols(state) == clues`.
- **Сложность.** D1 5×5; D2 7×7; D3 10×10; D4 12×12/15×10; D5 15×15 с глубоким выводом.
- **Подсказки.** строка/столбец с однозначной клеткой → клетка → подсветка области (без авто-заливки).
- **Управление.** режим «залить/крест», тап и drag по линии; Undo/Reset.
- **Открытый вопрос.** Источник рисунков (алгоритмические узоры либо пиксель-арт из Noto Emoji, Apache-2.0).
- **Совместимость.** Не перестраивать Mini Crossword; `VxMechanic.NONOGRAM` в Visual Logic остаётся неиспользуемым.

## Решения владельца, зафиксированные в Stage 5B.5

- **Стратегия первого релиза:** качество и разнообразие важнее количества. Stage 5B.4 исключён; Paper Folding, Mirror Geometry, Hidden Silhouettes отложены (описания и идентификаторы сохраняются).
- **Picture Puzzle** — самостоятельная механика категории **Casual Games** (рядом с Lines и Two Dots), не Visual Logic. Концепция: исходные изображения, программная нарезка, перемешивание, drag, вращение на высоких сложностях, проверка, рост числа деталей, тематические коллекции, позднее фигурные пазлы; один исходный образ вместо PNG на фрагмент; только изображения с разрешённой коммерческой лицензией.
- **Crosswords** — будущая самостоятельная категория: Mini Crossword (существующий, прогресс сохраняется), Classic Crossword, Arrowword (скандинавские сканворды), Nonogram (японские кроссворды), другие позднее. Sudoku, Word Search и Fillwords остаются отдельными категориями. Реорганизация не выполняется в 5B.5.
- **Arcade-политика** (попытки/откат/подсказки) — только проект: `ARCADE_GAMEPLAY_POLICY_PROPOSAL.md`.
- **Mechanic Logic / Logic Quest:** первоначальные списки механик в репозитории не найдены (`FUTURE_CATEGORIES_ORIGINAL_MECHANICS.md`).
- **Тест-режим:** единый стандарт Word Logic сохраняется: выбор механики, сложности, задания; ID; prev/next в механике; перезапуск; возврат к списку; прямой доступ; без влияния на XP/HP/достижения/статистику/сохранения; скрыт в release.


## VISUAL DIVERSITY STANDARD

Каждая механика обязана иметь узнаваемую индивидуальную графику, соответствующую её смыслу. Универсальный renderer не должен навязывать одинаковые объекты; квадратные блоки допустимы только если оправданы правилами; reuse кода не должен давать визуальную однообразность; графика новой механики проектируется отдельно и соответствует PERFORMANCE_STANDARD.md. Подробности: `VISUAL_LOGIC_GRAPHICS_STRATEGY.md`.


## GLOBAL HELP STANDARD (обязательно)

Ни одна новая категория или игровая механика LogicMIX не считается полностью реализованной без: (1) индивидуальной локализованной инструкции на 7 языках (en, uk, ru, it, es, de, fr), (2) регистрации в `HelpRegistry`, (3) кнопки справки «?» в стандартной верхней панели (`GameHeader(help = HelpSpec(topicId))`). Требование распространяется на будущие Scandinavian Arrowwords, Mechanical Logic, Logic Quests и все последующие категории. Проверяется `HelpSystemTest`. Подробности: `GLOBAL_PUZZLE_HELP_SYSTEM_REPORT.md`.



## NO AUTOMATIC ANSWER REVEAL (обязательно для интерактивных головоломок)

**Нет автоматического раскрытия правильности (ML-01.2).** Интерактивная головоломка не раскрывает правильность промежуточных действий игрока (подсветка, звук, отказ), если это не специально предусмотренное правило механики. Допустимость действия (технически возможно: своя ось, деталь не дублируется, ось свободна) и математическая правильность решения — разные понятия: валидатор работает только при финальной проверке и не используется для бесплатных подсказок. Игрок вправе собрать неверную конструкцию и обнаружить ошибку лишь при «Проверить»; кнопка проверки никогда не блокируется из-за неверной конструкции (её доступность — тоже подсказка). Пробный запуск не должен быть бесплатной проверкой: либо объединяется с проверкой, либо не показывает ничего о правильности. Официальные подсказки — отдельный ограниченный ресурс (`HintPolicy`/`HintPermit`).



## ALL OBJECTS INSIDE THE PLAY AREA (обязательно)

**Всё в границах поля (ML-01.3).** Все игровые объекты, контуры, стрелки, наконечники, индикаторы, кольца, эффекты и анимации полностью помещаются внутри отведённой игровой области с внутренним отступом (≈14 dp); без `clipToBounds` как «решения». Масштаб адаптивный и считается по полным визуальным габаритам (включая максимально возможную деталь на любой свободной оси, обводки и стрелки) заранее, только из задания, поэтому картинка не меняет размер и положение при установке деталей, подсказках, победе и вращении. В Gear это `GearViewport` с тестами `GearViewportTest`.


## TASK CONDITION ABOVE THE BOARD (обязательно, ML-08.1)

**Условие задания над игровым полем.** Основное условие каждой головоломки — краткое, конкретное, локализованное на 7 языков (en, uk, ru, it, es, de, fr) — располагается непосредственно над игровым полем. Порядок экрана: (1) заголовок механики и кнопка «?», (2) показатели сложности и попыток, (3) условие задания, (4) игровое поле, (5) интерактивные элементы или варианты ответа, (6) кнопки управления, подсказки и проверки. Запрещено размещать условие под кнопкой «Проверить» или внизу прокручиваемого экрана; запрещены общие формулировки вроде «Вычислите ответ по числам» (примеры: «Какой сосуд наполнится первым?», «Поднимите грузы до целевых отметок»). Подробные правила остаются в справке «?». В коде: `TaskCondition(text)` (`CategoryChrome.kt`). Сообщения обратной связи (ошибка, подсказка) допустимы под кнопками. Распространяется на все будущие механики.
