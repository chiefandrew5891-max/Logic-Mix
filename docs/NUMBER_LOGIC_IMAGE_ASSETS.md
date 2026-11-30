# Number Logic — графические ресурсы

**Stage 3C.6: растровые ресурсы игровых объектов Number Logic удалены.** Весы, гири, монеты, сосуды и песочные часы рисуются кодом (Compose Canvas), см. `VECTOR_GRAPHICS_ARCHITECTURE.md`.

Удалено 14 PNG из `app/src/main/res/drawable-nodpi/` (1 052 461 байт, измерено по git): `nl_scale_base/beam/pan`, `nl_weight_1/2/3`, `nl_coin`, `nl_coin_glow`, `nl_jug_body`, `nl_jug_liquid_mask`, `nl_jug_ticks`, `nl_hourglass_body`, `nl_hourglass_sand_mask`, `nl_hourglass_sand_texture`.

Исходники и скрипты обработки остались в `assets_source/` (вне `res/`, в APK/AAB не попадают): `originals/`, `stage3d_and_unsorted/`, `hourglass_3c5/`, `rebuild_nl_assets.py`. Они нужны только для истории.

## Stage 3D
PNG персонажей, атласа скелета, мостов, берегов, островов и фонаря (`nl_char_*`, `nl_characters_skeleton_atlas*`, `nl_bridge_*`, `nl_island*`, `nl_torch*`) в `res/` не добавлялись и не используются: Bridge and Torch, Hashi и Number Maze отрисованы векторно (`VECTOR_GRAPHICS_ARCHITECTURE.md`). Исходники остались вне APK/AAB в `assets_source/number_logic/stage3d_and_unsorted/` только для истории. В Stage 3D из `res/` ничего дополнительно не удалялось (все `nl_*.png` были удалены в Stage 3C.6).
