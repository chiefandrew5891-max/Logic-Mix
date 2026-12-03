# Word Logic — компоненты UI (Stage 4C)

Файл: `feature/wordlogic/ui/WordComponents.kt` (+ доски). Все компоненты строятся на `TileBox` и токенах `LogicMixTokens`, поэтому наследуют светлую/тёмную тему и фон приложения; отдельной темы Word Logic нет.

## Состояния (`TileState`)
`NORMAL`, `SELECTED`, `FILLED`, `CONFIRMED`, `ERROR`, `LOCKED`. Состояние различается не только цветом: меняется толщина рамки, а для TalkBack задаётся `stateDescription` (`wlm_state_*`).

| Компонент | Назначение |
|---|---|
| `TileBox` | базовая скруглённая плитка (анимация масштаба при выборе, семантика, кликабельность) |
| `LetterTile` / `AnswerSlot` | буква-кнопка / ячейка ответа |
| `WordTile` | слово/фрагмент (Proverbs, Semantic) |
| `GlyphCanvas` / `SymbolTile` | знак шифра, нарисованный Canvas по вектору `M/L/D` (сетка 0..3); без Unicode-символов |
| `CipherMapping` | строка таблицы «знак → буква» |
| `SelectionGroup` | рамка найденной группы: номер + название + цвет |
| `WordInputPanel` | клавиатура языка (`LetterLayouts`) + дополнительные буквы словаря (é, à, ñ…) |
| `PuzzleInstruction`, `PuzzleActionBar` | инструкция; Undo / Reset / Подсказка |
| `TileFlow` | перенос плиток целиками (`FlowRow`) — слова не рвутся |
| `BoardIo(act, tap)` | единый вход доски в ViewModel |
| `RebusPicture` | рисует концепт `RebusArt` через `Path` (разбор один раз на концепт, `remember`) |

Хост `WordMechanicScreen`: заголовок, инструкция, доска, уведомление (отказ/неверная попытка), панель подсказки, действия, карточка победы, `imePadding()` — клавиатура не перекрывает поле и кнопки.

Не реализовано отдельно: `CipherMapping` используется только в `CipherBoard`; `HintPanel` — внутренняя функция хоста.
