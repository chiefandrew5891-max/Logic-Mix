package com.akynex.logicmix.domain.help

/** Instruction of Liquid Maze: gravity feed, side overflows, plugs, drains and limited supply. */
internal object HelpContentLiquidMaze {
    private fun sec(title: Loc, body: Loc, vararg ex: HelpExample) = HelpSection(title, body, ex.toList())

    val topic = HelpTopic(
        "ml.liquid_maze", 1,
        loc("Liquid Maze", "Лабіринт рідини", "Лабиринт жидкости", "Labirinto del liquido", "Laberinto de líquido", "Flüssigkeitslabyrinth", "Labyrinthe de liquide"),
        listOf(
            sec(
                HelpTitles.GOAL,
                loc("The system is fixed: nothing can be moved or switched. Liquid flows down by gravity from the top reservoir through transparent tubes. Study the picture and choose the vessel that becomes full first. Other answers: two vessels at the same moment, or none (the supply runs out first).",
                    "Система незмінна: нічого не можна переставляти чи перемикати. Рідина стікає під дією сили тяжіння з верхнього резервуара прозорими трубками. Вивчіть малюнок і виберіть посудину, яка наповниться першою. Інші відповіді: дві посудини одночасно або жодна (запас вичерпається раніше).",
                    "Система неизменна: ничего нельзя переставлять или переключать. Жидкость стекает под действием силы тяжести из верхнего резервуара по прозрачным трубкам. Изучите рисунок и выберите сосуд, который наполнится первым. Другие ответы: два сосуда одновременно или ни один (запас закончится раньше).",
                    "Il sistema è fisso: nulla si sposta né si commuta. Il liquido scende per gravità dal serbatoio in alto attraverso tubi trasparenti. Osserva il disegno e scegli il recipiente che si riempie per primo. Altre risposte: due recipienti nello stesso istante oppure nessuno (la scorta finisce prima).",
                    "El sistema es fijo: nada se mueve ni se conmuta. El líquido baja por gravedad desde el depósito superior por tubos transparentes. Estudia el dibujo y elige el recipiente que se llena primero. Otras respuestas: dos recipientes a la vez o ninguno (la reserva se agota antes).",
                    "Das System ist fest: Nichts wird verschoben oder geschaltet. Die Flüssigkeit fließt durch die Schwerkraft aus dem oberen Behälter durch durchsichtige Rohre. Studiere das Bild und wähle das Gefäß, das zuerst voll ist. Weitere Antworten: zwei Gefäße gleichzeitig oder keines (der Vorrat ist vorher leer).",
                    "Le système est fixe : rien ne se déplace ni ne se commute. Le liquide descend par gravité du réservoir du haut dans des tuyaux transparents. Étudiez l'image et choisissez le récipient qui se remplit en premier. Autres réponses : deux récipients en même temps, ou aucun (la réserve s'épuise avant)."),
                HelpExample.LM_FLOW,
            ),
            sec(
                loc("Overflows, plugs and drains", "Переливи, заглушки та зливи", "Переливы, заглушки и сливы", "Travasi, tappi e scarichi", "Rebosaderos, tapones y desagües", "Überläufe, Stopfen und Abflüsse", "Trop-pleins, bouchons et vidanges"),
                loc("A vessel passes liquid on through its side outlet only once the level reaches the outlet; from then on everything flowing in goes out. The tube leads to a lower vessel or to a drain. A plug closes an outlet for good, so that vessel simply fills up. Capacity, starting level, outlet height and the feed rate in cm³/s are all shown. A vessel is full when its level reaches the rim; the supply is limited and shown at the source.",
                    "Посудина передає рідину далі через бічний отвір лише тоді, коли рівень досягає отвору; відтоді все, що надходить, виходить. Трубка веде до нижчої посудини або до зливу. Заглушка закриває отвір назавжди, тому така посудина просто наповнюється. Місткість, початковий рівень, висота отвору та витрата в см³/с показані. Посудина повна, коли рівень сягає краю; запас обмежений і вказаний біля джерела.",
                    "Сосуд передаёт жидкость дальше через боковое отверстие только тогда, когда уровень достигает отверстия; с этого момента всё поступающее вытекает. Трубка ведёт в более низкий сосуд или в слив. Заглушка закрывает отверстие навсегда, поэтому такой сосуд просто наполняется. Вместимость, начальный уровень, высота отверстия и расход в см³/с показаны. Сосуд полон, когда уровень достигает края; запас ограничен и указан у источника.",
                    "Un recipiente passa il liquido attraverso l'uscita laterale solo quando il livello la raggiunge; da quel momento tutto ciò che entra esce. Il tubo porta a un recipiente più basso o a uno scarico. Un tappo chiude l'uscita per sempre: quel recipiente si riempie e basta. Capacità, livello iniziale, altezza dell'uscita e portata in cm³/s sono indicati. Un recipiente è pieno quando il livello arriva al bordo; la scorta è limitata e indicata alla sorgente.",
                    "Un recipiente pasa el líquido por su salida lateral solo cuando el nivel la alcanza; desde entonces todo lo que entra sale. El tubo lleva a un recipiente más bajo o a un desagüe. Un tapón cierra la salida para siempre, así que ese recipiente solo se llena. Capacidad, nivel inicial, altura de la salida y caudal en cm³/s están a la vista. Un recipiente está lleno cuando el nivel llega al borde; la reserva es limitada y se indica en la fuente.",
                    "Ein Gefäß gibt Flüssigkeit über den seitlichen Ausgang erst weiter, wenn der Pegel ihn erreicht; ab dann fließt alles Zulaufende ab. Das Rohr führt zu einem tieferen Gefäß oder zu einem Abfluss. Ein Stopfen verschließt einen Ausgang dauerhaft, das Gefäß füllt sich dann einfach. Fassungsvermögen, Anfangspegel, Ausgangshöhe und Zulauf in cm³/s sind angegeben. Ein Gefäß ist voll, wenn der Pegel den Rand erreicht; der Vorrat ist begrenzt und an der Quelle angegeben.",
                    "Un récipient transmet le liquide par sa sortie latérale seulement quand le niveau l'atteint ; ensuite tout ce qui entre ressort. Le tuyau mène à un récipient plus bas ou à une vidange. Un bouchon ferme une sortie pour toujours : ce récipient ne fait que se remplir. Capacité, niveau initial, hauteur de la sortie et débit en cm³/s sont indiqués. Un récipient est plein quand le niveau atteint le bord ; la réserve est limitée et indiquée à la source."),
                HelpExample.LM_OVERFLOW,
            ),
            HelpSection(
                HelpTitles.TIPS,
                loc("Tubes that cross on the picture are not joined unless a node is drawn. Compare how long each vessel needs: volume still missing divided by the flow into it. Choose as often as you like before checking. A hint is a separate, limited help for the current task; this instruction is always free.",
                    "Трубки, що перетинаються на малюнку, не з'єднані, якщо немає вузла. Порівняйте, скільки часу потрібно кожній посудині: обсяг, якого бракує, поділений на потік у неї. Змінюйте вибір скільки завгодно до перевірки. Підказка — окрема обмежена допомога до поточного завдання; ця інструкція завжди безкоштовна.",
                    "Трубки, пересекающиеся на рисунке, не соединены, если нет узла. Сравните, сколько времени нужно каждому сосуду: недостающий объём, делённый на поток в него. Меняйте выбор сколько угодно до проверки. Подсказка — отдельная ограниченная помощь по текущему заданию; эта инструкция всегда бесплатна.",
                    "I tubi che si incrociano nel disegno non sono collegati se non c'è un nodo. Confronta il tempo che serve a ogni recipiente: volume mancante diviso per il flusso in ingresso. Cambia la scelta quanto vuoi prima di controllare. Il suggerimento è un aiuto separato e limitato per il compito attuale; questa istruzione è sempre gratuita.",
                    "Los tubos que se cruzan en el dibujo no están unidos si no hay un nodo. Compara cuánto tiempo necesita cada recipiente: volumen que falta dividido por el caudal que recibe. Cambia tu elección cuanto quieras antes de comprobar. La pista es una ayuda aparte y limitada para la tarea actual; esta instrucción es siempre gratuita.",
                    "Rohre, die sich im Bild kreuzen, sind ohne Knoten nicht verbunden. Vergleiche, wie lange jedes Gefäß braucht: fehlendes Volumen geteilt durch den Zufluss. Ändere deine Wahl beliebig oft vor dem Prüfen. Ein Hinweis ist eine eigene, begrenzte Hilfe für die aktuelle Aufgabe; diese Anleitung ist immer kostenlos.",
                    "Les tuyaux qui se croisent sur l'image ne sont pas reliés sans nœud. Comparez le temps dont chaque récipient a besoin : volume manquant divisé par le débit entrant. Changez de choix autant que vous voulez avant de vérifier. L'indice est une aide distincte et limitée pour la tâche actuelle ; cette instruction est toujours gratuite."),
            ),
        ),
    )
}
