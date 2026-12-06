package com.akynex.logicmix.feature.wordlogic.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.wordlogic.engine.Hint
import com.akynex.logicmix.domain.wordlogic.engine.HintDenial
import com.akynex.logicmix.domain.wordlogic.engine.WordSession
import com.akynex.logicmix.domain.wordlogic.play.WordGame
import com.akynex.logicmix.feature.game.Card

/**
 * Hint presentation for Word Logic. The domain produces [Hint] data (a key, arguments and the board objects to mark);
 * this file turns it into a persistent card on the game screen and a pulsing frame on the marked objects.
 *
 * The first release of the hint panel looked up "wl.hint.49.1" while the domain emitted "wl.hint.ac.1", so every hint
 * resolved to no text, the panel drew nothing and only the counter moved. The lookup now uses the domain's own keys and
 * a unit test (HintSystemTest) checks that every key a mechanic can emit has a string.
 */
internal fun hintRes(key: String): Int? = when (key) {
    "wl.hint.ac.1" -> R.string.wlh_ac_1
    "wl.hint.ac.2" -> R.string.wlh_ac_2
    "wl.hint.ac.3" -> R.string.wlh_ac_3
    "wl.hint.ac.done" -> R.string.wlh_ac_done
    "wl.hint.wlad.1" -> R.string.wlh_wlad_1
    "wl.hint.wlad.2" -> R.string.wlh_wlad_2
    "wl.hint.wlad.3" -> R.string.wlh_wlad_3
    "wl.hint.wlad.back" -> R.string.wlh_wlad_back
    "wl.hint.wlad.done" -> R.string.wlh_wlad_done
    "wl.hint.reb.1" -> R.string.wlh_reb_1
    "wl.hint.reb.1.plain" -> R.string.wlh_reb_1_plain
    "wl.hint.reb.1.short" -> R.string.wlh_reb_1_short
    "wl.hint.reb.2" -> R.string.wlh_reb_2
    "wl.hint.reb.2.pattern" -> R.string.wlh_reb_2_pattern
    "wl.hint.reb.3" -> R.string.wlh_reb_3
    "wl.hint.cry.1" -> R.string.wlh_cry_1
    "wl.hint.cry.2" -> R.string.wlh_cry_2
    "wl.hint.cry.3" -> R.string.wlh_cry_3
    "wl.hint.cry.done" -> R.string.wlh_cry_done
    "wl.hint.prv.f1" -> R.string.wlh_prv_f1
    "wl.hint.prv.f2" -> R.string.wlh_prv_f2
    "wl.hint.prv.f3" -> R.string.wlh_prv_f3
    "wl.hint.prv.b1" -> R.string.wlh_prv_b1
    "wl.hint.prv.b2" -> R.string.wlh_prv_b2
    "wl.hint.prv.b3" -> R.string.wlh_prv_b3
    "wl.hint.prv.o1" -> R.string.wlh_prv_o1
    "wl.hint.prv.o2" -> R.string.wlh_prv_o2
    "wl.hint.prv.o3" -> R.string.wlh_prv_o3
    "wl.hint.prv.back" -> R.string.wlh_prv_back
    "wl.hint.prv.m1" -> R.string.wlh_prv_m1
    "wl.hint.prv.m2" -> R.string.wlh_prv_m2
    "wl.hint.prv.m3" -> R.string.wlh_prv_m3
    "wl.hint.sem.1" -> R.string.wlh_sem_1
    "wl.hint.sem.2" -> R.string.wlh_sem_2
    "wl.hint.sem.3" -> R.string.wlh_sem_3
    else -> null
}

/** Every board object marked by any received hint, as "kind:value" (the boards decide how to mark each kind). */
val WordGame.focus: Set<String> get() = (hints + listOfNotNull(note)).flatMap { it.focus }.toSet()

@Composable
private fun opText(token: String): String {
    val p = token.split(":")
    return when (p[0]) {
        "drop", "pick" -> {
            val i = p.getOrNull(1)?.toIntOrNull() ?: 0
            val drop = p[0] == "drop"
            when {
                i == 1 -> stringResource(if (drop) R.string.wlh_op_drop_first else R.string.wlh_op_pick_first)
                i == -1 -> stringResource(if (drop) R.string.wlh_op_drop_last else R.string.wlh_op_pick_last)
                i < 0 -> stringResource(if (drop) R.string.wlh_op_drop_end else R.string.wlh_op_pick_end, -i)
                else -> stringResource(if (drop) R.string.wlh_op_drop else R.string.wlh_op_pick, i)
            }
        }
        "replace" -> stringResource(R.string.wlh_op_replace, p.getOrElse(1) { "" }, p.getOrElse(2) { "" })
        "reverse" -> stringResource(R.string.wlh_op_reverse)
        "addEnd" -> stringResource(R.string.wlh_op_add_end, p.getOrElse(1) { "" })
        "addStart" -> stringResource(R.string.wlh_op_add_start, p.getOrElse(1) { "" })
        "swap" -> stringResource(R.string.wlh_op_swap, p.getOrElse(1) { "" }, p.getOrElse(2) { "" })
        else -> ""
    }
}

/** Localised text of one hint, or null when the hint has no text (a legacy marker from an old save, or an unknown key). */
@Composable
internal fun hintMessage(h: Hint): String? {
    val res = hintRes(h.key) ?: return null
    val args = h.args + List(2) { "" }
    return if (h.key == "wl.hint.reb.1") {
        // The operations are language-independent tokens; localise them here, in the language of the interface.
        val ops = h.args.getOrElse(1) { "" }.split(";").filter { it.isNotBlank() }
        val joined = ops.map { opText(it) }.joinToString("; ")
        stringResource(res, args[0], joined)
    } else stringResource(res, args[0], args[1])
}

/**
 * Persistent hint cards: one per received hint (re-viewing costs nothing), the free note of the last request and the reason
 * of a request that produced nothing. Never a Toast; it stays on screen until the puzzle ends.
 */
@Composable
fun HintCards(game: WordGame) {
    if (game.hints.isEmpty() && game.note == null && game.denial == null) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS)) {
        game.hints.forEach { h ->
            HintCard(stringResource(R.string.wlh_card_title, h.level), if (h.key == WordSession.LEGACY_KEY) stringResource(R.string.wlh_legacy) else hintMessage(h))
        }
        game.note?.let { n -> hintMessage(n)?.let { HintCard(stringResource(R.string.cat_hint), it) } }
        when (game.denial) {
            HintDenial.LIMIT -> HintCard(stringResource(R.string.cat_hint), stringResource(R.string.wlh_limit))
            HintDenial.NOTHING_USEFUL -> HintCard(stringResource(R.string.cat_hint), stringResource(R.string.wlh_none))
            HintDenial.NOT_PERMITTED -> HintCard(stringResource(R.string.cat_hint), stringResource(R.string.wlh_denied))
            else -> {}
        }
    }
}

@Composable
private fun HintCard(title: String, text: String?) {
    if (text == null) return
    Card {
        Text(title, style = LogicMixTokens.typography.labelMedium, color = LogicMixTokens.colors.gold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Text(text, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

/**
 * Marks a board object that a hint points at: a thick pulsing frame plus a corner triangle, so the mark is readable without
 * colour and in both themes. When [active] is false it adds nothing.
 */
fun Modifier.hintFrame(active: Boolean, description: String? = null): Modifier = if (!active) this else composed {
    val pulse = rememberInfiniteTransition(label = "hint").animateFloat(
        initialValue = 0.45f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "hintPulse",
    ).value
    val gold = LogicMixTokens.colors.gold
    this
        .drawWithContent {
            drawContent()
            val w = 3.dp.toPx()
            drawRoundRect(gold.copy(alpha = pulse), topLeft = Offset(w / 2, w / 2), size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w), cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(w))
            val t = minOf(size.width, size.height) * 0.3f
            drawPath(Path().apply { moveTo(size.width, 0f); lineTo(size.width - t, 0f); lineTo(size.width, t); close() }, gold)
        }
        .semantics { if (description != null) contentDescription = description }
}
