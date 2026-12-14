package com.akynex.logicmix.domain.visual.key

import org.junit.Test
import java.io.File

/** Writes the base profiles for the preview renderer when KEY_PROFILES is set; never runs in a normal build. */
class KeyProfileDump {
    @Test fun dump() {
        val out = System.getenv("KEY_PROFILES") ?: return
        val sb = StringBuilder("[")
        KeyProfiles.all.forEachIndexed { i, p ->
            if (i > 0) sb.append(",")
            sb.append("{\"id\":\"${p.id}\",\"name\":\"${p.def.name}\",\"ring\":[" + p.hole.rings[0].joinToString(",") { "[%.3f,%.3f]".format(it.x, it.y) } + "]}")
        }
        File(out).writeText(sb.append("]").toString())
    }

    @Test fun dumpTasks() {
        val out = System.getenv("KEY_TASKS") ?: return
        fun ring(r: com.akynex.logicmix.domain.visual.comp.Region) = r.rings[0].joinToString(",") { "[%.3f,%.3f]".format(it.x, it.y) }
        val sb = StringBuilder("[")
        KeyCatalog.specs.forEachIndexed { n, s ->
            val t = KeyCatalog.task(s)!!
            if (n > 0) sb.append(",")
            sb.append("{\"id\":\"${t.id}\",\"level\":${t.level},\"profile\":\"${t.profile.id}\",\"name\":\"${t.profile.def.name}\",\"view\":\"${s.view}\",\"angle\":${s.angle},")
            sb.append("\"answer\":${t.answer},\"est\":${t.difficulty.level},\"nearest\":%.2f,\"mirrorDev\":%.2f,\"attempt\":${t.attempt},\"hole\":[${ring(t.hole)}],\"options\":[".format(t.difficulty.nearest, t.profile.mirrorDev))
            sb.append(t.options.joinToString(",") { o ->
                val dev = KeyGeom.dev(t.hole, KeyTransform.undo(o.shown, s.view, s.angle)).hd
                "{\"kind\":\"${o.reason?.kind ?: "correct"}\",\"detail\":\"${o.reason?.detail ?: ""}\",\"dev\":%.2f,\"ring\":[${ring(o.shown)}]}".format(dev)
            })
            sb.append("]}")
        }
        File(out).writeText(sb.append("]").toString())
    }

    @Test fun dumpProto() {
        val out = System.getenv("KEY_PROTO") ?: return
        fun ring(r: com.akynex.logicmix.domain.visual.comp.Region) = r.rings[0].joinToString(",") { "[%.3f,%.3f]".format(it.x, it.y) }
        fun pr(l: List<com.akynex.logicmix.domain.visual.comp.P>) = l.joinToString(",") { "[%.3f,%.3f]".format(it.x, it.y) }
        val specs = listOf(
            KeySpec("kv-d1", 1, 0, KeyView.FRONT, 0.0, (System.getenv("KS1") ?: "11").toLong(), 4, true),
            KeySpec("kv-d2", 2, 1, KeyView.FRONT, 90.0, (System.getenv("KS2") ?: "12").toLong(), 4, true),
            KeySpec("kv-d3", 3, 2, KeyView.BACK, 0.0, (System.getenv("KS3") ?: "13").toLong(), 6, true),
            KeySpec("kv-d4", 4, 3, KeyView.BACK, 180.0, (System.getenv("KS4") ?: "14").toLong(), 6, true),
            KeySpec("kv-d5", 5, 4, KeyView.BACK, 37.0, (System.getenv("KS5") ?: "15").toLong(), 8, true),
        )
        val cam = KeyCamera()
        val sb = StringBuilder("[")
        specs.forEachIndexed { n, s ->
            val prof = KeyBits.all[s.profile]
            val t0 = System.nanoTime()
            val t = KeyGenerator.generate(s, com.akynex.logicmix.domain.visual.x.SearchBudget(60_000, 30_000), prof)
            val ms = (System.nanoTime() - t0) / 1e6
            println("${s.id} ${prof.id} mirrorDev=%.2f gen=%.0f ms ok=${t != null}".format(prof.mirrorDev, ms))
            if (t == null) return@forEachIndexed
            println("  problems=" + KeyValidator.problems(t) + " nearest=%.2f".format(t.difficulty.nearest))
            val keySec = KeyTransform.shown(prof.hole, KeyView.FRONT, s.angle)
            val iso = KeyIso.bit(keySec.rings[0], 85.0, cam)
            if (n > 0) sb.append(",")
            sb.append("{\"id\":\"${s.id}\",\"level\":${s.level},\"view\":\"${s.view}\",\"angle\":${s.angle},\"answer\":${t.answer},\"gen_ms\":%.0f,".format(ms))
            sb.append("\"section\":[${ring(keySec)}],\"front\":[${pr(iso.front)}],\"axis\":[${iso.axis.x},${iso.axis.y}],\"back\":[${iso.backCenter.x},${iso.backCenter.y}],")
            sb.append("\"walls\":[" + iso.walls.joinToString(",") { "{\"q\":[${pr(it.quad)}],\"s\":%.3f}".format(it.shade) } + "],")
            sb.append("\"locks\":[" + t.options.joinToString(",") { o ->
                val hole = if (s.view == KeyView.BACK) KeyGeom.mirror(o.lock) else o.lock
                "{\"kind\":\"${o.reason?.kind ?: "correct"}\",\"detail\":\"${o.reason?.detail ?: ""}\",\"ring\":[${ring(hole)}]}"
            } + "]}")
        }
        File(out).writeText(sb.append("]").toString())
    }
}
