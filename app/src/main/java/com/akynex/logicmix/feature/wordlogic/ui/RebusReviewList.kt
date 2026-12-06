package com.akynex.logicmix.feature.wordlogic.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.domain.wordlogic.mech.RebusEvaluator
import com.akynex.logicmix.domain.wordlogic.mech.RebusPuzzle
import com.akynex.logicmix.domain.wordlogic.pack.PackCodec
import com.akynex.logicmix.domain.wordlogic.pack.PackParse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Test mode only (hosted by DebugPanel, which release builds never show): rebuses in REVIEW_REQUIRED status.
 * They live in assets/wordlogic/review, are not part of the playable pool and are listed read-only for language review.
 */
@Composable
internal fun RebusReviewList() {
    val context = LocalContext.current
    val items = produceState<List<RebusPuzzle>>(emptyList()) {
        value = withContext(Dispatchers.IO) {
            val names = context.assets.list("wordlogic/review").orEmpty().sorted()
            names.flatMap { n ->
                val text = context.assets.open("wordlogic/review/$n").bufferedReader(Charsets.UTF_8).use { it.readText() }
                ((PackCodec.decode(text) as? PackParse.Ok)?.pack?.puzzles.orEmpty()).filterIsInstance<RebusPuzzle>()
            }
        }
    }.value
    Column(Modifier.fillMaxWidth().padding(8.dp)) {
        Text("REVIEW_REQUIRED: ${items.size}", color = MaterialTheme.colorScheme.onBackground)
        items.forEach { p ->
            Spacer(Modifier.height(6.dp))
            val terms = p.terms.joinToString(" + ") { RebusEvaluator.describe(it) }
            Text("${p.id} L${p.difficulty} → ${p.answers.joinToString("/")}\n$terms", color = MaterialTheme.colorScheme.onBackground)
        }
    }
}
