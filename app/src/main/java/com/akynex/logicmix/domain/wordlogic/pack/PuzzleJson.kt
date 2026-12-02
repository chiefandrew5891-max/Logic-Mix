package com.akynex.logicmix.domain.wordlogic.pack

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.mech.*
import org.json.JSONArray
import org.json.JSONObject

/** Raised for any structurally wrong puzzle JSON; callers turn it into a rejected pack, never a crash. */
class PackFormatException(message: String) : Exception(message)

/** JSON form of the six puzzle types. Field names are part of the pack contract (schema version 1). */
object PuzzleJson {
    fun encode(p: WordPuzzle): JSONObject = JSONObject().apply {
        put("id", p.id); put("type", p.type.code); put("lang", p.language?.tag ?: JSONObject.NULL)
        put("difficulty", p.difficulty); put("review", p.review.name); put("schema", p.schemaVersion)
        put("data", data(p))
    }

    fun decode(o: JSONObject): WordPuzzle {
        val type = MechanicType.entries.firstOrNull { it.code == o.str("type") } ?: throw PackFormatException("unknown mechanic '${o.optString("type")}'")
        val lang = if (o.isNull("lang")) null else langOf(o.str("lang"))
        val id = o.str("id"); val diff = o.int("difficulty")
        val review = ReviewStatus.entries.firstOrNull { it.name == o.str("review") } ?: throw PackFormatException("unknown review status")
        val d = o.obj("data")
        return when (type) {
            MechanicType.ANCIENT_CIPHER -> AncientCipherPuzzle(
                id, lang, diff,
                d.arr("glyphs").objs().map { Glyph(it.int("id"), it.str("v")) },
                d.arr("symbols").strs(),
                d.arr("legend").objs().associate { it.int("g") to it.str("s") },
                d.arr("revealed").ints().toSet(),
                d.arr("clues").objs().map(::clueOf),
                d.arr("message").ints(),
                d.arr("answers").strs().toSet(),
                sourceOf(d), review,
            )
            MechanicType.WORD_LADDER -> WordLadderPuzzle(
                id, lang ?: throw PackFormatException("ladder needs a language"), diff, d.str("start"), d.str("end"), d.int("minSteps"),
                d.optBoolean("minimal"), if (d.has("maxSteps")) d.int("maxSteps") else null, d.optString("dict", ""), review,
            )
            MechanicType.REBUS -> RebusPuzzle(
                id, lang ?: throw PackFormatException("rebus needs a language"), diff, d.arr("terms").objs().map(::termOf),
                d.arr("rows").let { r -> (0 until r.length()).map { r.getJSONArray(it).ints() } },
                d.arr("answers").strs().toSet(), d.str("explanation"), d.optBoolean("formal", true), d.optBoolean("yo"), sourceOf(d), review,
            )
            MechanicType.CRYPTOGRAM -> CryptogramPuzzle(
                id, lang ?: throw PackFormatException("cryptogram needs a language"), diff, d.str("text"), d.arr("alphabet").strs(),
                d.arr("key").objs().associate { it.str("p") to it.str("c") }, d.arr("givens").strs().toSet(), d.arr("alternatives").strs().toSet(), sourceOf(d), review,
            )
            MechanicType.PROVERBS -> ProverbPuzzle(
                id, lang ?: throw PackFormatException("proverb needs a language"), diff, entryOf(d.obj("entry")), taskOf(d.obj("task")),
                d.arr("variants").strs().toSet(), d.optBoolean("yo"), review,
            )
            MechanicType.SEMANTIC_GROUPING -> SemanticPuzzle(
                id, lang ?: throw PackFormatException("grouping needs a language"), diff, d.arr("words").strs(),
                d.arr("groups").objs().map { SemanticGroup(it.str("id"), it.str("label"), it.arr("m").strs().toSet()) },
                d.arr("solutions").let { a -> (0 until a.length()).map { a.getJSONArray(it).strs().toSet() } }, sourceOf(d), review,
            )
        }
    }

    // ---- encode ----
    private fun data(p: WordPuzzle): JSONObject = JSONObject().apply {
        when (p) {
            is AncientCipherPuzzle -> {
                put("glyphs", arr(p.glyphs) { JSONObject().put("id", it.id).put("v", it.vector) }); put("symbols", arr(p.symbols) { it })
                put("legend", arr(p.legend.entries.sortedBy { it.key }) { JSONObject().put("g", it.key).put("s", it.value) })
                put("revealed", arr(p.revealed.sorted()) { it }); put("clues", arr(p.clues, ::clueJson))
                put("message", arr(p.message) { it }); put("answers", arr(p.answers.sorted()) { it }); putSource(p.source)
            }
            is WordLadderPuzzle -> {
                put("start", p.start); put("end", p.end); put("minSteps", p.minSteps); put("minimal", p.requireMinimal)
                p.maxSteps?.let { put("maxSteps", it) }; put("dict", p.dictionaryVersion)
            }
            is RebusPuzzle -> {
                put("terms", arr(p.terms, ::termJson)); put("rows", arr(p.rows) { r -> arr(r) { it } })
                put("answers", arr(p.answers.sorted()) { it }); put("explanation", p.explanation); put("formal", p.formal); put("yo", p.lenientYo); putSource(p.source)
            }
            is CryptogramPuzzle -> {
                put("text", p.plaintext); put("alphabet", arr(p.alphabet) { it })
                put("key", arr(p.key.entries.sortedBy { it.key }) { JSONObject().put("p", it.key).put("c", it.value) })
                put("givens", arr(p.givens.sorted()) { it }); put("alternatives", arr(p.alternatives.sorted()) { it }); putSource(p.source)
            }
            is ProverbPuzzle -> {
                put("entry", entryJson(p.entry)); put("task", taskJson(p.task)); put("variants", arr(p.variants.sorted()) { it }); put("yo", p.lenientYo)
            }
            is SemanticPuzzle -> {
                put("words", arr(p.words) { it })
                put("groups", arr(p.groups) { JSONObject().put("id", it.id).put("label", it.label).put("m", arr(it.members.sorted()) { m -> m }) })
                put("solutions", arr(p.solutions) { s -> arr(s.sorted()) { it } }); putSource(p.source)
            }
            else -> throw PackFormatException("unsupported puzzle class")
        }
    }

    private fun <T> arr(items: Iterable<T>, f: (T) -> Any?) = JSONArray().apply { items.forEach { put(f(it)) } }
    private fun JSONObject.putSource(s: ContentSource?) { if (s != null) put("source", sourceJson(s)) }
    private fun sourceJson(s: ContentSource) = JSONObject().put("name", s.name).put("license", s.license).put("url", s.url ?: JSONObject.NULL).put("attr", s.attribution ?: JSONObject.NULL)
    private fun sourceOf(d: JSONObject): ContentSource? = if (d.has("source")) sourceOf2(d.obj("source")) else null
    internal fun sourceOf2(o: JSONObject) = ContentSource(o.str("name"), o.str("license"), o.optStr("url"), o.optStr("attr"))
    internal fun sourceToJson(s: ContentSource) = sourceJson(s)

    private fun entryJson(e: ProverbEntry) = JSONObject().put("text", e.text).put("meaning", e.meaning).put("source", sourceJson(e.source))
    private fun entryOf(o: JSONObject) = ProverbEntry(o.str("text"), o.str("meaning"), sourceOf2(o.obj("source")))

    private fun clueJson(c: CipherClue): JSONObject = when (c) {
        is CipherClue.KnownWord -> JSONObject().put("k", "word").put("g", arr(c.glyphs) { it }).put("s", arr(c.symbols) { it })
        is CipherClue.Anchor -> JSONObject().put("k", "anchor").put("g", c.glyph).put("s", c.symbol)
        is CipherClue.Order -> JSONObject().put("k", "order").put("lo", c.lower).put("hi", c.higher)
        is CipherClue.Sum -> JSONObject().put("k", "sum").put("g", arr(c.glyphs) { it }).put("t", c.total)
    }

    private fun clueOf(o: JSONObject): CipherClue = when (o.str("k")) {
        "word" -> CipherClue.KnownWord(o.arr("g").ints(), o.arr("s").strs())
        "anchor" -> CipherClue.Anchor(o.int("g"), o.str("s"))
        "order" -> CipherClue.Order(o.int("lo"), o.int("hi"))
        "sum" -> CipherClue.Sum(o.arr("g").ints(), o.int("t"))
        else -> throw PackFormatException("unknown clue kind")
    }

    private fun termJson(t: RebusTerm): JSONObject = when (t) {
        is RebusTerm.Lit -> JSONObject().put("k", "lit").put("t", t.text)
        is RebusTerm.Pic -> JSONObject().put("k", "pic").put("w", t.word).put("pic", t.pictureId)
        is RebusTerm.Num -> JSONObject().put("k", "num").put("v", t.value)
        is RebusTerm.Drop -> JSONObject().put("k", "drop").put("s", termJson(t.src)).put("i", t.index)
        is RebusTerm.Pick -> JSONObject().put("k", "pick").put("s", termJson(t.src)).put("i", t.index)
        is RebusTerm.Replace -> JSONObject().put("k", "rep").put("s", termJson(t.src)).put("from", t.from).put("to", t.to)
        is RebusTerm.Reverse -> JSONObject().put("k", "rev").put("s", termJson(t.src))
        is RebusTerm.Add -> JSONObject().put("k", "add").put("s", termJson(t.src)).put("t", t.text).put("end", t.atEnd)
        is RebusTerm.Swap -> JSONObject().put("k", "swap").put("s", termJson(t.src)).put("i", t.i).put("j", t.j)
    }

    private fun termOf(o: JSONObject, depth: Int = 0): RebusTerm {
        if (depth > 8) throw PackFormatException("term nesting too deep")
        fun src() = termOf(o.obj("s"), depth + 1)
        return when (o.str("k")) {
            "lit" -> RebusTerm.Lit(o.str("t"))
            "pic" -> RebusTerm.Pic(o.str("w"), o.str("pic"))
            "num" -> RebusTerm.Num(o.int("v"))
            "drop" -> RebusTerm.Drop(src(), o.int("i"))
            "pick" -> RebusTerm.Pick(src(), o.int("i"))
            "rep" -> RebusTerm.Replace(src(), o.str("from"), o.str("to"))
            "rev" -> RebusTerm.Reverse(src())
            "add" -> RebusTerm.Add(src(), o.str("t"), o.optBoolean("end"))
            "swap" -> RebusTerm.Swap(src(), o.int("i"), o.int("j"))
            else -> throw PackFormatException("unknown rebus term")
        }
    }

    private fun taskJson(t: ProverbTask): JSONObject = when (t) {
        is ProverbTask.FillBlank -> JSONObject().put("k", "fill").put("i", t.maskedIndex).put("o", arr(t.options) { it })
        is ProverbTask.OrderWords -> JSONObject().put("k", "order").put("w", arr(t.shuffled) { it })
        is ProverbTask.MatchHalves -> JSONObject().put("k", "match").put("others", arr(t.others, ::entryJson))
        is ProverbTask.ByMeaning -> JSONObject().put("k", "meaning").put("o", arr(t.options) { it })
    }

    private fun taskOf(o: JSONObject): ProverbTask = when (o.str("k")) {
        "fill" -> ProverbTask.FillBlank(o.int("i"), o.arr("o").strs())
        "order" -> ProverbTask.OrderWords(o.arr("w").strs())
        "match" -> ProverbTask.MatchHalves(o.arr("others").objs().map(::entryOf))
        "meaning" -> ProverbTask.ByMeaning(o.arr("o").strs())
        else -> throw PackFormatException("unknown proverb task")
    }

    fun langOf(tag: String): ContentLanguage = ContentLanguage.entries.firstOrNull { it.tag == tag } ?: throw PackFormatException("unsupported language '$tag'")
}

// Strict readers: a wrong type or missing field is a format error, not a silent default.
internal fun JSONObject.str(k: String): String = if (has(k) && opt(k) is String) getString(k) else throw PackFormatException("missing text field '$k'")
internal fun JSONObject.optStr(k: String): String? = if (has(k) && !isNull(k)) opt(k) as? String else null
internal fun JSONObject.int(k: String): Int = (if (has(k)) opt(k) else null).let { if (it is Int) it else throw PackFormatException("missing number field '$k'") }
internal fun JSONObject.arr(k: String): JSONArray = if (has(k)) optJSONArray(k) ?: throw PackFormatException("'$k' must be a list") else throw PackFormatException("missing list '$k'")
internal fun JSONObject.obj(k: String): JSONObject = if (has(k)) optJSONObject(k) ?: throw PackFormatException("'$k' must be an object") else throw PackFormatException("missing object '$k'")
internal fun JSONArray.objs(): List<JSONObject> = (0 until length()).map { optJSONObject(it) ?: throw PackFormatException("list item must be an object") }
internal fun JSONArray.strs(): List<String> = (0 until length()).map { (opt(it) as? String) ?: throw PackFormatException("list item must be text") }
internal fun JSONArray.ints(): List<Int> = (0 until length()).map { (opt(it) as? Int) ?: throw PackFormatException("list item must be a number") }
