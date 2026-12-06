# Word Logic — рендерер Rebus (Stage 4C)

## Принцип
Идентификаторы `pic:<слово>` из каталога превращаются в программные векторные рисунки (Compose `Path`, координаты 0..100, роли цвета MAIN/ACCENT/LIGHT/DARK/OUTLINE). Растров и emoji нет. Название объекта не показывается — ответ не раскрывается.

## Файлы
- `RebusArt.kt` — реестр: 148 концептов (`concepts`), `conceptOf(язык, "pic:слово")` (слова разных языков → один концепт), `unsupported`.
- `RebusRenderModel.kt` — чистая модель: `rows(puzzle)` → ячейки (`concept` | `literal` + бейджи операций), `legend`, `drawable`, `RebusPlayable`.
- `RebusPicture.kt` — Canvas-отрисовка; `PathParser` вызывается один раз на концепт.

## Числа (по фактическому каталогу)
| Показатель | Значение |
|---|---|
| Уникальных (язык, слово) `pic:` | 381 |
| Нарисовано концептов | 148 |
| Покрыто идентификаторов | 374 |
| Не поддержано идентификаторов | 7 |
| Исключено заданий | 17 из 229 |

Не поддержаны: `en:pic:hair`, `en:pic:tail`, `es:pic:ala`, `it:pic:ala`, `ru:pic:нога`, `ru:pic:крыло`, `uk:pic:хвіст` (нет однозначно узнаваемого рисунка — плейсхолдеры не создавались). Задания: см. `WORD_LOGIC_UI_ARCHITECTURE.md`. Тест `rebusPictureCoverageIsExactlyTheDocumentedExclusions` фиксирует список.

## Операции
Бейджи: `#n` (взять n-ю букву), `−n` (убрать), `↔` (наоборот), `+X`/`X+` (добавить), `A→B` (заменить), `i↔j` (поменять местами). Легенда показывает только встречающиеся в задании операции; текст легенды локализован, символы — нет.

## Ввод
Системная IME (`OutlinedTextField`): подходит для всех алфавитов, акцентов и китайского. Режим сравнения (строгий/гибкий, ё/е и т.п.) задаёт домен; `Submit` проверяет все допустимые ответы.

## Известные ограничения
Слабейшие рисунки: arm, leg, nose, eagle, sheep. Визуальная проверка на устройстве не выполнялась.

## Stage 4D
154 концепта, `RebusArt.unsupported` пуст, все 229 ребусов рисуются. Перерисованы: leg, eagle, sheep; добавлены wing, tail, hair. Галерея: `RebusGallery` (кнопка в `DebugPanel`).

## Stage 4D Final — профессиональная векторная графика
- Самодельные рисунки удалены. Источник — Google Noto Emoji (Apache-2.0), тег v2.038, коммит `e8073ab7…`. Конвейер: `tools/build_rebus_vectors.py` → `tools/rebus_svg_to_model.py` (SVG → компактная JSON-модель с оригинальной геометрией, матрицами, градиентами) → `assets/wordlogic/rebus/noto_<cp>.json`. Сверка JSON→SVG с оригиналом: 125 файлов, ≤34 из 16384 пикселей отличаются.
- Отрисовка: `RebusVectorModel.kt` (парсер, JVM-тестируется) и `RebusPicture.kt` (android Path/Paint/шейдеры, без сети и без перекраски). Каталог: `RebusVectorCatalog.kt` (генерируется). Реестр ресурсов: `docs/REBUS_GRAPHICS_REGISTRY.md`.
- 126 концептов, 125 файлов. Ограниченные (`restriction`: berry, nut, pot, wave) показываются только в галерее. Для 25 понятий нет лицензированной картинки (tail, hare, table, gold, seed, net, fork, sand, doll, lake, tower, roof, lamp, harp, hill, horn, pan, cart, belt, stairs, comb, pearl, plate, nail, plum) — их ребусы выведены из пула, ID сохранены.
- Активных ребусов 145 из 229; пул Word Logic 1880. Fluent/Twemoji в приложение не включены, OpenMoji не используется.
- Галерея (debug): поиск, категории, источник, увеличенный просмотр на светлом/тёмном фоне, имена, лицензия, число ребусов, статус; в release не показывается.
- Атрибуция: строка `wlg_credits` в Настройках и `assets/wordlogic/rebus/NOTICE.txt`.
