# Stage 5P.1 — report (partial)

Baseline: `2f4c4b1`. Backup branch: `backup/stage-b-before-5p1` (= `2f4c4b1`, untouched).
No Gradle/Android SDK/device was available: all Android code below is **not compiled**; JVM tests cover only the pure domain.

## Done

| Item | Status |
|---|---|
| Matchsticks: crossing sticks (`+` vertical vs horizontal) | Cause: `OP_H`/`OP_V` share one centre, hit test picked by centre distance and always took the horizontal. Fix: distance to the stick body (`domain/matchstick/StickHit.kt`), tie → stick drawn last. No size/graphics/puzzle changes. 8 JVM tests pass. Needs device check (touch on the vertical arm of `+`). |
| P0 "next puzzle" repeat/hang | Two generic causes fixed. (1) `PuzzleDirector.solved` did not advance the selection history for direct-entry (standalone) solves, so the seeded pick returned the same puzzle forever once the level pool was exhausted. (2) Every category VM ran "record win" and "next" as unordered coroutines, so a fast Next could read stale state; no double-tap guard; an exception skipped `assignments.solved`. New `core/balance/CompletionGate` orders finish→next and makes next single-flight; wired into Visual, Crossword, Matchstick, WordLogic, WordSearch(not gated, already locked), Sudoku, Number Logic VMs. JVM tests (`CompletionFlowTest`, 45 balance tests) pass. Not reproduced on device; VM wiring needs Android compile + device check. WordSearch VM keeps its own mutex (finish not gated yet). |
| P1 Sudoku hints | Limit of 2 lives in `SudokuGame.hint` (persisted via `encode`, kept through undo/reset/restore, rejected hint changes nothing). UI button disabled at 0, counter "Hints left: n of 2" in 7 languages. 6 JVM tests pass. |

## Not done in this pass (honest)
Global hint audit of other categories, safe prefetch / bounded definition cache, per-category lazy loading, Visual debug mode for the 438 old tasks, terminology pass, DataStore/audio/Compose audits, scalability tests, content inventory reconciliation (1407 index refs vs historic Word Logic counts), standards docs update. These remain open and are not claimed as implemented.

## Owner checks on device
1. Matchsticks: in a `+` puzzle, tap the vertical arm and the horizontal arm separately; move vertical → `−` remains.
2. Visual Logic, Mini Crossword (and other categories): solve, tap Next quickly several times; expect exactly one new puzzle.
3. Sudoku: third hint must be unavailable; reopen app mid-game, counter persists.
