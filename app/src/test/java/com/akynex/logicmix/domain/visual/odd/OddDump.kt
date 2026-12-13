package com.akynex.logicmix.domain.visual.odd

import org.junit.Test
import java.io.File

/** Writes every catalog task as JSON for the PNG preview script (only when ODD_DUMP names a file); the outlines are exactly what the app draws. */
class OddDump {
    @Test fun dump() {
        val out = System.getenv("ODD_DUMP") ?: return
        fun n(v: Double) = "%.4f".format(java.util.Locale.ROOT, v)
        val sb = StringBuilder("[")
        OddCatalog.specs.forEachIndexed { ti, s ->
            val t = OddGenerator.generate(s)!!
            if (ti > 0) sb.append(',')
            sb.append("{\"id\":\"${t.id}\",\"d\":${s.difficulty},\"fam\":\"${s.family}\",\"rule\":\"${t.rule.kind}\",\"a\":${t.rule.a},\"b\":${t.rule.b},\"answer\":${t.answer},\"style\":${s.style},\"seed\":${s.seed},\"est\":${t.difficulty.level},\"figs\":[")
            t.figs.forEachIndexed { fi, f ->
                if (fi > 0) sb.append(',')
                sb.append("{\"size\":${f.sizePct},\"parts\":[")
                f.parts.forEachIndexed { pi, p ->
                    if (pi > 0) sb.append(',')
                    val pts = (OddGeo.outline(p) ?: p.pts)
                    sb.append("{\"k\":\"${p.k}\",\"role\":${p.role},\"fill\":${p.fill},\"c\":${f.resolve(p.color)},\"r\":${n(p.r)},\"pts\":[${pts.joinToString(",") { "[${n(it.x)},${n(it.y)}]" }}]}")
                }
                sb.append("]}")
            }
            sb.append("]}")
        }
        File(out).writeText(sb.append("]").toString())
    }
}
