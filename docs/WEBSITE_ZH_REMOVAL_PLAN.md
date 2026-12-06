# План удаления китайского из сайта (logic-mix-site) — на согласование

Статус: НЕ опубликовано. Сайт и backend не изменялись. Проверено на локальной копии (`python3 build.py --check` проходит, `zh-CN` в репозитории не остаётся).

Хостинг: GitHub Pages (`CNAME`: akynexstudio.com, `.nojekyll`) — серверных редиректов нет.

## Изменения
1. Удалить `zh-CN/` (7 страниц: index, about, games, games/logic-mix, support, privacy, terms), `content/privacy_zh-CN.md`, `content/terms_zh-CN.md`.
2. `build.py`: `LANGS` без `zh-CN`, строка «8 languages» → «7 languages».
3. `content/ui.json`, `content/ui_studio.json`: удалить блок `zh-CN`.
4. Пересобрать `python3 build.py`: исчезают пункт переключателя языка и `hreflang="zh-CN"` на всех остальных страницах (52 файла).
5. Sitemap и robots в репозитории отсутствуют — менять нечего (при добавлении — только 7 языков).
6. Редиректы: на GitHub Pages — заглушки `zh-CN/**/index.html` с `<meta http-equiv="refresh" content="0;url=/en/...">` и `<link rel="canonical">` на английскую страницу (по одной на каждую из 7 старых страниц). Это опционально; без них старые URL дадут 404.
7. Дизайн и остальные 7 языков не меняются.

Готовый патч (без заглушек редиректов): `site-zh-removal.patch` в файлах сессии. Примечание: `ui.json` при перезаписи переформатируется, при применении лучше удалить блок вручную.
