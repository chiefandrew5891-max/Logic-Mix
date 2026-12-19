package com.akynex.logicmix.domain.help

/** Mechanical Logic: the category description and the instructions of implemented mechanics (Gear Mechanism). */
internal object HelpContentMechanical {
    private fun sec(title: Loc, body: Loc, vararg ex: HelpExample) = HelpSection(title, body, ex.toList())

    private val gear = HelpTopic(
        "ml.gear_mechanism", 1,
        loc("Gear Mechanism", "Механізм шестерень", "Механизм шестерёнок", "Meccanismo a ingranaggi", "Mecanismo de engranajes", "Zahnradmechanismus", "Mécanisme à engrenages"),
        listOf(
            sec(
                HelpTitles.GOAL,
                loc("Carry the rotation from the motor to every target by placing gears on the free axles. The target must turn in the required direction and, if shown, with the required speed ratio.",
                    "Передайте обертання від двигуна до кожної цілі, розмістивши шестерні на вільних осях. Ціль має обертатися у потрібному напрямку та, якщо вказано, з потрібним співвідношенням швидкостей.",
                    "Передайте вращение от двигателя к каждой цели, расставив шестерёнки на свободных осях. Цель должна вращаться в нужном направлении и, если указано, с нужным соотношением скоростей.",
                    "Porta la rotazione dal motore a ogni obiettivo posizionando gli ingranaggi sugli assi liberi. L'obiettivo deve girare nel verso richiesto e, se indicato, con il rapporto di velocità richiesto.",
                    "Lleva el giro del motor a cada objetivo colocando engranajes en los ejes libres. El objetivo debe girar en el sentido pedido y, si se indica, con la relación de velocidad pedida.",
                    "Führe die Drehung vom Motor zu jedem Ziel, indem du Zahnräder auf freie Achsen setzt. Das Ziel muss sich in der verlangten Richtung und, falls angegeben, mit dem verlangten Drehzahlverhältnis drehen.",
                    "Menez la rotation du moteur jusqu'à chaque cible en posant des engrenages sur les axes libres. La cible doit tourner dans le sens demandé et, si indiqué, avec le rapport de vitesse demandé."),
            ),
            sec(
                loc("Placing gears", "Розміщення шестерень", "Размещение шестерёнок", "Posizionare gli ingranaggi", "Colocar engranajes", "Zahnräder setzen", "Placer les engrenages"),
                loc("Drag a gear from the bottom tray onto a dashed axle, or tap a gear and then tap an axle. The gear snaps to the axle. Tap a placed gear, or drag it away, to take it off. A gear that does not fit shows a red mark; this costs nothing. Moving gears and test runs never use attempts.",
                    "Перетягніть шестерню з нижнього лотка на пунктирну вісь або торкніться шестерні, а потім осі. Шестерня сама стає по центру осі. Торкніться встановленої шестерні або перетягніть її, щоб зняти. Невдале розміщення позначається червоним, це нічого не коштує. Переміщення та пробні запуски не витрачають спроб.",
                    "Перетащите шестерёнку из нижнего лотка на пунктирную ось или коснитесь шестерёнки, а затем оси. Шестерёнка сама встанет по центру оси. Коснитесь установленной шестерёнки или перетащите её, чтобы снять. Неудачное размещение отмечается красным, это ничего не стоит. Перемещения и пробные запуски не тратят попыток.",
                    "Trascina un ingranaggio dal vassoio in basso su un asse tratteggiato, oppure tocca l'ingranaggio e poi l'asse. L'ingranaggio si centra da solo. Tocca un ingranaggio posato, o trascinalo via, per toglierlo. Un ingranaggio che non entra mostra un segno rosso e non costa nulla. Spostamenti e prove non consumano tentativi.",
                    "Arrastra un engranaje de la bandeja inferior a un eje discontinuo, o toca el engranaje y luego el eje. Se centra solo. Toca un engranaje colocado, o arrástralo, para quitarlo. Uno que no encaja muestra una marca roja y no cuesta nada. Mover piezas y las pruebas no gastan intentos.",
                    "Ziehe ein Zahnrad aus der unteren Ablage auf eine gestrichelte Achse oder tippe erst das Zahnrad, dann die Achse an. Es rastet mittig ein. Tippe ein gesetztes Zahnrad an oder ziehe es weg, um es abzunehmen. Passt es nicht, erscheint eine rote Markierung; das kostet nichts. Verschieben und Probeläufe verbrauchen keine Versuche.",
                    "Faites glisser un engrenage du bac du bas vers un axe en pointillés, ou touchez l'engrenage puis l'axe. Il se centre tout seul. Touchez un engrenage posé, ou faites-le glisser, pour le retirer. Un engrenage qui ne convient pas affiche une marque rouge sans aucun coût. Les déplacements et essais ne consomment pas de tentatives."),
            ),
            sec(
                loc("Meshing and direction", "Зачеплення та напрямок", "Зацепление и направление", "Ingranamento e direzione", "Engrane y sentido", "Eingriff und Drehrichtung", "Engrènement et sens"),
                loc("Gears turn each other only when their teeth mesh: the distance between axles equals the sum of the pitch radii and the teeth are the same size. Two meshed gears always turn in opposite directions. A gear that only touches or overlaps without meshing transmits nothing, and overlapping gears cannot be placed. Press Run to test; all connected gears turn together.",
                    "Шестерні крутять одна одну лише тоді, коли їхні зубці зачіплюються: відстань між осями дорівнює сумі ділильних радіусів, а зубці однакового розміру. Дві зчеплені шестерні завжди обертаються в протилежні боки. Шестерня, що лише торкається чи перекривається без зачеплення, нічого не передає, а перекриті шестерні поставити не можна. Натисніть «Пуск» для перевірки: усі з'єднані шестерні обертаються разом.",
                    "Шестерёнки вращают друг друга только при зацеплении зубьев: расстояние между осями равно сумме делительных радиусов, а зубья одинакового размера. Две сцепленные шестерёнки всегда вращаются в противоположные стороны. Шестерёнка, которая лишь касается или перекрывается без зацепления, ничего не передаёт, а перекрывающиеся шестерёнки поставить нельзя. Нажмите «Пуск» для проверки: все соединённые шестерёнки вращаются вместе.",
                    "Gli ingranaggi si trascinano solo quando i denti si incastrano: la distanza tra gli assi è la somma dei raggi primitivi e i denti hanno la stessa dimensione. Due ingranaggi ingranati girano sempre in versi opposti. Uno che tocca o si sovrappone senza ingranare non trasmette nulla, e ingranaggi sovrapposti non si possono posare. Premi «Avvia» per provare: tutti quelli collegati girano insieme.",
                    "Los engranajes se mueven entre sí solo si los dientes engranan: la distancia entre ejes es la suma de los radios primitivos y los dientes tienen el mismo tamaño. Dos engranajes acoplados siempre giran en sentidos opuestos. Uno que solo roza o se solapa sin engranar no transmite nada, y los engranajes solapados no se pueden colocar. Pulsa «Iniciar» para probar: todos los conectados giran juntos.",
                    "Zahnräder treiben sich nur an, wenn die Zähne ineinandergreifen: Der Achsabstand ist die Summe der Teilkreisradien und die Zähne sind gleich groß. Zwei im Eingriff stehende Zahnräder drehen immer gegenläufig. Ein Zahnrad, das nur berührt oder überlappt, ohne einzugreifen, überträgt nichts, und überlappende Zahnräder lassen sich nicht setzen. Drücke «Start» zum Testen: Alle verbundenen Zahnräder drehen gemeinsam.",
                    "Les engrenages ne s'entraînent que si les dents s'engrènent : la distance entre axes vaut la somme des rayons primitifs et les dents ont la même taille. Deux engrenages en prise tournent toujours en sens opposés. Un engrenage qui ne fait que toucher ou chevaucher sans s'engrener ne transmet rien, et des engrenages qui se chevauchent ne peuvent pas être posés. Appuyez sur « Lancer » pour tester : tous les engrenages reliés tournent ensemble."),
                HelpExample.GEAR_MESH, HelpExample.GEAR_REVERSE,
            ),
            sec(
                loc("Branches", "Розгалуження", "Разветвления", "Ramificazioni", "Ramificaciones", "Verzweigungen", "Ramifications"),
                loc("One gear can drive several others. Build a separate chain for each target; each chain turns the opposite way after every mesh, so an even number of meshes keeps the direction and an odd number reverses it.",
                    "Одна шестерня може приводити в рух кілька інших. Збудуйте окремий ланцюг до кожної цілі; після кожного зачеплення напрямок змінюється, тож парна кількість зачеплень зберігає напрямок, а непарна — змінює.",
                    "Одна шестерёнка может приводить в движение несколько других. Постройте отдельную цепь к каждой цели; после каждого зацепления направление меняется, поэтому чётное число зацеплений сохраняет направление, а нечётное — меняет.",
                    "Un ingranaggio può muoverne diversi altri. Costruisci una catena separata per ogni obiettivo; dopo ogni ingranamento il verso si inverte, quindi un numero pari di ingranamenti mantiene il verso e uno dispari lo inverte.",
                    "Un engranaje puede mover varios otros. Construye una cadena aparte para cada objetivo; tras cada engrane el sentido se invierte, así que un número par de engranes mantiene el sentido y uno impar lo invierte.",
                    "Ein Zahnrad kann mehrere andere antreiben. Baue für jedes Ziel eine eigene Kette; nach jedem Eingriff kehrt sich die Richtung um, eine gerade Zahl von Eingriffen erhält die Richtung, eine ungerade kehrt sie um.",
                    "Un engrenage peut en entraîner plusieurs. Construisez une chaîne distincte pour chaque cible ; après chaque engrènement le sens s'inverse : un nombre pair d'engrènements conserve le sens, un nombre impair l'inverse."),
            ),
            sec(
                loc("Compound gears and ratios", "Складені шестерні та співвідношення", "Составные шестерёнки и передаточные отношения", "Ingranaggi composti e rapporti", "Engranajes compuestos y relaciones", "Verbundräder und Übersetzung", "Engrenages composés et rapports"),
                loc("The speed ratio of two meshed gears is the inverse of their tooth counts: a small gear turns faster than a large one. In a plain chain the middle gears do not change the final ratio, only the direction. A compound gear has two rings of different size on one axle; both turn at the same speed but mesh in different layers, which changes the ratio.",
                    "Співвідношення швидкостей двох зчеплених шестерень обернено до кількості їхніх зубців: мала шестерня крутиться швидше за велику. У простому ланцюгу проміжні шестерні не змінюють підсумкового співвідношення, а лише напрямок. Складена шестерня має два вінці різного розміру на одній осі; вони обертаються з однаковою швидкістю, але зачіплюються в різних шарах, і це змінює співвідношення.",
                    "Отношение скоростей двух сцепленных шестерёнок обратно числу их зубьев: малая шестерёнка вращается быстрее большой. В простой цепи промежуточные шестерёнки не меняют итоговое отношение, а лишь направление. Составная шестерёнка имеет два венца разного размера на одной оси; они вращаются с одинаковой скоростью, но зацепляются в разных слоях, и это меняет отношение.",
                    "Il rapporto di velocità di due ingranaggi ingranati è inverso al numero dei denti: uno piccolo gira più veloce di uno grande. In una catena semplice quelli intermedi non cambiano il rapporto finale, solo il verso. Un ingranaggio composto ha due corone di dimensione diversa sullo stesso asse; girano alla stessa velocità ma ingranano su livelli diversi, e questo cambia il rapporto.",
                    "La relación de velocidad de dos engranajes acoplados es inversa al número de dientes: uno pequeño gira más rápido que uno grande. En una cadena simple los intermedios no cambian la relación final, solo el sentido. Un engranaje compuesto tiene dos coronas de distinto tamaño en un mismo eje; giran a la misma velocidad pero engranan en capas distintas, lo que cambia la relación.",
                    "Das Drehzahlverhältnis zweier Zahnräder ist umgekehrt zur Zähnezahl: Ein kleines Rad dreht schneller als ein großes. In einer einfachen Kette ändern Zwischenräder das Endverhältnis nicht, nur die Richtung. Ein Verbundrad hat zwei Kränze unterschiedlicher Größe auf einer Achse; sie drehen gleich schnell, greifen aber in verschiedenen Ebenen ein, was das Verhältnis ändert.",
                    "Le rapport de vitesse de deux engrenages en prise est inverse du nombre de dents : un petit tourne plus vite qu'un grand. Dans une chaîne simple, les engrenages intermédiaires ne changent pas le rapport final, seulement le sens. Un engrenage composé a deux couronnes de tailles différentes sur un même axe ; elles tournent à la même vitesse mais s'engrènent dans des plans différents, ce qui change le rapport."),
                HelpExample.GEAR_COMPOUND,
            ),
            HelpSection(
                HelpTitles.TIPS,
                loc("Start from the motor and add one gear at a time. Not every gear or axle has to be used, and any working arrangement wins. A hint shows one concrete next step; the instruction itself is free.",
                    "Починайте від двигуна й додавайте по одній шестерні. Використовувати всі шестерні та осі не обов'язково, переможе будь-яке робоче розташування. Підказка показує один конкретний наступний крок; сама інструкція безкоштовна.",
                    "Начинайте от двигателя и добавляйте по одной шестерёнке. Использовать все шестерёнки и оси не обязательно, победит любое рабочее расположение. Подсказка показывает один конкретный следующий шаг; сама инструкция бесплатна.",
                    "Parti dal motore e aggiungi un ingranaggio alla volta. Non serve usare tutti i pezzi o gli assi: vince qualsiasi disposizione funzionante. Un indizio mostra un passo concreto; l'istruzione è gratuita.",
                    "Empieza por el motor y añade un engranaje cada vez. No hace falta usar todas las piezas ni ejes: gana cualquier disposición que funcione. Una pista muestra un paso concreto; la instrucción es gratuita.",
                    "Beginne beim Motor und füge ein Zahnrad nach dem anderen hinzu. Nicht alle Teile oder Achsen müssen genutzt werden, jede funktionierende Anordnung gewinnt. Ein Tipp zeigt einen konkreten nächsten Schritt; die Anleitung ist kostenlos.",
                    "Partez du moteur et ajoutez un engrenage à la fois. Il n'est pas nécessaire d'utiliser toutes les pièces ni tous les axes : tout montage qui fonctionne gagne. Un indice montre une étape concrète ; l'instruction est gratuite."),
            ),
        ),
    )

    val topics: List<HelpTopic> = listOf(
        gear,
        topic(
            HelpTopics.MECHANICAL_CATEGORY,
            loc("Mechanical Logic", "Механічна логіка", "Механическая логика", "Logica meccanica", "Lógica mecánica", "Mechanische Logik", "Logique mécanique"),
            loc("Solve puzzles by working with the objects themselves.", "Розв'язуйте головоломки, безпосередньо працюючи з предметами.", "Решайте головоломки, непосредственно работая с предметами.", "Risolvi i rompicapi lavorando direttamente con gli oggetti.", "Resuelve acertijos trabajando directamente con los objetos.", "Löse Rätsel, indem du direkt mit den Objekten arbeitest.", "Résolvez des énigmes en manipulant directement les objets."),
            loc("In this category you move parts, turn mechanisms, operate levers and valves, connect elements and steer light, then watch the result of your actions. Every puzzle is a small game of its own, with its own instruction behind the question mark button once it appears.",
                "У цій категорії ви переміщуєте деталі, обертаєте механізми, керуєте важелями та вентилями, з'єднуєте елементи й спрямовуєте світло, а потім спостерігаєте результат своїх дій. Кожна головоломка — окрема міні-гра з власною інструкцією за кнопкою зі знаком питання, щойно вона з'явиться.",
                "В этой категории вы перемещаете детали, вращаете механизмы, управляете рычагами и вентилями, соединяете элементы и направляете свет, а затем наблюдаете результат своих действий. Каждая головоломка — отдельная мини-игра со своей инструкцией за кнопкой со знаком вопроса, как только она появится.",
                "In questa categoria sposti pezzi, ruoti meccanismi, azioni leve e valvole, colleghi elementi e dirigi la luce, poi osservi il risultato delle tue azioni. Ogni rompicapo è un piccolo gioco a sé, con la propria istruzione dietro al pulsante del punto interrogativo, appena disponibile.",
                "En esta categoría mueves piezas, giras mecanismos, manejas palancas y válvulas, conectas elementos y diriges la luz, y luego observas el resultado de tus acciones. Cada acertijo es un minijuego propio, con su instrucción tras el botón del signo de interrogación cuando esté disponible.",
                "In dieser Kategorie bewegst du Teile, drehst Mechanismen, bedienst Hebel und Ventile, verbindest Elemente und lenkst Licht und siehst dann das Ergebnis deiner Aktionen. Jedes Rätsel ist ein eigenes kleines Spiel, dessen Anleitung hinter dem Fragezeichen-Knopf steht, sobald es verfügbar ist.",
                "Dans cette catégorie, vous déplacez des pièces, faites tourner des mécanismes, actionnez leviers et vannes, reliez des éléments et dirigez la lumière, puis observez le résultat de vos actions. Chaque énigme est un petit jeu à part, avec sa propre instruction derrière le bouton point d'interrogation dès qu'elle est disponible."),
        ),
    )
}
