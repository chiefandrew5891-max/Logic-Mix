package com.akynex.logicmix.feature.mechanical.gear

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.audio.LocalUiFeedback
import com.akynex.logicmix.core.audio.Sfx
import com.akynex.logicmix.core.audio.SoundEffectsController
import com.akynex.logicmix.core.designsystem.XpLine
import com.akynex.logicmix.domain.mechanical.gear.GearGame
import com.akynex.logicmix.domain.mechanical.gear.GearStatus
import com.akynex.logicmix.domain.mechanical.gear.GearTestLedger
import com.akynex.logicmix.domain.mechanical.gear.GearVerdict
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.akynex.logicmix.core.designsystem.CategoryScaffold
import com.akynex.logicmix.core.designsystem.GameHeader
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.HelpSpec
import com.akynex.logicmix.core.designsystem.InfoNote
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.core.help.currentAppLanguageTag
import com.akynex.logicmix.domain.help.loc
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.mechanical.gear.GearAction
import com.akynex.logicmix.domain.mechanical.gear.GearCatalog
import com.akynex.logicmix.domain.mechanical.gear.GearGenerator
import com.akynex.logicmix.domain.mechanical.gear.GearMechanism
import com.akynex.logicmix.domain.mechanical.gear.GearTask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private object GearUi {
    val title = loc("Gear Mechanism", "Механізм шестерень", "Механизм шестерёнок", "Meccanismo a ingranaggi", "Mecanismo de engranajes", "Zahnradmechanismus", "Mécanisme à engrenages")
    val testNote = loc("Test Mode (debug): progress is not saved", "Тестовий режим (debug): прогрес не зберігається", "Тестовый режим (debug): прогресс не сохраняется", "Modalità test (debug): il progresso non viene salvato", "Modo de prueba (debug): el progreso no se guarda", "Testmodus (Debug): Fortschritt wird nicht gespeichert", "Mode test (debug) : la progression n'est pas enregistrée")
    val run = loc("Run", "Пуск", "Пуск", "Avvia", "Iniciar", "Start", "Lancer")
    val stop = loc("Stop", "Стоп", "Стоп", "Ferma", "Parar", "Stopp", "Arrêter")
    val undo = loc("Undo", "Скасувати", "Отменить", "Annulla", "Deshacer", "Zurück", "Annuler")
    val hint = loc("Hint", "Підказка", "Подсказка", "Indizio", "Pista", "Tipp", "Indice")
    val newTask = loc("New", "Нове", "Новое", "Nuovo", "Nuevo", "Neu", "Nouveau")
    val loading = loc("Generating…", "Генерація…", "Генерация…", "Generazione…", "Generando…", "Erzeugung…", "Génération…")
    val target = loc("Target", "Ціль", "Цель", "Obiettivo", "Objetivo", "Ziel", "Cible")
    val board = loc("Gear field and inventory", "Поле шестерень та інвентар", "Поле шестерёнок и инвентарь", "Campo degli ingranaggi e inventario", "Campo de engranajes e inventario", "Zahnradfeld und Inventar", "Plateau d'engrenages et inventaire")
    val refused = loc("This gear does not fit here.", "Ця шестерня тут не підходить.", "Эта шестерёнка здесь не подходит.", "Questo ingranaggio non va qui.", "Este engranaje no encaja aquí.", "Dieses Zahnrad passt hier nicht.", "Cet engrenage ne convient pas ici.")
    val solved = loc("All targets turn as required.", "Усі цілі обертаються як потрібно.", "Все цели вращаются как нужно.", "Tutti gli obiettivi girano come richiesto.", "Todos los objetivos giran como se pide.", "Alle Ziele drehen sich wie verlangt.", "Toutes les cibles tournent comme demandé.")
    val noHints = loc("No hints left.", "Підказок не залишилось.", "Подсказки закончились.", "Nessun indizio rimasto.", "No quedan pistas.", "Keine Tipps mehr.", "Plus d'indices.")
    val hintStart = loc("Everything is in place: press Check.", "Усе на місці: натисніть «Перевірити».", "Всё на месте: нажмите «Проверить».", "Tutto è a posto: premi «Verifica».", "Todo está en su sitio: pulsa «Comprobar».", "Alles sitzt: drücke «Prüfen».", "Tout est en place : appuyez sur « Vérifier ».")
    val check = loc("Check", "Перевірити", "Проверить", "Verifica", "Comprobar", "Prüfen", "Vérifier")
    val part = loc("Part", "Деталь", "Деталь", "Pezzo", "Pieza", "Teil", "Pièce")
    val wrong = loc("Not quite. The mechanism does not meet the targets: rearrange it.", "Не зовсім. Механізм не відповідає цілям: перебудуйте його.", "Не совсем. Механизм не соответствует целям: перестройте его.", "Non ancora. Il meccanismo non rispetta gli obiettivi: riorganizzalo.", "Aún no. El mecanismo no cumple los objetivos: reorganízalo.", "Noch nicht. Der Mechanismus erfüllt die Ziele nicht: baue ihn um.", "Pas encore. Le mécanisme ne remplit pas les objectifs : modifiez-le.")
    val unchanged = loc("Change the mechanism before checking again.", "Змініть механізм перед повторною перевіркою.", "Измените механизм перед повторной проверкой.", "Modifica il meccanismo prima di verificare di nuovo.", "Cambia el mecanismo antes de volver a comprobar.", "Ändere den Mechanismus, bevor du erneut prüfst.", "Modifiez le mécanisme avant de vérifier à nouveau.")
    val testXp = loc("Test XP — real progress is not changed", "Тестові XP — реальний прогрес не змінюється", "Тестовый XP — реальный прогресс не меняется", "XP di test — il progresso reale non cambia", "XP de prueba — el progreso real no cambia", "Test-XP — der echte Fortschritt bleibt unverändert", "XP de test — la progression réelle ne change pas")
    val hintRemove = loc("Take off the highlighted gear: it blocks the solution.", "Зніміть виділену шестерню: вона заважає розв'язку.", "Снимите выделенную шестерёнку: она мешает решению.", "Rimuovi l'ingranaggio evidenziato: blocca la soluzione.", "Quita el engranaje resaltado: bloquea la solución.", "Nimm das markierte Zahnrad ab: es blockiert die Lösung.", "Retirez l'engrenage surligné : il bloque la solution.")
    val hintPlace = loc("Put the gear with {z} teeth on the highlighted axle.", "Поставте шестерню з {z} зубцями на виділену вісь.", "Поставьте шестерёнку с {z} зубьями на выделенную ось.", "Metti l'ingranaggio da {z} denti sull'asse evidenziato.", "Pon el engranaje de {z} dientes en el eje resaltado.", "Setze das Zahnrad mit {z} Zähnen auf die markierte Achse.", "Placez l'engrenage de {z} dents sur l'axe surligné.")
    val running = loc("Running. Rearranging stops the mechanism.", "Працює. Зміна деталей зупиняє механізм.", "Работает. Перестановка деталей останавливает механизм.", "In funzione. Spostare i pezzi ferma il meccanismo.", "En marcha. Mover piezas detiene el mecanismo.", "Läuft. Umbauen stoppt den Mechanismus.", "En marche. Déplacer une pièce arrête le mécanisme.")
    val idle = loc("Place gears, try them with Run, then press Check.", "Розставте шестерні, випробуйте «Пуск» і натисніть «Перевірити».", "Расставьте шестерёнки, попробуйте «Пуск» и нажмите «Проверить».", "Posiziona gli ingranaggi, prova con «Avvia» e premi «Verifica».", "Coloca los engranajes, prueba con «Iniciar» y pulsa «Comprobar».", "Setze Zahnräder ein, probiere «Start» und drücke «Prüfen».", "Placez les engrenages, essayez « Lancer » puis appuyez sur « Vérifier ».")
}

private class Saved(val taskId: String, val game: String)

/** Debug Test Mode screen of Gear Mechanism: picks D1-D5, one of five curated tasks or a freshly generated local one. */
@Composable
fun GearMechanismRoute(onBack: () -> Unit) {
    val lang = currentAppLanguageTag()
    var difficulty by rememberSaveable { mutableStateOf(1) }
    var index by rememberSaveable { mutableStateOf(0) }
    var freshSeed by rememberSaveable { mutableStateOf(-1L) }
    var savedTaskId by rememberSaveable { mutableStateOf("") }
    var savedGame by rememberSaveable { mutableStateOf("") }
    var restartNonce by remember { mutableIntStateOf(0) }
    var task by remember { mutableStateOf<GearTask?>(null) }

    // Generation and solving run off the UI thread.
    LaunchedEffect(difficulty, index, freshSeed) {
        task = null
        task = withContext(Dispatchers.Default) {
            if (freshSeed >= 0) GearGenerator.generate(difficulty, freshSeed) else GearCatalog.task(difficulty, index)
        }
    }

    CategoryScaffold {
        val current = task
        GameHeader(
            title = GearUi.title[lang],
            onBack = onBack,
            subtitle = current?.ref?.let { "D${it.difficulty}" },
            onRestart = { savedTaskId = ""; restartNonce++ },
            help = HelpSpec(GearMechanism.ID, persist = false),
        )
        InfoNote(GearUi.testNote[lang])
        GameToolRow((1..5).map { d -> GameTool("D$d", { difficulty = d; freshSeed = -1L; index = 0 }, selected = d == difficulty) })
        GameToolRow(
            (0 until 5).map { i -> GameTool("${i + 1}", { index = i; freshSeed = -1L }, selected = freshSeed < 0 && i == index) } +
                GameTool(GearUi.newTask[lang], { freshSeed = System.nanoTime() and 0xFFFFFFL }, selected = freshSeed >= 0),
        )
        if (current == null) {
            InfoNote(GearUi.loading[lang])
        } else {
            key(current.ref.taskId, restartNonce) {
                val restored = if (savedTaskId == current.ref.taskId) Saved(savedTaskId, savedGame) else null
                GearPlay(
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
private fun GearPlay(task: GearTask, restored: Saved?, lang: String, onSave: (String) -> Unit, onNext: () -> Unit) {
    val game = remember(task) { restored?.let { GearGame.restore(task, it.game) } ?: GearGame(task) }
    val sfx = LocalUiFeedback.current as? SoundEffectsController
    var state by remember(game) { mutableStateOf(game.state) }
    var hintsUsed by remember(game) { mutableIntStateOf(game.hintsUsed) }
    var attemptsLeft by remember(game) { mutableIntStateOf(game.attemptsLeft) }
    var status by remember(game) { mutableStateOf(game.status) }
    var selected by remember(game) { mutableStateOf<String?>(null) }
    var hint by remember(game) { mutableStateOf<GearAction?>(null) }
    var message by remember(game) { mutableStateOf<String?>(null) }
    var flash by remember(game) { mutableStateOf<GearFlash?>(null) }
    var flashToken by remember(game) { mutableIntStateOf(0) }
    var time by remember(game) { mutableFloatStateOf(0f) }
    var xp by remember(game) { mutableIntStateOf(GearTestLedger.amount(task.ref.taskId)) }

    fun sync() {
        state = game.state
        hintsUsed = game.hintsUsed
        attemptsLeft = game.attemptsLeft
        status = game.status
        onSave(game.save())
    }

    fun reject(axleId: Int) {
        flash = GearFlash(axleId, ++flashToken)
        message = GearUi.refused[lang]
    }

    fun tryPlace(pieceId: String, axleId: Int): Boolean {
        if (game.locked) return false
        if (!game.place(pieceId, axleId)) { reject(axleId); return false }
        selected = null; hint = null; message = null
        sync()
        return true
    }

    fun requestHint() {
        if (game.locked) return
        if (HintPolicy.left(game.hintsUsed) <= 0) { message = GearUi.noHints[lang]; return }
        val action = game.hint() ?: return
        hint = action
        message = when (action) {
            is GearAction.Place -> {
                val letter = 'A' + task.inventory.indexOfFirst { it.id == action.pieceId }
                "${GearUi.part[lang]} $letter: " + GearUi.hintPlace[lang].replace("{z}", task.piece(action.pieceId)?.rims?.joinToString("/") { it.teeth.toString() } ?: "?")
            }
            is GearAction.Remove -> GearUi.hintRemove[lang]
            GearAction.Check -> GearUi.hintStart[lang]
            else -> null
        }
        sync()
    }

    fun check() {
        when (game.check()) {
            GearVerdict.SOLVED -> { selected = null; hint = null; message = null }
            GearVerdict.WRONG -> { sfx?.play(Sfx.WRONG); hint = null; message = GearUi.wrong[lang] }
            GearVerdict.LOST -> { sfx?.play(Sfx.WRONG); hint = null; message = null }
            GearVerdict.UNCHANGED -> message = GearUi.unchanged[lang]
            else -> Unit
        }
        sync()
    }

    val running = state.running
    val locked = status != GearStatus.PLAYING

    // Time-driven rotation: only while running; the loop ends when the screen leaves or the mechanism stops.
    LaunchedEffect(game, running) {
        if (running) {
            var last = androidx.compose.runtime.withFrameNanos { it }
            while (true) {
                val now = androidx.compose.runtime.withFrameNanos { it }
                time += ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = now
            }
        }
    }
    LaunchedEffect(flash) { if (flash != null) { delay(700); flash = null } }
    // Result is recorded once per task: the ledger pays a task id only the first time, so a recreated screen cannot repeat it.
    LaunchedEffect(status) {
        when (status) {
            GearStatus.SOLVED -> {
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
            GearStatus.LOST -> { delay(1400); onNext() }
            GearStatus.PLAYING -> Unit
        }
    }

    Column(Modifier.fillMaxWidth()) {
        task.targets.forEachIndexed { i, spec ->
            val dir = when (spec.direction) { 1 -> " ↻"; -1 -> " ↺"; else -> "" }
            val ratio = spec.ratio?.let { " ×$it" } ?: ""
            Text(
                "${GearUi.target[lang]} ${i + 1}:$dir$ratio",
                style = LogicMixTokens.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        val ink = MaterialTheme.colorScheme.onBackground
        for (i in 0 until GearGame.MAX_ATTEMPTS) Text("\u2665", fontSize = 20.sp, color = if (i < attemptsLeft) MaterialTheme.colorScheme.error else ink.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 2.dp))
        Text(stringResource(R.string.k3_tries), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.75f), modifier = Modifier.padding(start = 6.dp))
    }
    if (status == GearStatus.LOST) {
        Text(stringResource(R.string.k3_lost), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    GearBoard(
        task = task,
        placed = state.placed,
        selected = selected,
        hint = hint,
        flash = flash,
        timeSec = { time },
        description = GearUi.board[lang],
        locked = locked,
        onSelect = { selected = it },
        onTryPlace = { p, a -> tryPlace(p, a) },
        onRemove = { a ->
            if (game.remove(a)) { hint = null; message = null }
            sync()
        },
    )
    if (status == GearStatus.SOLVED) {
        Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(GearUi.solved[lang], style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            XpLine(xp)
            Text(GearUi.testXp[lang], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        ActionButton(stringResource(R.string.ws_next_level), { onNext() }, filled = true)
    } else {
        val hintsLeft = HintPolicy.left(hintsUsed)
        GameToolRow(
            listOf(
                GameTool(if (running) GearUi.stop[lang] else GearUi.run[lang], {
                    if (if (running) game.stop() else game.run()) { hint = null; message = null }
                    sync()
                }, enabled = !locked && (running || state.placed.isNotEmpty()), selected = running),
                GameTool(GearUi.undo[lang], {
                    if (game.undo()) { selected = null; hint = null; message = null }
                    sync()
                }, enabled = game.canUndo),
                GameTool("${GearUi.hint[lang]} $hintsLeft", { requestHint() }, enabled = !locked),
            ),
        )
        ActionButton(GearUi.check[lang], { check() }, filled = false, enabled = !locked && state.placed.isNotEmpty())
        InfoNote(message ?: if (running) GearUi.running[lang] else GearUi.idle[lang])
    }
    InfoNote("${task.ref.taskId} · seed ${task.ref.seed} · gen v${task.ref.generatorVersion}")
}
