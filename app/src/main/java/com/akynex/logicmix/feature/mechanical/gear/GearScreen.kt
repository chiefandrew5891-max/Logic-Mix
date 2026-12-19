package com.akynex.logicmix.feature.mechanical.gear

import androidx.compose.foundation.layout.Column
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
import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.hint.HintRequest
import com.akynex.logicmix.domain.mechanical.MechanicalMoveResult
import com.akynex.logicmix.domain.mechanical.MechanicalOutcome
import com.akynex.logicmix.domain.mechanical.MechanicalSession
import com.akynex.logicmix.domain.mechanical.MechanicalSnapshot
import com.akynex.logicmix.domain.mechanical.gear.GearAction
import com.akynex.logicmix.domain.mechanical.gear.GearCatalog
import com.akynex.logicmix.domain.mechanical.gear.GearGenerator
import com.akynex.logicmix.domain.mechanical.gear.GearMechanism
import com.akynex.logicmix.domain.mechanical.gear.GearPhysics
import com.akynex.logicmix.domain.mechanical.gear.GearPuzzle
import com.akynex.logicmix.domain.mechanical.gear.GearStateCodec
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
    val solved = loc("Solved! All targets turn as required.", "Розв'язано! Усі цілі обертаються як потрібно.", "Решено! Все цели вращаются как нужно.", "Risolto! Tutti gli obiettivi girano come richiesto.", "¡Resuelto! Todos los objetivos giran como se pide.", "Gelöst! Alle Ziele drehen sich wie verlangt.", "Résolu ! Toutes les cibles tournent comme demandé.")
    val noHints = loc("No hints left.", "Підказок не залишилось.", "Подсказки закончились.", "Nessun indizio rimasto.", "No quedan pistas.", "Keine Tipps mehr.", "Plus d'indices.")
    val hintStart = loc("Everything is in place: press Run.", "Усе на місці: натисніть «Пуск».", "Всё на месте: нажмите «Пуск».", "Tutto è a posto: premi «Avvia».", "Todo está en su sitio: pulsa «Iniciar».", "Alles sitzt: drücke «Start».", "Tout est en place : appuyez sur « Lancer ».")
    val hintRemove = loc("Take off the highlighted gear: it blocks the solution.", "Зніміть виділену шестерню: вона заважає розв'язку.", "Снимите выделенную шестерёнку: она мешает решению.", "Rimuovi l'ingranaggio evidenziato: blocca la soluzione.", "Quita el engranaje resaltado: bloquea la solución.", "Nimm das markierte Zahnrad ab: es blockiert die Lösung.", "Retirez l'engrenage surligné : il bloque la solution.")
    val hintPlace = loc("Put the gear with {z} teeth on the highlighted axle.", "Поставте шестерню з {z} зубцями на виділену вісь.", "Поставьте шестерёнку с {z} зубьями на выделенную ось.", "Metti l'ingranaggio da {z} denti sull'asse evidenziato.", "Pon el engranaje de {z} dientes en el eje resaltado.", "Setze das Zahnrad mit {z} Zähnen auf die markierte Achse.", "Placez l'engrenage de {z} dents sur l'axe surligné.")
    val running = loc("Running. Rearranging stops the mechanism.", "Працює. Зміна деталей зупиняє механізм.", "Работает. Перестановка деталей останавливает механизм.", "In funzione. Spostare i pezzi ferma il meccanismo.", "En marcha. Mover piezas detiene el mecanismo.", "Läuft. Umbauen stoppt den Mechanismus.", "En marche. Déplacer une pièce arrête le mécanisme.")
    val idle = loc("Place gears, then press Run.", "Розставте шестерні та натисніть «Пуск».", "Расставьте шестерёнки и нажмите «Пуск».", "Posiziona gli ingranaggi e premi «Avvia».", "Coloca los engranajes y pulsa «Iniciar».", "Setze Zahnräder ein und drücke «Start».", "Placez les engrenages puis appuyez sur « Lancer ».")
}

private class Saved(val taskId: String, val state: String, val hints: Int)

/** Debug Test Mode screen of Gear Mechanism: picks D1-D5, one of five curated tasks or a freshly generated local one. */
@Composable
fun GearMechanismRoute(onBack: () -> Unit) {
    val lang = currentAppLanguageTag()
    var difficulty by rememberSaveable { mutableStateOf(1) }
    var index by rememberSaveable { mutableStateOf(0) }
    var freshSeed by rememberSaveable { mutableStateOf(-1L) }
    var savedTaskId by rememberSaveable { mutableStateOf("") }
    var savedState by rememberSaveable { mutableStateOf("") }
    var savedHints by rememberSaveable { mutableStateOf(0) }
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
                val restored = if (savedTaskId == current.ref.taskId) Saved(savedTaskId, savedState, savedHints) else null
                GearPlay(current, restored, lang) { s -> savedTaskId = current.ref.taskId; savedState = s.state; savedHints = s.hintsUsed }
            }
        }
    }
}

@Composable
private fun GearPlay(task: GearTask, restored: Saved?, lang: String, onSnapshot: (MechanicalSnapshot) -> Unit) {
    val session = remember(task) {
        val snap = restored?.let { MechanicalSnapshot(task.ref, GearStateCodec.version, it.state, it.hints, 0) }
        (snap?.let { MechanicalSession.restore(GearPuzzle, GearStateCodec, task, it) })
            ?: MechanicalSession(GearPuzzle, GearStateCodec, task.ref, task)
    }
    var state by remember(session) { mutableStateOf(session.state) }
    var hintsUsed by remember(session) { mutableIntStateOf(session.hintsUsed) }
    var selected by remember(session) { mutableStateOf<String?>(null) }
    var hint by remember(session) { mutableStateOf<GearAction?>(null) }
    var message by remember(session) { mutableStateOf<String?>(null) }
    var flash by remember(session) { mutableStateOf<GearFlash?>(null) }
    var flashToken by remember(session) { mutableIntStateOf(0) }
    var time by remember(session) { mutableFloatStateOf(0f) }
    var showWin by remember(session) { mutableStateOf(false) }

    fun sync() {
        state = session.state
        hintsUsed = session.hintsUsed
        onSnapshot(session.snapshot())
    }

    fun reject(axleId: Int) {
        flash = GearFlash(axleId, ++flashToken)
        message = GearUi.refused[lang]
    }

    fun tryPlace(pieceId: String, axleId: Int): Boolean {
        val st = session.state
        if (session.outcome != MechanicalOutcome.IN_PROGRESS) return false
        if (!GearPhysics.canPlace(task, st.placed - axleId, pieceId, axleId)) { reject(axleId); return false }
        if (axleId in st.placed) session.perform(GearAction.Remove(axleId))
        val ok = session.perform(GearAction.Place(pieceId, axleId)) == MechanicalMoveResult.APPLIED
        if (ok) { selected = null; hint = null; message = null }
        sync()
        return ok
    }

    fun requestHint() {
        if (session.outcome != MechanicalOutcome.IN_PROGRESS) return
        if (HintPolicy.left(session.hintsUsed) <= 0) { message = GearUi.noHints[lang]; return }
        if (!HintPermit.Local.allow(HintRequest(task.ref.taskId, session.hintsUsed + 1))) return
        val action = session.useHint()
        hint = action
        message = when (action) {
            is GearAction.Place -> GearUi.hintPlace[lang].replace("{z}", task.piece(action.pieceId)?.rims?.joinToString("/") { it.teeth.toString() } ?: "?")
            is GearAction.Remove -> GearUi.hintRemove[lang]
            GearAction.Start -> GearUi.hintStart[lang]
            else -> null
        }
        sync()
    }

    val running = state.running
    val won = GearPuzzle.outcome(task, state) == MechanicalOutcome.WON

    // Time-driven rotation: only while running; the loop ends when the screen leaves or the mechanism stops.
    LaunchedEffect(session, running) {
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
    LaunchedEffect(won) { if (won) { delay(1200); showWin = true } else showWin = false }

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
    GearBoard(
        task = task,
        placed = state.placed,
        selected = selected,
        hint = hint,
        flash = flash,
        timeSec = { time },
        description = GearUi.board[lang],
        onSelect = { selected = it },
        onTryPlace = { p, a -> tryPlace(p, a) },
        onRemove = { a ->
            if (session.perform(GearAction.Remove(a)) == MechanicalMoveResult.APPLIED) { hint = null; message = null }
            sync()
        },
    )
    val hintsLeft = HintPolicy.left(hintsUsed)
    GameToolRow(
        listOf(
            GameTool(if (running) GearUi.stop[lang] else GearUi.run[lang], {
                val r = session.perform(if (running) GearAction.Stop else GearAction.Start)
                if (r == MechanicalMoveResult.APPLIED) { hint = null; message = null }
                sync()
            }, enabled = !won && (running || state.placed.isNotEmpty()), selected = running),
            GameTool(GearUi.undo[lang], {
                if (session.undo()) { selected = null; hint = null; message = null }
                sync()
            }, enabled = session.canUndo && !won),
            GameTool("${GearUi.hint[lang]} $hintsLeft", { requestHint() }, enabled = !won),
        ),
    )
    val note = when {
        showWin -> GearUi.solved[lang]
        message != null -> message
        running -> GearUi.running[lang]
        else -> GearUi.idle[lang]
    }
    InfoNote(note ?: "")
    InfoNote("${task.ref.taskId} · seed ${task.ref.seed} · gen v${task.ref.generatorVersion}")
}
