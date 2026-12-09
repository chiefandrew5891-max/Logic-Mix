# Visual Logic — отчёт о графическом редизайне

Ветка: `feature/stage-b`. Домен, ID, seed, голдены, Career/Arcade, подсказки не менялись.

## Инвентаризация
13 GeoFamily (`FigureArt`, `ArtStyle`) + 9 InteractiveFamily (`PlaceBoard`/`PieceArt`/`SlideNetBoards`) + классический `vl` (`TileCanvas`, без изменений) = 23 играбельных семейства + legacy.

| Механика | ID | Старый визуал | Новый визуал | Реализация | Ограничения |
|---|---|---|---|---|---|
| Rotation | ROTATION | цветные квадраты | асимметричные «штампы» с объёмом | FigureArt STAMP | — |
| Mirror | MIRROR | цветные квадраты | кристаллические грани, цельный контур | FigureArt CRYSTAL | — |
| Matrix | MATRIX | квадраты | кольца/бусины по значению | FigureArt RINGS | — |
| Sequence | SEQUENCE | квадраты | ромбы/треугольники/круги (GEMS) | FigureArt GEMS | — |
| Abstract | ABSTRACT | квадраты | плитки с фигурой на значение, не только цвет | FigureArt TILES | — |
| Silhouette | SILHOUETTE | квадраты | цельный тёмный/тоновый силуэт с контуром | FigureArt SILHOUETTE | — |
| Key & Lock | KEYHOLE | квадраты | золотая пластина с винтами и вырезом-скважиной; латунные ключи | FigureArt KEY | ключ — клеточный силуэт (модель) |
| Fragment | FRAGMENT | квадраты | керамика, пунктир «пропавших» клеток | FigureArt FRAGMENT | — |
| Spatial | SPATIAL | квадраты | псевдо-3D призмы | FigureArt EXTRUDE | — |
| Paper Fold | PAPER_FOLD | квадраты | лист в клетку с пробитыми отверстиями | FigureArt PAPER | — |
| Cube Net | CUBE_NET (interactive) | квадраты | слитые грани, сгибы, символы (косметика); при решении — настоящее шарнирное складывание (`NetFold.kt`) в изометрию, внутри поля; до решения куб не показывается | NetBoard + drawFoldedNet | 10 нетов складываются в единичный куб (юнит-тесты); символы косметические |
| Compose | COMPOSE | квадраты | стеклянные фрагменты | FigureArt GLASS | — |
| Odd One Out | ODD_ONE | квадраты | органические «капли» | FigureArt BLOB | — |
| Polyomino | POLYOMINO | отдельные кубики | цельная плита с общим контуром | PieceArt | — |
| Silhouette (place) | SILHOUETTE | кубики | сплошной регион + плоские детали с контуром | PieceArt/drawRegion | — |
| Dissection | DISSECTION | плитки | вырезные детали, золотой пунктир региона | PieceArt | модель клеточная; настоящие полигоны только в `vx`; нет SearchBudget |
| Mosaic | MOSAIC | цветные кубики | стеклянные плитки + символ на каждый цвет (цвет не единственный признак) | PlaceBoard | только однородные сетки |
| Hex | HEX | шестиугольники | кристаллические соты, янтарные гнёзда | PieceArt | — |
| Area Paradox | PARADOX | плитки | тетрадный лист, плоские детали с контуром | PlaceBoard + drawNotebookSheet | Before/After НЕ сделан: модель — обычная укладка, не парадокс (отдельная задача) |
| Rush Hour | RUSH_HOUR | блоки | парковка сверху, автомобили/грузовики, стрелка выезда, красная вспышка+haptic при блоке | SlideNetBoards | — |
| Klotski | KLOTSKI | блоки | прямоугольные блоки, зона выхода, вспышка+haptic при блоке | SlideNetBoards | — |
| Cube Net | CUBE_NET (interactive) | квадраты | слитые грани, сгибы, символы (косметика); при решении — настоящее шарнирное складывание (`NetFold.kt`) в изометрию, внутри поля; до решения куб не показывается | NetBoard + drawFoldedNet | 10 нетов складываются в единичный куб (юнит-тесты); символы косметические |
| Visual Patterns (vl) | — | фигуры | 3 скина (самоцветы / орнамент / контур-кольца), по id задания; шесть форм с сохранением симметрии вида | TileArt.kt + TileCanvas | различимость форм сохранена; визуально проверено в headless-рендере |

## Проверки
- Фактически выполнено: JVM-регрессия домена (540 OK на текущем коде + 9 новых тестов `VisualGeometryTest`: boundaryEdges, фолдинг всех 10 нетов); компиляция UI-файлов (`PlaceBoard`, `PieceArt`, `VisualArt`, `FigureArt`, `SlideNetBoards`) против Compose Desktop 1.7.3 без ошибок; офскрин-рендер PNG через `ImageComposeScene` — проверены глазами geo-стили, Mosaic, Dissection, Rush Hour, Net.
- Статически: `VisualScreen.kt` правился вручную, вне харнесса.
- Требует Android Studio: сборка Gradle, `VisualScreen.kt`, тесты, локализация.
- Требует устройства: плавность на S25/Redmi 13, haptic, анимации.
## Остаток и ограничения
1. Area Paradox: Before/After не сделан (модель — обычная укладка; нужна переработка ядра, отдельная задача).
2. Ключи KEYHOLE — силуэты клеток; настоящие бородки/кольцо требуют изменения домена.
3. Dissection: клеточная модель, нет SearchBudget (отдельная задача).
4. Mosaic: Path на плитку при перетаскивании — не измерено на Redmi 13.
5. Не проверено: Gradle-сборка и компиляция `VisualScreen.kt` (правилась вручную), локализация 7 языков, устройство.

## 11 vx-механик (ждут Stage 5C, не активированы)
Shadow, Perspective, Three Views, Cube Folding, Tangram, Shape Key, Perfect Fit, Dissection (полигоны), Rings, Untangle, Mosaic (расширенная). Tangram как играбельная механика отсутствует — только в `vx`.
