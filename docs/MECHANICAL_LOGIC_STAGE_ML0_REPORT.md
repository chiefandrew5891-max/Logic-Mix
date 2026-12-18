# Stage ML-0 — отчёт

## Сделано
- Реестр 18 механик (`MechanicalRegistry`), все `PLANNED`, стабильные ID `ml.*`, оригинальные номера, 6 групп, названия/описания/статусы на 7 языках.
- Контракты: головоломка, кодек состояния, генератор, верификатор, `MechanicalTaskRef`, чистая `MechanicalSession` с undo/restart/snapshot/restore.
- Доступ: `MechanicalAccess.foundationVisible` (только debug); `forGameModes()` пуст; `isPlayable` категории не менялось.
- Справка: тема `mechanical.category` (7 языков); индивидуальных инструкций нет.
- UI: debug-каталог `MechanicalLogicRoute`, `MechanicalUiRegistry` (пуст); release — Coming Soon.
- Тесты и документация (master plan, architecture, template).

## Переиспользовано
`CategoryScaffold`, `GameHeader`/`HelpSpec`, `Loc`/`loc`, `LogicMixTokens`, существующая навигация, `GameCategory.MECHANIC_LOGIC`, строка `category_mechanic_logic`, `BuildConfig.DEBUG`.

## Не менялось
Экономика, подсказки (HintPolicy/HintPermit), другие категории и их Test Mode, Gradle/SDK, `game_mechanic_logic.png`, зависимости.

## Проверки
- Локально (kotlinc + JUnit, только domain): `MechanicalFoundationTest`, `MechanicalContractsTest`, `HelpSystemTest` — 38 тестов OK.
- Не проверено локально: сборка Android, `assembleDebug`, Compose-код (нет Android SDK), UI-тесты, физический телефон. Эти проверки — CI и владелец.
- CI-прогоны для моих пушей требуют ручного одобрения в Actions.

## Ограничения
- Краткие описания механик предварительные.
- Release-ограничение обеспечено маршрутом (`BuildConfig.DEBUG`), автоматического UI-теста нет.
