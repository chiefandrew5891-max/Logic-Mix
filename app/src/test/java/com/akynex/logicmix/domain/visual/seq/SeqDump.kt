package com.akynex.logicmix.domain.visual.seq

import org.junit.Test
import java.io.File

/** Offline preview support: dumps every catalog task as JSON (read by a Python renderer). Writes only when SEQ_DUMP is set. */
class SeqDump {
    private fun f(d: Double) = "%.4f".format(java.util.Locale.ROOT, d)
    private fun st(s: SeqState, segs: MutableMap<String, String>): String = s.layers.joinToString(",", "[", "]") { l ->
        val key = "${l.motif}/${l.form}/${l.n}"
        segs.getOrPut(key) { SeqMotifs.segs(l.motif, l.form, l.n).joinToString(",", "[", "]") { it.joinToString(",", "[", "]") { v -> f(v) } } }
        val el = SeqGeom.elements(l).joinToString(",", "[", "]") { e -> "[${f(e.x)},${f(e.y)},${f(e.rotDeg)},${f(e.scale)},${e.color},${if (e.flip) 1 else 0}]" }
        "{\"k\":\"$key\",\"h\":${l.hollow},\"e\":$el}"
    }
    private fun rd(r: RuleDesc): String = "\"${r.kind}(${r.layer},${r.a},${r.b})" + (if (r.inner.isNotEmpty()) "[" + r.inner.joinToString(";") { rd(it).trim('"') } + "]" else "") + "\""

    @Test fun dump() {
        val path = System.getenv("SEQ_DUMP") ?: return
        val segs = LinkedHashMap<String, String>()
        val tasks = SeqCatalog.specs.map { sp ->
            val t = SeqGenerator.generate(sp)!!
            val opts = t.options.joinToString(",", "[", "]") { st(it, segs) }
            val why = t.options.indices.joinToString(",", "[", "]") { i -> if (i == t.correct) "\"OK\"" else t.distractors[i]!!.let { "\"${it.kind}/r${it.rule}\"" } }
            "{\"id\":\"${t.id}\",\"d\":${sp.difficulty},\"tpl\":\"${sp.template}\",\"fam\":\"${sp.family}\",\"score\":${t.difficulty.score},\"correct\":${t.correct}," +
                "\"rules\":" + t.model.rules.joinToString(",", "[", "]") { rd(it.desc()) } + ",\"shown\":" + t.shown.joinToString(",", "[", "]") { st(it, segs) } +
                ",\"opts\":$opts,\"why\":$why}"
        }
        File(path).writeText("{\"segs\":{" + segs.entries.joinToString(",") { "\"${it.key}\":${it.value}" } + "},\"tasks\":" + tasks.joinToString(",", "[", "]") + "}")
    }
}
