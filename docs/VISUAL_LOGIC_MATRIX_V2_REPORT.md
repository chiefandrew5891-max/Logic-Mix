# Matrix V2 — report

Debug-only mechanic (`VisualTestMech.MatrixV2`, ids `mx2-dN-NN`); it replaces the Matrix tile of the debug panel, Career keeps the old Matrix.

## Mathematics (`domain/visual/matrix2`)
- Cell = glyph (shape 3, count 1-4, rotation 8 x 45°, size 3, fill 3) + 8-sector overlay mask.
- 19 pattern types: additive step (shape, count, rotation, size, fill), Latin (shape, size, fill), sum, difference, constant-per-row (shape, count, rotation, fill), overlay union / intersection / difference / XOR / rotation.
- Levels: D1 2x2, 1 rule, 4 options; D2 3x3, 1 rule, 5; D3 3x3, 2 rules, 6; D4 3x3, mask logic + 1 rule, 8; D5 3x3, mask + 2 rules, 10.
- Six families M1-M6 (forms, rings, sectors, stars, graphs, layers) each prefer their own properties and are drawn with their own glyph set.
- `MxGenerator` is seeded and parametric (generated on the device); `MxValidator` does not look at the generating rules: it finds every regularity fitting the visible cells and requires one common prediction and exactly one option equal to it.
- `MxCatalog`: 50 tasks (10 per level), unique by fingerprint. `MxText`: prompt, title and 3 hints in en, uk, ru, it, es, de, fr = 350 representations.
- `MxGame`: two attempts, three hints (`HintPolicy`/`HintPermit`), no free attempts on restart, a lost task is replaced by a fresh one of the same level.

## Art
References: `docs/img/matrix_v2/Matrix_V2_D1..D5.png` (navy tiles, gold frames, turquoise / violet gems). Drawn in Compose Canvas in `feature/visual/MatrixV2Ui.kt`. The "correct" numbers printed on the reference pictures are not used: every answer is computed and validated.
