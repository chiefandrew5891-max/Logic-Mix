package com.akynex.logicmix.domain.visual.silhouette

import com.akynex.logicmix.domain.visual.mosaic.MGeo
import com.akynex.logicmix.domain.visual.mosaic.MPt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.atan2
import kotlin.math.ceil
import com.akynex.logicmix.domain.visual.mosaic.MCubic

/** Raised for any template the importer cannot accept; the message is for the template author, never shown to players. */
class SilImportException(message: String) : Exception(message)

/** 2x3 affine matrix as in SVG: x' = a x + c y + e, y' = b x + d y + f. */
class SilAffine(val a: Double, val b: Double, val c: Double, val d: Double, val e: Double, val f: Double) {
    /** this * o: o is applied first. */
    fun times(o: SilAffine) = SilAffine(
        a * o.a + c * o.b, b * o.a + d * o.b, a * o.c + c * o.d, b * o.c + d * o.d, a * o.e + c * o.f + e, b * o.e + d * o.f + f,
    )

    fun map(p: MPt) = MPt(a * p.x + c * p.y + e, b * p.x + d * p.y + f)

    companion object {
        val IDENTITY = SilAffine(1.0, 0.0, 0.0, 1.0, 0.0, 0.0)
    }
}

/**
 * Importer of the supported SVG subset (see docs/SILHOUETTE_SVG_TEMPLATE_STANDARD.md). It runs at catalog preparation time or on first load of a
 * task; it never touches rasters. Supported: `<svg viewBox|width|height>`, `<g transform>`, `<path id d transform fill data-*>`; path commands
 * M m L l H h V v C c S s Q q T t A a Z z; transforms translate, scale, rotate, skewX, skewY, matrix. Everything else (filters, gradients, animation,
 * styles, `<use>`...) is ignored; `<text>`, `<image>` and `<foreignObject>` are rejected.
 */
object SilSvg {
    class SvgPath(val id: String, val segs: List<MCubic>, val fill: Int?)
    class Template(val width: Double, val height: Double, val outer: List<MCubic>, val pieces: List<SvgPath>)

    /** The longer side of every imported template is scaled to this many board units. */
    const val BOARD = 100.0
    private const val CLOSE_EPS = 1e-6
    private val FORBIDDEN = setOf("text", "image", "foreignobject", "script")
    private val OUTER_IDS = setOf("silhouette", "outline")

    // ---------------------------------------------------------------- path data

    private class Scan(val s: String) {
        var i = 0
        fun skipSep() { while (i < s.length && (s[i] == ' ' || s[i] == ',' || s[i] == '\n' || s[i] == '\t' || s[i] == '\r')) i++ }
        fun atNumber(): Boolean { skipSep(); return i < s.length && (s[i].isDigit() || s[i] == '-' || s[i] == '+' || s[i] == '.') }
        fun number(): Double {
            skipSep()
            val st = i
            if (i < s.length && (s[i] == '-' || s[i] == '+')) i++
            var digits = 0
            while (i < s.length && s[i].isDigit()) { i++; digits++ }
            if (i < s.length && s[i] == '.') { i++; while (i < s.length && s[i].isDigit()) { i++; digits++ } }
            if (digits == 0) throw SilImportException("number expected at $st in path data")
            if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                val save = i; i++
                if (i < s.length && (s[i] == '-' || s[i] == '+')) i++
                if (i < s.length && s[i].isDigit()) while (i < s.length && s[i].isDigit()) i++ else i = save
            }
            val v = s.substring(st, i).toDouble()
            if (!v.isFinite()) throw SilImportException("non finite number")
            return v
        }
        fun flag(): Boolean { skipSep(); val c = s.getOrNull(i) ?: throw SilImportException("arc flag expected"); i++; return when (c) { '0' -> false; '1' -> true; else -> throw SilImportException("bad arc flag '$c'") } }
    }

    private fun quad(p0: MPt, q: MPt, p2: MPt) = MCubic(p0, p0 + (q - p0) * (2.0 / 3), p2 + (q - p2) * (2.0 / 3), p2)

    /** SVG endpoint arc to cubic segments of at most 90 degrees; a degenerate arc becomes a line, as the SVG specification says. */
    private fun arc(p0: MPt, rx0: Double, ry0: Double, phiDeg: Double, large: Boolean, sweep: Boolean, p1: MPt): List<MCubic> {
        if (p0.dist(p1) < 1e-12) return emptyList()
        var rx = abs(rx0); var ry = abs(ry0)
        if (rx < 1e-12 || ry < 1e-12) return listOf(MCubic.line(p0, p1))
        val phi = phiDeg * PI / 180
        val cp = cos(phi); val sp = sin(phi)
        val dx = (p0.x - p1.x) / 2; val dy = (p0.y - p1.y) / 2
        val x1 = cp * dx + sp * dy; val y1 = -sp * dx + cp * dy
        val lam = x1 * x1 / (rx * rx) + y1 * y1 / (ry * ry)
        if (lam > 1) { val k = sqrt(lam); rx *= k; ry *= k }
        val num = rx * rx * ry * ry - rx * rx * y1 * y1 - ry * ry * x1 * x1
        val den = rx * rx * y1 * y1 + ry * ry * x1 * x1
        var co = if (den < 1e-18) 0.0 else sqrt(max(0.0, num / den))
        if (large == sweep) co = -co
        val cxp = co * rx * y1 / ry; val cyp = -co * ry * x1 / rx
        val cx = cp * cxp - sp * cyp + (p0.x + p1.x) / 2
        val cy = sp * cxp + cp * cyp + (p0.y + p1.y) / 2
        val th1 = atan2((y1 - cyp) / ry, (x1 - cxp) / rx)
        var dth = atan2((-y1 - cyp) / ry, (-x1 - cxp) / rx) - th1
        if (sweep && dth < 0) dth += 2 * PI
        if (!sweep && dth > 0) dth -= 2 * PI
        val n = max(1, ceil(abs(dth) / (PI / 2) - 1e-9).toInt())
        val step = dth / n
        val t = 4.0 / 3 * tan(step / 4)
        fun pt(a: Double) = MPt(cx + rx * cos(a) * cp - ry * sin(a) * sp, cy + rx * cos(a) * sp + ry * sin(a) * cp)
        fun der(a: Double) = MPt(-rx * sin(a) * cp - ry * cos(a) * sp, -rx * sin(a) * sp + ry * cos(a) * cp)
        val out = ArrayList<MCubic>(n)
        var prev = p0
        for (k in 0 until n) {
            val a0 = th1 + k * step; val a1 = a0 + step
            val end = if (k == n - 1) p1 else pt(a1)
            out += MCubic(prev, prev + der(a0) * t, end + der(a1) * -t, end)
            prev = end
        }
        return out
    }

    /** Parses path data into closed subpaths of cubic segments (every line, quadratic and arc is converted), mapped through [m]. */
    fun parsePath(d: String, m: SilAffine = SilAffine.IDENTITY): List<List<MCubic>> {
        val sc = Scan(d)
        val subs = ArrayList<List<MCubic>>()
        var cur = ArrayList<MCubic>()
        var start = MPt(0.0, 0.0); var pos = start
        var lastCtl: MPt? = null; var lastQ: MPt? = null
        var cmd = ' '
        var open = false

        fun finish(closeExplicit: Boolean) {
            if (!open) return
            if (cur.isEmpty()) throw SilImportException("empty subpath")
            if (pos.dist(start) > CLOSE_EPS) {
                if (!closeExplicit) throw SilImportException("subpath is not closed (needs Z or an end point equal to the start)")
                cur += MCubic.line(pos, start)
            }
            subs += cur.map { MCubic(m.map(it.p0), m.map(it.c1), m.map(it.c2), m.map(it.p3)) }
            cur = ArrayList(); pos = start; open = false
        }

        while (true) {
            sc.skipSep()
            if (sc.i >= d.length) break
            val c = d[sc.i]
            if (c.isLetter()) { cmd = c; sc.i++ } else if (cmd == ' ') throw SilImportException("path data must start with M")
            else if (cmd == 'Z' || cmd == 'z') throw SilImportException("number after Z without a command")
            val rel = cmd.isLowerCase()
            fun px(v: Double) = if (rel) pos.x + v else v
            fun py(v: Double) = if (rel) pos.y + v else v
            when (cmd.uppercaseChar()) {
                'M' -> {
                    finish(false)
                    if (!sc.atNumber()) throw SilImportException("M needs coordinates")
                    val x = px(sc.number()); val y = py(sc.number())
                    pos = MPt(x, y); start = pos; open = true; lastCtl = null; lastQ = null
                    cmd = if (rel) 'l' else 'L'
                }
                'L' -> { val x = px(sc.number()); val y = py(sc.number()); val n = MPt(x, y); cur += MCubic.line(pos, n); pos = n; lastCtl = null; lastQ = null }
                'H' -> { val n = MPt(px(sc.number()), pos.y); cur += MCubic.line(pos, n); pos = n; lastCtl = null; lastQ = null }
                'V' -> { val n = MPt(pos.x, py(sc.number())); cur += MCubic.line(pos, n); pos = n; lastCtl = null; lastQ = null }
                'C' -> {
                    val c1 = MPt(px(sc.number()), py(sc.number())); val c2 = MPt(px(sc.number()), py(sc.number())); val n = MPt(px(sc.number()), py(sc.number()))
                    cur += MCubic(pos, c1, c2, n); pos = n; lastCtl = c2; lastQ = null
                }
                'S' -> {
                    val c1 = lastCtl?.let { pos + (pos - it) } ?: pos
                    val c2 = MPt(px(sc.number()), py(sc.number())); val n = MPt(px(sc.number()), py(sc.number()))
                    cur += MCubic(pos, c1, c2, n); pos = n; lastCtl = c2; lastQ = null
                }
                'Q' -> {
                    val q = MPt(px(sc.number()), py(sc.number())); val n = MPt(px(sc.number()), py(sc.number()))
                    cur += quad(pos, q, n); pos = n; lastQ = q; lastCtl = null
                }
                'T' -> {
                    val q = lastQ?.let { pos + (pos - it) } ?: pos
                    val n = MPt(px(sc.number()), py(sc.number()))
                    cur += quad(pos, q, n); pos = n; lastQ = q; lastCtl = null
                }
                'A' -> {
                    val rx = sc.number(); val ry = sc.number(); val rot = sc.number(); val large = sc.flag(); val sweep = sc.flag()
                    val n = MPt(px(sc.number()), py(sc.number()))
                    cur += arc(pos, rx, ry, rot, large, sweep, n); pos = n; lastCtl = null; lastQ = null
                }
                'Z' -> { finish(true); lastCtl = null; lastQ = null }
                else -> throw SilImportException("unsupported path command '$cmd'")
            }
            if (open && cmd.uppercaseChar() != 'M' && !sc.atNumber() && sc.i < d.length && !d[sc.i].isLetter()) throw SilImportException("unexpected character '${d[sc.i]}'")
        }
        finish(false)
        if (subs.isEmpty()) throw SilImportException("no path data")
        return subs
    }

    // ---------------------------------------------------------------- transforms and units

    fun parseTransform(t: String?): SilAffine {
        if (t.isNullOrBlank()) return SilAffine.IDENTITY
        var m = SilAffine.IDENTITY
        val re = Regex("""([a-zA-Z]+)\s*\(([^)]*)\)""")
        var consumed = 0
        for (g in re.findAll(t)) {
            val a = g.groupValues[2].split(Regex("[\\s,]+")).filter { it.isNotEmpty() }.map { it.toDoubleOrNull() ?: throw SilImportException("bad transform '$t'") }
            val n = when (g.groupValues[1]) {
                "translate" -> SilAffine(1.0, 0.0, 0.0, 1.0, a.getOrNull(0) ?: throw SilImportException("bad translate"), a.getOrElse(1) { 0.0 })
                "scale" -> { val sx = a.getOrNull(0) ?: throw SilImportException("bad scale"); SilAffine(sx, 0.0, 0.0, a.getOrElse(1) { sx }, 0.0, 0.0) }
                "rotate" -> {
                    val r = (a.getOrNull(0) ?: throw SilImportException("bad rotate")) * PI / 180
                    val rot = SilAffine(cos(r), sin(r), -sin(r), cos(r), 0.0, 0.0)
                    if (a.size >= 3) SilAffine(1.0, 0.0, 0.0, 1.0, a[1], a[2]).times(rot).times(SilAffine(1.0, 0.0, 0.0, 1.0, -a[1], -a[2])) else rot
                }
                "skewX" -> SilAffine(1.0, 0.0, tan((a.getOrNull(0) ?: 0.0) * PI / 180), 1.0, 0.0, 0.0)
                "skewY" -> SilAffine(1.0, tan((a.getOrNull(0) ?: 0.0) * PI / 180), 0.0, 1.0, 0.0, 0.0)
                "matrix" -> if (a.size == 6) SilAffine(a[0], a[1], a[2], a[3], a[4], a[5]) else throw SilImportException("bad matrix")
                else -> throw SilImportException("unsupported transform '${g.groupValues[1]}'")
            }
            m = m.times(n)
            consumed += g.value.length
        }
        if (m === SilAffine.IDENTITY && t.isNotBlank()) throw SilImportException("bad transform '$t'")
        return m
    }

    /** CSS length to user units (96 dpi); a plain number or px is itself. */
    fun lengthPx(v: String?): Double? {
        val s = v?.trim() ?: return null
        val m = Regex("""^([+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?)\s*(px|pt|pc|mm|cm|in)?$""").matchEntire(s) ?: return null
        val n = m.groupValues[1].toDouble()
        return when (m.groupValues[2]) { "pt" -> n * 96 / 72; "pc" -> n * 16; "mm" -> n * 96 / 25.4; "cm" -> n * 96 / 2.54; "in" -> n * 96; else -> n }
    }

    private fun color(s: String?): Int? {
        val v = s?.trim() ?: return null
        val m = Regex("""^#([0-9a-fA-F]{6})$""").matchEntire(v) ?: Regex("""^#([0-9a-fA-F]{3})$""").matchEntire(v)?.let { r ->
            return r.groupValues[1].map { "$it$it" }.joinToString("").toInt(16)
        } ?: return null
        return m.groupValues[1].toInt(16)
    }

    // ---------------------------------------------------------------- the document

    private val TAG = Regex("""<\s*(/?)\s*([A-Za-z][\w:-]*)([^>]*?)(/?)\s*>""", RegexOption.DOT_MATCHES_ALL)
    private val ATTR = Regex("""([\w:-]+)\s*=\s*("([^"]*)"|'([^']*)')""")

    private fun attrs(s: String): Map<String, String> = ATTR.findAll(s).associate { it.groupValues[1] to (it.groups[3]?.value ?: it.groups[4]?.value ?: "") }

    /** Winding is normalised so every imported outline has a positive shoelace area; neighbours then traverse a shared border in opposite directions. */
    private fun oriented(segs: List<MCubic>): List<MCubic> =
        if (MGeo.signedArea(MGeo.flatten(segs)) >= 0) segs else segs.reversed().map { it.reversed() }

    fun parse(svg: String): Template {
        if (svg.length > 400_000) throw SilImportException("template is too large")
        val clean = svg.replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "").replace(Regex("<\\?.*?\\?>", RegexOption.DOT_MATCHES_ALL), "")
        var vb: DoubleArray? = null
        var w = 0.0; var h = 0.0
        val stack = ArrayList<SilAffine>()
        stack += SilAffine.IDENTITY
        var sawSvg = false
        val raw = ArrayList<Triple<String, List<MCubic>, Int?>>()
        for (t in TAG.findAll(clean)) {
            val closing = t.groupValues[1] == "/"; val name = t.groupValues[2].lowercase().substringAfter(':'); val selfClose = t.groupValues[4] == "/"
            val at = attrs(t.groupValues[3])
            if (name in FORBIDDEN && !closing) throw SilImportException("<$name> is not allowed in a template")
            when (name) {
                "svg" -> if (!closing && !sawSvg) {
                    sawSvg = true
                    at["viewBox"]?.let { v ->
                        val n = v.trim().split(Regex("[\\s,]+")).map { it.toDoubleOrNull() }
                        if (n.size != 4 || n.any { it == null } || n[2]!! <= 0 || n[3]!! <= 0) throw SilImportException("bad viewBox")
                        vb = n.map { it!! }.toDoubleArray()
                    }
                    w = lengthPx(at["width"]) ?: 0.0; h = lengthPx(at["height"]) ?: 0.0
                    if (vb == null) {
                        if (w <= 0 || h <= 0) throw SilImportException("template needs a viewBox (or numeric width and height)")
                        vb = doubleArrayOf(0.0, 0.0, w, h)
                    }
                }
                "g" -> if (closing) { if (stack.size > 1) stack.removeAt(stack.size - 1) } else if (!selfClose) stack += stack.last().times(parseTransform(at["transform"]))
                "path" -> if (!closing) {
                    val id = at["id"] ?: throw SilImportException("every path needs an id")
                    val d = at["d"] ?: throw SilImportException("path '$id' has no d")
                    val subs = parsePath(d, stack.last().times(parseTransform(at["transform"])))
                    if (subs.size != 1) throw SilImportException("path '$id' must have exactly one closed contour (found ${subs.size})")
                    raw += Triple(id, subs[0], color(at["data-color"]) ?: color(at["fill"]))
                }
            }
        }
        val box = vb ?: throw SilImportException("no <svg> element")
        val s = BOARD / max(box[2], box[3])
        val norm = SilAffine(s, 0.0, 0.0, s, -box[0] * s, -box[1] * s)
        fun fix(segs: List<MCubic>) = oriented(segs.map { MCubic(norm.map(it.p0), norm.map(it.c1), norm.map(it.c2), norm.map(it.p3)) })
        val outers = raw.filter { it.first.lowercase() in OUTER_IDS }
        if (outers.size != 1) throw SilImportException("exactly one path with id 'silhouette' is required (found ${outers.size})")
        val pieces = raw.filter { it.first.lowercase() !in OUTER_IDS }.map { SvgPath(it.first, fix(it.second), it.third) }
        if (pieces.map { it.id }.toSet().size != pieces.size) throw SilImportException("duplicate piece ids")
        return Template(box[2] * s, box[3] * s, fix(outers[0].second), pieces.sortedBy { it.id })
    }

    // ---------------------------------------------------------------- compact path text

    private fun fmt(v: Double): String {
        val r = Math.round(v * 1000.0) / 1000.0
        val t = if (r == Math.rint(r) && abs(r) < 1e9) r.toLong().toString() else r.toString()
        return if (t == "-0") "0" else t
    }

    /** Absolute M, C, Z text with 3 decimals; it is itself valid SVG path data, so the importer reads it back. */
    fun encodePath(segs: List<MCubic>): String {
        val sb = StringBuilder("M").append(fmt(segs[0].p0.x)).append(' ').append(fmt(segs[0].p0.y))
        for (s in segs) sb.append('C').append(fmt(s.c1.x)).append(' ').append(fmt(s.c1.y)).append(' ').append(fmt(s.c2.x)).append(' ').append(fmt(s.c2.y))
            .append(' ').append(fmt(s.p3.x)).append(' ').append(fmt(s.p3.y))
        return sb.append('Z').toString()
    }

    fun decodePath(d: String): List<MCubic> = parsePath(d).single()

}
