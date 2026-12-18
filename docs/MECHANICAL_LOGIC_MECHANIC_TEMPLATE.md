# Шаблон подключения новой механики Mechanical Logic

1. Утвердить ТЗ механики: правила, модель, D1–D5, число заданий, награды/штрафы, момент фиксации ошибки.
2. Domain: типы Task/State/Action, `MechanicalPuzzle`, `MechanicalStateCodec`, генератор, верификатор — без Compose.
3. Зарегистрировать `MechanicalModule` в `MechanicalRegistry.modules` и перевести статус в `IN_DEVELOPMENT` (ID и номер не менять).
4. UI: Compose Canvas экран в `feature/mechanical/<id>/`, `GameHeader` с `HelpSpec`, регистрация в `MechanicalUiRegistry`.
5. Справка: тема `ml.<id>` на 7 языках в `HelpContentMechanical`, соответствует фактическим правилам.
6. Локализация: строки на en, uk, ru, it, es, de, fr (без китайского).
7. Test Mode: `hasTestMode = true`, статус `DEBUG_READY`; выбор D1–D5, задания, seed и ID.
8. Тесты: генератор детерминирован, верификатор независим, несколько путей решения принимаются, сохранение/восстановление, справка.
9. Проверка владельцем на смартфоне → `VERIFIED`; допуск в игровые режимы (`AVAILABLE`) — отдельным решением владельца.
