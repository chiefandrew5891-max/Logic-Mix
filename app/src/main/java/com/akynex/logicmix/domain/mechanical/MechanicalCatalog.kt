package com.akynex.logicmix.domain.mechanical

import com.akynex.logicmix.domain.help.loc
import com.akynex.logicmix.domain.mechanical.MechanicalGroup.DEVICES
import com.akynex.logicmix.domain.mechanical.MechanicalGroup.ELECTRICITY
import com.akynex.logicmix.domain.mechanical.MechanicalGroup.FLUIDS
import com.akynex.logicmix.domain.mechanical.MechanicalGroup.OPTICS
import com.akynex.logicmix.domain.mechanical.MechanicalGroup.PHYSICS
import com.akynex.logicmix.domain.mechanical.MechanicalGroup.SPATIAL

/**
 * The 15 mechanics (Beam Splitter and Color Optics are task kinds of Light Path since ML-04.6; Pipe Connection is folded into Hydraulic Mechanisms since ML-08) (owner's recovered catalog). Summaries are preliminary one-line principles; the real rules,
 * mathematics and difficulty parameters are approved per mechanic in later tasks. Every status is PLANNED except Gear Mechanism (DEBUG_READY since ML-01) Lever Logic (DEBUG_READY since ML-02), Clockwork (DEBUG_READY since ML-03) Light Path (DEBUG_READY since ML-04) and Hydraulic Mechanisms (DEBUG_READY since ML-08).
 */
internal object MechanicalCatalog {
    val all: List<MechanicalMechanic> = listOf(
        MechanicalMechanic(
            "ml.gear_mechanism", 14, DEVICES,
            loc("Gear Mechanism", "Шестерні", "Шестерёнки", "Ingranaggi", "Engranajes", "Zahnräder", "Engrenages"),
            loc("Arrange and turn gears so the motion reaches the target.", "Розташуйте та крутіть шестерні, щоб рух дійшов до мети.", "Расставьте и вращайте шестерёнки, чтобы движение дошло до цели.", "Disponi e ruota gli ingranaggi perché il movimento raggiunga l'obiettivo.", "Coloca y gira los engranajes para que el movimiento llegue a la meta.", "Ordne Zahnräder und drehe sie, damit die Bewegung das Ziel erreicht.", "Placez et tournez les engrenages pour que le mouvement atteigne le but."),
            MechanicalStatus.DEBUG_READY,
        ),
        MechanicalMechanic(
            "ml.lever_logic", 18, DEVICES,
            loc("Lever Logic", "Система важелів", "Система рычагов", "Sistema di leve", "Sistema de palancas", "Hebelsystem", "Système de leviers"),
            loc("Operate a system of levers to reach the goal.", "Керуйте системою важелів, щоб досягти мети.", "Управляйте системой рычагов, чтобы достичь цели.", "Aziona un sistema di leve per raggiungere l'obiettivo.", "Maneja un sistema de palancas para alcanzar la meta.", "Bediene ein Hebelsystem, um das Ziel zu erreichen.", "Actionnez un système de leviers pour atteindre le but."),
            MechanicalStatus.DEBUG_READY,
        ),
        MechanicalMechanic(
            "ml.clockwork", 20, DEVICES,
            loc("Clockwork", "Годинниковий механізм", "Часовой механизм", "Meccanismo a orologeria", "Mecanismo de relojería", "Uhrwerk", "Mécanisme d'horlogerie"),
            loc("Set a clockwork mechanism in motion correctly.", "Правильно запустіть годинниковий механізм.", "Правильно запустите часовой механизм.", "Metti correttamente in moto un meccanismo a orologeria.", "Pon en marcha correctamente un mecanismo de relojería.", "Setze ein Uhrwerk richtig in Gang.", "Mettez correctement en marche un mécanisme d'horlogerie."),
            MechanicalStatus.DEBUG_READY,
        ),
        MechanicalMechanic(
            "ml.mirror_beam", 7, OPTICS,
            loc("Light Path", "Шлях світла", "Путь света", "Percorso della luce", "Camino de la luz", "Lichtweg", "Trajet de la lumière"),
            loc("Direct a beam of light with mirrors.", "Спрямуйте промінь світла за допомогою дзеркал.", "Направьте луч света с помощью зеркал.", "Dirigi un raggio di luce con gli specchi.", "Dirige un haz de luz con espejos.", "Lenke einen Lichtstrahl mit Spiegeln.", "Dirigez un rayon de lumière avec des miroirs."),
            MechanicalStatus.DEBUG_READY,
        ),
        MechanicalMechanic(
            "ml.sun_dial", 11, OPTICS,
            loc("Sun Dial", "Сонячний годинник", "Солнечные часы", "Meridiana", "Reloj de sol", "Sonnenuhr", "Cadran solaire"),
            loc("Work with light and shadow on a sundial.", "Працюйте зі світлом і тінню на сонячному годиннику.", "Работайте со светом и тенью на солнечных часах.", "Lavora con luce e ombra su una meridiana.", "Trabaja con la luz y la sombra en un reloj de sol.", "Arbeite mit Licht und Schatten an einer Sonnenuhr.", "Travaillez la lumière et l'ombre sur un cadran solaire."),
        ),
        MechanicalMechanic(
            "ml.water_control", 3, FLUIDS,
            loc("Hydraulic Mechanisms", "Гідравлічні механізми", "Гидравлические механизмы", "Meccanismi idraulici", "Mecanismos hidráulicos", "Hydraulische Mechanismen", "Mécanismes hydrauliques"),
            loc("Pistons, valves and pressure: predict, size and drive hydraulic systems.", "Поршні, клапани й тиск: прогнозуйте, підбирайте та керуйте гідравлічними системами.", "Поршни, клапаны и давление: прогнозируйте, подбирайте и управляйте гидравлическими системами.", "Pistoni, valvole e pressione: prevedi, dimensiona e comanda sistemi idraulici.", "Pistones, válvulas y presión: predice, dimensiona y controla sistemas hidráulicos.", "Kolben, Ventile und Druck: Hydrauliksysteme vorhersagen, auslegen und steuern.", "Pistons, vannes et pression : prévoyez, dimensionnez et pilotez des systèmes hydrauliques."),
            MechanicalStatus.DEBUG_READY,
        ),
        MechanicalMechanic(
            "ml.liquid_maze", 47, FLUIDS,
            loc("Liquid Maze", "Лабіринт рідини", "Лабиринт жидкости", "Labirinto del liquido", "Laberinto de líquido", "Flüssigkeitslabyrinth", "Labyrinthe de liquide"),
            loc("Follow the liquid through tubes and overflows: which vessel fills first?", "Простежте рух рідини трубками та переливами: яка посудина наповниться першою?", "Проследите движение жидкости по трубкам и переливам: какой сосуд наполнится первым?", "Segui il liquido tra tubi e travasi: quale recipiente si riempie per primo?", "Sigue el líquido por tubos y rebosaderos: ¿qué recipiente se llena primero?", "Verfolge die Flüssigkeit durch Rohre und Überläufe: Welches Gefäß füllt sich zuerst?", "Suivez le liquide dans les tuyaux et les trop-pleins : quel récipient se remplit en premier ?"),
            MechanicalStatus.DEBUG_READY,
        ),
        MechanicalMechanic(
            "ml.pin_logic", 43, FLUIDS,
            loc("Pin Logic", "Витягни штифт", "Вытащи штифт", "Estrai il perno", "Saca el pasador", "Zieh den Stift", "Retirez la goupille"),
            loc("Pull out the pins in the right order.", "Витягніть штифти в правильному порядку.", "Вытащите штифты в правильном порядке.", "Estrai i perni nell'ordine giusto.", "Saca los pasadores en el orden correcto.", "Ziehe die Stifte in der richtigen Reihenfolge.", "Retirez les goupilles dans le bon ordre."),
        ),
        MechanicalMechanic(
            "ml.power_circuit", 30, ELECTRICITY,
            loc("Power Circuit", "Електричне коло", "Электрическая цепь", "Circuito elettrico", "Circuito eléctrico", "Stromkreis", "Circuit électrique"),
            loc("Switch an electrical circuit to power the goal.", "Перемикайте електричне коло, щоб подати живлення до мети.", "Переключайте электрическую цепь, чтобы подать питание к цели.", "Commuta un circuito elettrico per alimentare l'obiettivo.", "Conmuta un circuito eléctrico para dar corriente a la meta.", "Schalte einen Stromkreis, um das Ziel mit Strom zu versorgen.", "Commutez un circuit électrique pour alimenter le but."),
        ),
        MechanicalMechanic(
            "ml.logic_gates", 31, ELECTRICITY,
            loc("Logic Gates", "Логічні схеми", "Логические схемы", "Circuiti logici", "Circuitos lógicos", "Logikschaltungen", "Circuits logiques"),
            loc("Set a logic circuit to produce the required signal.", "Налаштуйте логічну схему, щоб отримати потрібний сигнал.", "Настройте логическую схему, чтобы получить нужный сигнал.", "Imposta un circuito logico per ottenere il segnale richiesto.", "Configura un circuito lógico para obtener la señal requerida.", "Stelle eine Logikschaltung so ein, dass das gewünschte Signal entsteht.", "Réglez un circuit logique pour obtenir le signal voulu."),
        ),
        MechanicalMechanic(
            "ml.bridges", 33, ELECTRICITY,
            loc("Bridges", "Острови та мости", "Острова и мосты", "Isole e ponti", "Islas y puentes", "Inseln und Brücken", "Îles et ponts"),
            loc("Connect islands with bridges.", "З'єднайте острови мостами.", "Соедините острова мостами.", "Collega le isole con dei ponti.", "Conecta las islas con puentes.", "Verbinde Inseln mit Brücken.", "Reliez les îles par des ponts."),
        ),
        MechanicalMechanic(
            "ml.ball_track", 42, PHYSICS,
            loc("Ball Track", "Маршрут кульки", "Маршрут шарика", "Percorso della pallina", "Recorrido de la bola", "Kugelbahn", "Parcours de la bille"),
            loc("Guide a ball along its route to the goal.", "Проведіть кульку маршрутом до мети.", "Проведите шарик по маршруту к цели.", "Guida una pallina lungo il percorso fino all'obiettivo.", "Guía una bola por el recorrido hasta la meta.", "Führe eine Kugel auf ihrer Bahn zum Ziel.", "Guidez une bille le long du parcours jusqu'au but."),
        ),
        MechanicalMechanic(
            "ml.chain_reaction", 44, PHYSICS,
            loc("Chain Reaction", "Ланцюгова реакція", "Цепная реакция", "Reazione a catena", "Reacción en cadena", "Kettenreaktion", "Réaction en chaîne"),
            loc("Set up a chain of events that triggers the whole sequence.", "Налаштуйте ланцюг подій, що запускає всю послідовність.", "Настройте цепочку событий, запускающую всю последовательность.", "Prepara una catena di eventi che avvia l'intera sequenza.", "Prepara una cadena de eventos que active toda la secuencia.", "Richte eine Ereigniskette ein, die die ganze Abfolge auslöst.", "Préparez une chaîne d'événements qui déclenche toute la séquence."),
        ),
        MechanicalMechanic(
            "ml.bridge_builder", 45, PHYSICS,
            loc("Bridge Builder", "Будівництво мосту", "Строительство моста", "Costruzione del ponte", "Construcción del puente", "Brückenbau", "Construction du pont"),
            loc("Build a bridge that holds.", "Побудуйте міст, що витримає.", "Постройте мост, который выдержит.", "Costruisci un ponte che regga.", "Construye un puente que aguante.", "Baue eine Brücke, die hält.", "Construisez un pont qui tient."),
        ),
        MechanicalMechanic(
            "ml.rope_logic", 46, SPATIAL,
            loc("Rope Logic", "Переплетені мотузки", "Переплетённые верёвки", "Corde intrecciate", "Cuerdas entrelazadas", "Verflochtene Seile", "Cordes entrelacées"),
            loc("Untangle and arrange interwoven ropes.", "Розплутайте та розташуйте переплетені мотузки.", "Распутайте и расположите переплетённые верёвки.", "Sbroglia e disponi corde intrecciate.", "Desenreda y coloca cuerdas entrelazadas.", "Entwirre und ordne verflochtene Seile.", "Démêlez et disposez des cordes entrelacées."),
        ),
        MechanicalMechanic(
            "ml.mechanical_disassembly", 19, SPATIAL,
            loc("Mechanical Disassembly", "Розбірна конструкція", "Разборная конструкция", "Struttura smontabile", "Estructura desmontable", "Zerlegbare Konstruktion", "Construction démontable"),
            loc("Take a construction apart piece by piece.", "Розберіть конструкцію деталь за деталлю.", "Разберите конструкцию деталь за деталью.", "Smonta una struttura pezzo per pezzo.", "Desmonta una construcción pieza a pieza.", "Zerlege eine Konstruktion Teil für Teil.", "Démontez une construction pièce par pièce."),
            transferProposed = true,
        ),
    )
}
