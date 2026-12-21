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
    val title = loc("Hydraulic Mechanisms", "Гідравлічні механізми", "Гидравлические механизмы", "Meccanismi idraulici", "Mecanismos hidráulicos", "Hydraulische Mechanismen", "Mécanismes hydrauliques")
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
    val idleChoice = loc("Work out the answer from the numbers, pick it and press Check.", "Обчисліть відповідь за числами, оберіть її й натисніть «Перевірити».", "Вычислите ответ по числам, выберите его и нажмите «Проверить».", "Calcola la risposta dai numeri, sceglila e premi «Verifica».", "Calcula la respuesta con los números, elígela y pulsa «Comprobar».", "Rechne die Antwort aus den Zahlen, wähle sie und drücke «Prüfen».", "Calculez la réponse avec les nombres, choisissez-la et appuyez sur « Vérifier ».")
    val idleDrives = loc("Set each drive: valve closed or a pressure. Lift what must be lifted, keep the rest still, then press Check.", "Налаштуйте кожен привід: клапан закритий або тиск. Підніміть що потрібно, решту залиште, потім натисніть «Перевірити».", "Настройте каждый привод: клапан закрыт или давление. Поднимите что нужно, остальное оставьте, затем нажмите «Проверить».", "Imposta ogni azionamento: valvola chiusa o una pressione. Solleva ciò che serve, lascia fermo il resto, poi premi «Verifica».", "Ajusta cada accionamiento: válvula cerrada o una presión. Levanta lo necesario, deja quieto el resto y pulsa «Comprobar».", "Stelle jeden Antrieb ein: Ventil zu oder ein Druck. Hebe, was gehoben werden muss, lass den Rest stehen und drücke «Prüfen».", "Réglez chaque vérin : vanne fermée ou une pression. Levez ce qu'il faut, laissez le reste, puis appuyez sur « Vérifier ».")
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
    HydraulicBoard(task, state, { progress }, HydUi.board[lang], HydUi.closed[lang])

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
        } else {
            for (d in task.drives.indices) {
                val mode = state.modes.getOrElse(d) { 0 }
                GameToolRow(
                    (0..task.pressures.size).map { m ->
                        val text = if (m == 0) "${'A' + d} ✕" else "${'A' + d} ${task.pressures[m - 1].label()}"
                        GameTool(text, { if (game.setDrive(d, m)) { message = null; sync() } }, enabled = !locked, selected = mode == m)
                    },
                )
            }
        }
        GameToolRow(
            listOf(
                GameTool(HydUi.undo[lang], { if (game.undo()) { message = null; sync() } }, enabled = game.canUndo),
                GameTool("${HydUi.hint[lang]} ${HintPolicy.left(hintsUsed)}", { requestHint() }, enabled = !locked),
            ),
        )
        ActionButton(HydUi.check[lang], { check() }, filled = false, enabled = !locked)
        InfoNote(message ?: if (task.kind.isChoice) HydUi.idleChoice[lang] else HydUi.idleDrives[lang])
    }
    InfoNote("${task.ref.taskId} · seed ${task.ref.seed} · gen v${task.ref.generatorVersion}")
}
