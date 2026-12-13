package com.akynex.logicmix.domain.visual.comp

/** An expression over the operands A, B, C, D. A leaf may carry a transform in the shared frame (turn about the field centre, then mirror). */
sealed interface CExpr {
    /** Quarter turns clockwise, 0..3, and a mirror about the vertical centre line. The mirror is applied first. */
    data class Leaf(val index: Int, val rot: Int = 0, val mirror: Boolean = false) : CExpr
    data class Bin(val op: CompOp, val left: CExpr, val right: CExpr) : CExpr
}

/** One evaluated sub-expression, for the step display, the hints and the debug report. */
class CompStep(val expr: CExpr, val region: Region)

/** Evaluates expressions, prints them, and reads the compact template syntax used by the catalog: `(A|Bm)&Cr`. */
object CompExpr {
    /** Letters A-D are operands; suffix r = 90 degrees clockwise, R = 180, l = 270, m = mirror. Operators: | union, & intersection, \ difference, ^ xor. */
    fun parse(src: String): CExpr = Parser(src).let { it.chain().also { _ -> require(it.pos == src.length) { "bad template $src" } } }

    private class Parser(val src: String) {
        var pos = 0
        fun term(): CExpr {
            val c = src[pos]
            if (c == '(') { pos++; val e = chain(); require(src[pos] == ')'); pos++; return e }
            require(c in 'A'..'D') { "bad template $src" }
            pos++
            var rot = 0; var mir = false
            while (pos < src.length && src[pos] in "rRlm") { when (src[pos]) { 'r' -> rot = 1; 'R' -> rot = 2; 'l' -> rot = 3; else -> mir = true }; pos++ }
            return CExpr.Leaf(c - 'A', rot, mir)
        }
        fun chain(): CExpr {
            var e = term()
            while (pos < src.length && CompOp.byKey(src[pos]) != null) { val op = CompOp.byKey(src[pos])!!; pos++; e = CExpr.Bin(op, e, term()) }
            return e
        }
    }

    fun turnSymbol(rot: Int) = when (rot) { 1 -> "90°"; 2 -> "180°"; 3 -> "270°"; else -> "" }

    fun text(e: CExpr, top: Boolean = true): String = when (e) {
        is CExpr.Leaf -> "${"ABCD"[e.index]}${turnSymbol(e.rot)}${if (e.mirror) "↔" else ""}"
        is CExpr.Bin -> (text(e.left, false) + " ${e.op.symbol} " + text(e.right, false)).let { if (top) it else "($it)" }
    }

    fun leaves(e: CExpr): List<CExpr.Leaf> = when (e) { is CExpr.Leaf -> listOf(e); is CExpr.Bin -> leaves(e.left) + leaves(e.right) }
    fun opCount(e: CExpr): Int = if (e is CExpr.Bin) 1 + opCount(e.left) + opCount(e.right) else 0
    fun depth(e: CExpr): Int = if (e is CExpr.Bin) 1 + maxOf(depth(e.left), depth(e.right)) else 0
    fun ops(e: CExpr): Set<CompOp> = if (e is CExpr.Bin) setOf(e.op) + ops(e.left) + ops(e.right) else emptySet()

    fun leafRegion(l: CExpr.Leaf, operands: List<Region>): Region {
        val base = operands[l.index]
        return CompGeom.rotate(if (l.mirror) CompGeom.mirror(base) else base, l.rot)
    }

    fun eval(e: CExpr, operands: List<Region>): Region = when (e) {
        is CExpr.Leaf -> leafRegion(e, operands)
        is CExpr.Bin -> CompGeom.op(eval(e.left, operands), eval(e.right, operands), e.op)
    }

    /** Every operation node in evaluation order (inner first), with its result. */
    fun steps(e: CExpr, operands: List<Region>): List<CompStep> {
        val out = ArrayList<CompStep>()
        fun go(x: CExpr): Region = when (x) {
            is CExpr.Leaf -> leafRegion(x, operands)
            is CExpr.Bin -> CompGeom.op(go(x.left), go(x.right), x.op).also { out.add(CompStep(x, it)) }
        }
        go(e)
        return out
    }

    /** The first operation to be carried out: the left-most innermost binary node. */
    fun firstOp(e: CExpr): CExpr.Bin? = when (e) { is CExpr.Leaf -> null; is CExpr.Bin -> firstOp(e.left) ?: firstOp(e.right) ?: e }
}

/** What went wrong in a plausible wrong answer: [kind] is a stable tag, [detail] says where (for the debug panel only). */
data class CompReason(val kind: String, val detail: String)

class CompMutant(val expr: CExpr, val reason: CompReason)

/** Typical solver mistakes: each mutant differs from the correct expression by exactly one logical error. */
object CompMistakes {
    fun all(e: CExpr): List<CompMutant> {
        val out = ArrayList<CompMutant>()
        fun walk(x: CExpr, rebuild: (CExpr) -> CExpr) {
            when (x) {
                is CExpr.Leaf -> {
                    for (r in 0..3) if (r != x.rot) out.add(CompMutant(rebuild(x.copy(rot = r)), CompReason("rotation", "${text(x)} turn $r")))
                    out.add(CompMutant(rebuild(x.copy(mirror = !x.mirror)), CompReason("mirror", "${text(x)} mirror ${!x.mirror}")))
                }
                is CExpr.Bin -> {
                    val here = CompExpr.text(x, false)
                    for (o in CompOp.entries) if (o != x.op) out.add(CompMutant(rebuild(x.copy(op = o)), CompReason(if (x.op == CompOp.UNION && o == CompOp.XOR) "xor_for_union" else "op_swap", "$here: ${x.op.symbol} -> ${o.symbol}")))
                    if (x.op == CompOp.DIFF) out.add(CompMutant(rebuild(CExpr.Bin(x.op, x.right, x.left)), CompReason("order", "$here: operands swapped")))
                    out.add(CompMutant(rebuild(x.left), CompReason("skip", "$here: operation skipped, left kept")))
                    out.add(CompMutant(rebuild(x.right), CompReason("skip", "$here: operation skipped, right kept")))
                    val l = x.left; val r = x.right
                    if (l is CExpr.Bin) out.add(CompMutant(rebuild(CExpr.Bin(l.op, l.left, CExpr.Bin(x.op, l.right, r))), CompReason("paren", "$here: bracket moved right")))
                    if (r is CExpr.Bin) out.add(CompMutant(rebuild(CExpr.Bin(r.op, CExpr.Bin(x.op, l, r.left), r.right)), CompReason("paren", "$here: bracket moved left")))
                    walk(x.left) { n -> rebuild(x.copy(left = n)) }
                    walk(x.right) { n -> rebuild(x.copy(right = n)) }
                }
            }
        }
        walk(e) { it }
        return out
    }

    private fun text(l: CExpr.Leaf) = CompExpr.text(l)
}
