# Mechanical Logic — архитектура (Stage ML-0)

## Слои и пакеты
| Слой | Где | Содержимое сейчас |
|------|-----|-------------------|
| Domain | `domain/mechanical/` (без Compose) | `MechanicalModel` (группы, статусы, D1–D5), `MechanicalCatalog` (18 записей), `MechanicalContracts` (контракты и чистая сессия), `MechanicalRegistry` (реестр, модули, доступ, выбор в Test Mode) |
| Application / Session | `MechanicalSession` | perform / undo / restart / snapshot / restore; счётчики подсказок и попыток меняются только явными вызовами, ход игрока их не тратит |
| Presentation | `feature/mechanical/` | `MechanicalLogicRoute` — debug-каталог; `MechanicalUiRegistry` — точка регистрации экранов механик (пуста) |
| Rendering | — | на ML-0 ничего не добавлено: используются существующие `LogicMixTokens`, Canvas-компоненты; графические материалы появятся с первой механикой по референсам владельца |
| Integration | `HelpContentMechanical`, `MainActivity.Routes` | категорийная справка, debug-маршрут |

Намеренно не создано: универсальный физический движок, общий набор команд, игровой цикл, генераторы и фиктивные задания.

## Контракт интерактивной механики
`Initial State → Player Action → State Transition → Validation → Updated State`.
- `MechanicalPuzzle<Task, State, Action>`: `initialState`, `isLegal`, `apply`, `outcome` (IN_PROGRESS / WON / LOST), необязательный `hint`.
- Типы Task/State/Action свои у каждой механики; координаты пикселей не входят в состояние.
- Победа определяется только `outcome` по математическому состоянию; допустимы несколько путей решения. Сохранённая последовательность генератора не сравнивается с действиями игрока.
- `MechanicalStateCodec<State>`: версионированная сериализация; `decode` возвращает null для неизвестной версии.
- `MechanicalTaskRef(mechanicId, taskId, seed, generatorVersion, difficulty)` — воспроизводимость и сохранение.
- `MechanicalGenerator<Task>`: детерминированно по (difficulty, seed), локально, без сети/Firebase.
- `MechanicalTaskVerifier<Task>`: `problems` (корректность задания), `hasSolution`, `fitsDifficulty`, `fingerprint` (контроль повторов). Единственность решения требуется только если её требуют правила механики.
- Допустимость действий проверяет `isLegal`; достижение цели — `outcome`.

## Реестр и статусы
`PLANNED → IN_DEVELOPMENT → DEBUG_READY → VERIFIED → AVAILABLE` (порядок enum = зрелость).
- `isTestable` (≥ DEBUG_READY) и `canOpenInTestMode` требуют зарегистрированный `MechanicalModule` с генератором, валидатором, D1–D5 и `hasTestMode`.
- `forGameModes()` возвращает только AVAILABLE — сейчас пусто, поэтому Career, Endless и Arcade их не видят. `GameCategory.MECHANIC_LOGIC.isPlayable == false` не менялось.
- `MechanicalRegistry.problems()` проверяет согласованность (статус без модуля, AVAILABLE без справки, дубли).
- Модули регистрируются в `MechanicalRegistry.modules`, экраны — в `MechanicalUiRegistry`, справка — в `HelpContentMechanical`/`HelpRegistry`. Ленивая инициализация: ничего из механик не грузится при старте.

## Доступность
- Debug: карточка категории открывает `mechanical_logic` (каталог 18 механик со статусами). Планируемая механика показывает «не реализована» и никогда не открывает пустой экран.
- Release: `Routes.forCategory` возвращает Coming Soon; debug-маршрут не регистрируется. Test Mode отсутствует в release.
- Экран не получает репозиториев: прогресс, XP, жизни и подсказки не затрагиваются.

## Справка
Тема `mechanical.category` (7 языков, только общее описание). Кнопка «?» в `GameHeader` с `persist = false` — не открывается автоматически, не тратит подсказки/попытки/XP. Индивидуальные инструкции механик не написаны (фиктивные не показываем).

## Экономика, сохранение, звук
- Награды, XP, жизни и подсказки — существующие системы; отдельной экономики нет. Момент фиксации ошибки определяется правилами каждой механики; промежуточные действия ошибкой не считаются.
- Сохранение: `MechanicalSnapshot` (ref, версия состояния, текст состояния, подсказки, попытки). Форматы других категорий не тронуты.
- Звук: используется существующая `Sfx`; новых файлов нет.

## Тестирование
`MechanicalFoundationTest` (реестр, ID, номера, группы, 7 языков, статусы, исключение из режимов, debug/release) и `MechanicalContractsTest` (контракты на тестовой модели, существующей только в тестовом коде). `HelpSystemTest` расширен темой категории.
