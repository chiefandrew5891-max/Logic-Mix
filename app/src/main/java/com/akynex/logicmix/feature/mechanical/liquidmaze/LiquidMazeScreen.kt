package com.akynex.logicmix.feature.mechanical.liquidmaze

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
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeCatalog
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeGame
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeGenerator
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeMechanism
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeSolver
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmAction
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmStatus
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmTask
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmVerdict
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private object LmUi {
    val title = loc("Liquid Maze", "Лабіринт", "Лабиринт", "Labirinto", "Laberinto", "Labyrinth", "Labyrinthe")
    val testNote = loc("Test Mode (debug): progress is not saved", "Тестовий режим (debug): прогрес не зберігається", "Тестовый режим (debug): прогресс не сохраняется", "Modalità test (debug): il progresso non viene salvato", "Modo de prueba (debug): el progreso no se guarda", "Testmodus (Debug): Fortschritt wird nicht gespeichert", "Mode test (debug) : la progression n'est pas enregistrée")
    val undoFree = loc("Hint", "Підказка", "Подсказка", "Indizio", "Pista", "Tipp", "Indice")
    val newTask = loc("New", "Нове", "Новое", "Nuovo", "Nuevo", "Neu", "Nouveau")
    val loading = loc("Generating…", "Генерація…", "Генерация…", "Generazione…", "Generando…", "Erzeugung…", "Génération…")
    val board = loc("Liquid maze: vessels connected by transparent tubes", "Лабіринт рідини: посудини, з'єднані прозорими трубками", "Лабиринт жидкости: сосуды, соединённые прозрачными трубками", "Labirinto del liquido: recipienti collegati da tubi trasparenti", "Laberinto de líquido: recipientes unidos por tubos transparentes", "Flüssigkeitslabyrinth: Gefäße mit durchsichtigen Rohren", "Labyrinthe de liquide : récipients reliés par des tuyaux transparents")
    val solved = loc("Correct: that is how the liquid flows.", "Вірно: рідина тече саме так.", "Верно: жидкость течёт именно так.", "Esatto: il liquido scorre proprio così.", "Correcto: el líquido fluye así.", "Richtig: so fließt die Flüssigkeit.", "Exact : le liquide s'écoule ainsi.")
    val noHints = loc("No hints left.", "Підказок не залишилось.", "Подсказки закончились.", "Nessun indizio rimasto.", "No quedan pistas.", "Keine Tipps mehr.", "Plus d'indices.")
    val check = loc("Check", "Перевірити", "Проверить", "Verifica", "Comprobar", "Prüfen", "Vérifier")
    val none = loc("None", "Жодна", "Ни один", "Nessuno", "Ninguno", "Keines", "Aucun")
    val wrong = loc("Not quite: watch how the liquid really flows.", "Не зовсім: стежте, як насправді тече рідина.", "Не совсем: понаблюдайте, как на самом деле течёт жидкость.", "Non proprio: osserva come scorre davvero il liquido.", "No exactamente: observa cómo fluye de verdad el líquido.", "Nicht ganz: Beobachte, wie die Flüssigkeit wirklich fließt.", "Pas tout à fait : observez comment le liquide s'écoule vraiment.")
    val unchanged = loc("Choose another answer before checking again.", "Оберіть іншу відповідь перед повторною перевіркою.", "Выберите другой ответ перед повторной проверкой.", "Scegli un'altra risposta prima di verificare di nuovo.", "Elige otra respuesta antes de comprobar de nuevo.", "Wähle eine andere Antwort, bevor du erneut prüfst.", "Choisissez une autre réponse avant de vérifier à nouveau.")
    val pick = loc("Choose an answer first.", "Спершу оберіть відповідь.", "Сначала выберите ответ.", "Prima scegli una risposta.", "Primero elige una respuesta.", "Wähle zuerst eine Antwort.", "Choisissez d'abord une réponse.")
    val testXp = loc("Test XP — real progress is not changed", "Тестові XP — реальний прогрес не змінюється", "Тестовый XP — реальный прогресс не меняется", "XP di test — il progresso reale non cambia", "XP de prueba: el progreso real no cambia", "Test-XP — der echte Fortschritt bleibt unverändert", "XP de test — la progression réelle ne change pas")
    val hintStrike = loc("This option is not correct.", "Цей варіант неправильний.", "Этот вариант неверный.", "Questa opzione non è corretta.", "Esta opción no es correcta.", "Diese Option ist falsch.", "Cette option est fausse.")
    val hintChoose = loc("Look closely at option", "Придивіться до варіанта", "Присмотритесь к варианту", "Guarda bene l'opzione", "Fíjate en la opción", "Sieh dir Option", "Regardez bien l'option")
    val hintCheck = loc("The choice is right: press Check.", "Вибір правильний: натисніть «Перевірити».", "Выбор верный: нажмите «Проверить».", "La scelta è giusta: premi «Verifica».", "La elección es correcta: pulsa «Comprobar».", "Die Wahl stimmt: Tippe auf «Prüfen».", "Le choix est bon : touchez « Vérifier ».")
    val condition = loc("Which vessel fills first?", "Яка посудина наповниться першою?", "Какой сосуд наполнится первым?", "Quale recipiente si riempie per primo?", "¿Qué recipiente se llena primero?", "Welches Gefäß füllt sich zuerst?", "Quel récipient se remplit en premier ?")
    val sub = loc("All numbers are on the picture. Choose an answer and press Check.", "Усі числа на малюнку. Оберіть відповідь і натисніть «Перевірити».", "Все числа на рисунке. Выберите ответ и нажмите «Проверить».", "Tutti i numeri sono nel disegno. Scegli una risposta e premi «Verifica».", "Todos los números están en el dibujo. Elige una respuesta y pulsa «Comprobar».", "Alle Zahlen stehen im Bild. Wähle eine Antwort und tippe auf «Prüfen».", "Tous les nombres sont sur l'image. Choisissez une réponse et touchez « Vérifier ».")
    val zoomHint = loc("Pinch to zoom, drag to move", "Двома пальцями — масштаб, тягніть — переміщення", "Двумя пальцами — масштаб, перетаскивание — перемещение", "Pizzica per ingrandire, trascina per spostare", "Pellizca para ampliar, arrastra para mover", "Zwei Finger zum Zoomen, ziehen zum Verschieben", "Pincez pour zoomer, glissez pour déplacer")
    val reset = loc("⤢ ×1", "⤢ ×1", "⤢ ×1", "⤢ ×1", "⤢ ×1", "⤢ ×1", "⤢ ×1")
    val unit = loc("cm³", "см³", "см³", "cm³", "cm³", "cm³", "cm³")
    val rate = loc("cm³/s", "см³/с", "см³/с", "cm³/s", "cm³/s", "cm³/s", "cm³/s")
    val source = loc("Source", "Джерело", "Источник", "Sorgente", "Fuente", "Quelle", "Source")
    val plug = loc("Plug", "Заглушка", "Заглушка", "Tappo", "Tapón", "Stopfen", "Bouchon")
}

private class Saved(val taskId: String, val game: String)

/** Debug Test Mode screen of Liquid Maze: picks D1-D5, one of five curated tasks or a freshly generated local one. */
@Composable
fun LiquidMazeRoute(onBack: () -> Unit) {
    val lang = currentAppLanguageTag()
    var difficulty by rememberSaveable { mutableStateOf(1) }
    var index by rememberSaveable { mutableStateOf(0) }
    var freshSeed by rememberSaveable { mutableStateOf(-1L) }
    var savedTaskId by rememberSaveable { mutableStateOf("") }
    var savedGame by rememberSaveable { mutableStateOf("") }
    var restartNonce by remember { mutableIntStateOf(0) }
    var task by remember { mutableStateOf<LmTask?>(null) }

    LaunchedEffect(difficulty, index, freshSeed) {
        task = null
        task = withContext(Dispatchers.Default) {
            if (freshSeed >= 0) LiquidMazeGenerator.generate(difficulty, freshSeed) else LiquidMazeCatalog.task(difficulty, index)
        }
    }

    CategoryScaffold {
        val current = task
        GameHeader(
            title = LmUi.title[lang],
            onBack = onBack,
            subtitle = current?.ref?.let { "D${it.difficulty}" },
            onRestart = { savedTaskId = ""; restartNonce++ },
            help = HelpSpec(LiquidMazeMechanism.ID, persist = false),
        )
        InfoNote(LmUi.testNote[lang])
        GameToolRow((1..5).map { d -> GameTool("D$d", { difficulty = d; freshSeed = -1L; index = 0 }, selected = d == difficulty) })
        GameToolRow(
            (0 until LiquidMazeCatalog.PER_LEVEL).map { i -> GameTool("${i + 1}", { index = i; freshSeed = -1L }, selected = freshSeed < 0 && i == index) } +
                GameTool(LmUi.newTask[lang], { freshSeed = 1 + (System.nanoTime() and 0xFFFFFFL) }, selected = freshSeed >= 0),
        )
        if (current == null) {
            InfoNote(LmUi.loading[lang])
        } else {
            key(current.ref.taskId, restartNonce) {
                val restored = if (savedTaskId == current.ref.taskId) Saved(savedTaskId, savedGame) else null
                LiquidMazePlay(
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

private fun optionLabel(task: LmTask, i: Int, lang: String): String {
    val o = task.options[i]
    return if (o.isEmpty()) LmUi.none[lang] else o.joinToString("+") { "${'A' + it}" }
}

@Composable
private fun LiquidMazePlay(task: LmTask, restored: Saved?, lang: String, onSave: (String) -> Unit, onNext: () -> Unit) {
    val game = remember(task) { restored?.let { LiquidMazeGame.restore(task, it.game) } ?: LiquidMazeGame(task) }
    val playback = remember(task) { LmPlayback(task, LiquidMazeSolver.solve(task)) }
    val sfx = LocalUiFeedback.current as? SoundEffectsController
    var state by remember(game) { mutableStateOf(game.state) }
    var hintsUsed by remember(game) { mutableIntStateOf(game.hintsUsed) }
    var attemptsLeft by remember(game) { mutableIntStateOf(game.attemptsLeft) }
    var status by remember(game) { mutableStateOf(game.status) }
    var message by remember(game) { mutableStateOf<String?>(null) }
    var progress by remember(game) { mutableFloatStateOf(0f) }
    var playNonce by remember(game) { mutableIntStateOf(0) }
    var xp by remember(game) { mutableIntStateOf(GearTestLedger.amount(task.ref.taskId)) }

    // Choosing an answer only stops a running replay; nothing says whether the choice is right.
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
        if (HintPolicy.left(game.hintsUsed) <= 0) { message = LmUi.noHints[lang]; return }
        val action = game.hint() ?: return
        message = when (action) {
            is LmAction.Strike -> "${LmUi.hintStrike[lang]} (${optionLabel(task, action.option, lang)})"
            is LmAction.Choose -> "${LmUi.hintChoose[lang]} ${optionLabel(task, action.option, lang)}"
            else -> LmUi.hintCheck[lang]
        }
        sync()
    }

    fun check() {
        if (state.choice < 0) { message = LmUi.pick[lang]; return }
        when (game.check()) {
            LmVerdict.SOLVED -> { message = null; sync(false); playNonce++ }
            LmVerdict.WRONG -> { sfx?.play(Sfx.WRONG); message = LmUi.wrong[lang]; sync(false); playNonce++ }
            LmVerdict.LOST -> { sfx?.play(Sfx.WRONG); message = null; sync(false); playNonce++ }
            LmVerdict.UNCHANGED -> { sfx?.play(Sfx.WRONG); message = LmUi.unchanged[lang]; sync(false) }
            LmVerdict.LOCKED -> Unit
        }
    }

    val locked = status != LmStatus.PLAYING

    // The computed result plays once per check.
    LaunchedEffect(playNonce) {
        if (playNonce == 0) return@LaunchedEffect
        val total = playback.seconds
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
            LmStatus.SOLVED -> {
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
            LmStatus.LOST -> { delay(3200); onNext() }
            LmStatus.PLAYING -> Unit
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        val ink = MaterialTheme.colorScheme.onBackground
        for (i in 0 until LiquidMazeGame.MAX_ATTEMPTS) Text("\u2665", fontSize = 20.sp, color = if (i < attemptsLeft) MaterialTheme.colorScheme.error else ink.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 2.dp))
        Text(stringResource(R.string.k3_tries), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.75f), modifier = Modifier.padding(start = 6.dp))
    }
    if (status == LmStatus.LOST) {
        Text(stringResource(R.string.k3_lost), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    if (status != LmStatus.SOLVED) {
        Card {
            Text(LmUi.condition[lang], style = LogicMixTokens.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(LmUi.sub[lang], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
    LiquidMazeBoard(task, playback, { progress }, LmUi.board[lang], LmText(LmUi.unit[lang], LmUi.rate[lang], LmUi.source[lang], LmUi.plug[lang]), LmUi.reset[lang])
    Text(LmUi.zoomHint[lang], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    if (status == LmStatus.SOLVED) {
        Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(LmUi.solved[lang], style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            XpLine(xp)
            Text(LmUi.testXp[lang], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        ActionButton(stringResource(R.string.ws_next_level), { onNext() }, filled = true)
    } else {
        task.options.indices.chunked(5).forEach { row ->
            GameToolRow(row.map { i ->
                GameTool(optionLabel(task, i, lang), { if (game.choose(i)) { message = null; sync() } }, enabled = !locked && i !in state.struck, selected = state.choice == i)
            })
        }
        GameToolRow(listOf(GameTool("${LmUi.undoFree[lang]} ${HintPolicy.left(hintsUsed)}", { requestHint() }, enabled = !locked)))
        ActionButton(LmUi.check[lang], { check() }, filled = false, enabled = !locked)
        message?.let { InfoNote(it) }
    }
    InfoNote("${task.ref.taskId} · seed ${task.ref.seed} · gen v${task.ref.generatorVersion}")
}
