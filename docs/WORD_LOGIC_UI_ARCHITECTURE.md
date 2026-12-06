# Word Logic — архитектура UI (Stage 4C)

Статус: реализовано, **Android-часть не скомпилирована в среде агента** (нет SDK/Gradle); проверена только чистая логика (kotlinc + JUnit, 127 тестов `domain/wordlogic`). Сборку и проверку на устройстве выполняет владелец.

## Слои

| Слой | Пакет | Содержимое |
|---|---|---|
| Домен (чистый Kotlin) | `domain/wordlogic/play` | `WordGame` (неизменяемая обёртка сессии), `WordMechanics` (puzzle → правила), `WordCatalog`, `WordUiModels` (раскладки), `WordCompletion` (`NoReward`, `WinOnce`) |
| Rebus | `feature/wordlogic/rebus` | `RebusArt` (векторный реестр), `RebusRenderModel`, `RebusPicture` (Canvas) |
| UI | `feature/wordlogic/ui` | `WordMechanicViewModel`, `WordContent`, `WordMechanicScreen` (хост), 6 досок, общие компоненты |

Параллельной архитектуры нет: UI работает поверх существующих `WordSession`, мех-классов, `PackRepository`, `CategoryGames`.

## Поток действия

`тап → BoardIo.act(action) → ViewModel.act → WordGame.act → WordSession.act (правила) → новый WordGame → StateFlow → UI`.
Единственный источник состояния — `WordGame` в `WordMechanicUi`. Локальное состояние UI: черновик слова лестницы (`rememberSaveable`), буфер IME у Rebus (синхронизируется через `epoch`), выбранная левая половинка Proverbs.
Отказ правил = новая сессия с `revision+1` и `lastRejection` → понятная причина (`wlm_rej_*`), звук `WORD_INVALID`; HP не списывается. Неверная, но допустимая попытка (Semantic/Proverbs/Rebus) → `WrongTry`, звук `WRONG`.
Управление только нажатиями (без drag-and-drop и `pointerInput`), поэтому устаревших callback нет.

## Механики и доски

| № | Доска | Действия |
|---|---|---|
| 49 | `CipherBoard` | Select/AssignSelected/Clear; условия-подсказки подсвечиваются (выполнено/нарушено); знаки рисуются Canvas (`GlyphCanvas`) |
| 56 | `LadderBoard` | вертикальная лестница, активная строка, клавиатура языка + акценты (`LadderKeys`), Append/RemoveLast; любые допустимые маршруты |
| 57 | `RebusBoard` | картинки/буквы/бейджи операций, поле ответа (системная IME), SetInput/Submit |
| 58 | `CryptoBoard` | слова-группы без разрыва, подсветка всех вхождений, Select/GuessSelected/Clear |
| 59 | `ProverbBoard` | 4 разных интерфейса по типу задания (см. ниже) |
| 60 | `GroupBoard` | Toggle/SubmitSelection/ClearSelection; найденные группы — рамка + номер + название + цвет |

### Proverbs: расхождение с ТЗ
В ТЗ перечислены 5 типов (включая «лишний элемент»). В коде домена их **4**: `FillBlank`, `OrderWords`, `MatchHalves`, `ByMeaning`. Типа «определить лишний» в доменной модели и каталоге нет; UI не выдумывает его.

### Semantic Grouping
Отдельных «областей групп» нет: правила определяют группу набором слов, поэтому взаимодействие — выбор + «Подтвердить». Название группы показывается только после её нахождения.

## Сохранение
Ключи `CategoryStore`: `wlm` (обычный режим) и `wlm_dbg` (debug); значение — `WordGame.encode()` (id задания, ходы, подсказки). Состояние «решено» пересчитывается при восстановлении. Одношаговые задания Proverbs (FillBlank, ByMeaning) промежуточного состояния не имеют.

## Подсказки
Три уровня из домена; текст берётся из `wlm_hint_<код>_<уровень>`. Подсказка не меняет доску, сбрасывается при любом изменении состояния, XP не даёт. Подсказки «всё уже верно» (`.done`) и «вернитесь» (`.back`) бесплатны. Уровень 3 у Ancient Cipher/Cryptograms/Word Ladders называет следующий шаг (по ТЗ п. 18) — решением задачи целиком не является.

## Глобальный баланс (4P/4P.1)
`WordMechanicViewModel.openById(id)` открывает ровно то задание, которое выбрал `PuzzleDirector`/`PuzzleSelectionEngine`; своей выборки и прогрессии нет.

**Stage 4C.1 — активация.** Причина недоступности в 83fd8d8: (1) обычный экран `WordLogicViewModel` брал только 20 старых заданий (10 на ru/en); (2) профили шести механик имели `ready = false`, а `PuzzleCatalogIndex` содержал только старые; (3) `CategoryAvailability.hasContent` скрывал Word Logic в языках без старых паков (de, fr, it, es, uk, zh-CN); (4) новые экраны были только в debug-маршруте, включавшемся параметром Gradle. Исправлено: `ready = true`; `WordContent.selectionRefs()` (1946 играбельных заданий, без 18 исключённых) добавляется в каталог контекста `PuzzleAssignments`; `WordLogicViewModel` при назначении нового id (`PuzzleId.isValid`) выставляет `mechanicId`, экран размещает `WordMechanicBody` (отдельный `WordMechanicViewModel` на id), после записи XP (`rewarded`) вызывается `assignments.solved`, «Далее» — прежний `next()`; доступность категории — по `MechanicPolicy`; `WORD_LOGIC_DEBUG` = true во всех debug-сборках. Пороги `minLevel` (15/20/30) и правило «первое знакомство» Stage 4P не менялись: на низких уровнях Career и Arcade выдают новые механики постепенно, быстрая проверка — через debug-кнопку.

## Награды
Обычный режим: `CategoryGames.complete(...)` один раз за задание (`WinOnce`). Debug: `NoReward` — ни XP, ни достижений, ни жизней, ни `assignments.solved`.

## Исключённые из активного пула задания
| Причина | Задания |
|---|---|
| Rebus: нет узнаваемого рисунка (`en:pic:hair`, `en:pic:tail`, `es:pic:ala`, `it:pic:ala`, `ru:pic:нога`, `ru:pic:крыло`, `uk:pic:хвіст`) | 17: reb-en-0004, 0008, 0022; reb-es-0002, 0005, 0008; reb-it-0007, 0008, 0011, 0023, 0024, 0028, 0031, 0032; reb-ru-0012, 0019; reb-uk-0007 |
| Proverbs MatchHalves: одинаковые «левые» половины (`más vale …`), правила не различают пары | prv-es-0041 — ИСПРАВЛЕНО в Stage 4D (одна пара заменена, sha256 пака пересчитан) |

Каталог не изменялся. Итого в пуле: 1964 − 18 = 1946 новых заданий.

## Известные ограничения
- Словари лесенок — небольшие кураторские списки (EN 840, UK 523, RU 578, IT 559, ES 540, DE 551, FR 522 слов): реальное слово вне словаря будет отклонено с причиной `NOT_IN_DICT`. Все 340 заданий проходимы по поставляемым словарям (тест).
- zh-CN: нет Word Ladders и Cryptograms (сообщение «недоступно», без английской подмены); Ancient Cipher — только универсальный набор.
- Слабейшие рисунки Rebus: arm, leg, nose, eagle, sheep (узнаваемы, но схематичны) — требуют проверки владельцем на устройстве.
