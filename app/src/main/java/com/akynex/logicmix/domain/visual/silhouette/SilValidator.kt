package com.akynex.logicmix.domain.visual.silhouette

import com.akynex.logicmix.domain.visual.mosaic.MCubic
import com.akynex.logicmix.domain.visual.mosaic.MGeo
import com.akynex.logicmix.domain.visual.mosaic.MPt
import com.akynex.logicmix.domain.visual.x.SearchBudget
import kotlin.math.abs

/**
 * Template checks. They run on first load of a task (off the main thread) and in the catalog test, never per finger move.
 * An empty list means the template is a valid, gap-free, overlap-free partition of its silhouette within the documented tolerances ([SilGeo.TOL],
 * [SilGeo.AREA_REL]). A cooperative [SearchBudget] bounds the pairwise work; an exhausted budget is reported as a problem, never as success.
 */
object SilValidator {
    private val ID = Regex("^[A-Za-z0-9_-]{1,32}$")
    private val ROT_STEPS = setOf(15, 30, 45, 60, 90, 120, 180)

    private fun closed(segs: List<MCubic>): Boolean =
        segs.isNotEmpty() && segs.indices.all { segs[it].p3.dist(segs[(it + 1) % segs.size].p0) < 1e-3 }

    fun check(p: SilPuzzle, budget: SearchBudget? = null): List<String> {
        val out = ArrayList<String>()
        if (p.formatVersion != SilBuilder.FORMAT) out += "unsupported format version ${p.formatVersion}"
        if (p.difficulty !in 1..5) out += "difficulty must be 1..5"
        if (p.rotStep !in ROT_STEPS) out += "rotation step must be one of $ROT_STEPS"
        if (p.guide !in 0..3) out += "guide must be 0..3"
        if (p.pieces.size !in 2..16) out += "piece count must be 2..16 (is ${p.pieces.size})"
        if (p.solution.size != p.pieces.size) { out += "solution size differs from piece count"; return out }
        if (p.pieces.map { it.id }.toSet().size != p.pieces.size || p.pieces.any { !ID.matches(it.id) }) out += "piece ids must be unique [A-Za-z0-9_-]{1,32}"
        if (p.width <= 0 || p.height <= 0) out += "bad size"
        if (!closed(p.outer)) { out += "silhouette outline is not closed"; return out }
        if (p.pieces.any { !closed(it.local) }) { out += "a piece outline is not closed"; return out }
        if (out.isNotEmpty()) return out

        val outerPoly = p.outerPoly
        if (SilGeo.selfIntersects(outerPoly)) out += "silhouette outline intersects itself"
        if (MGeo.signedArea(outerPoly) <= 0) out += "silhouette winding must be positive"
        if (p.outerArea < 1.0) out += "silhouette is degenerate"
        for (pc in p.pieces) {
            if (SilGeo.selfIntersects(pc.poly)) out += "piece ${pc.id} intersects itself"
            if (MGeo.signedArea(pc.poly) <= 0) out += "piece ${pc.id} winding must be positive (shared borders must run in opposite directions)"
            if (pc.area < 1.0) out += "piece ${pc.id} is degenerate"
            if (pc.poly.any { !it.x.isFinite() || !it.y.isFinite() }) out += "piece ${pc.id} has non finite coordinates"
        }
        if (out.isNotEmpty()) return out

        val sum = p.pieces.sumOf { it.area }
        if (abs(sum - p.outerArea) > SilGeo.AREA_REL * p.outerArea) out += "pieces cover area $sum, the silhouette has ${p.outerArea} (gap or overlap)"

        val sol = p.pieces.indices.map { p.solutionPoly(it) }
        val solInterior = p.pieces.indices.map { i -> p.pieces[i].interior.map { MPt(it.x + p.solution[i].x, it.y + p.solution[i].y) } }
        for (i in sol.indices) {
            if (!SilGeo.inside(sol[i], solInterior[i], outerPoly)) out += "piece ${p.pieces[i].id} leaves the silhouette"
        }
        for (i in sol.indices) for (j in i + 1 until sol.size) {
            if (budget != null && !budget.tick()) { out += "validation budget exhausted"; return out }
            if (SilGeo.overlap(sol[i], solInterior[i], sol[j], solInterior[j])) out += "pieces ${p.pieces[i].id} and ${p.pieces[j].id} overlap"
        }
        // Every inner edge must lie on the silhouette boundary or on a neighbour's boundary (shared border, no sliver gap).
        for (i in sol.indices) {
            val poly = sol[i]
            for (k in poly.indices) {
                val a = poly[k]; val b = poly[(k + 1) % poly.size]
                val mid = MPt((a.x + b.x) / 2, (a.y + b.y) / 2)
                if (SilGeo.distToBoundary(outerPoly, mid) <= SilGeo.TOL) continue
                val shared = sol.indices.any { j -> j != i && SilGeo.distToBoundary(sol[j], mid) <= SilGeo.TOL }
                if (!shared) { out += "piece ${p.pieces[i].id} has an inner edge without a neighbour (gap)"; break }
            }
        }
        return out
    }
}
