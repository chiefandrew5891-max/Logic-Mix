package com.akynex.logicmix.feature.mechanical.clock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.audio.LocalUiFeedback
import com.akynex.logicmix.core.audio.Sfx
import com.akynex.logicmix.core.audio.SoundEffectsController
import com.akynex.logicmix.core.designsystem.CategoryScaffold
import com.akynex.logicmix.core.designsystem.GameHeader
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.HelpSpec
import com.akynex.logicmix.core.designsystem.InfoNote
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.core.designsystem.XpLine
import com.akynex.logicmix.core.help.currentAppLanguageTag
import com.akynex.logicmix.domain.help.loc
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.mechanical.clock.ClockCatalog
import com.akynex.logicmix.domain.mechanical.clock.ClockGame
import com.akynex.logicmix.domain.mechanical.clock.ClockGenerator
import com.akynex.logicmix.domain.mechanical.clock.ClockGoal
import com.akynex.logicmix.domain.mechanical.clock.ClockHint
import com.akynex.logicmix.domain.mechanical.clock.ClockMath
import com.akynex.logicmix.domain.mechanical.clock.ClockMechanism
import com.akynex.logicmix.domain.mechanical.clock.ClockMode
import com.akynex.logicmix.domain.mechanical.clock.ClockSolver
import com.akynex.logicmix.domain.mechanical.clock.ClockStatus
import com.akynex.logicmix.domain.mechanical.clock.ClockTask
import com.akynex.logicmix.domain.mechanical.clock.ClockVerdict
import com.akynex.logicmix.domain.mechanical.gear.GearTestLedger
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs

private object ClockUi {
    val title = loc("Clockwork", "Годинникова логіка", "Часовая логика", "Logica dell'orologio", "Lógica del reloj", "Uhrwerk-Logik", "Logique d'horlogerie")
    val testNote = loc("Test Mode (debug): progress is not saved", "Тестовий режим (debug): прогрес не зберігається", "Тестовый режим (debug): прогресс не сохраняется", "Modalità test (debug): il progresso non viene salvato", "Modo de prueba (debug): el progreso no se guarda", "Testmodus (Debug): Fortschritt wird nicht gespeichert", "Mode test (debug) : la progression n'est pas enregistrée")
    val undo = loc("Undo", "Скасувати", "Отменить", "Annulla", "Deshacer", "Zurück", "Annuler")
    val hint = loc("Hint", "Підказка", "Подсказка", "Indizio", "Pista", "Tipp", "Indice")
    val newTask = loc("New", "Нове", "Новое", "Nuovo", "Nuevo", "Neu", "Nouveau")
    val loading = loc("Generating…", "Генерація…", "Генерация…", "Generazione…", "Generando…", "Erzeugung…", "Génération…")
    val board = loc("Clock field and answer controls", "Поле з годинниками та керування відповіддю", "Поле с часами и управление ответом", "Campo degli orologi e comandi della risposta", "Campo de relojes y controles de respuesta", "Uhrenfeld und Antwortsteuerung", "Plateau d'horloges et commandes de réponse")
    val dial = loc("Clock", "Годинник", "Часы", "Orologio", "Reloj", "Uhr", "Horloge")
    val min = loc("min", "хв", "мин", "min", "min", "Min.", "min")
    val solved = loc("The clocks agree with your answer.", "Годинники підтверджують вашу відповідь.", "Часы подтверждают ваш ответ.", "Gli orologi confermano la tua risposta.", "Los relojes confirman tu respuesta.", "Die Uhren bestätigen deine Antwort.", "Les horloges confirment votre réponse.")
    val noHints = loc("No hints left.", "Підказок не залишилось.", "Подсказки закончились.", "Nessun indizio rimasto.", "No quedan pistas.", "Keine Tipps mehr.", "Plus d'indices.")
    val check = loc("Check", "Перевірити", "Проверить", "Verifica", "Comprobar", "Prüfen", "Vérifier")
    val wrong = loc("Not quite. Read the question again and recount the time.", "Не зовсім. Перечитайте запитання й перерахуйте час.", "Не совсем. Перечитайте вопрос и пересчитайте время.", "Non ancora. Rileggi la domanda e ricalcola il tempo.", "Aún no. Vuelve a leer la pregunta y recalcula el tiempo.", "Noch nicht. Lies die Frage noch einmal und rechne die Zeit neu.", "Pas encore. Relisez la question et recalculez le temps.")
    val unchanged = loc("Change your answer before checking again.", "Змініть відповідь перед повторною перевіркою.", "Измените ответ перед повторной проверкой.", "Cambia la risposta prima di verificare di nuovo.", "Cambia tu respuesta antes de volver a comprobar.", "Ändere deine Antwort, bevor du erneut prüfst.", "Modifiez votre réponse avant de vérifier à nouveau.")
    val pick = loc("Pick a card first.", "Спершу виберіть картку.", "Сначала выберите карточку.", "Scegli prima una carta.", "Elige primero una tarjeta.", "Wähle zuerst eine Karte.", "Choisissez d'abord une carte.")
    val testXp = loc("Test XP — real progress is not changed", "Тестові XP — реальний прогрес не змінюється", "Тестовый XP — реальный прогресс не меняется", "XP di test — il progresso reale non cambia", "XP de prueba — el progreso real no cambia", "Test-XP — der echte Fortschritt bleibt unverändert", "XP de test — la progression réelle ne change pas")
    val idleSet = loc("Drag the minute hand or use the buttons, then press Check.", "Потягніть хвилинну стрілку або скористайтеся кнопками, потім натисніть «Перевірити».", "Потяните минутную стрелку или используйте кнопки, затем нажмите «Проверить».", "Trascina la lancetta dei minuti o usa i pulsanti, poi premi «Verifica».", "Arrastra la aguja de los minutos o usa los botones y pulsa «Comprobar».", "Ziehe den Minutenzeiger oder nutze die Tasten und drücke dann «Prüfen».", "Faites glisser l'aiguille des minutes ou utilisez les boutons, puis appuyez sur « Vérifier ».")
    val idleNumber = loc("Set the number with the buttons, then press Check.", "Виставте число кнопками й натисніть «Перевірити».", "Выставьте число кнопками и нажмите «Проверить».", "Imposta il numero con i pulsanti e premi «Verifica».", "Ajusta el número con los botones y pulsa «Comprobar».", "Stelle die Zahl mit den Tasten ein und drücke «Prüfen».", "Réglez le nombre avec les boutons puis appuyez sur « Vérifier ».")
    val idleChoice = loc("Pick the right card, then press Check.", "Виберіть правильну картку й натисніть «Перевірити».", "Выберите верную карточку и нажмите «Проверить».", "Scegli la carta giusta e premi «Verifica».", "Elige la tarjeta correcta y pulsa «Comprobar».", "Wähle die richtige Karte und drücke «Prüfen».", "Choisissez la bonne carte puis appuyez sur « Vérifier ».")

    // Hints
    val hHour = loc("The hour hand must point at {h}.", "Годинна стрілка має вказувати на {h}.", "Часовая стрелка должна указывать на {h}.", "La lancetta delle ore deve indicare {h}.", "La aguja de las horas debe señalar el {h}.", "Der Stundenzeiger muss auf {h} zeigen.", "L'aiguille des heures doit indiquer {h}.")
    val hMinute = loc("The minute hand must be at {m} minutes.", "Хвилинна стрілка має бути на {m} хвилинах.", "Минутная стрелка должна стоять на {m} минутах.", "La lancetta dei minuti deve essere a {m} minuti.", "La aguja de los minutos debe estar en {m} minutos.", "Der Minutenzeiger muss auf {m} Minuten stehen.", "L'aiguille des minutes doit être sur {m} minutes.")
    val hExact = loc("Set {t}.", "Виставте {t}.", "Выставьте {t}.", "Imposta {t}.", "Pon {t}.", "Stelle {t} ein.", "Réglez {t}.")
    val hRange = loc("The answer is between {a} and {b}.", "Відповідь між {a} та {b}.", "Ответ между {a} и {b}.", "La risposta è tra {a} e {b}.", "La respuesta está entre {a} y {b}.", "Die Antwort liegt zwischen {a} und {b}.", "La réponse est entre {a} et {b}.")
    val hNumber = loc("The answer is {n}.", "Відповідь: {n}.", "Ответ: {n}.", "La risposta è {n}.", "La respuesta es {n}.", "Die Antwort ist {n}.", "La réponse est {n}.")
    val hCard = loc("Card {c} is wrong.", "Картка {c} неправильна.", "Карточка {c} неверна.", "La carta {c} è sbagliata.", "La tarjeta {c} es incorrecta.", "Karte {c} ist falsch.", "La carte {c} est fausse.")

    // Questions
    val shiftFwd = loc("The clock shows {t}. What time will it show in {n} min?", "Годинник показує {t}. Що він покаже через {n} хв?", "Часы показывают {t}. Что они покажут через {n} мин?", "L'orologio segna {t}. Cosa segnerà tra {n} min?", "El reloj marca {t}. ¿Qué marcará dentro de {n} min?", "Die Uhr zeigt {t}. Was zeigt sie in {n} Min.?", "L'horloge indique {t}. Que montrera-t-elle dans {n} min ?")
    val shiftBack = loc("The clock shows {t}. What did it show {n} min ago?", "Годинник показує {t}. Що він показував {n} хв тому?", "Часы показывают {t}. Что они показывали {n} мин назад?", "L'orologio segna {t}. Cosa segnava {n} min fa?", "El reloj marca {t}. ¿Qué marcaba hace {n} min?", "Die Uhr zeigt {t}. Was zeigte sie vor {n} Min.?", "L'horloge indique {t}. Que montrait-elle il y a {n} min ?")
    val between = loc("Clock 1 shows {a}, clock 2 shows {b}. How many minutes later is clock 2?", "Годинник 1 показує {a}, годинник 2 — {b}. На скільки хвилин годинник 2 пізніший?", "Часы 1 показывают {a}, часы 2 — {b}. На сколько минут часы 2 позже?", "L'orologio 1 segna {a}, l'orologio 2 {b}. Di quanti minuti è in avanti il 2?", "El reloj 1 marca {a} y el reloj 2 marca {b}. ¿Cuántos minutos más tarde es el 2?", "Uhr 1 zeigt {a}, Uhr 2 zeigt {b}. Wie viele Minuten später ist Uhr 2?", "L'horloge 1 indique {a}, l'horloge 2 {b}. De combien de minutes la 2 est-elle en avance ?")
    val minuteTurn = loc("The minute hand runs for {n} min. How many degrees does it turn?", "Хвилинна стрілка рухається {n} хв. На скільки градусів вона повертається?", "Минутная стрелка идёт {n} мин. На сколько градусов она поворачивается?", "La lancetta dei minuti corre per {n} min. Di quanti gradi ruota?", "La aguja de los minutos avanza {n} min. ¿Cuántos grados gira?", "Der Minutenzeiger läuft {n} Min. Um wie viele Grad dreht er sich?", "L'aiguille des minutes avance pendant {n} min. De combien de degrés tourne-t-elle ?")
    val hourTurn = loc("The hour hand turns {d}°. How many minutes pass?", "Годинна стрілка повертається на {d}°. Скільки хвилин минуло?", "Часовая стрелка поворачивается на {d}°. Сколько минут прошло?", "La lancetta delle ore ruota di {d}°. Quanti minuti passano?", "La aguja de las horas gira {d}°. ¿Cuántos minutos pasan?", "Der Stundenzeiger dreht sich um {d}°. Wie viele Minuten vergehen?", "L'aiguille des heures tourne de {d}°. Combien de minutes passent-elles ?")
    val turnTo = loc("The clock shows {t}. Turn the minute hand {d}° {dir}. Set the new time.", "Годинник показує {t}. Поверніть хвилинну стрілку на {d}° {dir}. Виставте новий час.", "Часы показывают {t}. Поверните минутную стрелку на {d}° {dir}. Выставьте новое время.", "L'orologio segna {t}. Ruota la lancetta dei minuti di {d}° {dir}. Imposta la nuova ora.", "El reloj marca {t}. Gira la aguja de los minutos {d}° {dir}. Pon la nueva hora.", "Die Uhr zeigt {t}. Drehe den Minutenzeiger um {d}° {dir}. Stelle die neue Zeit ein.", "L'horloge indique {t}. Tournez l'aiguille des minutes de {d}° {dir}. Réglez la nouvelle heure.")
    val cw = loc("clockwise", "за годинниковою стрілкою", "по часовой стрелке", "in senso orario", "en sentido horario", "im Uhrzeigersinn", "dans le sens horaire")
    val ccw = loc("counter-clockwise", "проти годинникової стрілки", "против часовой стрелки", "in senso antiorario", "en sentido antihorario", "gegen den Uhrzeigersinn", "dans le sens antihoraire")
    val angle = loc("What is the smaller angle between the hands at {t}, in degrees?", "Який менший кут між стрілками о {t}, у градусах?", "Какой меньший угол между стрелками в {t}, в градусах?", "Qual è l'angolo minore tra le lancette alle {t}, in gradi?", "¿Cuál es el ángulo menor entre las agujas a las {t}, en grados?", "Wie groß ist der kleinere Winkel zwischen den Zeigern um {t}, in Grad?", "Quel est le plus petit angle entre les aiguilles à {t}, en degrés ?")
    val face = loc("Which clock has an angle of {d}° between the hands?", "На якому годиннику кут між стрілками дорівнює {d}°?", "На каких часах угол между стрелками равен {d}°?", "Quale orologio ha un angolo di {d}° tra le lancette?", "¿Qué reloj tiene un ángulo de {d}° entre las agujas?", "Welche Uhr hat einen Winkel von {d}° zwischen den Zeigern?", "Quelle horloge a un angle de {d}° entre les aiguilles ?")
    val setAngle = loc("Set any time from {a} to {b} at which the hands form an angle of {d}°.", "Виставте будь-який час від {a} до {b}, коли стрілки утворюють кут {d}°.", "Выставьте любое время от {a} до {b}, когда стрелки образуют угол {d}°.", "Imposta un'ora qualsiasi da {a} a {b} in cui le lancette formano un angolo di {d}°.", "Pon cualquier hora de {a} a {b} en la que las agujas formen un ángulo de {d}°.", "Stelle eine beliebige Zeit von {a} bis {b} ein, zu der die Zeiger einen Winkel von {d}° bilden.", "Réglez une heure quelconque de {a} à {b} où les aiguilles forment un angle de {d}°.")
    val shown = loc("The clock shows {t} and runs at speed {r}. What does it show after {n} real minutes?", "Годинник показує {t} і йде зі швидкістю {r}. Що він покаже через {n} реальних хвилин?", "Часы показывают {t} и идут со скоростью {r}. Что они покажут через {n} реальных минут?", "L'orologio segna {t} e va a velocità {r}. Cosa segnerà dopo {n} minuti reali?", "El reloj marca {t} y va a velocidad {r}. ¿Qué marcará tras {n} minutos reales?", "Die Uhr zeigt {t} und läuft mit Tempo {r}. Was zeigt sie nach {n} echten Minuten?", "L'horloge indique {t} et va à la vitesse {r}. Que montrera-t-elle après {n} minutes réelles ?")
    val geared = loc("Clock 2 is driven by clock 1 through gears (speed {r}) and shows {t}. What does clock 2 show after {n} real minutes?", "Годинник 2 приводиться годинником 1 через шестерні (швидкість {r}) і показує {t}. Що покаже годинник 2 через {n} реальних хвилин?", "Часы 2 приводятся часами 1 через шестерни (скорость {r}) и показывают {t}. Что покажут часы 2 через {n} реальных минут?", "L'orologio 2 è mosso dall'orologio 1 tramite ingranaggi (velocità {r}) e segna {t}. Cosa segnerà dopo {n} minuti reali?", "El reloj 2 lo mueve el reloj 1 mediante engranajes (velocidad {r}) y marca {t}. ¿Qué marcará tras {n} minutos reales?", "Uhr 2 wird von Uhr 1 über Zahnräder angetrieben (Tempo {r}) und zeigt {t}. Was zeigt Uhr 2 nach {n} echten Minuten?", "L'horloge 2 est entraînée par l'horloge 1 par engrenages (vitesse {r}) et indique {t}. Que montrera-t-elle après {n} minutes réelles ?")
    val real = loc("The clock shows {t} and runs at speed {r}. After how many real minutes will it first show {s}?", "Годинник показує {t} і йде зі швидкістю {r}. Через скільки реальних хвилин він уперше покаже {s}?", "Часы показывают {t} и идут со скоростью {r}. Через сколько реальных минут они впервые покажут {s}?", "L'orologio segna {t} e va a velocità {r}. Dopo quanti minuti reali segnerà per la prima volta {s}?", "El reloj marca {t} y va a velocidad {r}. ¿Tras cuántos minutos reales marcará {s} por primera vez?", "Die Uhr zeigt {t} und läuft mit Tempo {r}. Nach wie vielen echten Minuten zeigt sie erstmals {s}?", "L'horloge indique {t} et va à la vitesse {r}. Après combien de minutes réelles montrera-t-elle {s} pour la première fois ?")
    val dialQ = loc("Which clock shows {t} after {n} real minutes? Each clock runs at its own speed.", "Який годинник покаже {t} через {n} реальних хвилин? Кожен іде зі своєю швидкістю.", "Какие часы покажут {t} через {n} реальных минут? Каждые идут со своей скоростью.", "Quale orologio segna {t} dopo {n} minuti reali? Ognuno va alla sua velocità.", "¿Qué reloj marcará {t} tras {n} minutos reales? Cada uno va a su velocidad.", "Welche Uhr zeigt nach {n} echten Minuten {t}? Jede läuft mit eigenem Tempo.", "Quelle horloge montrera {t} après {n} minutes réelles ? Chacune va à sa vitesse.")
    val meet = loc("Both clocks start as shown. After how many whole real minutes do their minute hands first point the same way?", "Обидва годинники стартують, як показано. Через скільки цілих реальних хвилин їхні хвилинні стрілки вперше вкажуть в один бік?", "Оба часов стартуют, как показано. Через сколько целых реальных минут их минутные стрелки впервые покажут в одну сторону?", "Entrambi gli orologi partono come mostrato. Dopo quanti minuti reali interi le lancette dei minuti puntano per la prima volta nella stessa direzione?", "Ambos relojes parten como se muestra. ¿Tras cuántos minutos reales enteros apuntan por primera vez en la misma dirección sus agujas de los minutos?", "Beide Uhren starten wie gezeigt. Nach wie vielen ganzen echten Minuten zeigen ihre Minutenzeiger erstmals in dieselbe Richtung?", "Les deux horloges partent comme montré. Après combien de minutes réelles entières leurs aiguilles des minutes pointent-elles pour la première fois dans le même sens ?")
    val same = loc("Both clocks start as shown. After how many whole real minutes do they first show the same time?", "Обидва годинники стартують, як показано. Через скільки цілих реальних хвилин вони вперше покажуть однаковий час?", "Оба часов стартуют, как показано. Через сколько целых реальных минут они впервые покажут одинаковое время?", "Entrambi gli orologi partono come mostrato. Dopo quanti minuti reali interi segnano per la prima volta la stessa ora?", "Ambos relojes parten como se muestra. ¿Tras cuántos minutos reales enteros marcan por primera vez la misma hora?", "Beide Uhren starten wie gezeigt. Nach wie vielen ganzen echten Minuten zeigen sie erstmals dieselbe Zeit?", "Les deux horloges partent comme montré. Après combien de minutes réelles entières indiquent-elles pour la première fois la même heure ?")
}

private fun fill(template: String, vararg values: Pair<String, String>): String {
    var s = template
    for ((k, v) in values) s = s.replace("{$k}", v)
    return s
}

private fun prompt(task: ClockTask, lang: String): String {
    val f = ClockMath::format
    return when (val g = task.goal) {
        is ClockGoal.ShiftTime -> fill((if (g.delta > 0) ClockUi.shiftFwd else ClockUi.shiftBack)[lang], "t" to f(task.clocks[g.clock].start), "n" to abs(g.delta).toString())
        is ClockGoal.BetweenTimes -> fill(ClockUi.between[lang], "a" to f(task.clocks[g.a].start), "b" to f(task.clocks[g.b].start))
        is ClockGoal.MinuteTurn -> fill(ClockUi.minuteTurn[lang], "n" to g.delta.toString())
        is ClockGoal.HourTurnMinutes -> fill(ClockUi.hourTurn[lang], "d" to g.degrees.toString())
        is ClockGoal.TurnTo -> fill(ClockUi.turnTo[lang], "t" to f(task.clocks[g.clock].start), "d" to abs(g.degrees).toString(), "dir" to (if (g.degrees >= 0) ClockUi.cw else ClockUi.ccw)[lang])
        is ClockGoal.AngleAt -> fill(ClockUi.angle[lang], "t" to f(task.clocks[g.clock].start))
        is ClockGoal.FaceWithAngle -> fill(ClockUi.face[lang], "d" to (g.halfDeg / 2).toString())
        is ClockGoal.SetAngleInRange -> fill(ClockUi.setAngle[lang], "a" to f(g.from), "b" to f(g.to), "d" to (g.halfDeg / 2).toString())
        is ClockGoal.ShownAfter -> {
            val c = task.clocks[g.clock]
            fill((if (c.geared) ClockUi.geared else ClockUi.shown)[lang], "t" to f(c.start), "r" to rateLabel(c.rate), "n" to g.delta.toString())
        }
        is ClockGoal.WhichDial -> fill(ClockUi.dialQ[lang], "t" to f(g.target), "n" to g.delta.toString())
        is ClockGoal.RealUntilShows -> {
            val c = task.clocks[g.clock]
            fill(ClockUi.real[lang], "t" to f(c.start), "r" to rateLabel(c.rate), "s" to f(g.shown))
        }
        is ClockGoal.FirstMinuteHandsMeet -> ClockUi.meet[lang]
        is ClockGoal.FirstSameTime -> ClockUi.same[lang]
    }
}

private fun hintText(hint: ClockHint, lang: String): String = when (hint) {
    is ClockHint.Hour -> fill(ClockUi.hHour[lang], "h" to (if (hint.hour == 0) 12 else hint.hour).toString())
    is ClockHint.Minute -> fill(ClockUi.hMinute[lang], "m" to hint.minute.toString())
    is ClockHint.Exact -> fill(ClockUi.hExact[lang], "t" to ClockMath.format(hint.minute))
    is ClockHint.Range -> fill(ClockUi.hRange[lang], "a" to hint.low.toString(), "b" to hint.high.toString())
    is ClockHint.Number -> fill(ClockUi.hNumber[lang], "n" to hint.value.toString())
    is ClockHint.Eliminate -> fill(ClockUi.hCard[lang], "c" to ('A' + hint.index).toString())
}

private class Saved(val taskId: String, val game: String)

/** Debug Test Mode screen of Clockwork: picks D1-D5, one of five curated tasks or a freshly generated local one. */
@Composable
fun ClockMechanismRoute(onBack: () -> Unit) {
    val lang = currentAppLanguageTag()
    var difficulty by rememberSaveable { mutableStateOf(1) }
    var index by rememberSaveable { mutableStateOf(0) }
    var freshSeed by rememberSaveable { mutableStateOf(-1L) }
    var savedTaskId by rememberSaveable { mutableStateOf("") }
    var savedGame by rememberSaveable { mutableStateOf("") }
    var restartNonce by remember { mutableIntStateOf(0) }
    var task by remember { mutableStateOf<ClockTask?>(null) }

    // Generation runs off the UI thread.
    LaunchedEffect(difficulty, index, freshSeed) {
        task = null
        task = withContext(Dispatchers.Default) {
            if (freshSeed >= 0) ClockGenerator.generate(difficulty, freshSeed) else ClockCatalog.task(difficulty, index)
        }
    }

    CategoryScaffold {
        val current = task
        GameHeader(
            title = ClockUi.title[lang],
            onBack = onBack,
            subtitle = current?.ref?.let { "D${it.difficulty}" },
            onRestart = { savedTaskId = ""; restartNonce++ },
            help = HelpSpec(ClockMechanism.ID, persist = false),
        )
        InfoNote(ClockUi.testNote[lang])
        GameToolRow((1..5).map { d -> GameTool("D$d", { difficulty = d; freshSeed = -1L; index = 0 }, selected = d == difficulty) })
        GameToolRow(
            (0 until ClockCatalog.PER_LEVEL).map { i -> GameTool("${i + 1}", { index = i; freshSeed = -1L }, selected = freshSeed < 0 && i == index) } +
                GameTool(ClockUi.newTask[lang], { freshSeed = System.nanoTime() and 0xFFFFFFL }, selected = freshSeed >= 0),
        )
        if (current == null) {
            InfoNote(ClockUi.loading[lang])
        } else {
            key(current.ref.taskId, restartNonce) {
                val restored = if (savedTaskId == current.ref.taskId) Saved(savedTaskId, savedGame) else null
                ClockPlay(
                    task = current,
                    restored = restored,
                    lang = lang,
                    onSave = { g -> savedTaskId = current.ref.taskId; savedGame = g },
                    // next task of the same difficulty, generated locally
                    onNext = { savedTaskId = ""; freshSeed = System.nanoTime() and 0xFFFFFFL },
                )
            }
        }
    }
}

@Composable
private fun ClockPlay(task: ClockTask, restored: Saved?, lang: String, onSave: (String) -> Unit, onNext: () -> Unit) {
    val game = remember(task) { restored?.let { ClockGame.restore(task, it.game) } ?: ClockGame(task) }
    val sfx = LocalUiFeedback.current as? SoundEffectsController
    var state by remember(game) { mutableStateOf(game.state) }
    var hintsUsed by remember(game) { mutableIntStateOf(game.hintsUsed) }
    var attemptsLeft by remember(game) { mutableIntStateOf(game.attemptsLeft) }
    var status by remember(game) { mutableStateOf(game.status) }
    var message by remember(game) { mutableStateOf<String?>(null) }
    var xp by remember(game) { mutableIntStateOf(GearTestLedger.amount(task.ref.taskId)) }

    fun sync() {
        state = game.state
        hintsUsed = game.hintsUsed
        attemptsLeft = game.attemptsLeft
        status = game.status
        onSave(game.save())
    }

    // Setting hands, numbers or cards is silent: nothing tells the player whether it is right.
    fun changed(ok: Boolean) { if (ok) message = null; sync() }

    fun requestHint() {
        if (game.locked) return
        if (HintPolicy.left(game.hintsUsed) <= 0) { message = ClockUi.noHints[lang]; return }
        val h = game.hint() ?: return
        message = hintText(h, lang)
        sync()
    }

    fun check() {
        when (game.check()) {
            ClockVerdict.SOLVED -> message = null
            ClockVerdict.WRONG -> { sfx?.play(Sfx.WRONG); message = ClockUi.wrong[lang] }
            ClockVerdict.LOST -> { sfx?.play(Sfx.WRONG); message = null }
            ClockVerdict.UNCHANGED -> { sfx?.play(Sfx.WRONG); message = if (task.mode == ClockMode.CHOICE && game.state.choice < 0) ClockUi.pick[lang] else ClockUi.unchanged[lang] }
            ClockVerdict.LOCKED -> Unit
        }
        sync()
    }

    val locked = status != ClockStatus.PLAYING

    // Paid once per task id by the ledger, so a recreated screen cannot repeat it.
    LaunchedEffect(status) {
        when (status) {
            ClockStatus.SOLVED -> {
                val earned = GearTestLedger.award(task.ref.taskId, task.ref.difficulty, game.hintsUsed)
                xp = GearTestLedger.amount(task.ref.taskId)
                if (earned > 0) {
                    sfx?.play(Sfx.CORRECT)
                    delay(350)
                    sfx?.play(Sfx.XP_GAIN)
                    delay(350)
                    sfx?.play(Sfx.LEVEL_COMPLETE)
                }
            }
            ClockStatus.LOST -> { delay(1400); onNext() }
            ClockStatus.PLAYING -> Unit
        }
    }

    // The cards crossed out by hints follow from the number of hints used, in the solver's own order.
    val eliminated = remember(task, hintsUsed) {
        if (task.mode != ClockMode.CHOICE) emptySet() else {
            val right = ClockSolver.correctIndices(task).toSet()
            task.options.indices.filter { it !in right }.take(hintsUsed).toSet()
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        val ink = MaterialTheme.colorScheme.onBackground
        for (i in 0 until ClockGame.MAX_ATTEMPTS) Text("\u2665", fontSize = 20.sp, color = if (i < attemptsLeft) MaterialTheme.colorScheme.error else ink.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 2.dp))
        Text(stringResource(R.string.k3_tries), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.75f), modifier = Modifier.padding(start = 6.dp))
    }
    if (status == ClockStatus.LOST) {
        Text(stringResource(R.string.k3_lost), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    Text(
        prompt(task, lang),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    ClockBoard(
        task = task,
        state = state,
        eliminated = eliminated,
        locked = locked,
        texts = ClockBoardTexts(ClockUi.dial[lang], ClockUi.min[lang], if (task.goal is ClockGoal.AngleAt) "\u00B0" else ClockUi.min[lang], ClockUi.board[lang]),
        onTime = { m -> changed(game.setTime(m)) },
        onNumber = { n -> changed(game.setNumber(n)) },
        onChoose = { i -> changed(game.choose(i)) },
    )
    if (status == ClockStatus.SOLVED) {
        Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(ClockUi.solved[lang], style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            XpLine(xp)
            Text(ClockUi.testXp[lang], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        ActionButton(stringResource(R.string.ws_next_level), { onNext() }, filled = true)
    } else {
        val hintsLeft = HintPolicy.left(hintsUsed)
        GameToolRow(
            listOf(
                GameTool(ClockUi.undo[lang], { changed(game.undo()) }, enabled = !locked),
                GameTool("${ClockUi.hint[lang]} $hintsLeft", { requestHint() }, enabled = !locked),
            ),
        )
        ActionButton(ClockUi.check[lang], { check() }, filled = false, enabled = !locked)
        val idle = when (task.mode) { ClockMode.SET_TIME -> ClockUi.idleSet; ClockMode.NUMBER -> ClockUi.idleNumber; ClockMode.CHOICE -> ClockUi.idleChoice }
        InfoNote(message ?: idle[lang])
    }
    InfoNote("${task.ref.taskId} · seed ${task.ref.seed} · gen v${task.ref.generatorVersion}")
}
