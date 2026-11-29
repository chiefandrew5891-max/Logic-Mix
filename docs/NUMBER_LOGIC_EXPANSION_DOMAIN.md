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
