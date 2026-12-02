# Word Logic — реестр источников и лицензий (Stage 4B.2)

Код: `domain/wordlogic/sources/DataSources.kt`. Единственные ворота — `DataSources.mayShip(id)`: неизвестный id отклоняется; в APK допускается только `APPROVED_FOR_APK`. Дата проверки: 2026-12-02. Открытый доступ ≠ разрешение на распространение.

| Источник | Лицензия | Решение | Проверка |
|---|---|---|---|
| akynex-original (собственные тестовые данные) | собственная | APPROVED_FOR_APK | авторский контент |
| traditional-proverbs (народные выражения) | public domain | APPROVED_FOR_APK | фольклор; **формулировки сверяет носитель** |
| Kaikki / Wiktionary | CC BY-SA 4.0 (+GFDL) | REVIEW_REQUIRED | **не проверено**: хост недоступен из среды; по общим сведениям, нужны атрибуция и share-alike для производных баз |
| Wikidata | CC0 (утверждения) | REVIEW_REQUIRED | **не проверено** онлайн; ссылки на Wikipedia не CC0 |
| LibreOffice dictionaries | по словарю | REVIEW_REQUIRED | проверен только en_US (SCOWL, разрешительная); остальные — читать LICENSE каждого |
| wordfreq | код Apache-2.0, данные CC BY-SA 4.0 + условия подисточников | REVIEW_REQUIRED | проверено по README лицензии |
| CC-CEDICT | CC BY-SA | REVIEW_REQUIRED | **не проверено** онлайн; английские определения не использовать как zh-определения |

Сырые дампы в APK не включаются; допускаются только отфильтрованные списки после решения владельца по share-alike. Атрибуции формирует `DataSources.attributions`. Сетевых загрузок не выполнялось.
