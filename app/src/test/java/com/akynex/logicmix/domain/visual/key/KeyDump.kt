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
}
