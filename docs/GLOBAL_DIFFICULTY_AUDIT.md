# Stage 4P — аудит категорий (по исходному коду)

Источник цифр: `PuzzleCatalogIndex` (запущен как программа, вывод ниже). Игровых заданий в индексе: **1407**
(без 1964 неактивных заданий Word Logic Stage 4B.3 и без казуальных Orb Lines / Two Dots, которые не входят в Arcade/Career-микс).

| Категория | Заданий | Механик | Языки | Стабильные id | Выбор следующего задания (до 4P) | Прогресс |
|---|---:|---:|---|---|---|---|
| Number Logic | 408 (113 + 295, подтверждено) | 12 | универсальные | `nl-NNN`, `ns-*`, `wj-/bs-/…` | порядок `NumberLogicCatalog` | Room (first solve), `GameSessionStore` |
| Matchsticks | 262 | 4 | универсальные | `matchstick-N`, `matchfig-N`, `matchshape-N` | `MatchLevels` (позиция) | Room + store |
| Visual Logic | 438 | 5 | универсальные | `vl-`, `vg-`, `vi-` | `VisualMix` (позиция) | Room + store |
| Mini Crossword | 35 | 1 | en, uk, ru, it, es, de, fr (нет zh-CN) | `cw-<lang>-NN` | индекс уровня | Room + store |
| Word Search / Fillwords | 84 | 1 | те же 7 (нет zh-CN) | `ws-<lang>-NN` | индекс уровня | `WordSearchStore` |
| Sudoku | генерация (в индексе 160 = 4×40 seed) | 1 | универсальный | `sudoku-<diff>-<seed>` | seed | `SudokuStore` |
| Word Logic (активные) | 20 (ru 10, en 10) | 1 | ru, en | `wl-ru-NN`, `wl-en-NN` | индекс уровня; нет английского fallback | Room + store |
| Word Logic 4B.3 | 1964 в пакетах | 6 | 8 | стабильные | **неактивны**, интерфейсов нет | — |
| Mechanic Logic, Logic Quest | Coming Soon | — | — | — | не включаются | — |
| Orb Lines, Two Dots | казуальные | — | — | — | никогда не попадают в Arcade | свои store |

Arcade до Stage 4P: цикл всех выбранных категорий по одному разу (`ArcadeEngine.cycleOrder`), без прогрессии сложности;
каждый экран категории сам выдаёт «следующий нерешённый уровень Career». Career по умолчанию — одна категория (Number Logic).

Классификации сложности до 4P были локальными (разные шкалы 1–4/1–5, Sudoku — имена), не сопоставимыми между категориями.
Дубликатов id в индексе нет; правила и id заданий не менялись.

## Вывод индексатора
```
TOTAL 1407
== NUMBER_SEQUENCE: 408, mechanics=12, ids unique=true
  native: 1=82, 2=83, 3=82, 4=81, 5=80
  unified: D1=64, D2=108, D3=79, D4=96, D5=61
  langs: {universal=408}
   num.water_jugs n=30 native=6/6/6/6/6 D=6/6/12/6/0
   num.sequence n=113 native=23/24/23/22/21 D=47/66/0/0/0
   num.balance n=30 native=6/6/6/6/6 D=6/6/12/6/0
   num.hashi n=30 native=6/6/6/6/6 D=0/0/0/12/18
   num.kakuro n=30 native=6/6/6/6/6 D=0/0/0/12/18
   num.maze n=30 native=6/6/6/6/6 D=0/6/12/12/0
   num.counterfeit n=25 native=5/5/5/5/5 D=0/5/10/10/0
   num.bridge_torch n=25 native=5/5/5/5/5 D=0/0/5/10/10
   num.magic_square n=25 native=5/5/5/5/5 D=0/5/10/10/0
   num.pyramid n=25 native=5/5/5/5/5 D=5/10/10/0/0
   num.cryptarithm n=25 native=5/5/5/5/5 D=0/0/0/10/15
   num.hourglass n=20 native=4/4/4/4/4 D=0/4/8/8/0
== MATCHSTICK: 262, mechanics=4, ids unique=true
  native: 1=66, 2=65, 3=65, 4=65, 5=1
  unified: D1=40, D2=92, D3=119, D4=11, D5=0
  langs: {universal=262}
   match.figure n=140 native=20/27/39/54/0 D=20/27/93/0/0
   match.equation n=60 native=20/19/20/1/0 D=20/39/1/0/0
   match.shape n=32 native=20/12/0/0/0 D=0/20/12/0/0
   match.roman n=30 native=6/7/6/10/1 D=0/6/13/11/0
== VISUAL_LOGIC: 438, mechanics=5, ids unique=true
  native: 1=114, 2=94, 3=106, 4=89, 5=35
  unified: D1=90, D2=101, D3=177, D4=68, D5=2
  langs: {universal=438}
   visual.place n=180 native=48/42/42/42/6 D=48/42/84/6/0
   visual.choice n=12 native=3/5/4/0/0 D=3/9/0/0/0
   visual.slide n=60 native=16/14/14/14/2 D=0/16/14/28/2
   visual.cube_net n=30 native=8/7/7/7/1 D=0/8/14/8/0
   visual.geo n=156 native=39/26/39/26/26 D=39/26/65/26/0
== MINI_CROSSWORD: 35, mechanics=1, ids unique=true
  native: 1=14, 2=14, 3=7, 4=0, 5=0
  unified: D1=14, D2=14, D3=7, D4=0, D5=0
  langs: {de=5, en=5, es=5, fr=5, it=5, ru=5, uk=5}
   crossword.mini n=35 native=14/14/7/0/0 D=14/14/7/0/0
== WORD_SEARCH: 84, mechanics=1, ids unique=true
  native: 1=21, 2=21, 3=21, 4=21, 5=0
  unified: D1=21, D2=42, D3=21, D4=0, D5=0
  langs: {de=12, en=12, es=12, fr=12, it=12, ru=12, uk=12}
   wordsearch.classic n=84 native=21/21/21/21/0 D=21/42/21/0/0
== SUDOKU: 160, mechanics=1, ids unique=true
  native: 1=40, 2=40, 3=40, 4=40, 5=0
  unified: D1=0, D2=40, D3=40, D4=40, D5=40
  langs: {universal=160}
   sudoku.classic n=160 native=40/40/40/40/0 D=0/40/40/40/40
== WORD_LOGIC: 20, mechanics=1, ids unique=true
  native: 1=10, 2=8, 3=2, 4=0, 5=0
  unified: D1=10, D2=10, D3=0, D4=0, D5=0
  langs: {en=10, ru=10}
   word.classic n=20 native=10/8/2/0/0 D=10/10/0/0/0
```

## Дополнительный аудит 4P.1
- **Sudoku:** 160 заданий (4 уровня × 40 seed), ids `sudoku-<easy|medium|hard|expert>-<seed>`. Простейшие («easy») классифицированы D2:
  для неподготовленного человека 9×9 требует понимания правил и рабочей памяти выше D1; занижать сложность искусственно не стали. Категория
  открывается с уровня Career 25. При явном выборе только Sudoku в Arcade используется исключение входа (самые лёгкие задания категории).
- **Fillwords:** отдельной категории нет — `GameCategory.WORD_SEARCH` использует иконку `game_fillwords`; это одна категория
  «Word Search / Fillwords» (84 задания `ws-<lang>-NN`, 7 языков, без zh-CN). Новая категория не создавалась.
- **D5:** число экспертных заданий не увеличивалось; на уровнях 90+ доля D5 ниже таблицы (≈7.5% вместо 40%), это зафиксированное отклонение.
- **Итоговая статистика 4P.1 (10 000 выборов, Career + Arcade, все 8 языков):** D1 44.4%, D2 27.2%, D3 15.2%, D4 9.5%, D5 3.7%;
  максимальный скачок между соседними заданиями +2.
