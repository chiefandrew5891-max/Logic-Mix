package com.akynex.logicmix.domain.help

/** Mechanical Logic: only the general category description. Per-mechanic instructions are added with each implemented mechanic. */
internal object HelpContentMechanical {
    val topics: List<HelpTopic> = listOf(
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
