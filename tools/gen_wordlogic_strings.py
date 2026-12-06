#!/usr/bin/env python3
"""Generates res/values*/wordlogic_strings.xml (Stage 4C). Run from the repo root: python3 tools/gen_wordlogic_strings.py"""
import os

LANGS = ["en", "ru", "uk", "it", "es", "de", "fr", "zh"]
DIRS = {"en": "values", "ru": "values-ru", "uk": "values-uk", "it": "values-it", "es": "values-es", "de": "values-de", "fr": "values-fr", "zh": "values-zh-rCN"}

S = {
# common
"wlm_state_selected": ("selected", "выбрано", "вибрано", "selezionato", "seleccionado", "ausgewählt", "sélectionné", "已选中"),
"wlm_state_confirmed": ("confirmed", "подтверждено", "підтверджено", "confermato", "confirmado", "bestätigt", "confirmé", "已确认"),
"wlm_state_error": ("error", "ошибка", "помилка", "errore", "error", "Fehler", "erreur", "错误"),
"wlm_state_locked": ("locked", "заблокировано", "заблоковано", "bloccato", "bloqueado", "gesperrt", "verrouillé", "已锁定"),
"wlm_sign_number": ("Sign %1$d", "Знак %1$d", "Знак %1$d", "Segno %1$d", "Signo %1$d", "Zeichen %1$d", "Signe %1$d", "符号 %1$d"),
"wlm_undo": ("Undo", "Отменить", "Скасувати", "Annulla", "Deshacer", "Zurück", "Annuler", "撤销"),
"wlm_reset": ("Reset", "Сбросить", "Скинути", "Reimposta", "Reiniciar", "Zurücksetzen", "Réinitialiser", "重置"),
"wlm_hint_with_count": ("Hint (%1$d)", "Подсказка (%1$d)", "Підказка (%1$d)", "Suggerimento (%1$d)", "Pista (%1$d)", "Hinweis (%1$d)", "Indice (%1$d)", "提示（%1$d）"),
"wlm_hint_level": ("Hint %1$d of 3", "Подсказка %1$d из 3", "Підказка %1$d з 3", "Suggerimento %1$d di 3", "Pista %1$d de 3", "Hinweis %1$d von 3", "Indice %1$d sur 3", "提示 %1$d/3"),
"wlm_not_available": ("This mechanic has no puzzles in the selected language yet.", "Для этой механики пока нет заданий на выбранном языке.", "Для цієї механіки поки що немає завдань обраною мовою.", "Per questa meccanica non ci sono ancora rompicapi nella lingua scelta.", "Esta mecánica aún no tiene acertijos en el idioma elegido.", "Für diese Mechanik gibt es in der gewählten Sprache noch keine Rätsel.", "Cette mécanique n'a pas encore d'énigmes dans la langue choisie.", "该玩法暂无所选语言的题目。"),
"wlm_wrong": ("Not quite. Try again.", "Пока неверно. Попробуйте ещё раз.", "Поки що неправильно. Спробуйте ще раз.", "Non ancora. Riprova.", "Todavía no. Inténtalo de nuevo.", "Noch nicht richtig. Versuche es erneut.", "Pas tout à fait. Réessayez.", "还不对，再试一次。"),
# titles
"wlm_title_ac": ("Ancient Cipher", "Древние шифры", "Стародавні шифри", "Cifrario antico", "Cifrado antiguo", "Antike Chiffre", "Chiffre ancien", "古老密码"),
"wlm_title_wlad": ("Word Ladder", "Словесная лестница", "Словесна драбина", "Scala di parole", "Escalera de palabras", "Wortleiter", "Échelle de mots", "单词阶梯"),
"wlm_title_reb": ("Rebus", "Ребус", "Ребус", "Rebus", "Jeroglífico", "Rebus", "Rébus", "画谜"),
"wlm_title_cry": ("Cryptogram", "Криптограмма", "Криптограма", "Crittogramma", "Criptograma", "Kryptogramm", "Cryptogramme", "密文谜题"),
"wlm_title_prv": ("Proverbs", "Пословицы", "Прислів'я", "Proverbi", "Refranes", "Sprichwörter", "Proverbes", "谚语成语"),
"wlm_title_sem": ("Word Groups", "Смысловые группы", "Смислові групи", "Gruppi di parole", "Grupos de palabras", "Wortgruppen", "Groupes de mots", "词语分组"),
# instructions
"wlm_inst_ac": ("Decode the message: tap a sign, then pick its letter. Use the clues to deduce the missing matches.", "Расшифруйте сообщение: коснитесь знака и выберите для него букву. Недостающие соответствия выводите из условий.", "Розшифруйте повідомлення: торкніться знака й оберіть для нього літеру. Бракуючі відповідності виводьте з умов.", "Decifra il messaggio: tocca un segno e scegli la sua lettera. Usa gli indizi per dedurre gli abbinamenti mancanti.", "Descifra el mensaje: toca un signo y elige su letra. Usa las pistas para deducir las correspondencias que faltan.", "Entschlüssle die Nachricht: Tippe ein Zeichen an und wähle seinen Buchstaben. Leite fehlende Zuordnungen aus den Hinweisen ab.", "Déchiffrez le message : touchez un signe, puis choisissez sa lettre. Déduisez les correspondances manquantes grâce aux indices.", "破译信息：点按符号并选择对应的字母，根据线索推出缺失的对应关系。"),
"wlm_inst_wlad": ("Turn the start word into the goal word, changing one letter per step. Every step must be a real word.", "Превратите начальное слово в целевое, меняя по одной букве за шаг. Каждый шаг — настоящее слово.", "Перетворіть початкове слово на цільове, змінюючи по одній літері за крок. Кожен крок — справжнє слово.", "Trasforma la parola iniziale in quella finale cambiando una lettera per volta. Ogni passo deve essere una parola reale.", "Convierte la palabra inicial en la final cambiando una letra por paso. Cada paso debe ser una palabra real.", "Verwandle das Startwort ins Zielwort, ein Buchstabe pro Schritt. Jeder Schritt muss ein echtes Wort sein.", "Transformez le mot de départ en mot d'arrivée en changeant une lettre à la fois. Chaque étape doit être un vrai mot.", "每步只改一个字母，把起始词变成目标词，每一步都必须是真实单词。"),
"wlm_inst_reb": ("Read the picture puzzle: pictures and letters are combined by the marks and give one word or phrase. Type the answer.", "Прочитайте ребус: картинки и буквы объединяются по значкам и дают слово или фразу. Введите ответ.", "Прочитайте ребус: картинки й літери поєднуються за значками й дають слово або фразу. Введіть відповідь.", "Leggi il rebus: immagini e lettere si combinano secondo i segni e danno una parola o una frase. Scrivi la risposta.", "Lee el jeroglífico: imágenes y letras se combinan según las marcas y dan una palabra o frase. Escribe la respuesta.", "Lies das Bilderrätsel: Bilder und Buchstaben werden gemäß den Zeichen kombiniert. Gib die Lösung ein.", "Lisez le rébus : images et lettres se combinent selon les marques pour donner un mot ou une phrase. Saisissez la réponse.", "解读画谜：图片和字母按标记组合成词或短语，输入答案。"),
"wlm_inst_cry": ("Decode the phrase: the same cipher letter always stands for the same real letter.", "Расшифруйте фразу: одна и та же зашифрованная буква всегда означает одну и ту же настоящую.", "Розшифруйте фразу: одна й та сама зашифрована літера завжди означає одну й ту саму справжню.", "Decifra la frase: la stessa lettera cifrata rappresenta sempre la stessa lettera vera.", "Descifra la frase: la misma letra cifrada siempre representa la misma letra real.", "Entschlüssle den Satz: Derselbe Geheimbuchstabe steht immer für denselben echten Buchstaben.", "Déchiffrez la phrase : une même lettre chiffrée représente toujours la même vraie lettre.", "破译这句话：同一个密文字母始终代表同一个真实字母。"),
"wlm_inst_prv_fill": ("Pick the word that fills the gap.", "Выберите слово, которое подходит на место пропуска.", "Оберіть слово, яке пасує на місце пропуску.", "Scegli la parola che riempie lo spazio.", "Elige la palabra que rellena el hueco.", "Wähle das Wort, das die Lücke füllt.", "Choisissez le mot qui comble le trou.", "选出填入空缺处的词。"),
"wlm_inst_prv_order": ("Tap the words in the right order to build the expression.", "Нажимайте слова в правильном порядке, чтобы собрать выражение.", "Натискайте слова в правильному порядку, щоб скласти вислів.", "Tocca le parole nell'ordine giusto per ricostruire l'espressione.", "Toca las palabras en el orden correcto para formar la expresión.", "Tippe die Wörter in der richtigen Reihenfolge an, um den Ausdruck zu bilden.", "Touchez les mots dans le bon ordre pour reconstituer l'expression.", "按正确顺序点按词语，拼出完整的表达。"),
"wlm_inst_prv_match": ("Tap a beginning on the left, then its ending on the right.", "Нажмите начало слева, затем его окончание справа.", "Натисніть початок ліворуч, потім його закінчення праворуч.", "Tocca un inizio a sinistra, poi la sua fine a destra.", "Toca un comienzo a la izquierda y luego su final a la derecha.", "Tippe links einen Anfang an, dann rechts das passende Ende.", "Touchez un début à gauche, puis sa fin à droite.", "先点左边的前半句，再点右边对应的后半句。"),
"wlm_inst_prv_meaning": ("Pick the expression that has this meaning.", "Выберите выражение с таким значением.", "Оберіть вислів із таким значенням.", "Scegli l'espressione con questo significato.", "Elige la expresión con este significado.", "Wähle den Ausdruck mit dieser Bedeutung.", "Choisissez l'expression qui a ce sens.", "选出含义相符的表达。"),
"wlm_inst_sem": ("Select words that share a feature and confirm the group. Find all groups.", "Выберите слова с общим признаком и подтвердите группу. Найдите все группы.", "Оберіть слова зі спільною ознакою й підтвердьте групу. Знайдіть усі групи.", "Seleziona le parole con una caratteristica comune e conferma il gruppo. Trova tutti i gruppi.", "Selecciona palabras con un rasgo común y confirma el grupo. Encuentra todos los grupos.", "Wähle Wörter mit einem gemeinsamen Merkmal und bestätige die Gruppe. Finde alle Gruppen.", "Sélectionnez des mots partageant un point commun et validez le groupe. Trouvez tous les groupes.", "选出有共同特征的词并确认分组，找出所有分组。"),
# cipher
"wlm_ac_message": ("Message", "Сообщение", "Повідомлення", "Messaggio", "Mensaje", "Nachricht", "Message", "信息"),
"wlm_ac_clues": ("Clues", "Условия", "Умови", "Indizi", "Pistas", "Hinweise", "Indices", "线索"),
"wlm_ac_legend": ("Key", "Ключ", "Ключ", "Chiave", "Clave", "Schlüssel", "Clé", "对照表"),
"wlm_ac_symbols": ("Letters", "Буквы", "Літери", "Lettere", "Letras", "Buchstaben", "Lettres", "字母"),
"wlm_ac_clear": ("Clear", "Очистить", "Очистити", "Cancella", "Borrar", "Löschen", "Effacer", "清除"),
# ladder
"wlm_ladder_start": ("Start", "Старт", "Старт", "Inizio", "Inicio", "Start", "Départ", "起点"),
"wlm_ladder_goal": ("Goal", "Цель", "Мета", "Obiettivo", "Meta", "Ziel", "But", "目标"),
"wlm_ladder_steps": ("Steps: %1$d", "Шагов: %1$d", "Кроків: %1$d", "Passi: %1$d", "Pasos: %1$d", "Schritte: %1$d", "Étapes : %1$d", "步数：%1$d"),
"wlm_ladder_confirm": ("Confirm word", "Подтвердить слово", "Підтвердити слово", "Conferma parola", "Confirmar palabra", "Wort bestätigen", "Valider le mot", "确认单词"),
# rebus
"wlm_rebus_answer": ("Your answer", "Ваш ответ", "Ваша відповідь", "La tua risposta", "Tu respuesta", "Deine Antwort", "Votre réponse", "你的答案"),
"wlm_rebus_attempts": ("Attempts: %1$d", "Попыток: %1$d", "Спроб: %1$d", "Tentativi: %1$d", "Intentos: %1$d", "Versuche: %1$d", "Essais : %1$d", "尝试次数：%1$d"),
"wlm_leg_pick": ("#n — take the n-th letter", "#n — взять n-ю букву", "#n — взяти n-ту літеру", "#n — prendi la n-esima lettera", "#n — toma la n-ésima letra", "#n — n-ten Buchstaben nehmen", "#n — prendre la n-ième lettre", "#n — 取第 n 个字母"),
"wlm_leg_drop": ("−n — remove the n-th letter", "−n — убрать n-ю букву", "−n — прибрати n-ту літеру", "−n — togli la n-esima lettera", "−n — quita la n-ésima letra", "−n — n-ten Buchstaben entfernen", "−n — retirer la n-ième lettre", "−n — 去掉第 n 个字母"),
"wlm_leg_reverse": ("↔ — read backwards", "↔ — читать наоборот", "↔ — читати навпаки", "↔ — leggi al contrario", "↔ — leer al revés", "↔ — rückwärts lesen", "↔ — lire à l'envers", "↔ — 倒读"),
"wlm_leg_add": ("+X / X+ — add a letter after / before", "+X / X+ — добавить букву после / перед", "+X / X+ — додати літеру після / перед", "+X / X+ — aggiungi una lettera dopo / prima", "+X / X+ — añade una letra después / antes", "+X / X+ — Buchstaben hinten / vorne anfügen", "+X / X+ — ajouter une lettre après / avant", "+X / X+ — 在后面 / 前面加字母"),
"wlm_leg_replace": ("A→B — replace letter A with B", "A→B — заменить букву A на B", "A→B — замінити літеру A на B", "A→B — sostituisci la lettera A con B", "A→B — sustituye la letra A por B", "A→B — Buchstaben A durch B ersetzen", "A→B — remplacer la lettre A par B", "A→B — 把字母 A 换成 B"),
"wlm_leg_swap": ("i↔j — swap letters i and j", "i↔j — поменять местами буквы i и j", "i↔j — поміняти місцями літери i та j", "i↔j — scambia le lettere i e j", "i↔j — intercambia las letras i y j", "i↔j — Buchstaben i und j vertauschen", "i↔j — échanger les lettres i et j", "i↔j — 交换第 i 与第 j 个字母"),
# cryptogram / proverbs / semantic
"wlm_cry_letters": ("Letters", "Буквы", "Літери", "Lettere", "Letras", "Buchstaben", "Lettres", "字母"),
"wlm_prv_answer_line": ("Your phrase", "Ваша фраза", "Ваша фраза", "La tua frase", "Tu frase", "Dein Satz", "Votre phrase", "你的表达"),
"wlm_prv_remove_last": ("Remove last word", "Убрать последнее слово", "Прибрати останнє слово", "Rimuovi l'ultima parola", "Quitar la última palabra", "Letztes Wort entfernen", "Retirer le dernier mot", "删除最后一个词"),
"wlm_prv_mistakes": ("Wrong tries: %1$d", "Неверных попыток: %1$d", "Хибних спроб: %1$d", "Tentativi errati: %1$d", "Intentos fallidos: %1$d", "Fehlversuche: %1$d", "Essais ratés : %1$d", "错误次数：%1$d"),
"wlm_sem_confirm": ("Confirm group", "Подтвердить группу", "Підтвердити групу", "Conferma gruppo", "Confirmar grupo", "Gruppe bestätigen", "Valider le groupe", "确认分组"),
"wlm_sem_selected": ("Selected: %1$d", "Выбрано: %1$d", "Вибрано: %1$d", "Selezionate: %1$d", "Seleccionadas: %1$d", "Ausgewählt: %1$d", "Sélectionnés : %1$d", "已选：%1$d"),
# rejections
"wlm_rej_not_in_dict": ("This word is not in the game dictionary.", "Этого слова нет в словаре игры.", "Цього слова немає у словнику гри.", "Questa parola non è nel dizionario del gioco.", "Esta palabra no está en el diccionario del juego.", "Dieses Wort steht nicht im Spielwörterbuch.", "Ce mot n'est pas dans le dictionnaire du jeu.", "游戏词典中没有这个词。"),
"wlm_rej_no_dict": ("The dictionary for this language is unavailable.", "Словарь для этого языка недоступен.", "Словник для цієї мови недоступний.", "Il dizionario per questa lingua non è disponibile.", "El diccionario de este idioma no está disponible.", "Das Wörterbuch für diese Sprache ist nicht verfügbar.", "Le dictionnaire de cette langue est indisponible.", "该语言的词典不可用。"),
"wlm_rej_wrong_length": ("The word must have the same length.", "Слово должно быть той же длины.", "Слово має бути тієї ж довжини.", "La parola deve avere la stessa lunghezza.", "La palabra debe tener la misma longitud.", "Das Wort muss gleich lang sein.", "Le mot doit avoir la même longueur.", "单词长度必须相同。"),
"wlm_rej_one_letter": ("Change exactly one letter.", "Нужно изменить ровно одну букву.", "Потрібно змінити рівно одну літеру.", "Cambia esattamente una lettera.", "Cambia exactamente una letra.", "Ändere genau einen Buchstaben.", "Changez exactement une lettre.", "必须恰好改动一个字母。"),
"wlm_rej_same_word": ("That is the same word.", "Это то же самое слово.", "Це те саме слово.", "È la stessa parola.", "Es la misma palabra.", "Das ist dasselbe Wort.", "C'est le même mot.", "这是同一个单词。"),
"wlm_rej_already_used": ("This word is already on the ladder.", "Это слово уже есть на лестнице.", "Це слово вже є на драбині.", "Questa parola è già nella scala.", "Esta palabra ya está en la escalera.", "Dieses Wort steht schon auf der Leiter.", "Ce mot est déjà sur l'échelle.", "这个单词已在阶梯中。"),
"wlm_rej_step_limit": ("No steps left for this ladder.", "Лимит шагов для этой лестницы исчерпан.", "Ліміт кроків для цієї драбини вичерпано.", "Passi esauriti per questa scala.", "No quedan pasos para esta escalera.", "Keine Schritte mehr für diese Leiter.", "Plus d'étapes pour cette échelle.", "此阶梯的步数已用完。"),
"wlm_rej_duplicate": ("This letter or sign is already used elsewhere.", "Эта буква или знак уже использованы в другом месте.", "Ця літера або знак уже використані деінде.", "Questa lettera o segno è già usato altrove.", "Esta letra o signo ya se usa en otro sitio.", "Dieser Buchstabe bzw. dieses Zeichen ist schon vergeben.", "Cette lettre ou ce signe est déjà utilisé ailleurs.", "该字母或符号已在别处使用。"),
"wlm_rej_locked": ("This cell is given and cannot be changed.", "Эта ячейка задана и не меняется.", "Ця комірка задана й не змінюється.", "Questa cella è data e non si può cambiare.", "Esta casilla es un dato y no se puede cambiar.", "Dieses Feld ist vorgegeben und nicht änderbar.", "Cette case est donnée et ne peut pas changer.", "此格为已知，不能更改。"),
"wlm_rej_too_few": ("Select at least two words.", "Выберите не менее двух слов.", "Оберіть щонайменше два слова.", "Seleziona almeno due parole.", "Selecciona al menos dos palabras.", "Wähle mindestens zwei Wörter.", "Sélectionnez au moins deux mots.", "至少选择两个词。"),
"wlm_rej_too_many": ("Too many items selected.", "Выбрано слишком много элементов.", "Вибрано забагато елементів.", "Troppi elementi selezionati.", "Demasiados elementos seleccionados.", "Zu viele Elemente ausgewählt.", "Trop d'éléments sélectionnés.", "选择的项目过多。"),
"wlm_rej_nothing": ("Nothing to do here yet.", "Здесь пока нечего менять.", "Тут поки нічого змінювати.", "Niente da fare qui per ora.", "Aquí aún no hay nada que hacer.", "Hier gibt es noch nichts zu tun.", "Rien à faire ici pour l'instant.", "这里暂时无需操作。"),
"wlm_rej_already_done": ("Already done.", "Это уже сделано.", "Це вже зроблено.", "Già fatto.", "Ya está hecho.", "Bereits erledigt.", "Déjà fait.", "已经完成。"),
"wlm_rej_generic": ("That move is not allowed.", "Это действие недопустимо.", "Ця дія неприпустима.", "Mossa non consentita.", "Movimiento no permitido.", "Dieser Zug ist nicht erlaubt.", "Ce coup n'est pas autorisé.", "此操作不被允许。"),
# hints
# debug (test builds only)
"wlm_dbg_open": ("Word Logic test mode", "Тестовый режим Word Logic", "Тестовий режим Word Logic", "Modalità test Word Logic", "Modo de prueba Word Logic", "Word-Logic-Testmodus", "Mode test Word Logic", "Word Logic 测试模式"),
"wlm_dbg_banner": ("Test mode: no XP, lives or achievements. Progress is stored separately.", "Тестовый режим: без XP, жизней и достижений. Прогресс хранится отдельно.", "Тестовий режим: без XP, життів і досягнень. Прогрес зберігається окремо.", "Modalità test: niente XP, vite o obiettivi. I progressi sono salvati a parte.", "Modo de prueba: sin XP, vidas ni logros. El progreso se guarda aparte.", "Testmodus: keine XP, Leben oder Erfolge. Fortschritt wird getrennt gespeichert.", "Mode test : pas d'XP, de vies ni de succès. La progression est stockée à part.", "测试模式：不计 XP、生命和成就，进度单独保存。"),
"wlm_dbg_no_reward": ("Test mode: no XP awarded.", "Тестовый режим: XP не начислено.", "Тестовий режим: XP не нараховано.", "Modalità test: nessun XP assegnato.", "Modo de prueba: no se otorga XP.", "Testmodus: keine XP vergeben.", "Mode test : aucun XP accordé.", "测试模式：不奖励 XP。"),
"wlm_dbg_universal": ("Universal", "Универсальные", "Універсальні", "Universale", "Universal", "Universell", "Universel", "通用"),
"wlm_dbg_all": ("All levels", "Все уровни", "Усі рівні", "Tutti i livelli", "Todos los niveles", "Alle Stufen", "Tous niveaux", "全部难度"),
"wlm_dbg_prev": ("Previous", "Назад", "Назад", "Precedente", "Anterior", "Zurück", "Précédent", "上一题"),
"wlm_dbg_next": ("Next", "Далее", "Далі", "Successivo", "Siguiente", "Weiter", "Suivant", "下一题"),
"wlm_dbg_restore": ("Restore test", "Тест восстановления", "Тест відновлення", "Test di ripristino", "Prueba de restauración", "Wiederherstellungstest", "Test de restauration", "恢复测试"),
}

def esc(t):
    return t.replace("\\", "\\\\").replace("'", "\\'").replace("&", "&amp;").replace("<", "&lt;").replace('"', '\\"').replace("@", "\\@").replace("?", "\\?") if False else \
        t.replace("&", "&amp;").replace("<", "&lt;").replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"')

def main():
    res = os.path.join("app", "src", "main", "res")
    for i, lang in enumerate(LANGS):
        out = ['<?xml version="1.0" encoding="utf-8"?>', "<!-- Generated by tools/gen_wordlogic_strings.py (Stage 4C). -->", "<resources>"]
        for k, v in S.items():
            assert len(v) == len(LANGS), k
            out.append(f'    <string name="{k}">{esc(v[i])}</string>')
        out.append("</resources>")
        d = os.path.join(res, DIRS[lang])
        with open(os.path.join(d, "wordlogic_strings.xml"), "w", encoding="utf-8") as f:
            f.write("\n".join(out) + "\n")
    print(len(S), "keys x", len(LANGS), "locales")

main()
