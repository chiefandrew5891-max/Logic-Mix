# Number Logic Expansion — доменный слой (этап 2)

Пакет `domain/game/nummech/`. Чистый Kotlin, без Android. UI, строки, Career/Arcade и XP — следующий этап.

Контракт: `PuzzleDefinition`, `PuzzleGame` (apply/undo/reset/hint/encode + restore), `PuzzleGenerator`, `SearchBudget`.
Каталог: `NumMechCatalog` + `NUM_MECH_ENTRIES` — 295 заданий `nm-001..nm-295` (WJ 30, BS 30, CC 25, HG 20, BT 25, Hashi 30, MS 25, PY 25, KK 30, CA 25, MZ 30).
Существующие 113 заданий (`ns-*`, `nl-*`) не затронуты.

Ограничения: Kakuro до 7×7; криптарифмы только + и −; взвешивания Counterfeit необратимы (Undo откатывает только пометки);
Gradle/Android не проверялись, тесты запускались автономно через kotlinc + JUnit.
