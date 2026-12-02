package com.akynex.logicmix.domain.wordlogic.engine

/** Tiny escaping codec for the state strings and canonical forms (separators in data never break the format). */
object Enc {
    private const val ESC = '\\'

    fun pack(parts: List<String>): String = parts.joinToString("|") { p ->
        buildString { for (c in p) { if (c == '|' || c == ESC) append(ESC); append(c) } }
    }

    fun unpack(raw: String): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            when {
                c == ESC && i + 1 < raw.length -> { cur.append(raw[i + 1]); i++ }
                c == '|' -> { out += cur.toString(); cur.clear() }
                else -> cur.append(c)
            }
            i++
        }
        out += cur.toString()
        return out
    }

    fun packMap(m: Map<String, String>): String = pack(m.entries.sortedBy { it.key }.map { pack(listOf(it.key, it.value)) })

    fun unpackMap(raw: String): Map<String, String> {
        if (raw.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (e in unpack(raw)) { val kv = unpack(e); if (kv.size == 2) out[kv[0]] = kv[1] }
        return out
    }

    fun packList(l: Collection<String>): String = if (l.isEmpty()) "" else pack(l.toList())
    fun unpackList(raw: String): List<String> = if (raw.isEmpty()) emptyList() else unpack(raw)

    /** Canonical, order-independent description helper. */
    fun canon(vararg parts: Any?): String = pack(parts.map { it?.toString() ?: "~" })
}
