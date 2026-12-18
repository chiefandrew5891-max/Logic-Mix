# Global Puzzle Help System — технический отчёт

## Архитектура
- `domain/help/` — чистый Kotlin: `HelpTopic` (id, версия, заголовок, разделы, примеры; `Loc` на 7 языков), `HelpRegistry` (единый реестр, ~61 тема, по одной на механику), `HelpIntroLedger` (состояние ознакомления, ключ `help.intro.<id>` = `<версия>:seen|skipped`), `MatrixHelpExamples` (учебные модели секторных операций через `MxLogic.apply`).
- `core/help/` — `HelpIntroStore` (Hilt, SharedPreferences `help_intro`), `LocalAppLanguageTag`, `LocalHelpIntroStore`, `LocalHelpExampleRenderer`.
- `core/designsystem/HelpUi.kt` — `HelpSpec`, `HelpButton`, `HelpDialog`; `GameHeader(help = HelpSpec(topicId))` показывает «?» справа, стиль кнопки назад (`HeaderIconButton`).
- `feature/visual/MatrixHelpExampleView.kt` — рисует примеры через существующий `MxCellView`; контент создаётся лениво при открытии диалога.
- Язык справки — из настроек LogicMIX (`LanguageResolver.effective`), а не из системы; тот же источник применён к MxText и заголовку LevelUp.
- Справка не трогает HintPolicy/HintPermit, попытки, XP, прогресс. Таймер Sudoku ставится на паузу (`setHelpOpen`). Debug (`persist=false`) хранит ознакомление только в памяти.

## Режимы
Career, Endless, Arcade, Debug/Test используют одни и те же Route/Screen-композиции с `GameHeader`, поэтому справка и её контент общие.

## Покрытие (категории → темы)
| Категория | Темы |
|---|---|
| Number Logic | num.attention, balance, hidden_relation, matrix, missing_op, mixed, order_ops, parentheses, pyramid, sequence (и др., 21 тема) |
| Matches | match.equations, figures, roman, shapes (+ формы) |
| Word Logic | 5 legacy + 6 механик |
| Crossword / Mini | crossword |
| Word Search / Fillwords | wordsearch |
| Sudoku | sudoku |
| Casual | orb_lines, two_dots |
| Visual Logic (18) | classic, keyhole, keyhole_v3, fragment, spatial, paper_fold, cube_net, composition, odd_one_out, sequence, polyomino, dissection, mosaic, hex, paradox, rush_hour, klotski, matrix_v2 |

Всего индивидуальных инструкций ≈ 61; языки: en, uk, ru, it, es, de, fr — 7/7 (проверено тестом). Abstraction/Silhouette/Mirror/Rotation не возвращались.

## Результаты тестов
- `HelpSystemTest` (15 тестов: полнота реестра, 7 языков, выбор языка, ознакомление, версии, изоляция debug, математика примеров Matrix V2) — **OK (15/15)**, запущен локально через kotlinc + JUnit (domain-часть).
- Android-сборка, `testDebugUnitTest`, `assembleDebug` и UI-тесты локально не выполнялись (нет Android SDK). Compose-код проверен только чтением. CI-запуски на пуши требуют ручного одобрения владельцем (`action_required`).
- Проверка на физическом смартфоне **не выполнялась**.

## Известные ограничения
- Заголовок центрируется между кнопками, при наличии таймера/рестарта не строго по центру экрана.
- Зелёный CI не подтверждён.
- UI-тесты диалога (Compose) не добавлены.

## Как добавить справку новой механике
1. Создать `HelpTopic` (стабильный id, version, `loc(...)` на 7 языках, разделы) в `HelpContent*.kt`.
2. Зарегистрировать в `HelpRegistry`/резолвере.
3. В экране: `GameHeader(help = HelpSpec(topicId, persist = !debug))`.
4. Запустить `HelpSystemTest`. При существенной смене правил — увеличить `version`.

## Проверка на смартфоне
1. Сменить язык в LogicMIX на отличный от системного — справка должна быть на языке LogicMIX.
2. Впервые открыть механику: диалог появляется сам; закрыть Back → «?» мягко подсвечивается; следующее задание — без авто-показа.
3. «?» в каждой механике и режиме (Career/Endless/Arcade/Debug); прокрутка, шапка и кнопки остаются на месте.
4. Sudoku: таймер стоит, пока справка открыта.
5. Подсказки/попытки/XP не меняются; светлая/тёмная тема; крупный шрифт; Matrix V2 — примеры ∪ ∩ − ⊕ и поворот.
