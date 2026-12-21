# Mechanical Logic — Master Plan

Категория: `GameCategory.MECHANIC_LOGIC` (идентификатор не менялся). Статус на этапе ML-0: **все механики PLANNED при старте (ML-05 Beam Splitter и ML-06 Color Beams объединены с ML-04 Light Path, см. ML-04.6; Pipe Connection объединена с Hydraulic Mechanisms, см. ML-08), на момент ML-08 их 15**, категория в production остаётся Coming Soon.
Источник списка: каталог, восстановленный владельцем (ТЗ Stage ML-0). Оригинальные номера сохранены для связи с историческим каталогом из 50 головоломок.

Краткие описания в приложении — **предварительные**; правила, математика, графика, число заданий и параметры D1–D5 утверждаются отдельными ТЗ.

| № | ID | English | Русский | Группа | Статус |
|---|----|---------|---------|--------|--------|
| 14 | `ml.gear_mechanism` | Gear Mechanism | Шестерёнки | A. Механические устройства | DEBUG_READY |
| 18 | `ml.lever_logic` | Lever Logic | Система рычагов | A | DEBUG_READY (ML-02) |
| 20 | `ml.clockwork` | Clockwork | Часовая логика | A | DEBUG_READY (ML-03, только Test Mode) |
| 7 | `ml.mirror_beam` | Light Path | Путь света | B. Оптика и свет | DEBUG_READY (ML-04 + ML-04.1 переработка, см. `tasks/MECHANICAL_LOGIC_ML04_1_LIGHT_PATH_REDESIGN.md`, только Test Mode; не в Career/Endless/Arcade/Trainer, без ограничений по уровню) |
| 11 | `ml.sun_dial` | Sun Dial | Солнечные часы | B | PLANNED |
| 3 | `ml.water_control` | Hydraulic Mechanisms | Гидравлические механизмы | C. Жидкости и гидравлика | DEBUG_READY (ML-08, только Test Mode; идентификатор сохранён, `ml.pipe_connection` (№ 29) удалён и объединён с этой механикой; см. `MECHANICAL_LOGIC_ML08_REPORT.md`; не в Career/Endless/Arcade/Trainer) |
| 47 | `ml.liquid_maze` | Liquid Maze | Лабиринт жидкости | C | DEBUG_READY (только Test Mode; см. `MECHANICAL_LOGIC_LIQUID_MAZE_REPORT.md`) |
| 43 | `ml.pin_logic` | Pin Logic | Вытащи штифт | C | PLANNED |
| 30 | `ml.power_circuit` | Power Circuit | Электрическая цепь | D. Электричество и сети | PLANNED |
| 31 | `ml.logic_gates` | Logic Gates | Логические схемы | D | PLANNED |
| 33 | `ml.bridges` | Bridges | Острова и мосты | D | PLANNED |
| 42 | `ml.ball_track` | Ball Track | Маршрут шарика | E. Физические процессы | PLANNED |
| 44 | `ml.chain_reaction` | Chain Reaction | Цепная реакция | E | PLANNED |
| 45 | `ml.bridge_builder` | Bridge Builder | Строительство моста | E | PLANNED |
| 46 | `ml.rope_logic` | Rope Logic | Переплетённые верёвки | F. Пространственные механизмы | PLANNED |
| 19 | `ml.mechanical_disassembly` | Mechanical Disassembly | Разборная конструкция | F | PLANNED |

№19 Mechanical Disassembly — **предложенный перенос из Spatial Logic**, ещё не подтверждён (`transferProposed = true`).

Стабильные ID (`ml.*`) не меняются после начала реализации. Ориентиры математических моделей по группам: шестерёнки — геометрия и граф связей; оптика — геометрические лучи; гидравлика — объёмы и уровни; электричество — графы и дискретные сигналы; шарики — траектории и состояния направляющих; цепные реакции — последовательности событий; конструкции — пространственные ограничения. Единого физического движка нет.

Источник данных в коде: `domain/mechanical/MechanicalCatalog.kt`.

Статус: ML-01 Gear Mechanism, ML-02 Lever Logic и ML-03 Clockwork проверены и утверждены владельцем. Будущие планы (разблокировка категорий по уровню/XP, балансировка, расширение Gear Mechanism): [FUTURE_DEVELOPMENT_PLANS.md](FUTURE_DEVELOPMENT_PLANS.md).

## Lever Logic (ML-02) — решение владельца для будущей балансировки

В смешанном Arcade механика рычагов должна появляться не ранее глобального D3. В самостоятельной категории доступны все пять внутренних уровней D1–D5. Сейчас механика не включена ни в Career, Endless, Arcade, ни в Trainer (только Test Mode, DEBUG_READY).

## Light Path: статус и отложенные задачи (ML-04.5 – ML-04.7)

ML-04.6: ML-05 Beam Splitting и ML-06 Color Beams объединены с ML-04 как виды заданий SPLITTER, COLOR и COMBINED; число самостоятельных механик категории — 16.


ML-04.7: добавлено окружение Ancient Sanctuary; ручной выбор карт удалён, окружение выбирается автоматически по алгоритму Shuffle Bag при генерации каждого нового задания (без повторов подряд).

**Разработка Light Path завершена** (ML-04…ML-04.7; механика остаётся только в Test Mode / debug-каталоге). Отложено:
- окружение Crystal Island (не создаётся);
- дальнейшая интеграция механики в игровые режимы.
Новые окружения и следующие механики Mechanical Logic пока не разрабатываются.

## ML-08: Hydraulic Mechanisms

ТЗ заменяет прежнюю концепцию «Water Control»: механика не дублирует измерение объёмов Number Logic, а моделирует поршни, насосы, клапаны, дозаторы и давление (P = F/S, V = S·x, W = P·V, точная рациональная арифметика). Задачи по трубопроводам входят сюда, отдельная механика Pipe Connection не создаётся: число самостоятельных механик категории — **15**. Статус `ml.water_control` — DEBUG_READY; подключение к Career, Endless, Arcade и Trainer — только после утверждения владельцем. Отчёт: `MECHANICAL_LOGIC_ML08_REPORT.md`.
