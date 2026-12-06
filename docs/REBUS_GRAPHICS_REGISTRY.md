# Реестр графики Rebus (Stage 4D)

Источник всех изображений: **Noto Emoji** (Google), `v2.038`, commit `e8073ab740292f8d5f19b5de144087ac58044d06`.
Лицензия SVG: Apache-2.0 (Copyright 2013 Google, Inc.), https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/LICENSE.
Преобразование: SVG -> компактная JSON-модель (`tools/rebus_svg_to_model.py`): геометрия, цвета, градиенты (с gradientTransform), обводки и
прозрачность сохранены без упрощения; проверено сравнением с оригиналом (`--compare`). Файлы: `app/src/main/assets/wordlogic/rebus/noto_<code>.json`.
Перегенерация: `python3 tools/build_rebus_vectors.py`. Уведомление в приложении: `assets/wordlogic/rebus/NOTICE.txt` и экран настроек.

| Концепт | Категория | Оригинал | Файл | Ограничение |
|---|---|---|---|---|
| apple | food | [emoji_u1f34e.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f34e.svg) | noto_1f34e.json |  |
| pear | food | [emoji_u1f350.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f350.svg) | noto_1f350.json |  |
| lemon | food | [emoji_u1f34b.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f34b.svg) | noto_1f34b.json |  |
| grapes | food | [emoji_u1f347.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f347.svg) | noto_1f347.json |  |
| rose | plant | [emoji_u1f339.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f339.svg) | noto_1f339.json |  |
| flower | plant | [emoji_u1f33c.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f33c.svg) | noto_1f33c.json |  |
| leaf | plant | [emoji_u1f343.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f343.svg) | noto_1f343.json |  |
| snow | nature | [emoji_u2744.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u2744.svg) | noto_2744.json |  |
| sea | nature | [emoji_u1f30a.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f30a.svg) | noto_1f30a.json |  |
| wave | nature | [emoji_u1f30a.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f30a.svg) | noto_1f30a.json | same picture as sea |
| rain | nature | [emoji_u1f327.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f327.svg) | noto_1f327.json |  |
| ice | nature | [emoji_u1f9ca.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f9ca.svg) | noto_1f9ca.json |  |
| fire | nature | [emoji_u1f525.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f525.svg) | noto_1f525.json |  |
| sun | nature | [emoji_u2600.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u2600.svg) | noto_2600.json |  |
| moon | nature | [emoji_u1f319.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f319.svg) | noto_1f319.json |  |
| star | nature | [emoji_u2b50.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u2b50.svg) | noto_2b50.json |  |
| cloud | nature | [emoji_u2601.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u2601.svg) | noto_2601.json |  |
| stone | nature | [emoji_u1faa8.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1faa8.svg) | noto_1faa8.json |  |
| mountain | nature | [emoji_u26f0.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u26f0.svg) | noto_26f0.json |  |
| road | nature | [emoji_u1f6e3.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f6e3.svg) | noto_1f6e3.json |  |
| bread | food | [emoji_u1f35e.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f35e.svg) | noto_1f35e.json |  |
| saw | tool | [emoji_u1fa9a.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1fa9a.svg) | noto_1fa9a.json |  |
| snake | animal | [emoji_u1f40d.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f40d.svg) | noto_1f40d.json |  |
| pen | tool | [emoji_u1f58a.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f58a.svg) | noto_1f58a.json |  |
| pencil | tool | [emoji_u270f.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u270f.svg) | noto_270f.json |  |
| crown | home | [emoji_u1f451.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f451.svg) | noto_1f451.json |  |
| die | home | [emoji_u1f3b2.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f3b2.svg) | noto_1f3b2.json |  |
| clock | home | [emoji_u1f550.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f550.svg) | noto_1f550.json |  |
| cup | food | [emoji_u2615.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u2615.svg) | noto_2615.json |  |
| pot | home | [emoji_u1f372.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f372.svg) | noto_1f372.json | shows a stew pot |
| car | transport | [emoji_u1f697.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f697.svg) | noto_1f697.json |  |
| hat | clothing | [emoji_u1f3a9.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f3a9.svg) | noto_1f3a9.json |  |
| glove | clothing | [emoji_u1f9e4.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f9e4.svg) | noto_1f9e4.json |  |
| plane | transport | [emoji_u2708.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u2708.svg) | noto_2708.json |  |
| train | transport | [emoji_u1f686.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f686.svg) | noto_1f686.json |  |
| ship | transport | [emoji_u1f6a2.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f6a2.svg) | noto_1f6a2.json |  |
| kite | transport | [emoji_u1fa81.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1fa81.svg) | noto_1fa81.json |  |
| umbrella | home | [emoji_u2602.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u2602.svg) | noto_2602.json |  |
| panda | animal | [emoji_u1f43c.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f43c.svg) | noto_1f43c.json |  |
| elephant | animal | [emoji_u1f418.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f418.svg) | noto_1f418.json |  |
| frog | animal | [emoji_u1f438.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f438.svg) | noto_1f438.json |  |
| dog | animal | [emoji_u1f415.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f415.svg) | noto_1f415.json |  |
| cat | animal | [emoji_u1f408.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f408.svg) | noto_1f408.json |  |
| hen | bird | [emoji_u1f414.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f414.svg) | noto_1f414.json |  |
| bird | bird | [emoji_u1f426.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f426.svg) | noto_1f426.json |  |
| foot | body | [emoji_u1f9b6.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f9b6.svg) | noto_1f9b6.json |  |
| berry | food | [emoji_u1f353.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f353.svg) | noto_1f353.json | shows a strawberry only |
| nut | food | [emoji_u1f95c.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f95c.svg) | noto_1f95c.json | shows peanuts only |
| milk | food | [emoji_u1f95b.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f95b.svg) | noto_1f95b.json |  |
| egg | food | [emoji_u1f95a.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f95a.svg) | noto_1f95a.json |  |
| bone | body | [emoji_u1f9b4.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f9b4.svg) | noto_1f9b4.json |  |
| shell | nature | [emoji_u1f41a.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f41a.svg) | noto_1f41a.json |  |
| drum | music | [emoji_u1f941.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f941.svg) | noto_1f941.json |  |
| guitar | music | [emoji_u1f3b8.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f3b8.svg) | noto_1f3b8.json |  |
| bell | home | [emoji_u1f514.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f514.svg) | noto_1f514.json |  |
| house | building | [emoji_u1f3e0.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f3e0.svg) | noto_1f3e0.json |  |
| castle | building | [emoji_u1f3f0.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f3f0.svg) | noto_1f3f0.json |  |
| door | building | [emoji_u1f6aa.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f6aa.svg) | noto_1f6aa.json |  |
| window | building | [emoji_u1fa9f.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1fa9f.svg) | noto_1fa9f.json |  |
| wall | building | [emoji_u1f9f1.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f9f1.svg) | noto_1f9f1.json |  |
| bridge | building | [emoji_u1f309.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f309.svg) | noto_1f309.json |  |
| bed | home | [emoji_u1f6cf.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f6cf.svg) | noto_1f6cf.json |  |
| chair | home | [emoji_u1fa91.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1fa91.svg) | noto_1fa91.json |  |
| mirror | home | [emoji_u1fa9e.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1fa9e.svg) | noto_1fa9e.json |  |
| book | home | [emoji_u1f4d5.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f4d5.svg) | noto_1f4d5.json |  |
| bag | home | [emoji_u1f45c.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f45c.svg) | noto_1f45c.json |  |
| shoe | clothing | [emoji_u1f45e.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f45e.svg) | noto_1f45e.json |  |
| shirt | clothing | [emoji_u1f455.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f455.svg) | noto_1f455.json |  |
| coat | clothing | [emoji_u1f9e5.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f9e5.svg) | noto_1f9e5.json |  |
| ring | home | [emoji_u1f48d.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f48d.svg) | noto_1f48d.json |  |
| key | home | [emoji_u1f511.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f511.svg) | noto_1f511.json |  |
| hammer | tool | [emoji_u1f528.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f528.svg) | noto_1f528.json |  |
| axe | tool | [emoji_u1fa93.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1fa93.svg) | noto_1fa93.json |  |
| knife | tool | [emoji_u1f52a.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f52a.svg) | noto_1f52a.json |  |
| spoon | food | [emoji_u1f944.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f944.svg) | noto_1f944.json |  |
| bowl | food | [emoji_u1f963.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f963.svg) | noto_1f963.json |  |
| bucket | home | [emoji_u1faa3.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1faa3.svg) | noto_1faa3.json |  |
| ladder | home | [emoji_u1fa9c.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1fa9c.svg) | noto_1fa9c.json |  |
| flag | symbol | [emoji_u1f6a9.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f6a9.svg) | noto_1f6a9.json |  |
| ball | home | [emoji_u26bd.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u26bd.svg) | noto_26bd.json |  |
| brush | tool | [emoji_u1f58c.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f58c.svg) | noto_1f58c.json |  |
| needle | tool | [emoji_u1faa1.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1faa1.svg) | noto_1faa1.json |  |
| thread | tool | [emoji_u1f9f5.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f9f5.svg) | noto_1f9f5.json |  |
| rope | home | [emoji_u1faa2.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1faa2.svg) | noto_1faa2.json |  |
| map | home | [emoji_u1f5fa.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f5fa.svg) | noto_1f5fa.json |  |
| bike | transport | [emoji_u1f6b2.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f6b2.svg) | noto_1f6b2.json |  |
| bus | transport | [emoji_u1f68c.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f68c.svg) | noto_1f68c.json |  |
| mushroom | food | [emoji_u1f344.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f344.svg) | noto_1f344.json |  |
| cheese | food | [emoji_u1f9c0.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f9c0.svg) | noto_1f9c0.json |  |
| cake | food | [emoji_u1f370.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f370.svg) | noto_1f370.json |  |
| bean | food | [emoji_u1fad8.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1fad8.svg) | noto_1fad8.json |  |
| pea | food | [emoji_u1fadb.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1fadb.svg) | noto_1fadb.json |  |
| rice | food | [emoji_u1f35a.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f35a.svg) | noto_1f35a.json |  |
| hand | body | [emoji_u270b.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u270b.svg) | noto_270b.json |  |
| eye | body | [emoji_u1f441.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f441.svg) | noto_1f441.json |  |
| ear | body | [emoji_u1f442.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f442.svg) | noto_1f442.json |  |
| nose | body | [emoji_u1f443.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f443.svg) | noto_1f443.json |  |
| tooth | body | [emoji_u1f9b7.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f9b7.svg) | noto_1f9b7.json |  |
| heart | body | [emoji_u2764.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u2764.svg) | noto_2764.json |  |
| leg | body | [emoji_u1f9b5.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f9b5.svg) | noto_1f9b5.json |  |
| wing | body | [emoji_u1fabd.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1fabd.svg) | noto_1fabd.json |  |
| hair | body | [emoji_u1f9b1.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f9b1.svg) | noto_1f9b1.json |  |
| arm | body | [emoji_u1f4aa.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f4aa.svg) | noto_1f4aa.json |  |
| tree | plant | [emoji_u1f333.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f333.svg) | noto_1f333.json |  |
| fox | animal | [emoji_u1f98a.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f98a.svg) | noto_1f98a.json |  |
| wolf | animal | [emoji_u1f43a.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f43a.svg) | noto_1f43a.json |  |
| bear | animal | [emoji_u1f43b.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f43b.svg) | noto_1f43b.json |  |
| mouse | animal | [emoji_u1f401.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f401.svg) | noto_1f401.json |  |
| rat | animal | [emoji_u1f400.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f400.svg) | noto_1f400.json |  |
| pig | animal | [emoji_u1f416.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f416.svg) | noto_1f416.json |  |
| cow | animal | [emoji_u1f404.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f404.svg) | noto_1f404.json |  |
| sheep | animal | [emoji_u1f411.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f411.svg) | noto_1f411.json |  |
| goat | animal | [emoji_u1f410.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f410.svg) | noto_1f410.json |  |
| horse | animal | [emoji_u1f40e.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f40e.svg) | noto_1f40e.json |  |
| hedgehog | animal | [emoji_u1f994.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f994.svg) | noto_1f994.json |  |
| duck | bird | [emoji_u1f986.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f986.svg) | noto_1f986.json |  |
| eagle | bird | [emoji_u1f985.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f985.svg) | noto_1f985.json |  |
| owl | bird | [emoji_u1f989.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f989.svg) | noto_1f989.json |  |
| fly | insect | [emoji_u1fab0.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1fab0.svg) | noto_1fab0.json |  |
| bee | insect | [emoji_u1f41d.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f41d.svg) | noto_1f41d.json |  |
| ant | insect | [emoji_u1f41c.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f41c.svg) | noto_1f41c.json |  |
| fish | animal | [emoji_u1f41f.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f41f.svg) | noto_1f41f.json |  |
| whale | animal | [emoji_u1f40b.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f40b.svg) | noto_1f40b.json |  |
| crab | animal | [emoji_u1f980.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f980.svg) | noto_1f980.json |  |
| bat | animal | [emoji_u1f987.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1f987.svg) | noto_1f987.json |  |
| nest | plant | [emoji_u1fab9.svg](https://github.com/googlefonts/noto-emoji/blob/v2.038/svg/emoji_u1fab9.svg) | noto_1fab9.json |  |
