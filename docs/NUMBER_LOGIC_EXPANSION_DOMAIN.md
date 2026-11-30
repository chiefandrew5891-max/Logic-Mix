# Number Logic Expansion — доменный слой (этап 2)

Пакет `domain/game/nummech/`. Чистый Kotlin, без Android. UI, строки, Career/Arcade и XP — следующий этап.

Контракт: `PuzzleDefinition`, `PuzzleGame` (apply/undo/reset/hint/encode + restore), `PuzzleGenerator`, `SearchBudget`.
Каталог: `NumMechCatalog` + `NUM_MECH_ENTRIES` — 295 заданий `nm-001..nm-295` (WJ 30, BS 30, CC 25, HG 20, BT 25, Hashi 30, MS 25, PY 25, KK 30, CA 25, MZ 30).
Существующие 113 заданий (`ns-*`, `nl-*`) не затронуты.

Ограничения: Kakuro до 7×7; криптарифмы только + и −; взвешивания Counterfeit необратимы (Undo откатывает только пометки);
Gradle/Android не проверялись, тесты запускались автономно через kotlinc + JUnit.

## Этап 3b — инфраструктура интеграции

- `NumberLogicCatalog` (408 заданий) — единый порядок; `playable(ready)` исключает механики без готового поля.
- `NumMechSessions/TypedSession` — общая сессия: действие, Undo, Reset, Hint (в тупике откатывает ход), encode/restore.
- `GameViewModel` обслуживает и старые, и новые задания (Career и Arcade используют один `GameRoute`): состояние поля хранится в `GameSessionStore.setState`, награда запрашивается один раз за загрузку (`completionClaimed`), повторный XP исключён `solved`-таблицей репозитория.
- `NumMechScreen.kt`: контейнер (ходы, Hint/Undo/Reset, результат) и реестр `NumMechBoards`. Он пуст, поэтому новые механики пока не показываются; добавление поля в реестр включает механику.
- Строки контейнера и названия механик — на 8 языках (`nm_*`).
- Не проверено: компиляция Compose/Hilt-слоя, Gradle, устройство, обе темы.

## 3B.1 — Integration verification

Environment: Gradle wrapper present (8.13, AGP 8.13.2, JDK 17), but the Android SDK cannot be downloaded (`dl.google.com` unresolvable), so no Gradle build, Compose/Hilt compilation, `GameSessionStoreTest`/`GameTest` or instrumented tests were run.

Verified offline: 69 standalone JUnit tests (domain, catalog 408, pyramid duplicates, sessions); all `nm_*`/`game_*` strings exist in 8 locales; Arcade hosts Number Logic via `GameRoute` and shared `monetization.arcade`, so existing Arcade achievements apply; duplicate XP is blocked by `solvedDao.insertIfAbsent` and `completionClaimed`; progress is keyed by id, so the reordered classic tasks keep progress.

Run locally (macOS, JDK 17):
`./gradlew assembleDebug testDebugUnitTest lintDebug`
`./gradlew :app:testDebugUnitTest --tests "*GameSessionStoreTest*"`
`./gradlew connectedDebugAndroidTest` (emulator required)


## Stage 3C — игровые поля

Зарегистрированы в `NumMechBoards`: Water Jugs (30 заданий), Balance Scales (30), Counterfeit Coin (25), Hourglasses (20). Доступно 218 заданий Number Logic (113 классических + 105 новых); оставшиеся 190 скрыты до появления полей (`NumberLogicCatalog.playable(NumMechBoards.ready)`, тест `stage3cBoardsExposeExactly218`).

Файлы `feature/game/nummech/`:
- `WaterJugsBoard` — один Canvas, вода в слое с маской; выбор сосуда → тап по другому = переливание; кнопки «Наполнить/Вылить»; анимация уровня 350–700 мс, струя, рябь, подъём сосуда, пульс при цели.
- `ScalesView` — общий компонент весов (коромысло на пружине, чаши подвешены к концам и остаются вертикальными, предметы падают на чашу). Используется Balance Scales и Counterfeit.
- `BalanceScalesBoard` — тап по гире (лоток или чаша) → тап по чаше/лотку. Для HIDDEN наклон показывает только знак.
- `CounterfeitBoard` — монеты одинаковы до решения; размещение на чашах — локальное UI-состояние; в домен уходят только Weigh/Mark/Accuse. Результат показывается, пока расстановка совпадает с последним взвешиванием. `nl_coin_glow` — только у верно названной монеты после победы.
- `HourglassBoard` — виртуальное время домена; переворот (поворот 180°, 600 мс), Advance (пересыпание + струя, 350–900 мс). Песок ограничен маской.

Все доски читают состояние из `TypedSession` при каждой ревизии и анимируют только разницу между двумя доменными состояниями; восстановленная партия показывается сразу в итоговом виде. Анимации не используют системный таймер игры. Звук, XP, достижения, подсказки, Undo/Reset и сохранение — через существующие `GameViewModel`/`NumMechContent`.

Известные ограничения: drag-and-drop не реализован (только нажатия); расстановка монет до взвешивания не сохраняется; Gradle-сборка и запуск на устройстве в среде разработки не выполнялись.

Stage 3C.6: графика всех четырёх механик Stage 3C — программная (Canvas), PNG удалены; доменные правила и каталог (408 заданий) не менялись. См. `VECTOR_GRAPHICS_ARCHITECTURE.md`.
