# Word Logic Expansion — архитектура (Stage 4A, проект)

Документ — проект, не реализация. Окончательные решения утверждает владелец проекта перед Stage 4B. Связанные документы: `WORD_LOGIC_CURRENT_AUDIT.md`, `WORD_LOGIC_MECHANICS_SPEC.md`, `WORD_LOGIC_LANGUAGE_DATA_STRATEGY.md`, `WORD_LOGIC_IMPLEMENTATION_ROADMAP.md`, `NUMBER_LOGIC_EXPANSION_DOMAIN.md`, `BACKEND_IMPLEMENTATION_PLAN.md`, `UI_ARCHITECTURE.md`, `VECTOR_GRAPHICS_ARCHITECTURE.md`.

## 1. Названия категорий (зафиксировано в Stage 4A)

Отображаемые названия — только через строки `category_*` (единый источник). Внутренние идентификаторы (`GameCategory`, ключи сохранения, id заданий, аналитика, БД) не менялись.

| Категория / enum | en | ru | uk | it | es | de | fr | zh-CN |
|---|---|---|---|---|---|---|---|---|
| Number Logic / `NUMBER_SEQUENCE` | Number Logic | Числовая логика | Числова логіка | Logica numerica | Lógica numérica | Zahlenlogik | Logique numérique | 数字逻辑 |
| Word Logic / `WORD_LOGIC` | Word Logic | Словесная логика | Словесна логіка | Logica verbale | Lógica verbal | Wortlogik | Logique verbale | 语言逻辑 |
| Visual Logic / `VISUAL_LOGIC` | Visual Logic | Визуальная логика | Візуальна логіка | Logica visiva | Lógica visual | Visuelle Logik | Logique visuelle | 视觉逻辑 |

Будущие категории (зафиксированы): **Mechanic Logic — Механическая логика**, **Logic Quest — Логические квесты**. В коде они уже существуют как «скоро» (`GameCategory.MECHANIC_LOGIC/LOGIC_QUEST`, `category_mechanic_logic/category_logic_quest` на 8 языках, совпадают с утверждёнными); Stage 4A их не трогал.

Единый источник: удалены дубли `game_title`, `lb_number_logic`, `lb_visual_logic`, `lb_word_logic`; `GameScreen`, `LeaderboardScreen`, `StyleInfoScreen` используют `category_*`; `style_info_play` теперь шаблон `%1$s`.

## 2. Принципы

1. **Client-first**: полный локальный стартовый каталог, работа офлайн; сервер — позже (см. `BACKEND_IMPLEMENTATION_PLAN.md`, этап E).
2. **Не смешивать несовместимые модели.** Number Logic использует `PuzzleDefinition` (привязан к `NumMechanic`) и `PuzzleGame<A,G>`. Word Logic получает **собственные** `WordMechanic`, `WordPuzzleDefinition`, `WordSession`, но **с той же формой контракта** (apply/undo/reset/hint/encode/restore, неизменяемое состояние, детерминированный seed, `SearchBudget`). Общий интерфейс (`LogicSession`) можно выделить отдельным рефакторингом после Stage 4E; Number Logic в Stage 4 не меняется.
3. Переиспользуем без изменений: `CategoryStore`/`CategoryGames.complete` (XP один раз на id), `monetization.arcade.activeFor`, `ContentLanguage`, `CategoryAvailability`, дизайн-систему (`CategoryScaffold`, `Card`, `ChoiceCard`, `GameToolRow`, `InfoNote`), `SearchBudget`, векторную графику (`VECTOR_GRAPHICS_ARCHITECTURE.md`).
4. Разделение слоёв: **domain** (чистый Kotlin, JVM-тесты) → **data** (пакеты, загрузка, проверка) → **ui** (Compose). UI не содержит правил.

## 3. Структура пакетов (предложение)

```
domain/wordlogic/                 // существующее — не ломаем (Legacy Classic)
domain/wordlogic/v2/
  WordMechanic.kt                 // CLASSIC_CHOICE, ANCIENT_CIPHER, WORD_LADDER, REBUS, CRYPTOGRAM, PROVERB, SEMANTIC_GROUP
  WordPuzzleDefinition.kt         // id, mechanic, language(nullable=neutral), difficulty 1..5, seed, formatVersion, payload
  WordSession.kt                  // контракт сессии (apply/undo/reset/hint(level)/encode/restore)
  text/TextNormalizer.kt          // нормализация по языку (см. стратегию данных)
  hint/HintLevel.kt               // HintContent(level, text, target?) — только данные, без действий
  cipher/ CipherModel, CipherSession, CipherGenerator, CipherValidator
  ladder/ LadderGraph, LadderSession, LadderSolver(BFS), LadderValidator
  rebus/  RebusModel (слои/токены), RebusSession, RebusValidator
  crypto/ CryptoModel, CryptoSession, CryptoGenerator, CryptoValidator
  proverb/ ProverbModel (5 подрежимов), ProverbSession, ProverbValidator
  semantic/ GroupModel, GroupSession, GroupValidator
data/wordlogic/
  WordPackManifest, WordPackLoader, WordPackVerifier, WordCatalog (упорядочивание/индекс)
feature/wordlogic/
  WordLogicViewModel (оболочка)  + board/ (CipherBoard, LadderBoard, …) + WordHintPanel
```

## 4. Доменные модели (эскиз)

```kotlin
enum class WordMechanic(val code: String) { CLASSIC("cl"), CIPHER("ac"), LADDER("wd"), REBUS("rb"), CRYPTO("cr"), PROVERB("pv"), GROUP("sg") }

interface WordPuzzleDefinition {
    val id: String               // стабильный, неизменяемый: "wl2-<code>-<lang|xx>-<NNNN>"
    val mechanic: WordMechanic
    val language: ContentLanguage?   // null = языконезависимое (xx)
    val difficulty: Int          // 1..5
    val seed: Long
    val formatVersion: Int
    val contentRev: Int          // растёт при правке контента; id не меняется
}

interface WordSession<A, S : WordSession<A, S>> {
    val solved: Boolean
    val moves: Int
    fun apply(action: A): S?          // null = недопустимое действие (состояние не меняется)
    fun undo(): S
    fun reset(): S
    fun hint(level: Int): HintContent // НЕ меняет сессию и поле
    fun noteHint(level: Int): S       // только счётчик/пометка «показано», без изменения поля
    fun encode(): String
}
```

Подсказка — `HintContent(level 1..3, text/resId, highlight: Target?)`. Подсветка (`Target`) — чисто визуальная, живёт в UI-состоянии, не в игровом поле, не засчитывает ход и не ставит букву. Счётчик подсказок хранится в сессии и влияет только на бонус «без подсказок».

## 5. Форматы данных

Паки — JSON в `assets/wordlogic/<lang|xx>/<mechanic>.json`, формат версионируется (`schema`).

```json
{ "schema": 1, "mechanic": "proverb", "lang": "de", "packVersion": 3,
  "puzzles": [ { "id": "wl2-pv-de-0007", "d": 2, "rev": 1, "kind": "fill",
                 "payload": { ... }, "hints": ["...","...","..."], "explain": "...",
                 "source": "wiktionary:Redewendung/..." } ] }
```
`manifest.json`: список файлов, `sha256`, `count`, `schema`, `packVersion`, `minAppVersion`, `sourcesLicense`.
Размерный бюджет данных Word Logic v1: **≤ 3 MB в APK (gzip внутри APK ≈ 1 MB)**; всё сверх — только серверные пакеты.

## 6. Идентификаторы, прогресс, версии

- id неизменяем и не зависит от порядка. Старые `wl-<lang>-NN` сохраняются как есть.
- **Порядок Career** задаётся полем `order` (сначала Legacy Classic, затем новые по возрастанию сложности и стабильному рангу). Новые задания и серверные пакеты **только дописываются/вставляются без изменения чужих id**.
- Рекомендация: заменить позиционный `levelIndex` на правило «первое нерешённое по порядку каталога» (решённые хранятся в существующей таблице `solved`). Тогда обновление каталога не ломает прогресс. До утверждения владельцем `levelIndex` остаётся (обратная совместимость).
- Состояние попытки: `CategoryStore.saveState("word_logic", puzzleId, encode())`; `encode()` начинается с версии формата (`v1|...`); `restore()` отбрасывает мусор и неверную версию → чистое состояние, как в `WordLogicGame.restore`.
- Список снятых id (tombstones): прогресс по ним сохраняется, XP не повторяется.

## 7. Целостность и «последний проверенный пакет»

Каталог = встроенные ассеты ∪ проверенные пакеты из `filesDir/wordlogic/verified/`. Загрузка пакета: скачать → `staging/` → проверить `sha256`, `schema`, `minAppVersion`, прогнать **те же валидаторы, что и тесты** (`problems()` для каждого задания, дубликаты по `dedupKey`, существование решения через решатель) → атомарно переименовать в `verified/`. Любая ошибка → остаётся предыдущий `verified/` или встроенный каталог. Подпись пакетов (ed25519) — задача серверного этапа, Stage 4A лишь резервирует поле `signature` в манифесте.

## 8. Детерминированная генерация

Применимо: Cryptograms (перестановка по seed из корпуса фраз), Ancient Cipher (универсальные символьные задания), Word Ladders (выбор пар из графа), Semantic Grouping (сборка сетки из проверенных наборов). Не применимо: Rebus, Proverbs (ручной контент). Генерация — офлайн-инструмент (`tools/`) с записью результата в пак; **в рантайме клиент пакеты не генерирует** (гарантия однозначности и размера). Seed хранится в задании для воспроизводимости.

## 9. Единая проверяемая цепочка действия (обязательна для всех досок)

Пользовательское действие → обработчик → актуальное выбранное состояние → доменное действие → валидация → новая сессия → `StateFlow` → UI.

Правила:
1. **Единый источник истины — `WordSession` внутри `StateFlow<WordUiState>` во ViewModel.** Выбранная ячейка/символ — часть состояния сессии (или `UiState`), а не локальный `remember` в нескольких местах.
2. Обработчики кнопок/клавиатуры **не получают значение выбора параметром из композиции**; ViewModel читает `_state.value` в момент вызова (`vm.onKey(ch)`), а не захваченную копию.
3. Callback в `pointerInput`/`Modifier.clickable` из `remember`-блоков — через `rememberUpdatedState(vm::onTap)`; ключи `pointerInput(rev)` содержат `rev`.
4. `WordUiState.rev` увеличивается при **каждом** изменении сессии (включая undo/reset/restore); все `remember`/`LaunchedEffect`/анимации ключуются по `rev` (урок Hourglasses `426c3c9`).
5. **Один источник геометрии:** `BoardLayout` (чистый класс) считает прямоугольники и `hitTest(point)`; и `Canvas` рисует, и `pointerInput` попадает по **одному и тому же** `BoardLayout` (урок Hashi hit-test). `hitTest` покрыт JVM-тестами.
6. Звук воспроизводится **только после** успешного доменного действия (`apply` вернул не `null`).
7. `hint()` не вызывает `apply`.
8. Тесты: домен (JVM) + тесты ViewModel (Turbine/`runTest`: действие → новое состояние → сохранение) + UI-тесты Compose (`createComposeRule`: клик по координатам → изменение состояния). Успешный доменный тест **не** считается доказательством работы UI.

## 10. Career / Arcade / XP / настройки

- Career: общий каталог Word Logic = Legacy (20) + новые; порядок по `order`.
- Arcade: `arcade.activeFor(WORD_LOGIC)` выдаёт «следующее нерешённое»; чередование механик — правило «не две подряд одной механики» (детерминированный перемешиватель по seed стадии), исключая механики, недоступные в языке (`WordMechanicAvailability`, аналог `CategoryAvailability`).
- Сложность: хранится 1..5; `ArcadeRules.tierOf` уже поддерживает 1..5 (1–2 → низкая, 3 → средняя, 4–5 → высокая). XP/награды — только через `CategoryGames.complete` (один раз на id).
- Настройки сложности/веса категорий: подключаются в 4D к существующим механизмам; в 4A они не менялись.
- Языковые ограничения механик — `WordMechanicAvailability` (таблица в спецификации механик). **Категория Word Logic не скрывается ни для одного языка**, включая zh-CN; правило скрытия Word Search и Mini Crossword для zh-CN сохраняется.
- Отсутствие контента в языке: вместо тихой EN-подмены — явное сообщение (для zh-CN — «нет заданий для этой механики», механика не показывается). Legacy-fallback на EN (для uk/it/es/de/fr) требует решения владельца (вопрос Q3).

## 11. Debug-каталог Word Logic

`WordLogicDebugCatalog` (только `BuildConfig.DEBUG`): 6 механик × 5 уровней = 30 + 3 краевых (длинный текст, диакритика, zh-CN-вариант) = **33 задания**. Отдельный префикс хранения (`word_logic_debug.*`), **не** пишет в таблицу `solved`, не начисляет XP, не двигает `levelIndex`. Каталог Number Logic не затрагивается.

## 12. Критический анализ и альтернативы

| Предложение | Риск | Альтернатива |
|---|---|---|
| Ancient Cipher и Cryptograms | Могут стать одной игрой с разным оформлением | Жёстко разведены (см. спецификацию, раздел «AC vs Cryptograms»); при отказе владельца — слить в одну механику с двумя режимами |
| Word Ladders на 8 языках | Для zh-CN не определена (нет «букв») | Исключить из zh-CN в v1; позднее — лестницы иероглифов (2-иероглифные слова) как отдельная адаптированная механика |
| Wiktionary/Kaikki как основной источник | CC BY-SA: share-alike для производных баз, требуется атрибуция | Использовать как *источник проверки*, а итоговые пакеты хранить отдельно и маркировать лицензией; юридическая проверка до 4B |
| wordfreq | Проект не поддерживается, данные CC BY-SA, часть источников со своими условиями | Использовать только для офлайн-фильтрации частоты при сборке, не распространять сырые данные |
| Словари LibreOffice (Hunspell) | Лицензии по языкам разные (GPL/LGPL/MPL/MIT и др.); для zh отсутствуют | Допускать только словари с совместимыми лицензиями; GPL-словари не вшивать |
| Серверная генерация | Усложнение до готовности клиента | Генерация офлайн в `tools/`, сервер лишь доставляет подписанные пакеты |
| Три уровня подсказок на каждую механику | Объём текстов ×8 языков | Подсказки генерируются из шаблонов + данных задания; уровень 3 — по сессии |
| Единый WordSession вместо Number-контракта | Дублирование | Тот же интерфейс по форме; общий базовый интерфейс — отдельный рефакторинг после Stage 4E |
| Много рендеров в Canvas | Производительность | Только Compose/Canvas, кэш `Path`/`TextMeasurer`; без растровых атласов |

## 13. Риски (сводка)

Лицензии данных; качество нативного контента в 8 языках (нужны носители); однозначность ответов (Rebus, Semantic Grouping); размер APK (бюджет ≤ 3 MB); производительность решателей (`SearchBudget`); регресс сохранений (тесты миграции `wl-*`); ошибки состояния Compose (раздел 9, UI-тесты); zh-CN — отдельный объём работы. Подробнее — `WORD_LOGIC_IMPLEMENTATION_ROADMAP.md`.

## 14. Stage 4B.1 — реализованная доменная архитектура и утверждённые решения

Пакет `domain/wordlogic` (чистый Kotlin, без Android-зависимостей, кроме `org.json` в `pack/`):

- `text/TextRules` — NFC, унификация апострофов/дефисов, `lowercase(Locale.ROOT)`, графемы (BreakIterator), Han-символы для zh-CN; диакритика и `ß` сохраняются; `ё→е` только в `TextMode.LENIENT_YO` и только для ru.
- `dict/` — `WordDictionary` / `WordAdmission`, `DictEntry`, `InMemoryWordDictionary` (индекс соседей по wildcard-корзинам). Полные словари — Stage 4B.2.
- `engine/` — `WordPuzzle`, `WordMechanic<P,S,A>` (чистые `initial/apply/isSolved/hint/encode/decode`), `Outcome`, `Hint` (3 уровня, ключи `wl.hint.<код>.<уровень>`), `WordSession` (неизменяемая, `revision`, undo до 200 шагов, reset сохраняет счётчик подсказок, подсказка не меняет доску), `MechanicPolicy` (языки/универсальность/целевые объёмы), `PuzzleId` (`reb-ru-0001`, `ac-uni-0001`), `WordLogicRollout` (новые механики не активны в Career/Arcade; debug-каталог выключен).
- `mech/` — отдельные модели: `AncientCipher` (легенда глифов, улики KnownWord/Anchor/Order/Sum, `CipherSolver` проверяет единственность ключа), `WordLadder` (BFS-проверка минимума, подсчёт кратчайших маршрутов), `Rebus` (формальные преобразования + флаг обязательной человеческой проверки для картинок), `Cryptogram` (детерминированный ключ без неподвижных точек, solver со словарём и бюджетом), `Proverbs` (FillBlank/OrderWords/MatchHalves/ByMeaning, источник и лицензия обязательны), `SemanticGrouping` (точные покрытия, объявленные альтернативные решения, необъявленные — ошибка валидации).
- Формальная проверка (`problems()`, solver'ы) отделена от смысловой: `ReviewStatus` (`AUTO_VALIDATED` / `NEEDS_REVIEW` / `HUMAN_VERIFIED`) никогда не повышается автоматически.
- `pack/` — контракт пакета (JSON, схема 1): manifest (схема, версия каталога, механика, язык, id заданий, SHA-256, источники/лицензии, генератор), `PackCodec` (не бросает исключений), `PackVerifier` (совместимость схемы, хеш по каноническому виду, id, дубликаты, политика язык↔механика, валидность заданий, лицензии), `LastVerifiedStore` (текущий + предыдущий слот) и `PackRepository` (порядок: последний проверенный → предыдущий → встроенный → `Unavailable`; кандидат ставится только после проверки и только если новее). Firebase/сеть не подключены.
- `progress/` — `WordProgress` по стабильным id (ключ `word_logic.progress.v2` в `CategoryStore.text`), `WordProgressMigration` (идемпотентна и монотонна: прогресс = ранее сохранённое ∪ решённые id из XP-журнала; позиционный `levelIndex` намеренно НЕ превращается в пройденные задания, т.к. он общий для языков; id вне текущего каталога не теряются). XP не начисляется повторно: миграция не вызывает `complete`, а `ProgressRepository` отклоняет повтор по id. Состояние незавершённой игры по-прежнему хранится под `word_logic.state.<id>`.
- `samples/` — 51 образец (не продакшн-каталог) и структура будущего debug-каталога (`WordLogicDebugCatalog`, пуст при выключенном флаге).

Утверждённые владельцем решения (Stage 4B.1): шесть механик; пять уровней; восемь языков (en, uk, ru, it, es, de, fr, zh-CN); 2180 новых + 20 существующих; универсальные задания считаются один раз, языковые — отдельно на язык; английский не заменяет отсутствующие языки (показывается локализованное сообщение); прогресс по стабильным id; Ancient Cipher ≠ Cryptograms; Word Ladders исключены из zh-CN v1; диакритика сохраняется, е/ё только где не ломает механику; приоритет собственному контенту и подтверждённым коммерчески совместимым лицензиям, CC BY-SA — только после отдельной проверки; client-first и полный офлайн.

Известное следствие: до Stage 4B.3 для uk/it/es/de/fr/zh-CN Word Logic показывает «задания пока недоступны» (раньше — английские задания с плашкой). Это прямое следствие утверждённого решения; Arcade может предложить категорию без заданий, пока не добавлен фильтр доступности (Stage 4D).
