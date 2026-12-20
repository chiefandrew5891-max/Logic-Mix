# ML-03 Clockwork — отчёт

## Коммиты (feature/stage-b)
- ML-03A `fa1c989` — модель, генератор, решатель, валидатор, игра.
- ML-03B `e16ce7c` — раскладка и векторная графика (`ClockLayout`, `ClockBoard`).
- ML-03C `1523620` — экран, Test Mode, справка на 7 языках, DEBUG_READY.
- ML-03D — тесты и документация (этот коммит).

## Что сделано
- Домен `domain/mechanical/clock/`: точная арифметика, 13 видов целей, D1–D5 (3–5 разновидностей на уровень), локальный генератор (seed, версия 1), независимый валидатор, градуированные подсказки.
- UI `feature/mechanical/clock/`: `ClockBoard`, `ClockScreen`, `ClockHelpExampleView`; справка `ml.clockwork` через Global Help System; регистрация в `MechanicalUiRegistry`.
- Не затронуты: предыдущие механики, экономика, Gradle, SDK, Firebase.

## Тесты
Локально (kotlinc, JUnit): 125 тестов OK — Clock (19) + раскладка (5) + Gear, Lever, Foundation, Contracts, Help. Проверены: 100 seed на уровень, все 25 демо-заданий, первый момент, единственная верная карточка, альтернативные решения, попытки, подсказки, save/restore, границы геометрии.

## Ограничения
Android SDK в среде отсутствует: Compose-код (`ClockBoard`, `ClockScreen`, `ClockHelpExampleView`) и `assembleDebug` локально не проверены. CI: https://github.com/chiefandrew5891-max/Logic-Mix/actions (запуск ожидает одобрения владельца, `action_required`).

## Проверка на телефоне
Test Mode → Часовая логика: D1–D5, 5 заданий + «Новое»; обе темы; Galaxy S25 и Redmi 13; ничего не выходит за поле и не перекрывается; при перетаскивании часовая стрелка следует за минутной; ответ не подсвечивается до «Проверить»; 2 попытки, 3 подсказки; справка открывается кнопкой «?» и сама не появляется.
