# Stage 5P.1 — report

Baseline: `2f4c4b1`. Backup branch: `backup/stage-b-before-5p1` (= `2f4c4b1`, untouched). `main` untouched (`9ab9faa`).

**Environment limit.** No Gradle / Android SDK / device. All Android code (ViewModels, Compose, Application) is **not compiled**; only pure-domain code was compiled with `kotlinc` and run with JUnit on a desktop JVM. All timings below are **desktop JVM**, not device numbers.

Legend: **V** = implemented + JVM-verified; **A** = implemented, Android compile/device check needed; **P** = partial; **N** = audited, change not needed; **B** = blocked (needs device/SDK).

## Fixes

| Item | Status |
|---|---|
| Matchsticks crossing sticks (`+`): hit test by distance to stick body, tie → stick drawn last (`StickHit.kt`, 8 tests) | V (touch on device: A) |
| P0 "next puzzle" repeat/hang. Causes: (1) `PuzzleDirector.solved` did not advance history for standalone solves; (2) unordered finish/next coroutines; (3) a throwing record skipped `assignments.solved`. | V (domain), A (VM wiring) |
| `CompletionGate.finish(scope, settle, block)`: ordered finish→next, single-flight next, `settle` (director slot) runs in `finally` under `NonCancellable`, failures contained. Wired in Visual, Crossword, Matchstick, Sudoku, WordLogic, Number Logic. WordSearch keeps its own mutex (record and next already under one lock; `completed` set after recording; finish made failure-safe: still calls `assignments.solved`). No second lock, so no deadlock. 7 flow tests: sequence, double tap, failing record, cancellation, failing next, state restore. | V / A |
| P1 Sudoku: hard cap 2 hints (model, persisted), UI counter, 7 languages | V / A |

## Hint audit (limits live in the model, button taps cannot bypass them)

| Category | Cap | Where |
|---|---|---|
| Number Logic | 3 per level | `MechHints` |
| Word Logic | 3 | `WordSession.MAX_HINTS` |
| New Visual (VxKernel) | 3 | kernel |
| Word Search | 3 | VM `canUseHint` |
| Sudoku | 2 | `HintPolicy.SUDOKU_MAX` |
| Crossword (letter + word) | 3 | `HintPolicy` (new) |
| Old Visual choice / place / slide / net (incl. VM net hint) | 3 | `HintPolicy` (new) |
| Matchsticks | unlimited by design: the hint only highlights a move, the player must make it | N |
| TwoDots, Orb | not capped, not changed | P |

Shared: `domain/hint/HintPolicy.kt` (`DEFAULT_MAX=3`, `SUDOKU_MAX=2`). `HintCapTest`: repeated taps never solve a puzzle. Buttons are not visually disabled except in Sudoku (extra taps are ignored).

## Item status

| Item | Status |
|---|---|
| Complete CompletionGate; WordSearch/Fillwords | V / A |
| Tests: sequence, double tap, exception, cancellation, restore | V |
| Global hint audit, no limit bypass | V (table above) |
| Safe prefetch: `Prefetcher` + `PuzzleAssignments.peekNext` (read-only, never saves, null for Arcade), wired into Visual VM; 5 tests | V / A |
| Bounded definition cache: `core/perf/BoundedCache` (weight LRU) | V |
| Prepare vs activate separation (prefetch builds an immutable model; `open`/`career` only on real open) | V / A |
| Lazy loading by category / mechanic / difficulty | N: index built on demand, per language, off Main (5P); holds ids and difficulty only; models are built by id |
| Cold start / initial initialization | P: `Application.onCreate` audited (music, effects, monetization, Play Games only if configured, WorkManager schedule); no catalog/dictionary/generator work. Measurement: B |
| Generators | P: audited; bounded attempts and deterministic seeds already in place; full validation stays in tests |
| Catalogs | V: 5P index off Main (JVM ~510 → ~125 ms) |
| Search algorithms | N: selection ~1 ms per pick at 3k–10k, 8 ms at 100k (JVM) |
| RAM | A: bounded caches, prefetcher released in `onCleared`, `SizedBitmaps.trim()` on `onTrimMemory` ≥ RUNNING_LOW |
| Compose / recompositions / Canvas / static geometry | P: static review only, no unsafe rewrites without a compiler |
| GPU | B: needs device profiling |
| Software backgrounds | N: no change (5P) |
| SizedImage | N: verified statically — off-Main decode with `inSampleSize` never below displayed size, cache keyed by resource id keeping the highest-resolution entry, re-decode only when a larger size is needed, byte-bounded LRU; `ImageSamplingTest` |
| Animations | N: infinite loops are lifecycle-aware or small (see 5P list) |
| Coroutines / background work | A: prefetch bounded (Semaphore, `maxPending`), cancelled on release; only `ContentSyncWorker` runs in background |
| DataStore | A: slider drag wrote on every tick, now ≤1 write per 100 ms (`sample`) with local drag state. Game states are written per logical move (kept). |
| Audio | P: audited statically, no change |
| Catalog scalability tests | V: `CatalogScalabilityTest` (JVM per pick: 3k ≈1 ms, 7.5k ≈2, 10k ≈1, 20k ≈3, 100k ≈8) |
| Content inventory | V (below) |
| Debug mode for 438 old Visual tasks | V (catalog, 3 tests) / A (VM, panel, route) |
| Terminology Task→Puzzle in 7 languages | V (strings), P (see below) |
| PERFORMANCE_STANDARD.md, FUTURE_CATEGORY_STANDARD.md (Performance Compliance) | done |
| Shared infrastructure for future mechanics | V: `BoundedCache`, `Prefetcher`, `peekNext`, `CompletionGate`, `HintPolicy`, `VisualDebugCatalog` |
| Regression testing | V (below) |

## Content inventory

- Static index (English): Number 408, Matchsticks 262, Visual 438, Crossword 5, WordSearch 12, Sudoku 160, WordLogic 10 (1407 refs).
- Word Logic new-mechanic packs add **2363** records (AC 310, CRY 286, PRV 349, REB 728, SEM 350, WLAD 340), loaded at runtime by `WordContent.selectionRefs(language)`; matches the historical "2363 prepared".
- Pack records per language: de 309, en 354, es 346, fr 343, it 328, ru 309, uk 274, universal AC 100. Active per language = own pack + universal, minus unplayable Rebus/Proverb filters (historically 2281).
- 60 inactive `vx-` Visual tasks stay out of the pool.

## Visual debug mode (debug builds only; corrected to the Word Logic pattern)

Route `visual_test/{test}` is registered only `if (BuildConfig.DEBUG)`; the VM flag requires `BuildConfig.DEBUG` and the `test` argument. Screen = Word Logic pattern: 23 mechanic tiles (classic choice, 13 generated families, 9 interactive families), difficulty tiles, numbered task tiles, task ID, Previous / Next / Restart **inside the selected mechanic**, back to the mechanic list, open by ID. All 438 tasks are reachable (`VisualDebugCatalog`, 4 tests: each task in exactly one mechanic). No XP, HP, achievements, progress, director, analytics, prefetch or saves; only one puzzle model is built at a time. Android UI not compiled.

## Terminology

Puzzle-meaning strings changed in all 7 languages (`cat_level`, `match_level`, `ws_level_info`, `ws_level_complete`, `ws_next_level`, `victory_level_complete`): Puzzle / Задание / Завдання / Rätsel / Desafío / Énigme / Rompicapo. Player-level strings (`home_level`, `arcade_level*`, `player_level_up*`) are intentionally unchanged. Other category-specific wording was not exhaustively swept (P). No identifiers renamed.

## Tests run (desktop JVM)

`CompletionFlowTest` (7), balance tests (45), `HintCapTest`, `PlaceTest`, `VisualLogicTest`, `SudokuHintLimitTest`, `PrefetchTest` (5), `CatalogScalabilityTest` (2), `VisualDebugCatalogTest` (3), `StickHitTest` (8). Not run: any Android/Compose/instrumented test.

## Unverified Android code

All VM edits (`gate.finish(..., settle=…)`, Visual VM prefetch and test mode), `VisualTestPanel`, `VisualScreen` / `MainActivity` wiring, `SettingsViewModel` volume throttling, `SettingsScreen` slider state, `LogicMixApplication.onTrimMemory`, `SizedBitmaps.trim`.

## Owner checks on device (Galaxy S25, Redmi 13)

1. Matchsticks `+`: tap the vertical and horizontal arm separately.
2. Solve a puzzle in each category and tap Next quickly several times: exactly one new puzzle.
3. Sudoku: third hint unavailable; counter persists after restart.
4. Debug build: Visual Logic → Test mode → prev/next/id; XP/progress unchanged.
5. Settings: drag the volume sliders; sound changes live, thumb does not jump.
6. Performance: cold start (`adb shell am start -W`), Android Studio Profiler / `dumpsys gfxinfo` / Perfetto in Career, Visual, Word Logic; compare with `2f4c4b1`.

## Blocked / remaining

GPU, frame-time, cold-start and RAM measurements on device; deep Compose/Canvas optimisation (needs compiler and profiler); TwoDots/Orb hint caps; full terminology sweep.
