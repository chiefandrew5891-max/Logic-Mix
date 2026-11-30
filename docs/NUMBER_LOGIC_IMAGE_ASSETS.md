# Number Logic — графические ресурсы

**Stage 3C.6: растровые ресурсы игровых объектов Number Logic удалены.** Весы, гири, монеты, сосуды и песочные часы рисуются кодом (Compose Canvas), см. `VECTOR_GRAPHICS_ARCHITECTURE.md`.

Удалено 14 PNG из `app/src/main/res/drawable-nodpi/` (1 052 461 байт, измерено по git): `nl_scale_base/beam/pan`, `nl_weight_1/2/3`, `nl_coin`, `nl_coin_glow`, `nl_jug_body`, `nl_jug_liquid_mask`, `nl_jug_ticks`, `nl_hourglass_body`, `nl_hourglass_sand_mask`, `nl_hourglass_sand_texture`.

Исходники и скрипты обработки остались в `assets_source/` (вне `res/`, в APK/AAB не попадают): `originals/`, `stage3d_and_unsorted/`, `hourglass_3c5/`, `rebuild_nl_assets.py`. Они нужны только для истории.

## План для Stage 3D (не реализовано)
PNG мостов, фонаря, островов и персонажей в `res/` отсутствуют (лежат только в `assets_source/stage3d_and_unsorted/`). Bridge and Torch, Hashi и персонажи будут реализованы векторно по спецификации из `VECTOR_GRAPHICS_ARCHITECTURE.md` (раздел «Stage 3D»).
