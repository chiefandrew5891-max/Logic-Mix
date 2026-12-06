# Стандарт тестового режима категорий

Обязателен для Number Logic, Word Logic и всех будущих категорий (Visual Logic, Mechanic Logic, Logic Quest и др.).

- Кнопка тестового режима внутри категории, только `BuildConfig.DEBUG`; обычный Run в Android Studio, без Gradle-параметров.
- Охватывает весь каталог: выбор механики, сложности, Prev/Next/Restart, открытие по id.
- Не пишет рекорды, статистику, аналитику, XP, награды и сессии.
- Подсказки работают как в игре (стандарт 3 подсказок), счётчик можно сбросить.
- Number Logic: `NumberTestPanel`, `Routes.GAME_TEST`. Word Logic: `DebugPanel` + `RebusGallery` (все 154 образа ребусов).
- Охват Number Logic (408): classic 113; bs 30, bt 25, ca 25, cc 25, hg 20, hw 30, kk 30, ms 25, mz 30, py 25, wj 30 (= 295). Проверяет `MechHintsCatalogTest`.
