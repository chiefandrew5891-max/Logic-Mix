package com.akynex.logicmix.domain.visual.comp

import org.junit.Test
import java.io.File

/** Writes every catalog task as JSON for the PNG preview script (only when COMP_DUMP names a file); the outlines are exactly what the app draws. */
class CompDump {
    @Test fun dump() {
        val out = System.getenv("COMP_DUMP") ?: return
        fun n(v: Double) = "%.3f".format(java.util.Locale.ROOT, v)
        fun reg(r: Region) = "[" + r.rings.joinToString(",") { ring -> "[" + ring.joinToString(",") { "[${n(it.x)},${n(it.y)}]" } + "]" } + "]"
        val sb = StringBuilder("[")
        CompCatalog.specs.forEachIndexed { i, s ->
            val t = CompGenerator.generate(s)!!
            if (i > 0) sb.append(',')
            sb.append("{\"id\":\"${t.id}\",\"d\":${t.level},\"est\":${t.difficulty.level},\"expr\":\"${CompExpr.text(t.expr)}\",\"answer\":${t.answer},\"key\":${reg(t.keyRegion)},")
            sb.append("\"operands\":[" + t.operands.joinToString(",") { "{\"l\":\"${it.label}\",\"r\":${reg(it.region)}}" } + "],")
            sb.append("\"steps\":[" + t.steps.joinToString(",") { "{\"e\":\"${CompExpr.text(it.expr)}\",\"r\":${reg(it.region)}}" } + "],")
            sb.append("\"options\":[" + t.options.joinToString(",") { "{\"why\":\"${it.reason?.kind ?: "correct"}\",\"r\":${reg(it.region)}}" } + "]}")
        }
        File(out).writeText(sb.append("]").toString())
    }
}
