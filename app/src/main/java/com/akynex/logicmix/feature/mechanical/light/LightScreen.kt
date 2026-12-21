package com.akynex.logicmix.feature.mechanical.light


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
import androidx.compose.ui.platform.LocalContext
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
import com.akynex.logicmix.domain.mechanical.light.GemCut
import com.akynex.logicmix.domain.mechanical.light.GemLibrary
import com.akynex.logicmix.domain.mechanical.light.LightCatalog
import com.akynex.logicmix.domain.mechanical.light.LightGame
import com.akynex.logicmix.domain.mechanical.light.LightGenerator
import com.akynex.logicmix.domain.mechanical.light.LightHint
import com.akynex.logicmix.domain.mechanical.light.LightKind
import com.akynex.logicmix.domain.mechanical.light.LightMechanism
import com.akynex.logicmix.domain.mechanical.light.LightEnvironment
import com.akynex.logicmix.domain.mechanical.light.LightStatus
import com.akynex.logicmix.domain.mechanical.light.LightTask
import com.akynex.logicmix.domain.mechanical.light.LightVerdict
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private object LightUi {
    val title = loc("Light Path", "Шлях світла", "Путь света", "Percorso della luce", "Camino de la luz", "Lichtweg", "Trajet de la lumière")
    val testNote = loc("Test Mode (debug): progress is not saved", "Тестовий режим (debug): прогрес не зберігається", "Тестовый режим (debug): прогресс не сохраняется", "Modalità test (debug): il progresso non viene salvato", "Modo de prueba (debug): el progreso no se guarda", "Testmodus (Debug): Fortschritt wird nicht gespeichert", "Mode test (debug) : la progression n'est pas enregistrée")
    val undo = loc("Undo", "Скасувати", "Отменить", "Annulla", "Deshacer", "Zurück", "Annuler")
    val rotate = loc("Rotate", "Повернути", "Повернуть", "Ruota", "Girar", "Drehen", "Tourner")
    val hint = loc("Hint", "Підказка", "Подсказка", "Indizio", "Pista", "Tipp", "Indice")
    val newTask = loc("New", "Нове", "Новое", "Nuovo", "Nuevo", "Neu", "Nouveau")
    val loading = loc("Generating…", "Генерація…", "Генерация…", "Generazione…", "Generando…", "Erzeugung…", "Génération…")
    val board = loc("Light Path field with gems on pedestals", "Поле шляху світла із самоцвітами на постаментах", "Поле пути света с самоцветами на постаментах", "Campo del percorso della luce con gemme sui piedistalli", "Campo del camino de la luz con gemas sobre pedestales", "Lichtweg-Feld mit Edelsteinen auf Sockeln", "Terrain du trajet de la lumière avec des gemmes sur des socles")
    val envEmerald = loc("Emerald Island", "Смарагдовий острів", "Изумрудный остров", "Isola di smeraldo", "Isla Esmeralda", "Smaragdinsel", "Île d'émeraude")
    val envAmber = loc("Amber Desert", "Бурштинова пустеля", "Янтарная пустыня", "Deserto d'ambra", "Desierto de ámbar", "Bernsteinwüste", "Désert d'ambre")
    val kindNames = mapOf(
        LightKind.CLASSIC to loc("Classic", "Класика", "Классика", "Classico", "Clásico", "Klassisch", "Classique"),
        LightKind.SPLITTER to loc("Splitter", "Розділення", "Разделение", "Divisione", "División", "Teilung", "Division"),
        LightKind.COLOR to loc("Colour", "Колір", "Цвет", "Colore", "Color", "Farbe", "Couleur"),
        LightKind.COMBINED to loc("Combined", "Комбо", "Комбо", "Combinato", "Combinado", "Kombi", "Combiné"),
    )
    val wrongNet = loc("Not every receiver is lit in its colour. Rearrange the gems.", "Не кожен приймач світиться потрібним кольором. Переставте самоцвіти.", "Не каждый приёмник светится нужным цветом. Переставьте самоцветы.", "Non tutti i ricevitori brillano del loro colore. Riordina le gemme.", "No todos los receptores brillan con su color. Reorganiza las gemas.", "Nicht jeder Empfänger leuchtet in seiner Farbe. Ordne die Steine neu.", "Tous les récepteurs ne brillent pas dans leur couleur. Réorganisez les gemmes.")
    val solvedNet = loc("Every receiver is lit.", "Усі приймачі засвітилися.", "Все приёмники засветились.", "Tutti i ricevitori sono accesi.", "Todos los receptores están encendidos.", "Alle Empfänger leuchten.", "Tous les récepteurs sont allumés.")
    val idleNet = loc("A fork symbol marks a splitter (one entrance, several exits), a funnel symbol a merger (several entrances, one exit). A ring on a receiver shows the colour it needs. Turn and move gems, then press Check.", "Символ вилки позначає розділювач (один вхід, кілька виходів), символ воронки — об'єднувач (кілька входів, один вихід). Кільце на приймачі показує потрібний колір. Повертайте й переставляйте самоцвіти та натисніть «Перевірити».", "Символ вилки обозначает разделитель (один вход, несколько выходов), символ воронки — объединитель (несколько входов, один выход). Кольцо на приёмнике показывает нужный цвет. Поворачивайте и переставляйте самоцветы и нажмите «Проверить».", "Il simbolo a forchetta indica un divisore (un ingresso, più uscite), quello a imbuto un unificatore (più ingressi, un'uscita). L'anello su un ricevitore mostra il colore richiesto. Gira e sposta le gemme, poi premi Verifica.", "El símbolo de horquilla marca un divisor (una entrada, varias salidas) y el de embudo un unificador (varias entradas, una salida). El anillo del receptor muestra el color que necesita. Gira y mueve las gemas y pulsa Comprobar.", "Das Gabelsymbol kennzeichnet einen Teiler (ein Eingang, mehrere Ausgänge), das Trichtersymbol einen Vereiniger (mehrere Eingänge, ein Ausgang). Der Ring am Empfänger zeigt die benötigte Farbe. Steine drehen und versetzen, dann Prüfen.", "Le symbole de fourche marque un diviseur (une entrée, plusieurs sorties), celui d'entonnoir un fusionneur (plusieurs entrées, une sortie). L'anneau d'un récepteur indique la couleur voulue. Tournez et déplacez les gemmes, puis Vérifier.")
    val resetView = loc("Reset view", "Скинути вигляд", "Сбросить вид", "Ripristina la vista", "Restablecer vista", "Ansicht zurücksetzen", "Réinitialiser la vue")
    val check = loc("Check", "Перевірити", "Проверить", "Verifica", "Comprobar", "Prüfen", "Vérifier")
    val wrong = loc("The light does not reach the receiver. Rearrange the gems.", "Світло не досягає приймача. Переставте самоцвіти.", "Свет не доходит до приёмника. Переставьте самоцветы.", "La luce non raggiunge il ricevitore. Riordina le gemme.", "La luz no llega al receptor. Reorganiza las gemas.", "Das Licht erreicht den Empfänger nicht. Ordne die Steine neu.", "La lumière n'atteint pas le récepteur. Réorganisez les gemmes.")
    val unchanged = loc("Change the gems before checking again.", "Змініть самоцвіти перед повторною перевіркою.", "Измените самоцветы перед повторной проверкой.", "Cambia le gemme prima di verificare di nuovo.", "Cambia las gemas antes de volver a comprobar.", "Ändere die Steine vor der nächsten Prüfung.", "Modifiez les gemmes avant de vérifier à nouveau.")
    val noHints = loc("No hints left.", "Підказок не залишилось.", "Подсказки закончились.", "Nessun indizio rimasto.", "No quedan pistas.", "Keine Tipps mehr.", "Plus d'indices.")
    val solved = loc("The light reaches the receiver.", "Світло досягло приймача.", "Свет дошёл до приёмника.", "La luce raggiunge il ricevitore.", "La luz llega al receptor.", "Das Licht erreicht den Empfänger.", "La lumière atteint le récepteur.")
    val testXp = loc("Test XP — real progress is not changed", "Тестові XP — реальний прогрес не змінюється", "Тестовый XP — реальный прогресс не меняется", "XP di test — il progresso reale non cambia", "XP de prueba — el progreso real no cambia", "Test-XP — der echte Fortschritt bleibt unverändert", "XP de test — la vraie progression n'est pas modifiée")
    val idleTurn = loc("Amber arrow = light enters the gem, cyan arrow = light leaves it. Tap a gem, press Rotate to turn it, then press Check.", "Бурштинова стрілка — світло входить у самоцвіт, блакитна — виходить. Торкніться самоцвіта, поверніть кнопкою «Повернути» і натисніть «Перевірити».", "Янтарная стрелка — свет входит в самоцвет, голубая — выходит. Коснитесь самоцвета, поверните кнопкой «Повернуть» и нажмите «Проверить».", "Freccia ambra = la luce entra nella gemma, freccia azzurra = esce. Tocca una gemma, girala con Ruota e premi Verifica.", "Flecha ámbar = la luz entra en la gema, flecha cian = sale. Toca una gema, gírala con Girar y pulsa Comprobar.", "Bernsteinpfeil = Licht tritt in den Stein ein, Cyanpfeil = Licht tritt aus. Stein antippen, mit Drehen drehen, dann Prüfen.", "Flèche ambre = la lumière entre dans la gemme, flèche cyan = elle en sort. Touchez une gemme, tournez-la avec Tourner, puis Vérifier.")
    val idleMove = loc("Amber arrow = light enters, cyan arrow = light leaves. Turn gems with Rotate and drag them (or tap a gem, then an empty pedestal) to another pedestal, also at another height. Then press Check.", "Бурштинова стрілка — світло входить, блакитна — виходить. Повертайте самоцвіти кнопкою «Повернути» і перетягуйте їх (або торкніться самоцвіта, потім порожнього постамента) на інший постамент, у тому числі іншої висоти. Потім натисніть «Перевірити».", "Янтарная стрелка — свет входит, голубая — выходит. Поворачивайте самоцветы кнопкой «Повернуть» и перетаскивайте их (или коснитесь самоцвета, затем пустого постамента) на другой постамент, в том числе другой высоты. Затем нажмите «Проверить».", "Freccia ambra = la luce entra, freccia azzurra = esce. Gira le gemme con Ruota e trascinale (o tocca una gemma e poi un piedistallo vuoto) su un altro piedistallo, anche di altezza diversa. Poi premi Verifica.", "Flecha ámbar = la luz entra, flecha cian = sale. Gira las gemas con Girar y arrástralas (o toca una gema y luego un pedestal vacío) a otro pedestal, también de otra altura. Luego pulsa Comprobar.", "Bernsteinpfeil = Licht tritt ein, Cyanpfeil = Licht tritt aus. Steine mit Drehen drehen und auf einen anderen Sockel ziehen (oder Stein und dann leeren Sockel antippen), auch in anderer Höhe. Dann Prüfen.", "Flèche ambre = la lumière entre, flèche cyan = elle sort. Tournez les gemmes avec Tourner et faites-les glisser (ou touchez une gemme puis un socle vide) vers un autre socle, même de hauteur différente. Puis Vérifier.")
    val hPlace = loc("The selected {g} gem belongs on the marked pedestal.", "Вибраний самоцвіт {g} має стояти на позначеному постаменті.", "Выбранный самоцвет {g} должен стоять на отмеченном постаменте.", "La gemma {g} selezionata va sul piedistallo segnato.", "La gema {g} seleccionada va en el pedestal marcado.", "Der gewählte Stein {g} gehört auf den markierten Sockel.", "La gemme {g} sélectionnée va sur le socle marqué.")
    val hTurn = loc("Turn the selected {g} gem {n} time(s) with Rotate.", "Поверніть вибраний самоцвіт {g} {n} раз(и) кнопкою «Повернути».", "Поверните выбранный самоцвет {g} {n} раз(а) кнопкой «Повернуть».", "Gira la gemma {g} selezionata {n} volta/e con Ruota.", "Gira la gema {g} seleccionada {n} vez/veces con Girar.", "Drehe den gewählten Stein {g} {n}-mal mit Drehen.", "Tournez la gemme {g} sélectionnée {n} fois avec Tourner.")
    val hBoth = loc("The selected {g} gem goes on the marked pedestal and is turned {n} time(s) with Rotate from now.", "Вибраний самоцвіт {g} іде на позначений постамент і має бути повернутий {n} раз(и) кнопкою «Повернути» від поточного положення.", "Выбранный самоцвет {g} идёт на отмеченный постамент и должен быть повёрнут {n} раз(а) кнопкой «Повернуть» от текущего положения.", "La gemma {g} selezionata va sul piedistallo segnato e si gira {n} volta/e con Ruota dalla posizione attuale.", "La gema {g} seleccionada va en el pedestal marcado y se gira {n} vez/veces con Girar desde ahora.", "Der gewählte Stein {g} kommt auf den markierten Sockel und wird ab jetzt {n}-mal mit Drehen gedreht.", "La gemme {g} sélectionnée va sur le socle marqué et se tourne {n} fois avec Tourner depuis sa position actuelle.")
    val cutNames = mapOf(
        GemCut.ROUND to loc("Round", "Круглий", "Круглый", "Tondo", "Redondo", "Rund", "Rond"),
        GemCut.EMERALD to loc("Emerald", "Смарагд", "Изумруд", "Smeraldo", "Esmeralda", "Smaragd", "Émeraude"),
        GemCut.PRINCESS to loc("Princess", "Принцеса", "Принцесса", "Principessa", "Princesa", "Prinzess", "Princesse"),
        GemCut.OVAL to loc("Oval", "Овал", "Овал", "Ovale", "Óvalo", "Oval", "Ovale"),
        GemCut.MARQUISE to loc("Marquise", "Маркіз", "Маркиз", "Marquise", "Marquesa", "Marquise", "Marquise"),
        GemCut.TRILLION to loc("Trillion", "Тріліон", "Триллион", "Trillion", "Trillion", "Trillion", "Trillion"),
        GemCut.ASSCHER to loc("Asscher", "Ашер", "Ашер", "Asscher", "Asscher", "Asscher", "Asscher"),
        GemCut.HEXAGON to loc("Hexagon", "Шестикутник", "Шестиугольник", "Esagono", "Hexágono", "Hexagon", "Hexagone"),
    )
}

private fun fill(template: String, vararg values: Pair<String, String>): String {
    var out = template
    for ((k, v) in values) out = out.replace("{$k}", v)
    return out
}

private class Saved(val taskId: String, val game: String)

/** Debug Test Mode screen of Light Path: picks D1-D5, one of five curated tasks or a freshly generated local one. */
@Composable
fun LightMechanismRoute(onBack: () -> Unit) {
    val lang = currentAppLanguageTag()
    val context = LocalContext.current
    var environment by rememberSaveable { mutableStateOf(LightEnvironment.EMERALD) }
    var kind by rememberSaveable { mutableStateOf(LightKind.CLASSIC) }
    var difficulty by rememberSaveable { mutableStateOf(1) }
    var index by rememberSaveable { mutableStateOf(0) }
    var freshSeed by rememberSaveable { mutableStateOf(-1L) }
    var savedTaskId by rememberSaveable { mutableStateOf("") }
    var savedGame by rememberSaveable { mutableStateOf("") }
    var restartNonce by remember { mutableIntStateOf(0) }
    var task by remember { mutableStateOf<LightTask?>(null) }
    var library by remember { mutableStateOf<GemLibrary?>(null) }

    // Gem meshes and task generation run off the UI thread.
    LaunchedEffect(Unit) { library = withContext(Dispatchers.IO) { LightAssets.library(context) } }
    LaunchedEffect(kind, difficulty, index, freshSeed) {
        task = null
        task = withContext(Dispatchers.Default) {
            if (freshSeed >= 0) {
                if (kind == LightKind.CLASSIC) LightGenerator.generate(difficulty, freshSeed) else LightGenerator.generate(kind, difficulty, freshSeed)
            } else LightCatalog.task(kind, difficulty, index)
        }
    }

    CategoryScaffold {
        val current = task
        val gems = library
        GameHeader(
            title = LightUi.title[lang],
            onBack = onBack,
            subtitle = current?.ref?.let { "D${it.difficulty}" },
            onRestart = { savedTaskId = ""; restartNonce++ },
            help = HelpSpec(LightMechanism.ID, persist = false),
        )
        InfoNote(LightUi.testNote[lang])
        // Test Mode: the skin of the field only; the task, gems, attempts and hints are untouched
        GameToolRow(
            LightEnvironment.values().map { env ->
                val name = (if (env == LightEnvironment.EMERALD) LightUi.envEmerald else LightUi.envAmber)[lang]
                GameTool(name, { environment = env }, selected = env == environment)
            },
        )
        // Test Mode: the kinds of Light Path; all of them share the same field, gems and environments
        GameToolRow(
            LightKind.values().map { k ->
                GameTool(LightUi.kindNames.getValue(k)[lang], { kind = k; difficulty = LightCatalog.levels(k).first(); freshSeed = -1L; index = 0 }, selected = k == kind)
            },
        )
        GameToolRow(LightCatalog.levels(kind).map { d -> GameTool("D$d", { difficulty = d; freshSeed = -1L; index = 0 }, selected = d == difficulty) })
        GameToolRow(
            (0 until LightCatalog.count(kind, difficulty)).map { i -> GameTool("${i + 1}", { index = i; freshSeed = -1L }, selected = freshSeed < 0 && i == index) } +
                GameTool(LightUi.newTask[lang], { freshSeed = System.nanoTime() and 0xFFFFFFL }, selected = freshSeed >= 0),
        )
        if (current == null || gems == null) {
            InfoNote(LightUi.loading[lang])
        } else {
            key(current.ref.taskId, restartNonce) {
                val restored = if (savedTaskId == current.ref.taskId) Saved(savedTaskId, savedGame) else null
                LightPlay(
                    task = current,
                    library = gems,
                    restored = restored,
                    lang = lang,
                    environment = environment,
                    onSave = { g -> savedTaskId = current.ref.taskId; savedGame = g },
                    // next task of the same difficulty, generated locally
                    onNext = { savedTaskId = ""; freshSeed = System.nanoTime() and 0xFFFFFFL },
                )
            }
        }
    }
}

@Composable
private fun LightPlay(task: LightTask, library: GemLibrary, restored: Saved?, lang: String, environment: LightEnvironment, onSave: (String) -> Unit, onNext: () -> Unit) {
    val game = remember(task) { restored?.let { LightGame.restore(task, it.game) } ?: LightGame(task) }
    val sfx = LocalUiFeedback.current as? SoundEffectsController
    var state by remember(game) { mutableStateOf(game.state) }
    var hintsUsed by remember(game) { mutableIntStateOf(game.hintsUsed) }
    var attemptsLeft by remember(game) { mutableIntStateOf(game.attemptsLeft) }
    var status by remember(game) { mutableStateOf(game.status) }
    var message by remember(game) { mutableStateOf<String?>(null) }
    var selected by remember(game) { mutableStateOf<Int?>(null) }
    var hintSlot by remember(game) { mutableStateOf<Int?>(null) }
    var xp by remember(game) { mutableIntStateOf(GearTestLedger.amount(task.ref.taskId)) }

    fun sync() {
        state = game.state
        hintsUsed = game.hintsUsed
        attemptsLeft = game.attemptsLeft
        status = game.status
        onSave(game.save())
    }

    // Moving and turning gems is silent and free: nothing tells the player whether it is right.
    fun changed(ok: Boolean) { if (ok) { message = null; hintSlot = null }; sync() }

    fun onGem(g: Int) {
        if (game.locked) return
        if (selected == g) { if (!task.gems[g].fixed) changed(game.rotate(g)) } else selected = g
    }

    fun onSlot(slot: Int) {
        val g = selected ?: return
        if (game.locked || !task.canMove || task.gems[g].fixed) return
        changed(game.move(g, slot))
    }

    fun onMove(g: Int, slot: Int) {
        if (game.locked || !task.canMove || task.gems[g].fixed) return
        selected = g
        changed(game.move(g, slot))
    }

    fun requestHint() {
        if (game.locked) return
        if (HintPolicy.left(game.hintsUsed) <= 0) { message = LightUi.noHints[lang]; return }
        val h = game.hint() ?: return
        val g = when (h) { is LightHint.Place -> h.gem; is LightHint.Turn -> h.gem }
        val slot = when (h) { is LightHint.Place -> h.slot; is LightHint.Turn -> h.slot }
        val name = LightUi.cutNames.getValue(task.gems[g].cut)[lang]
        selected = g
        hintSlot = if (state.slots[g] != slot) slot else null
        message = when (h) {
            is LightHint.Place -> fill(LightUi.hPlace[lang], "g" to name)
            is LightHint.Turn -> if (state.slots[g] != slot) fill(LightUi.hBoth[lang], "g" to name, "n" to h.steps.toString()) else fill(LightUi.hTurn[lang], "g" to name, "n" to h.steps.toString())
        }
        sync()
    }

    fun check() {
        when (game.check()) {
            LightVerdict.SOLVED -> { message = null; hintSlot = null }
            LightVerdict.WRONG -> { sfx?.play(Sfx.WRONG); message = (if (task.kind == LightKind.CLASSIC) LightUi.wrong else LightUi.wrongNet)[lang] }
            LightVerdict.LOST -> { sfx?.play(Sfx.WRONG); message = null }
            LightVerdict.UNCHANGED -> { sfx?.play(Sfx.WRONG); message = LightUi.unchanged[lang] }
            LightVerdict.LOCKED -> Unit
        }
        sync()
    }

    val locked = status != LightStatus.PLAYING

    // Paid once per task id by the ledger, so a recreated screen cannot repeat it.
    LaunchedEffect(status) {
        when (status) {
            LightStatus.SOLVED -> {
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
            LightStatus.LOST -> { delay(1400); onNext() }
            LightStatus.PLAYING -> Unit
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        val ink = MaterialTheme.colorScheme.onBackground
        for (i in 0 until LightGame.MAX_ATTEMPTS) Text("\u2665", fontSize = 20.sp, color = if (i < attemptsLeft) MaterialTheme.colorScheme.error else ink.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 2.dp))
        Text(stringResource(R.string.k3_tries), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.75f), modifier = Modifier.padding(start = 6.dp))
    }
    if (status == LightStatus.LOST) {
        Text(stringResource(R.string.k3_lost), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    LightBoard(
        task = task,
        library = library,
        state = state,
        selected = selected,
        hintSlot = hintSlot,
        solved = status == LightStatus.SOLVED,
        description = LightUi.board[lang],
        resetDescription = LightUi.resetView[lang],
        environment = environment,
        onGem = { onGem(it) },
        onSlot = { onSlot(it) },
        onMove = { g, slot -> onMove(g, slot) },
    )
    if (status == LightStatus.SOLVED) {
        Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text((if (task.kind == LightKind.CLASSIC) LightUi.solved else LightUi.solvedNet)[lang], style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            XpLine(xp)
            Text(LightUi.testXp[lang], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        ActionButton(stringResource(R.string.ws_next_level), { onNext() }, filled = true)
    } else {
        val hintsLeft = HintPolicy.left(hintsUsed)
        val canTurn = !locked && selected?.let { !task.gems[it].fixed } == true
        GameToolRow(
            listOf(
                GameTool(LightUi.undo[lang], { changed(game.undo()) }, enabled = !locked),
                GameTool(LightUi.rotate[lang], { selected?.let { g -> changed(game.rotate(g)) } }, enabled = canTurn),
                GameTool("${LightUi.hint[lang]} $hintsLeft", { requestHint() }, enabled = !locked),
            ),
        )
        ActionButton(LightUi.check[lang], { check() }, filled = false, enabled = !locked)
        InfoNote(message ?: (if (task.kind != LightKind.CLASSIC) LightUi.idleNet else if (task.canMove) LightUi.idleMove else LightUi.idleTurn)[lang])
    }
    InfoNote("${task.ref.taskId} · seed ${task.ref.seed} · gen v${task.ref.generatorVersion}")
}
