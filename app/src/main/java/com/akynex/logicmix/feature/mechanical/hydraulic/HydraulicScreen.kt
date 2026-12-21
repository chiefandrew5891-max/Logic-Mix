package com.akynex.logicmix.feature.mechanical.hydraulic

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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import com.akynex.logicmix.domain.mechanical.gear.GearTestLedger
import com.akynex.logicmix.domain.mechanical.hydraulic.HydAction
import com.akynex.logicmix.domain.mechanical.hydraulic.HydKind
import com.akynex.logicmix.domain.mechanical.hydraulic.HydStatus
import com.akynex.logicmix.domain.mechanical.hydraulic.HydTask
import com.akynex.logicmix.domain.mechanical.hydraulic.HydVerdict
import com.akynex.logicmix.domain.mechanical.hydraulic.HydraulicCatalog
import com.akynex.logicmix.domain.mechanical.hydraulic.HydraulicGame
import com.akynex.logicmix.domain.mechanical.hydraulic.HydraulicGenerator
import com.akynex.logicmix.domain.mechanical.hydraulic.HydraulicMechanism
import com.akynex.logicmix.domain.mechanical.hydraulic.HydraulicPhysics
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private object HydUi {
    val title = loc("Hydraulics", "Гідравліка", "Гидравлика", "Idraulica", "Hidráulica", "Hydraulik", "Hydraulique")
    val testNote = loc("Test Mode (debug): progress is not saved", "Тестовий режим (debug): прогрес не зберігається", "Тестовый режим (debug): прогресс не сохраняется", "Modalità test (debug): il progresso non viene salvato", "Modo de prueba (debug): el progreso no se guarda", "Testmodus (Debug): Fortschritt wird nicht gespeichert", "Mode test (debug) : la progression n'est pas enregistrée")
    val undo = loc("Undo", "Скасувати", "Отменить", "Annulla", "Deshacer", "Zurück", "Annuler")
    val hint = loc("Hint", "Підказка", "Подсказка", "Indizio", "Pista", "Tipp", "Indice")
    val newTask = loc("New", "Нове", "Новое", "Nuovo", "Nuevo", "Neu", "Nouveau")
    val loading = loc("Generating…", "Генерація…", "Генерация…", "Generazione…", "Generando…", "Erzeugung…", "Génération…")
    val board = loc("Hydraulic system", "Гідравлічна система", "Гидравлическая система", "Sistema idraulico", "Sistema hidráulico", "Hydrauliksystem", "Système hydraulique")
    val solved = loc("The system works as predicted.", "Система працює, як передбачено.", "Система работает, как предсказано.", "Il sistema funziona come previsto.", "El sistema funciona como se predijo.", "Das System arbeitet wie vorhergesagt.", "Le système fonctionne comme prévu.")
    val noHints = loc("No hints left.", "Підказок не залишилось.", "Подсказки закончились.", "Nessun indizio rimasto.", "No quedan pistas.", "Keine Tipps mehr.", "Plus d'indices.")
    val check = loc("Check", "Перевірити", "Проверить", "Verifica", "Comprobar", "Prüfen", "Vérifier")
    val closed = loc("closed", "закр.", "закр.", "chiusa", "cerr.", "zu", "fermée")
    val same = loc("Together", "Разом", "Вместе", "Insieme", "Juntas", "Zugleich", "Ensemble")
    val wrong = loc("Not quite: the system behaves differently. Rethink the numbers.", "Не зовсім: система поводиться інакше. Перегляньте розрахунок.", "Не совсем: система ведёт себя иначе. Пересмотрите расчёт.", "Non ancora: il sistema si comporta diversamente. Rivedi i calcoli.", "Aún no: el sistema se comporta distinto. Revisa los cálculos.", "Noch nicht: das System verhält sich anders. Überdenke die Rechnung.", "Pas encore : le système se comporte autrement. Revoyez le calcul.")
    val unchanged = loc("Change something before checking again.", "Щось змініть перед повторною перевіркою.", "Что-то измените перед повторной проверкой.", "Cambia qualcosa prima di verificare di nuovo.", "Cambia algo antes de volver a comprobar.", "Ändere etwas, bevor du erneut prüfst.", "Modifiez quelque chose avant de vérifier à nouveau.")
    val testXp = loc("Test XP — real progress is not changed", "Тестові XP — реальний прогрес не змінюється", "Тестовый XP — реальный прогресс не меняется", "XP di test — il progresso reale non cambia", "XP de prueba — el progreso real no cambia", "Test-XP — der echte Fortschritt bleibt unverändert", "XP de test — la progression réelle ne change pas")
    val hintStrike = loc("This option is not correct.", "Цей варіант неправильний.", "Этот вариант неверный.", "Questa opzione non è corretta.", "Esta opción no es correcta.", "Diese Option ist falsch.", "Cette option est fausse.")
    val hintChoose = loc("Look closely at option", "Придивіться до варіанта", "Присмотритесь к варианту", "Guarda bene l'opzione", "Fíjate en la opción", "Sieh dir Option", "Regardez bien l'option")
    val hintDrive = loc("Change the setting of drive", "Змініть налаштування приводу", "Измените настройку привода", "Cambia l'impostazione dell'azionamento", "Cambia el ajuste del accionamiento", "Ändere die Einstellung von Antrieb", "Modifiez le réglage du vérin")
    val hintCheck = loc("Everything is set: press Check.", "Усе виставлено: натисніть «Перевірити».", "Всё выставлено: нажмите «Проверить».", "Tutto è impostato: premi «Verifica».", "Todo está ajustado: pulsa «Comprobar».", "Alles eingestellt: drücke «Prüfen».", "Tout est réglé : appuyez sur « Vérifier ».")
    val condFirst = loc("Which vessel will fill first?", "Яка посудина наповниться першою?", "Какой сосуд наполнится первым?", "Quale recipiente si riempirà per primo?", "¿Qué recipiente se llenará primero?", "Welches Gefäß füllt sich zuerst?", "Quel récipient se remplira en premier ?")
    val condOrder = loc("In what order will the vessels fill?", "У якому порядку наповняться посудини?", "В каком порядке наполнятся сосуды?", "In quale ordine si riempiranno i recipienti?", "¿En qué orden se llenarán los recipientes?", "In welcher Reihenfolge füllen sich die Gefäße?", "Dans quel ordre les récipients se rempliront-ils ?")
    val condPiston = loc("Choose a piston to lift the load by {x} {u}", "Підберіть поршень, щоб підняти вантаж на {x} {u}", "Подберите поршень для подъёма груза на {x} {u}", "Scegli il pistone per sollevare il carico di {x} {u}", "Elige el pistón para subir la carga {x} {u}", "Wähle einen Kolben, der die Last um {x} {u} hebt", "Choisissez le piston pour lever la charge de {x} {u}")
    val condPlan = loc("Raise the loads to the target marks", "Підніміть вантажі до цільових позначок", "Поднимите грузы до целевых отметок", "Solleva i carichi fino ai segni di destinazione", "Sube las cargas hasta las marcas objetivo", "Hebe die Lasten bis zu den Zielmarken", "Levez les charges jusqu'aux repères cibles")
    val condBudget = loc("Complete the task without exceeding the liquid supply and the work budget", "Виконайте завдання, не перевищуючи запас рідини та бюджет роботи", "Выполните задачу, не превышая запас жидкости и бюджет работы", "Completa il compito senza superare la scorta di liquido e il budget di lavoro", "Completa la tarea sin superar la reserva de líquido ni el presupuesto de trabajo", "Löse die Aufgabe, ohne den Flüssigkeitsvorrat und das Arbeitsbudget zu überschreiten", "Réalisez la tâche sans dépasser la réserve de liquide ni le budget de travail")
    val subChoice = loc("Work it out from the numbers, choose an answer and press Check.", "Обчисліть за числами, оберіть відповідь і натисніть «Перевірити».", "Вычислите по числам, выберите ответ и нажмите «Проверить».", "Calcola dai numeri, scegli una risposta e premi «Verifica».", "Calcula con los números, elige una respuesta y pulsa «Comprobar».", "Rechne mit den Zahlen, wähle eine Antwort und drücke «Prüfen».", "Calculez avec les nombres, choisissez une réponse et appuyez sur « Vérifier ».")
    val subDrives = loc("Tap a valve to open or close it, tap its selector to set the pressure, then press Check.", "Торкніться клапана, щоб відкрити чи закрити його, а селектора — щоб задати тиск, потім натисніть «Перевірити».", "Нажмите на кран, чтобы открыть или закрыть его, и на селектор, чтобы задать давление, затем нажмите «Проверить».", "Tocca la valvola per aprirla o chiuderla, tocca il selettore per la pressione, poi premi «Verifica».", "Toca la válvula para abrirla o cerrarla, toca el selector para la presión y pulsa «Comprobar».", "Tippe auf das Ventil zum Öffnen oder Schließen, auf den Wähler für den Druck, dann «Prüfen».", "Touchez la vanne pour l'ouvrir ou la fermer, le sélecteur pour la pression, puis « Vérifier ».")
    val zoomHint = loc("Pinch to zoom, drag to move", "Двома пальцями — масштаб, тягніть — переміщення", "Двумя пальцами — масштаб, перетаскивание — перемещение", "Pizzica per zoomare, trascina per spostare", "Pellizca para ampliar, arrastra para mover", "Zum Zoomen zwei Finger, zum Verschieben ziehen", "Pincez pour zoomer, glissez pour déplacer")
    val reset = loc("⤢ ×1", "⤢ ×1", "⤢ ×1", "⤢ ×1", "⤢ ×1", "⤢ ×1", "⤢ ×1")
}

private class Saved(val taskId: String, val game: String)

/** Debug Test Mode screen of Hydraulic Mechanisms: picks D1-D5, one of five curated tasks or a freshly generated local one. */
@Composable
fun HydraulicMechanismRoute(onBack: () -> Unit) {
    val lang = currentAppLanguageTag()
    var difficulty by rememberSaveable { mutableStateOf(1) }
    var index by rememberSaveable { mutableStateOf(0) }
    var freshSeed by rememberSaveable { mutableStateOf(-1L) }
    var savedTaskId by rememberSaveable { mutableStateOf("") }
    var savedGame by rememberSaveable { mutableStateOf("") }
    var restartNonce by remember { mutableIntStateOf(0) }
    var task by remember { mutableStateOf<HydTask?>(null) }

    LaunchedEffect(difficulty, index, freshSeed) {
        task = null
        task = withContext(Dispatchers.Default) {
            if (freshSeed >= 0) HydraulicGenerator.generate(difficulty, freshSeed) else HydraulicCatalog.task(difficulty, index)
        }
    }

    CategoryScaffold {
        val current = task
        GameHeader(
            title = HydUi.title[lang],
            onBack = onBack,
            subtitle = current?.ref?.let { "D${it.difficulty}" },
            onRestart = { savedTaskId = ""; restartNonce++ },
            help = HelpSpec(HydraulicMechanism.ID, persist = false),
        )
        InfoNote(HydUi.testNote[lang])
        GameToolRow((1..5).map { d -> GameTool("D$d", { difficulty = d; freshSeed = -1L; index = 0 }, selected = d == difficulty) })
        GameToolRow(
            (0 until HydraulicCatalog.PER_LEVEL).map { i -> GameTool("${i + 1}", { index = i; freshSeed = -1L }, selected = freshSeed < 0 && i == index) } +
                GameTool(HydUi.newTask[lang], { freshSeed = 1 + (System.nanoTime() and 0xFFFFFFL) }, selected = freshSeed >= 0),
        )
        if (current == null) {
            InfoNote(HydUi.loading[lang])
        } else {
            key(current.ref.taskId, restartNonce) {
                val restored = if (savedTaskId == current.ref.taskId) Saved(savedTaskId, savedGame) else null
                HydraulicPlay(
                    task = current,
                    restored = restored,
                    lang = lang,
                    onSave = { g -> savedTaskId = current.ref.taskId; savedGame = g },
                    onNext = { savedTaskId = ""; freshSeed = 1 + (System.nanoTime() and 0xFFFFFFL) },
                )
            }
        }
    }
}

private fun optionLabel(task: HydTask, i: Int, lang: String): String = when (task.kind) {
    HydKind.FILL_FORECAST -> if (i < task.vessels.size) "${'A' + i}" else HydUi.same[lang]
    HydKind.EVENT_ORDER -> task.orders[i].joinToString("→") { "${'A' + it}" }
    else -> "${task.areas[i].label()} cm²"
}

@Composable
private fun HydraulicPlay(task: HydTask, restored: Saved?, lang: String, onSave: (String) -> Unit, onNext: () -> Unit) {
    val game = remember(task) { restored?.let { HydraulicGame.restore(task, it.game) } ?: HydraulicGame(task) }
    val sfx = LocalUiFeedback.current as? SoundEffectsController
    var state by remember(game) { mutableStateOf(game.state) }
    var hintsUsed by remember(game) { mutableIntStateOf(game.hintsUsed) }
    var attemptsLeft by remember(game) { mutableIntStateOf(game.attemptsLeft) }
    var status by remember(game) { mutableStateOf(game.status) }
    var message by remember(game) { mutableStateOf<String?>(null) }
    var progress by remember(game) { mutableFloatStateOf(0f) }
    var playNonce by remember(game) { mutableIntStateOf(0) }
    var xp by remember(game) { mutableIntStateOf(GearTestLedger.amount(task.ref.taskId)) }

    // Any edit stops the result animation and returns to the construction; nothing says whether the edit is right.
    fun sync(resetResult: Boolean = true) {
        state = game.state
        hintsUsed = game.hintsUsed
        attemptsLeft = game.attemptsLeft
        status = game.status
        if (resetResult) progress = 0f
        onSave(game.save())
    }

    fun requestHint() {
        if (game.locked) return
        if (HintPolicy.left(game.hintsUsed) <= 0) { message = HydUi.noHints[lang]; return }
        val action = game.hint() ?: return
        message = when (action) {
            is HydAction.Strike -> "${HydUi.hintStrike[lang]} (${optionLabel(task, action.option, lang)})"
            is HydAction.Choose -> "${HydUi.hintChoose[lang]} ${optionLabel(task, action.option, lang)}"
            is HydAction.SetDrive -> "${HydUi.hintDrive[lang]} ${'A' + action.drive}."
            else -> HydUi.hintCheck[lang]
        }
        sync()
    }

    fun check() {
        when (game.check()) {
            HydVerdict.SOLVED -> { message = null; sync(false); playNonce++ }
            HydVerdict.WRONG -> { sfx?.play(Sfx.WRONG); message = HydUi.wrong[lang]; sync(false); playNonce++ }
            HydVerdict.LOST -> { sfx?.play(Sfx.WRONG); message = null; sync(false); playNonce++ }
            HydVerdict.UNCHANGED -> { sfx?.play(Sfx.WRONG); message = HydUi.unchanged[lang]; sync(false) }
            HydVerdict.LOCKED -> Unit
        }
    }

    val locked = status != HydStatus.PLAYING

    // The computed result plays once per check: about 0.7 s per pump stroke, at least 1.4 s.
    LaunchedEffect(playNonce) {
        if (playNonce == 0) return@LaunchedEffect
        val total = maxOf(1.4f, HydraulicPhysics.showStrokes(task) * 0.7f)
        var last = withFrameNanos { it }
        progress = 0.0001f
        while (progress < 1f) {
            val now = withFrameNanos { it }
            progress = (progress + ((now - last) / 1_000_000_000f).coerceAtMost(0.05f) / total).coerceAtMost(1f)
            last = now
        }
    }
    LaunchedEffect(status) {
        when (status) {
            HydStatus.SOLVED -> {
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
            HydStatus.LOST -> { delay(3200); onNext() }
            HydStatus.PLAYING -> Unit
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        val ink = MaterialTheme.colorScheme.onBackground
        for (i in 0 until HydraulicGame.MAX_ATTEMPTS) Text("\u2665", fontSize = 20.sp, color = if (i < attemptsLeft) MaterialTheme.colorScheme.error else ink.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 2.dp))
        Text(stringResource(R.string.k3_tries), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.75f), modifier = Modifier.padding(start = 6.dp))
    }
    if (status == HydStatus.LOST) {
        Text(stringResource(R.string.k3_lost), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    if (status != HydStatus.SOLVED) {
        val cond = when (task.kind) {
            HydKind.FILL_FORECAST -> HydUi.condFirst[lang]
            HydKind.EVENT_ORDER -> HydUi.condOrder[lang]
            HydKind.PISTON_AREA -> HydUi.condPiston[lang].replace("{x}", task.drives.first().stroke.label()).replace("{u}", HydUnits(lang).cm)
            HydKind.DRIVE_PLAN -> HydUi.condPlan[lang]
            else -> HydUi.condBudget[lang]
        }
        Card {
            Text(cond, style = LogicMixTokens.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(if (task.kind.isChoice || task.kind == HydKind.PISTON_AREA) HydUi.subChoice[lang] else HydUi.subDrives[lang], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
    val lastPressure = remember(game) { IntArray(task.drives.size) { 1 } }
    val driveControl = !task.kind.isChoice
    HydraulicBoard(
        task, state, { progress }, HydUi.board[lang], HydUnits(lang), HydUi.closed[lang], HydUi.reset[lang],
        interactive = driveControl && !locked,
        onToggle = { d ->
            val mode = state.modes.getOrElse(d) { 0 }
            val next = if (mode > 0) 0 else lastPressure[d]
            if (game.setDrive(d, next)) { message = null; sync() }
        },
        onPressure = { d ->
            val mode = state.modes.getOrElse(d) { 0 }
            val next = if (mode <= 0) lastPressure[d] else mode % task.pressures.size + 1
            lastPressure[d] = next
            if (game.setDrive(d, next)) { message = null; sync() }
        },
    )
    Text(HydUi.zoomHint[lang], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    if (status == HydStatus.SOLVED) {
        Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(HydUi.solved[lang], style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            XpLine(xp)
            Text(HydUi.testXp[lang], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        ActionButton(stringResource(R.string.ws_next_level), { onNext() }, filled = true)
    } else {
        if (task.kind.isChoice) {
            GameToolRow((0 until task.optionCount).map { i ->
                GameTool(optionLabel(task, i, lang), { if (game.choose(i)) { message = null; sync() } }, enabled = !locked && i !in state.struck, selected = state.choice == i)
            })
        }
        GameToolRow(
            listOf(
                GameTool(HydUi.undo[lang], { if (game.undo()) { message = null; sync() } }, enabled = game.canUndo),
                GameTool("${HydUi.hint[lang]} ${HintPolicy.left(hintsUsed)}", { requestHint() }, enabled = !locked),
            ),
        )
        ActionButton(HydUi.check[lang], { check() }, filled = false, enabled = !locked)
        message?.let { InfoNote(it) }
    }
    InfoNote("${task.ref.taskId} · seed ${task.ref.seed} · gen v${task.ref.generatorVersion}")
}
