# Keyhole V3: технический каталог прототипов

## KV-D1 · D1 · kb-01 step-bit
- Вид: FRONT (BACK: замки показаны зеркально), поворот ключа φ=0°, замков 4. **Верный замок: B.**

| Замок | Роль | Вид ошибки |
|---|---|---|
| A | неверный | move_feature: part 1 moved by 17.4 (along the edge) |
| B | **верный** | — |
| C | неверный | resize_feature: part 1 size x2.40 |
| D | неверный | remove_feature: part 3 removed (a projection) |

## KV-D2 · D2 · kb-02 wave-slot-bit
- Вид: FRONT (BACK: замки показаны зеркально), поворот ключа φ=90°, замков 4. **Верный замок: A.**

| Замок | Роль | Вид ошибки |
|---|---|---|
| A | **верный** | — |
| B | неверный | move_feature: part 1 moved by 16.2 (along the edge) |
| C | неверный | remove_feature: part 2 removed (a projection) |
| D | неверный | wrong_view: the lock picture with the view treated the other way round |

## KV-D3 · D3 · kb-03 comb-bit
- Вид: BACK (BACK: замки показаны зеркально), поворот ключа φ=0°, замков 6. **Верный замок: E.**

| Замок | Роль | Вид ошибки |
|---|---|---|
| A | неверный | turn_feature: part 2 turned by -90 degrees |
| B | неверный | add_feature: opposite of a feature added at 180 degrees |
| C | неверный | resize_feature: part 2 size x1.80 |
| D | неверный | remove_feature: part 1 removed (a groove) |
| E | **верный** | — |
| F | неверный | wrong_view: the lock picture with the view treated the other way round |

## KV-D4 · D4 · kb-04 diagonal-guide-bit
- Вид: BACK (BACK: замки показаны зеркально), поворот ключа φ=180°, замков 6. **Верный замок: B.**

| Замок | Роль | Вид ошибки |
|---|---|---|
| A | неверный | resize_feature: part 2 width x2.40 |
| B | **верный** | — |
| C | неверный | move_feature: part 3 moved by 17.1 (along the edge) |
| D | неверный | add_feature: copy of a feature added at 180 degrees |
| E | неверный | remove_feature: part 2 removed (a groove) |
| F | неверный | wrong_view: the lock picture with the view treated the other way round |

## KV-D5 · D5 · kb-05 multi-step-wave-bit
- Вид: BACK (BACK: замки показаны зеркально), поворот ключа φ=37°, замков 8. **Верный замок: B.**

| Замок | Роль | Вид ошибки |
|---|---|---|
| A | неверный | move_feature: part 5 moved by -9.0 (across the edge) |
| B | **верный** | — |
| C | неверный | resize_feature: part 4 width x0.35 |
| D | неверный | add_feature: opposite of a feature added at 90 degrees |
| E | неверный | remove_feature: part 4 removed (a groove) |
| F | неверный | wrong_view: the lock picture with the view treated the other way round |
| G | неверный | move_feature: part 1 moved by 9.8 (across the edge) |
| H | неверный | remove_feature: part 5 removed (a projection) |

---
# История: V2 (отклонён)


Сгенерировано из `KeyCatalog` (`KeyProfileDump.dumpTasks`). Номера вариантов 1–4. `dev` — локальное отклонение (Хаусдорф после лучшего поворота) относительно замка, ед. поля 100×100; у правильного ключа ≈0.

Правило: FRONT — ключ виден со стороны острия (без зеркала); BACK — со стороны ручки (картинка зеркальна по вертикальной оси). Затем ключ показан повёрнутым на θ по часовой. Ключ можно вращать свободно; зеркало допускается только через направление взгляда.


## KY-001 · D1 · kp-01 (classic)

- Вид: FRONT, θ=0°. Правильный ответ: **3**. Вид FRONT, зеркала нет.
- Оценка модели: 2; ближайший отвлекающий dev=6.49; зеркальная неоднозначность профиля mirrorDev=2.96.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | move_feature part 3 moved by -14.0 (along the edge) | 6.49 |
| 2 | неверный | resize_feature part 1 depth x0.50 | 8.11 |
| 3 | **верный** | —  | 0.0 |
| 4 | неверный | add_feature copy of a feature added at 162 degrees | 9.98 |

## KY-002 · D1 · kp-02 (block-tab)

- Вид: FRONT, θ=0°. Правильный ответ: **4**. Вид FRONT, зеркала нет.
- Оценка модели: 2; ближайший отвлекающий dev=6.96; зеркальная неоднозначность профиля mirrorDev=5.63.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | add_feature copy of a feature added at 21 degrees | 7.16 |
| 2 | неверный | resize_feature part 1 depth x3.00 | 8.29 |
| 3 | неверный | remove_feature part 1 removed (a projection) | 6.96 |
| 4 | **верный** | —  | 0.0 |

## KY-003 · D1 · kp-03 (bitten-lollipop)

- Вид: FRONT, θ=0°. Правильный ответ: **3**. Вид FRONT, зеркала нет.
- Оценка модели: 2; ближайший отвлекающий dev=6.15; зеркальная неоднозначность профиля mirrorDev=5.27.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | add_feature copy of a feature added at 286 degrees | 6.15 |
| 2 | неверный | remove_feature part 1 removed (a groove) | 6.93 |
| 3 | **верный** | —  | 0.0 |
| 4 | неверный | resize_feature part 1 depth x3.00 | 12.81 |

## KY-004 · D1 · kp-04 (drop-fin)

- Вид: FRONT, θ=0°. Правильный ответ: **1**. Вид FRONT, зеркала нет.
- Оценка модели: 2; ближайший отвлекающий dev=6.02; зеркальная неоднозначность профиля mirrorDev=8.46.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | **верный** | —  | 0.0 |
| 2 | неверный | remove_feature part 2 removed (a groove) | 6.02 |
| 3 | неверный | move_feature part 1 moved by 10.4 (along the edge) | 6.48 |
| 4 | неверный | remove_feature part 1 removed (a projection) | 10.69 |

## KY-005 · D1 · kp-05 (rounded-L)

- Вид: FRONT, θ=0°. Правильный ответ: **4**. Вид FRONT, зеркала нет.
- Оценка модели: 2; ближайший отвлекающий dev=6.97; зеркальная неоднозначность профиля mirrorDev=9.04.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | move_feature part 1 moved by -10.2 (along the edge) | 6.97 |
| 2 | неверный | resize_feature part 1 size x2.40 | 8.8 |
| 3 | неверный | resize_feature part 1 depth x3.00 | 9.82 |
| 4 | **верный** | —  | 0.0 |

## KY-006 · D1 · kp-06 (horned-oval)

- Вид: FRONT, θ=0°. Правильный ответ: **3**. Вид FRONT, зеркала нет.
- Оценка модели: 1; ближайший отвлекающий dev=8.3; зеркальная неоднозначность профиля mirrorDev=2.5.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | resize_feature part 1 depth x3.00 | 8.3 |
| 2 | неверный | add_feature copy of a feature added at 181 degrees | 10.18 |
| 3 | **верный** | —  | 0.0 |
| 4 | неверный | resize_feature part 1 width x0.35 | 8.88 |

## KY-007 · D2 · kp-07 (double-ward)

- Вид: FRONT, θ=90°. Правильный ответ: **1**. Вид FRONT, зеркала нет; затем повернуть на 90° против часовой.
- Оценка модели: 3; ближайший отвлекающий dev=5.54; зеркальная неоднозначность профиля mirrorDev=5.98.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | **верный** | —  | 0.0 |
| 2 | неверный | wrong_view the lock picture with the view treated the other way round | 5.98 |
| 3 | неверный | resize_feature part 2 width x2.40 | 5.86 |
| 4 | неверный | add_feature opposite of a feature added at 20 degrees | 5.54 |

## KY-008 · D2 · kp-08 (trefoil)

- Вид: FRONT, θ=180°. Правильный ответ: **2**. Вид FRONT, зеркала нет; затем повернуть на 180° против часовой.
- Оценка модели: 2; ближайший отвлекающий dev=5.38; зеркальная неоднозначность профиля mirrorDev=4.19.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | move_feature part 1 moved by -11.5 (across the edge) | 6.54 |
| 2 | **верный** | —  | 0.0 |
| 3 | неверный | add_feature copy of a feature added at 227 degrees | 5.38 |
| 4 | неверный | remove_feature part 2 removed (a projection) | 5.63 |

## KY-009 · D2 · kp-09 (s-blade)

- Вид: FRONT, θ=270°. Правильный ответ: **2**. Вид FRONT, зеркала нет; затем повернуть на 270° против часовой.
- Оценка модели: 2; ближайший отвлекающий dev=5.12; зеркальная неоднозначность профиля mirrorDev=9.93.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | resize_feature part 2 width x2.40 | 5.88 |
| 2 | **верный** | —  | 0.0 |
| 3 | неверный | curvature base curvature changed (Wave) | 5.34 |
| 4 | неверный | add_feature copy of a feature added at 231 degrees | 5.12 |

## KY-010 · D2 · kp-10 (stairs)

- Вид: FRONT, θ=90°. Правильный ответ: **4**. Вид FRONT, зеркала нет; затем повернуть на 90° против часовой.
- Оценка модели: 2; ближайший отвлекающий dev=5.14; зеркальная неоднозначность профиля mirrorDev=6.18.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | swap_shape part 1 changed from Circle to Rect | 5.14 |
| 2 | неверный | remove_feature part 1 removed (a projection) | 7.77 |
| 3 | неверный | add_feature copy of a feature added at 12 degrees | 7.77 |
| 4 | **верный** | —  | 0.0 |

## KY-011 · D2 · kp-11 (uneven-plus)

- Вид: FRONT, θ=270°. Правильный ответ: **3**. Вид FRONT, зеркала нет; затем повернуть на 270° против часовой.
- Оценка модели: 2; ближайший отвлекающий dev=5.7; зеркальная неоднозначность профиля mirrorDev=3.14.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | add_feature opposite of a feature added at 229 degrees | 6.2 |
| 2 | неверный | resize_feature part 1 size x1.80 | 5.92 |
| 3 | **верный** | —  | 0.0 |
| 4 | неверный | remove_feature part 1 removed (a groove) | 5.7 |

## KY-012 · D2 · kp-12 (arrowhead)

- Вид: FRONT, θ=180°. Правильный ответ: **1**. Вид FRONT, зеркала нет; затем повернуть на 180° против часовой.
- Оценка модели: 2; ближайший отвлекающий dev=5.09; зеркальная неоднозначность профиля mirrorDev=5.09.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | **верный** | —  | 0.0 |
| 2 | неверный | wrong_view the lock picture with the view treated the other way round | 5.09 |
| 3 | неверный | resize_feature part 1 width x1.80 | 5.17 |
| 4 | неверный | add_feature copy of a feature added at 159 degrees | 6.89 |

## KY-013 · D3 · kp-13 (hook)

- Вид: BACK, θ=0°. Правильный ответ: **4**. Вид BACK: мысленно отзеркалить по вертикальной оси.
- Оценка модели: 3; ближайший отвлекающий dev=4.92; зеркальная неоднозначность профиля mirrorDev=8.69.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | resize_feature part 2 depth x2.40 | 4.92 |
| 2 | неверный | move_feature part 2 moved by -17.6 (along the edge) | 6.95 |
| 3 | неверный | wrong_view the lock picture with the view treated the other way round | 8.69 |
| 4 | **верный** | —  | 0.0 |

## KY-014 · D3 · kp-14 (pinwheel)

- Вид: BACK, θ=0°. Правильный ответ: **2**. Вид BACK: мысленно отзеркалить по вертикальной оси.
- Оценка модели: 3; ближайший отвлекающий dev=4.91; зеркальная неоднозначность профиля mirrorDev=5.93.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | curvature base curvature changed (Polar) | 4.91 |
| 2 | **верный** | —  | 0.0 |
| 3 | неверный | resize_feature part 1 depth x2.40 | 5.6 |
| 4 | неверный | wrong_view the lock picture with the view treated the other way round | 5.93 |

## KY-015 · D3 · kp-15 (notched-disc)

- Вид: BACK, θ=0°. Правильный ответ: **3**. Вид BACK: мысленно отзеркалить по вертикальной оси.
- Оценка модели: 3; ближайший отвлекающий dev=5.43; зеркальная неоднозначность профиля mirrorDev=5.43.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | wrong_view the lock picture with the view treated the other way round | 5.43 |
| 2 | неверный | remove_feature part 1 removed (a groove) | 5.68 |
| 3 | **верный** | —  | 0.0 |
| 4 | неверный | move_feature part 3 moved by -12.2 (along the edge) | 6.06 |

## KY-016 · D3 · kp-16 (wave-bar)

- Вид: BACK, θ=0°. Правильный ответ: **1**. Вид BACK: мысленно отзеркалить по вертикальной оси.
- Оценка модели: 3; ближайший отвлекающий dev=4.64; зеркальная неоднозначность профиля mirrorDev=6.73.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | **верный** | —  | 0.0 |
| 2 | неверный | add_feature opposite of a feature added at 118 degrees | 5.31 |
| 3 | неверный | wrong_view the lock picture with the view treated the other way round | 6.73 |
| 4 | неверный | resize_feature part 1 depth x2.40 | 4.64 |

## KY-017 · D3 · kp-17 (comma)

- Вид: BACK, θ=0°. Правильный ответ: **2**. Вид BACK: мысленно отзеркалить по вертикальной оси.
- Оценка модели: 3; ближайший отвлекающий dev=5.02; зеркальная неоднозначность профиля mirrorDev=11.18.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | move_feature part 1 moved by -14.2 (across the edge) | 5.53 |
| 2 | **верный** | —  | 0.0 |
| 3 | неверный | resize_feature part 2 size x2.40 | 5.02 |
| 4 | неверный | wrong_view the lock picture with the view treated the other way round | 11.18 |

## KY-018 · D3 · kp-18 (zigzag)

- Вид: BACK, θ=0°. Правильный ответ: **1**. Вид BACK: мысленно отзеркалить по вертикальной оси.
- Оценка модели: 3; ближайший отвлекающий dev=5.03; зеркальная неоднозначность профиля mirrorDev=7.03.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | **верный** | —  | 0.0 |
| 2 | неверный | move_feature part 1 moved by 14.9 (along the edge) | 5.48 |
| 3 | неверный | add_feature copy of a feature added at 19 degrees | 5.03 |
| 4 | неверный | wrong_view the lock picture with the view treated the other way round | 7.03 |

## KY-019 · D4 · kp-19 (trilobe)

- Вид: BACK, θ=90°. Правильный ответ: **3**. Вид BACK: мысленно отзеркалить по вертикальной оси; затем повернуть на 90° против часовой.
- Оценка модели: 4; ближайший отвлекающий dev=3.81; зеркальная неоднозначность профиля mirrorDev=5.41.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | move_feature part 1 moved by 8.0 (along the edge) | 4.32 |
| 2 | неверный | wrong_view the lock picture with the view treated the other way round | 5.41 |
| 3 | **верный** | —  | 0.0 |
| 4 | неверный | add_feature copy of a feature added at 259 degrees | 3.81 |

## KY-020 · D4 · kp-20 (ward-cross)

- Вид: BACK, θ=180°. Правильный ответ: **2**. Вид BACK: мысленно отзеркалить по вертикальной оси; затем повернуть на 180° против часовой.
- Оценка модели: 4; ближайший отвлекающий dev=3.74; зеркальная неоднозначность профиля mirrorDev=7.68.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | wrong_view the lock picture with the view treated the other way round | 7.68 |
| 2 | **верный** | —  | 0.0 |
| 3 | неверный | move_feature part 1 moved by -7.1 (across the edge) | 3.92 |
| 4 | неверный | turn_feature part 3 turned by 25 degrees | 3.74 |

## KY-021 · D4 · kp-21 (s-wave-notch)

- Вид: BACK, θ=270°. Правильный ответ: **4**. Вид BACK: мысленно отзеркалить по вертикальной оси; затем повернуть на 270° против часовой.
- Оценка модели: 4; ближайший отвлекающий dev=3.63; зеркальная неоднозначность профиля mirrorDev=5.96.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | add_feature copy of a feature added at 114 degrees | 4.7 |
| 2 | неверный | wrong_view the lock picture with the view treated the other way round | 5.96 |
| 3 | неверный | swap_shape part 2 changed from Circle to Rect | 3.63 |
| 4 | **верный** | —  | 0.0 |

## KY-022 · D4 · kp-22 (snail)

- Вид: BACK, θ=45°. Правильный ответ: **3**. Вид BACK: мысленно отзеркалить по вертикальной оси; затем повернуть на 45° против часовой.
- Оценка модели: 4; ближайший отвлекающий dev=4.53; зеркальная неоднозначность профиля mirrorDev=5.15.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | wrong_view the lock picture with the view treated the other way round | 5.15 |
| 2 | неверный | remove_feature part 2 removed (a projection) | 4.53 |
| 3 | **верный** | —  | 0.0 |
| 4 | неверный | resize_feature part 2 size x1.80 | 4.73 |

## KY-023 · D4 · kp-23 (toothed-crescent)

- Вид: BACK, θ=225°. Правильный ответ: **4**. Вид BACK: мысленно отзеркалить по вертикальной оси; затем повернуть на 225° против часовой.
- Оценка модели: 5; ближайший отвлекающий dev=4.47; зеркальная неоднозначность профиля mirrorDev=5.15.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | resize_feature part 2 width x1.80 | 4.48 |
| 2 | неверный | curvature base curvature changed (Circle) | 4.47 |
| 3 | неверный | wrong_view the lock picture with the view treated the other way round | 5.15 |
| 4 | **верный** | —  | 0.0 |

## KY-024 · D4 · kp-24 (diagonal-tower)

- Вид: BACK, θ=315°. Правильный ответ: **2**. Вид BACK: мысленно отзеркалить по вертикальной оси; затем повернуть на 315° против часовой.
- Оценка модели: 4; ближайший отвлекающий dev=3.69; зеркальная неоднозначность профиля mirrorDev=5.62.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | wrong_view the lock picture with the view treated the other way round | 5.62 |
| 2 | **верный** | —  | 0.0 |
| 3 | неверный | add_feature copy of a feature added at 63 degrees | 3.69 |
| 4 | неверный | add_feature opposite of a feature added at 148 degrees | 4.0 |

## KY-025 · D5 · kp-25 (five-petal)

- Вид: BACK, θ=37°. Правильный ответ: **3**. Вид BACK: мысленно отзеркалить по вертикальной оси; затем повернуть на 37° против часовой.
- Оценка модели: 5; ближайший отвлекающий dev=3.14; зеркальная неоднозначность профиля mirrorDev=3.14.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | add_feature opposite of a feature added at 293 degrees | 4.13 |
| 2 | неверный | turn_feature part 2 turned by -90 degrees | 3.18 |
| 3 | **верный** | —  | 0.0 |
| 4 | неверный | wrong_view the lock picture with the view treated the other way round | 3.14 |

## KY-026 · D5 · kp-26 (uneven-ward)

- Вид: FRONT, θ=118°. Правильный ответ: **1**. Вид FRONT, зеркала нет; затем повернуть на 118° против часовой.
- Оценка модели: 4; ближайший отвлекающий dev=3.33; зеркальная неоднозначность профиля mirrorDev=4.42.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | **верный** | —  | 0.0 |
| 2 | неверный | add_feature copy of a feature added at 12 degrees | 3.66 |
| 3 | неверный | resize_feature part 4 width x3.00 | 3.33 |
| 4 | неверный | wrong_view the lock picture with the view treated the other way round | 4.42 |

## KY-027 · D5 · kp-27 (wavy-keyhole)

- Вид: BACK, θ=205°. Правильный ответ: **3**. Вид BACK: мысленно отзеркалить по вертикальной оси; затем повернуть на 205° против часовой.
- Оценка модели: 5; ближайший отвлекающий dev=4.02; зеркальная неоднозначность профиля mirrorDev=6.42.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | turn_feature part 2 turned by -25 degrees | 4.43 |
| 2 | неверный | resize_feature part 2 width x0.50 | 4.02 |
| 3 | **верный** | —  | 0.0 |
| 4 | неверный | wrong_view the lock picture with the view treated the other way round | 6.42 |

## KY-028 · D5 · kp-28 (multi-slot)

- Вид: BACK, θ=301°. Правильный ответ: **1**. Вид BACK: мысленно отзеркалить по вертикальной оси; затем повернуть на 301° против часовой.
- Оценка модели: 5; ближайший отвлекающий dev=3.67; зеркальная неоднозначность профиля mirrorDev=3.67.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | **верный** | —  | 0.0 |
| 2 | неверный | add_feature copy of a feature added at 157 degrees | 4.33 |
| 3 | неверный | wrong_view the lock picture with the view treated the other way round | 3.67 |
| 4 | неверный | remove_feature part 5 removed (a groove) | 4.4 |

## KY-029 · D5 · kp-29 (propeller)

- Вид: FRONT, θ=64°. Правильный ответ: **3**. Вид FRONT, зеркала нет; затем повернуть на 64° против часовой.
- Оценка модели: 4; ближайший отвлекающий dev=3.3; зеркальная неоднозначность профиля mirrorDev=5.99.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | wrong_view the lock picture with the view treated the other way round | 5.99 |
| 2 | неверный | resize_feature part 3 width x1.80 | 3.56 |
| 3 | **верный** | —  | 0.0 |
| 4 | неверный | add_feature copy of a feature added at 340 degrees | 3.3 |

## KY-030 · D5 · kp-30 (technical)

- Вид: BACK, θ=152°. Правильный ответ: **3**. Вид BACK: мысленно отзеркалить по вертикальной оси; затем повернуть на 152° против часовой.
- Оценка модели: 5; ближайший отвлекающий dev=3.21; зеркальная неоднозначность профиля mirrorDev=4.71.

| # | роль | вид ошибки | dev |
|---|---|---|---|
| 1 | неверный | curvature base curvature changed (RPoly) | 3.21 |
| 2 | неверный | wrong_view the lock picture with the view treated the other way round | 4.71 |
| 3 | **верный** | —  | 0.0 |
| 4 | неверный | remove_feature part 3 removed (a groove) | 3.63 |
