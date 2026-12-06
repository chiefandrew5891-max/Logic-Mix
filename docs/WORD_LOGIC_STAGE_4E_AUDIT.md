# Word Logic — Stage 4E audit

Environment: no Gradle / Android SDK; Android and Compose code was **not compiled or run**. Real checks: JVM tests (kotlinc + JUnit) and static audit.

## Catalog (prepared packs in `assets/wordlogic/packs`, excluding the review folder)
By mechanic: Ancient Cipher 310 (100 universal), Word Ladders 340, Rebus 728, Cryptograms 286, Proverbs 349, Semantic 350 = 2363 prepared.
By language: en 354, ru 309, uk 274, it 328, es 346, de 309, fr 343, universal 100.
By difficulty: D1 371, D2 721, D3 507, D4 601, D5 163.
Active pool (JVM tests): **2281**; the rest are Rebus puzzles excluded for ambiguous/missing pictures (ids kept).
REVIEW_REQUIRED: 31 in `assets/wordlogic/review` (de 3, en 4, fr 9, it 3, ru 7, uk 5), test panel only.
No duplicate ids across packs and review (checked by script and by `CatalogTest`); no zh data.

## Findings
- No `pointerInput` in Word Logic; all boards are tap-based; no stale-callback risk found.
- `WORD_LOGIC_DEBUG`: true in debug, false in release (`app/build.gradle`).
- Build regressions from the Chinese removal were fixed earlier (`WordLogicDebugRoute`, `ProverbLayout.show`, `animateFloat` import); a heuristic sweep of all changed files found no further missing imports.
- Not verified here: rendering, themes, small screens, keyboard, process death, Career/Arcade on device. See the owner checklist in the report.
