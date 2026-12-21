package com.akynex.logicmix.feature.mechanical.lever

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
import com.akynex.logicmix.core.designsystem.TaskCondition
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.core.designsystem.XpLine
import com.akynex.logicmix.core.help.currentAppLanguageTag
import com.akynex.logicmix.domain.help.loc
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.mechanical.gear.GearTestLedger
import com.akynex.logicmix.domain.mechanical.lever.LeverAction
import com.akynex.logicmix.domain.mechanical.lever.LeverCatalog
import com.akynex.logicmix.domain.mechanical.lever.LeverGame
import com.akynex.logicmix.domain.mechanical.lever.LeverGenerator
import com.akynex.logicmix.domain.mechanical.lever.LeverMechanism
import com.akynex.logicmix.domain.mechanical.lever.LeverStatus
import com.akynex.logicmix.domain.mechanical.lever.LeverTask
import com.akynex.logicmix.domain.mechanical.lever.LeverVerdict
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private object LeverUi {
    val title = loc("Lever Logic", "Система важелів", "Система рычагов", "Sistema di leve", "Sistema de palancas", "Hebelsystem", "Système de leviers")
    val testNote = loc("Test Mode (debug): progress is not saved", "Тестовий режим (debug): прогрес не зберігається", "Тестовый режим (debug): прогресс не сохраняется", "Modalità test (debug): il progresso non viene salvato", "Modo de prueba (debug): el progreso no se guarda", "Testmodus (Debug): Fortschritt wird nicht gespeichert", "Mode test (debug) : la progression n'est pas enregistrée")
    val undo = loc("Undo", "Скасувати", "Отменить", "Annulla", "Deshacer", "Zurück", "Annuler")
    val hint = loc("Hint", "Підказка", "Подсказка", "Indizio", "Pista", "Tipp", "Indice")
    val newTask = loc("New", "Нове", "Новое", "Nuovo", "Nuevo", "Neu", "Nouveau")
    val loading = loc("Generating…", "Генерація…", "Генерация…", "Generazione…", "Generando…", "Erzeugung…", "Génération…")
    val board = loc("Lever field and inventory", "Поле важелів та інвентар", "Поле рычагов и инвентарь", "Campo delle leve e inventario", "Campo de palancas e inventario", "Hebelfeld und Inventar", "Plateau de leviers et inventaire")
    val solved = loc("Every lever is in balance.", "Усі важелі в рівновазі.", "Все рычаги в равновесии.", "Tutte le leve sono in equilibrio.", "Todas las palancas están en equilibrio.", "Alle Hebel sind im Gleichgewicht.", "Tous les leviers sont en équilibre.")
    val noHints = loc("No hints left.", "Підказок не залишилось.", "Подсказки закончились.", "Nessun indizio rimasto.", "No quedan pistas.", "Keine Tipps mehr.", "Plus d'indices.")
    val hintCheck = loc("Everything is in place: press Check.", "Усе на місці: натисніть «Перевірити».", "Всё на месте: нажмите «Проверить».", "Tutto è a posto: premi «Verifica».", "Todo está en su sitio: pulsa «Comprobar».", "Alles sitzt: drücke «Prüfen».", "Tout est en place : appuyez sur « Vérifier ».")
    val check = loc("Check", "Перевірити", "Проверить", "Verifica", "Comprobar", "Prüfen", "Vérifier")
    val part = loc("Weight", "Вантаж", "Груз", "Peso", "Peso", "Gewicht", "Poids")
    val wrong = loc("Not quite. Some lever is not in balance: rearrange the weights.", "Не зовсім. Якийсь важіль не в рівновазі: перекладіть вантажі.", "Не совсем. Какой-то рычаг не в равновесии: переставьте грузы.", "Non ancora. Qualche leva non è in equilibrio: riorganizza i pesi.", "Aún no. Alguna palanca no está en equilibrio: reorganiza los pesos.", "Noch nicht. Ein Hebel ist nicht im Gleichgewicht: ordne die Gewichte um.", "Pas encore. Un levier n'est pas en équilibre : déplacez les poids.")
    val unchanged = loc("Change something before checking again.", "Щось змініть перед повторною перевіркою.", "Что-то измените перед повторной проверкой.", "Cambia qualcosa prima di verificare di nuovo.", "Cambia algo antes de volver a comprobar.", "Ändere etwas, bevor du erneut prüfst.", "Modifiez quelque chose avant de vérifier à nouveau.")
    val testXp = loc("Test XP — real progress is not changed", "Тестові XP — реальний прогрес не змінюється", "Тестовый XP — реальный прогресс не меняется", "XP di test — il progresso reale non cambia", "XP de prueba — el progreso real no cambia", "Test-XP — der echte Fortschritt bleibt unverändert", "XP de test — la progression réelle ne change pas")
    val hintRemove = loc("Take off the highlighted weight: it blocks the solution.", "Зніміть виділений вантаж: він заважає розв'язку.", "Снимите выделенный груз: он мешает решению.", "Rimuovi il peso evidenziato: blocca la soluzione.", "Quita el peso resaltado: bloquea la solución.", "Nimm das markierte Gewicht ab: es blockiert die Lösung.", "Retirez le poids surligné : il bloque la solution.")
    val hintPlace = loc("hangs on the highlighted mark.", "слід повісити на виділену позначку.", "нужно повесить на выделенную отметку.", "va appeso al segno evidenziato.", "va en la marca resaltada.", "gehört an die markierte Stelle.", "va sur le repère surligné.")
    val hintPivot = loc("Move the support to the highlighted position.", "Пересуньте опору на виділену позицію.", "Передвиньте опору на выделенную позицию.", "Sposta il fulcro sulla posizione evidenziata.", "Mueve el fulcro a la posición resaltada.", "Versetze den Drehpunkt auf die markierte Position.", "Déplacez le pivot sur la position surlignée.")
    val idle = loc("Hang weights on the marks and set the supports, then press Check.", "Повісьте вантажі на позначки, виставте опори й натисніть «Перевірити».", "Повесьте грузы на отметки, выставьте опоры и нажмите «Проверить».", "Appendi i pesi ai segni, regola i fulcri e premi «Verifica».", "Cuelga los pesos en las marcas, ajusta los fulcros y pulsa «Comprobar».", "Hänge Gewichte an die Markierungen, stelle die Stützen ein und drücke «Prüfen».", "Accrochez les poids aux repères, réglez les pivots puis appuyez sur « Vérifier ».")
}

private class Saved(val taskId: String, val game: String)

/** Debug Test Mode screen of Lever Logic: picks D1-D5, one of five curated tasks or a freshly generated local one. */
@Composable
fun LeverMechanismRoute(onBack: () -> Unit) {
    val lang = currentAppLanguageTag()
    var difficulty by rememberSaveable { mutableStateOf(1) }
    var index by rememberSaveable { mutableStateOf(0) }
    var freshSeed by rememberSaveable { mutableStateOf(-1L) }
    var savedTaskId by rememberSaveable { mutableStateOf("") }
    var savedGame by rememberSaveable { mutableStateOf("") }
    var restartNonce by remember { mutableIntStateOf(0) }
    var task by remember { mutableStateOf<LeverTask?>(null) }

    // Generation and solving run off the UI thread.
    LaunchedEffect(difficulty, index, freshSeed) {
        task = null
        task = withContext(Dispatchers.Default) {
            if (freshSeed >= 0) LeverGenerator.generate(difficulty, freshSeed) else LeverCatalog.task(difficulty, index)
        }
    }

    CategoryScaffold {
        val current = task
        GameHeader(
            title = LeverUi.title[lang],
            onBack = onBack,
            subtitle = current?.ref?.let { "D${it.difficulty}" },
            onRestart = { savedTaskId = ""; restartNonce++ },
            help = HelpSpec(LeverMechanism.ID, persist = false),
        )
        InfoNote(LeverUi.testNote[lang])
        GameToolRow((1..5).map { d -> GameTool("D$d", { difficulty = d; freshSeed = -1L; index = 0 }, selected = d == difficulty) })
        GameToolRow(
            (0 until LeverCatalog.PER_LEVEL).map { i -> GameTool("${i + 1}", { index = i; freshSeed = -1L }, selected = freshSeed < 0 && i == index) } +
                GameTool(LeverUi.newTask[lang], { freshSeed = System.nanoTime() and 0xFFFFFFL }, selected = freshSeed >= 0),
        )
        if (current == null) {
            InfoNote(LeverUi.loading[lang])
        } else {
            key(current.ref.taskId, restartNonce) {
                val restored = if (savedTaskId == current.ref.taskId) Saved(savedTaskId, savedGame) else null
                LeverPlay(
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
private fun LeverPlay(task: LeverTask, restored: Saved?, lang: String, onSave: (String) -> Unit, onNext: () -> Unit) {
    val game = remember(task) { restored?.let { LeverGame.restore(task, it.game) } ?: LeverGame(task) }
    val sfx = LocalUiFeedback.current as? SoundEffectsController
    var state by remember(game) { mutableStateOf(game.state) }
    var hintsUsed by remember(game) { mutableIntStateOf(game.hintsUsed) }
    var attemptsLeft by remember(game) { mutableIntStateOf(game.attemptsLeft) }
    var status by remember(game) { mutableStateOf(game.status) }
    var selected by remember(game) { mutableStateOf<String?>(null) }
    var hint by remember(game) { mutableStateOf<LeverAction?>(null) }
    var message by remember(game) { mutableStateOf<String?>(null) }
    var time by remember(game) { mutableFloatStateOf(0f) }
    var xp by remember(game) { mutableIntStateOf(GearTestLedger.amount(task.ref.taskId)) }

    fun sync() {
        state = game.state
        hintsUsed = game.hintsUsed
        attemptsLeft = game.attemptsLeft
        status = game.status
        onSave(game.save())
    }

    // Any weight may go on any free mark; an occupied mark is swapped. No sound and no message: nothing says whether it is right.
    fun tryPlace(weightId: String, slotId: Int): Boolean {
        if (game.locked) return false
        if (game.state.placed[slotId] != null) game.remove(slotId)
        if (!game.place(weightId, slotId)) { sync(); return false }
        selected = null; hint = null; message = null
        sync()
        return true
    }

    fun requestHint() {
        if (game.locked) return
        if (HintPolicy.left(game.hintsUsed) <= 0) { message = LeverUi.noHints[lang]; return }
        val action = game.hint() ?: return
        hint = action
        message = when (action) {
            is LeverAction.Place -> {
                val letter = 'A' + task.inventory.indexOfFirst { it.id == action.weightId }
                val mass = task.weight(action.weightId)?.mass
                "${LeverUi.part[lang]} $letter ($mass) ${LeverUi.hintPlace[lang]}"
            }
            is LeverAction.Remove -> LeverUi.hintRemove[lang]
            is LeverAction.MovePivot -> LeverUi.hintPivot[lang]
            LeverAction.Check -> LeverUi.hintCheck[lang]
        }
        sync()
    }

    fun check() {
        when (game.check()) {
            LeverVerdict.SOLVED -> { selected = null; hint = null; message = null }
            LeverVerdict.WRONG -> { sfx?.play(Sfx.WRONG); hint = null; message = LeverUi.wrong[lang] }
            LeverVerdict.LOST -> { sfx?.play(Sfx.WRONG); hint = null; message = null }
            LeverVerdict.UNCHANGED -> { sfx?.play(Sfx.WRONG); hint = null; message = LeverUi.unchanged[lang] }
            LeverVerdict.LOCKED -> Unit
        }
        sync()
    }

    val locked = status != LeverStatus.PLAYING

    // Short settle animation after the win; it ends level and does not run again.
    LaunchedEffect(status) {
        if (status == LeverStatus.SOLVED) {
            var last = withFrameNanos { it }
            time = 0f
            while (time < 2.6f) {
                val now = withFrameNanos { it }
                time += ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = now
            }
        }
    }
    // Paid once per task id by the ledger, so a recreated screen cannot repeat it.
    LaunchedEffect(status) {
        when (status) {
            LeverStatus.SOLVED -> {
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
            LeverStatus.LOST -> { delay(1400); onNext() }
            LeverStatus.PLAYING -> Unit
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        val ink = MaterialTheme.colorScheme.onBackground
        for (i in 0 until LeverGame.MAX_ATTEMPTS) Text("\u2665", fontSize = 20.sp, color = if (i < attemptsLeft) MaterialTheme.colorScheme.error else ink.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 2.dp))
        Text(stringResource(R.string.k3_tries), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.75f), modifier = Modifier.padding(start = 6.dp))
    }
    if (status == LeverStatus.LOST) {
        Text(stringResource(R.string.k3_lost), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    if (status != LeverStatus.SOLVED) TaskCondition(LeverUi.idle[lang])
    LeverBoard(
        task = task,
        state = state,
        selected = selected,
        hint = hint,
        timeSec = { time },
        description = LeverUi.board[lang],
        locked = locked,
        solved = status == LeverStatus.SOLVED,
        onSelect = { selected = it },
        onTryPlace = { w, s -> tryPlace(w, s) },
        onRemove = { s ->
            if (game.remove(s)) { hint = null; message = null }
            sync()
        },
        onMovePivot = { b, x ->
            if (game.movePivot(b, x)) { hint = null; message = null }
            sync()
        },
    )
    if (status == LeverStatus.SOLVED) {
        Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(LeverUi.solved[lang], style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            XpLine(xp)
            Text(LeverUi.testXp[lang], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        ActionButton(stringResource(R.string.ws_next_level), { onNext() }, filled = true)
    } else {
        val hintsLeft = HintPolicy.left(hintsUsed)
        GameToolRow(
            listOf(
                GameTool(LeverUi.undo[lang], {
                    if (game.undo()) { selected = null; hint = null; message = null }
                    sync()
                }, enabled = game.canUndo),
                GameTool("${LeverUi.hint[lang]} $hintsLeft", { requestHint() }, enabled = !locked),
            ),
        )
        ActionButton(LeverUi.check[lang], { check() }, filled = false, enabled = !locked)
        message?.let { InfoNote(it) }
    }
    InfoNote("${task.ref.taskId} · seed ${task.ref.seed} · gen v${task.ref.generatorVersion}")
}
