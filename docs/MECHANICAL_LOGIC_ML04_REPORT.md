# ML-04 Light Path — отчёт

## Коммиты (feature/stage-b)
- Исходники кристаллов `3c9b16c`, `90f56a2` (SVG/PNG, `gem_models.json`, `gem_palettes.json`, `GemProjection.kt` → `docs/img/mechanical_logic/light_path/gems/`, копия модели в `assets/light_path/`).
- ML-04A `83baa81` — оптика, решатель, генератор, валидатор, игра, DEBUG_READY.
- ML-04B — порт `GemProjection`, раскладка, `LightBoard`.
- ML-04C `4e28bf4` — экран, справка на 7 языках, Test Mode.
- ML-04D — тесты и документация (этот коммит).

## Исходники
Все 8 огранок и 8 палитр взяты из `gem_models.json`/`gem_palettes.json` без изменений; проекция — порт `GemProjection.kt`; поворот считается по 3D-координатам.

## Тесты
Локально (kotlinc, JUnit): 139 тестов OK. Light: правила, 100 seed на каждый уровень D1–D5, все 25 демо-заданий, подсказки, попытки, save/restore, циклы, разбор JSON, границы поля на 3 размерах. `MazeHitTest` — старый вспомогательный класс, не тест.

## Ограничения
- Android SDK отсутствует: Compose-код (`LightBoard`, `LightScreen`, `LightHelpExampleView`) и `assembleDebug` локально не проверены. CI: https://github.com/chiefandrew5891-max/Logic-Mix/actions (ожидает одобрения владельца, `action_required`).
- Луч проходит через центры камней, а не через точки входа на гранях.
- Цвет луча один; окрашивание внутри камней отложено.
- Не подключено к Career/Endless/Arcade/Trainer; ограничений разблокировки нет.

## Проверка на телефоне
Test Mode → Путь света: D1–D5, 5 заданий + «Новое»; обе темы, включая Sapphire Aurora; Galaxy S25 и Redmi 13; ничего не выходит за поле; луч не виден до «Проверить»; 2 попытки, 3 подсказки; повтор нажатия на камень поворачивает; справка «?» открывается вручную.
