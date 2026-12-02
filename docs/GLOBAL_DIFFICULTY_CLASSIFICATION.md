# Единая шкала сложности D1–D5

D1 Very Easy · D2 Easy · D3 Medium · D4 Hard · D5 Expert. Оценка — с позиции неподготовленного человека: понимание правил,
управление, число действий, варианты, математика, рабочая память, планирование, время, языковые знания, вероятность ошибки,
порог освоения. Код: `domain/balance/MechanicClassification.kt`, все числа — в таблице профилей.

## Как происходит переклассификация
Сложность **механики** (диапазон `minD..maxD`, порог освоения `mastery` 1–5, минимальный уровень `minLevel`) задана отдельно
от сложности **задания** (нативная 1..N категории). Нативная сложность линейно переносится в диапазон механики:
`D = minD + round((native-1)·(maxD-minD)/(nativeMax-1))`. Задания, правила и id не меняются; классификация живёт только в таблице.

| Механика | Диапазон | Порог освоения | Мин. уровень |
|---|---|---:|---:|
| num.sequence | D1–D2 | 1 | 1 |
| num.water_jugs | D1–D4 | 2 | 4 |
| num.pyramid | D1–D3 | 2 | 6 |
| num.balance | D1–D4 | 2 | 8 |
| num.counterfeit | D2–D4 | 3 | 21 |
| num.maze | D2–D4 | 3 | 22 |
| num.hourglass | D2–D4 | 3 | 23 |
| num.magic_square | D2–D4 | 3 | 24 |
| num.bridge_torch | D3–D5 | 4 | 41 |
| num.hashi | D4–D5 | 5 | 51 |
| num.kakuro | D4–D5 | 5 | 51 |
| num.cryptarithm | D4–D5 | 5 | 61 |
| match.equation | D1–D3 | 1 | 1 |
| match.figure | D1–D4 | 2 | 3 |
| match.shape | D2–D4 | 3 | 15 |
| match.roman | D2–D4 | 3 | 18 |
| visual.choice | D1–D3 | 1 | 1 |
| visual.geo | D1–D4 | 2 | 5 |
| visual.place | D1–D4 | 3 | 10 |
| visual.slide (Rush Hour/Klotski) | D2–D5 | 4 | 25 |
| visual.cube_net | D2–D4 | 3 | 25 |
| crossword.mini | D1–D4 | 2 | 5 |
| wordsearch.classic | D1–D3 | 1 | 2 |
| word.classic (20 исходных) | D1–D3 | 2 | 8 |
| sudoku.classic (easy→D2 … expert→D5) | D2–D5 | 4 | 25 |
| word.ancient_cipher / cryptogram | D2–D5 | 4 | 30 — **ready=false** |
| word.ladder / rebus / proverb / semantic | D1–D5 | 2–3 | 15–20 — **ready=false** |

Механики с `ready=false` (новые Word Logic Stage 4B.3) в подбор не попадают до готовности интерфейсов (Stage 4C/4D).

Это экспертная оценка по структуре заданий, а не результат тестов с живыми игроками; коэффициенты подлежат настройке после
пользовательского тестирования.

## Распределение до и после (по индексу)
Нативная → единая шкала, число заданий:

| Категория | Было 1/2/3/4/5 | Стало D1/D2/D3/D4/D5 |
|---|---|---|
| Number Logic | 82/83/82/81/80 | 64/108/79/96/61 |
| Matchsticks | 66/65/65/65/1 | 40/92/119/11/0 |
| Visual Logic | 114/94/106/89/35 | 90/101/177/68/2 |
| Mini Crossword | 14/14/7/0/0 | 14/14/7/0/0 |
| Word Search | 21/21/21/21/0 | 21/42/21/0/0 |
| Sudoku | 40/40/40/40/0 (easy…expert) | 0/40/40/40/40 |
| Word Logic (20) | 10/8/2/0/0 | 10/10/0/0/0 |

Дефицит: D5 почти отсутствует вне Number Logic, Sudoku и Visual (slide); Matchsticks D4+ мало. Для уровней 91–99 (40% D5)
пул D5 исчерпывается быстро и вступает механизм управляемого повтора. Нужен контент — но по условию этапа он не добавлялся.
