package com.akynex.logicmix.domain.mechanical.gear

enum class GearProblemKind { OUT_OF_BOUNDS, COLLISION, INCOMPATIBLE_MODULE }

data class GearProblem(val kind: GearProblemKind, val axleA: Int, val axleB: Int = -1)

/** Teeth of rim [rimA] of axle [a] engage rim [rimB] of axle [b]; [angle] is the direction from a to b. */
class GearMesh(val a: Int, val rimA: Int, val b: Int, val rimB: Int, val angle: Double)

class GearAnalysis(val problems: List<GearProblem>, val meshes: List<GearMesh>)

/**
 * Kinematics of one configuration. [omega] holds the exact angular speed of every driven axle in units of the motor speed
 * (positive = clockwise). [phases] are tooth phases that keep meshing teeth interleaved while the gears turn.
 */
class GearSim(val omega: Map<Int, Frac>, private val phases: Map<Int, Double>, val jammed: Boolean) {
    fun phase(axle: Int, rimIndex: Int): Double = phases[axle * 8 + rimIndex] ?: 0.0
}

class GearEval(val analysis: GearAnalysis, val sim: GearSim, val solved: Boolean)

/** Pure geometry and kinematics of a gear train; no screen coordinates and no rendering. */
object GearPhysics {
    private const val CLEARANCE_EPS = GearMath.EPS

    fun piecesOn(task: GearTask, placed: Map<Int, String>): Map<Int, GearPiece> {
        val out = LinkedHashMap<Int, GearPiece>()
        for (a in task.axles) a.fixed?.let { out[a.id] = it }
        for ((axle, pieceId) in placed) task.piece(pieceId)?.let { out[axle] = it }
        return out
    }

    fun analyze(task: GearTask, pieces: Map<Int, GearPiece>): GearAnalysis {
        val problems = ArrayList<GearProblem>()
        val meshes = ArrayList<GearMesh>()
        val ids = pieces.keys.sorted()
        for (id in ids) {
            val a = task.axle(id)
            val r = pieces.getValue(id).reach
            if (a.x - r < -CLEARANCE_EPS || a.y - r < -CLEARANCE_EPS || a.x + r > task.size + CLEARANCE_EPS || a.y + r > task.size + CLEARANCE_EPS) {
                problems += GearProblem(GearProblemKind.OUT_OF_BOUNDS, id)
            }
        }
        for (i in ids.indices) for (j in i + 1 until ids.size) {
            val ax = task.axle(ids[i])
            val bx = task.axle(ids[j])
            val pa = pieces.getValue(ids[i])
            val pb = pieces.getValue(ids[j])
            val dx = bx.x - ax.x
            val dy = bx.y - ax.y
            val d = StrictMath.sqrt(dx * dx + dy * dy)
            pa.rims.forEachIndexed { ia, ra ->
                pb.rims.forEachIndexed { ib, rb ->
                    if (ra.plane != rb.plane) return@forEachIndexed
                    val sum = pa.radius(ra) + pb.radius(rb)
                    if (kotlin.math.abs(d - sum) <= GearMath.EPS) {
                        if (kotlin.math.abs(pa.moduleOf(ra) - pb.moduleOf(rb)) > 1e-9) problems += GearProblem(GearProblemKind.INCOMPATIBLE_MODULE, ids[i], ids[j])
                        else meshes += GearMesh(ids[i], ia, ids[j], ib, StrictMath.atan2(dy, dx))
                    } else if (d < pa.outerRadius(ra) + pb.outerRadius(rb) - GearMath.EPS) {
                        problems += GearProblem(GearProblemKind.COLLISION, ids[i], ids[j])
                    }
                }
            }
        }
        return GearAnalysis(problems, meshes)
    }

    /** Spreads motion from the motor through exact meshes; contradicting speeds (a locked loop) jam the whole train. */
    fun simulate(task: GearTask, pieces: Map<Int, GearPiece>, analysis: GearAnalysis): GearSim {
        val motor = task.motorAxle.id
        if (motor !in pieces) return GearSim(emptyMap(), emptyMap(), false)
        class Edge(val from: Int, val fromRim: Int, val to: Int, val toRim: Int, val angle: Double)
        val adj = HashMap<Int, MutableList<Edge>>()
        for (m in analysis.meshes) {
            adj.getOrPut(m.a) { ArrayList() } += Edge(m.a, m.rimA, m.b, m.rimB, m.angle)
            adj.getOrPut(m.b) { ArrayList() } += Edge(m.b, m.rimB, m.a, m.rimA, m.angle + Math.PI)
        }
        val omega = LinkedHashMap<Int, Frac>()
        val phases = HashMap<Int, Double>()
        omega[motor] = Frac.ONE
        var jammed = false
        val queue = ArrayDeque<Int>()
        queue.addLast(motor)
        while (queue.isNotEmpty()) {
            val u = queue.removeFirst()
            val pu = pieces.getValue(u)
            for (e in adj[u].orEmpty()) {
                val pv = pieces.getValue(e.to)
                val zu = pu.rims[e.fromRim].teeth
                val zv = pv.rims[e.toRim].teeth
                val w = -omega.getValue(u) * Frac.of(zu.toLong(), zv.toLong())
                val known = omega[e.to]
                if (known != null) {
                    if (known != w) jammed = true
                    continue
                }
                omega[e.to] = w
                val thetaA = phases[u * 8 + e.fromRim] ?: 0.0
                phases[e.to * 8 + e.toRim] = e.angle + Math.PI + (Math.PI - (thetaA - e.angle) * zu) / zv
                queue.addLast(e.to)
            }
        }
        return GearSim(omega, phases, jammed)
    }

    fun evaluate(task: GearTask, placed: Map<Int, String>): GearEval {
        val pieces = piecesOn(task, placed)
        val analysis = analyze(task, pieces)
        val sim = simulate(task, pieces, analysis)
        return GearEval(analysis, sim, isSolved(task, pieces, analysis, sim))
    }

    private fun isSolved(task: GearTask, pieces: Map<Int, GearPiece>, analysis: GearAnalysis, sim: GearSim): Boolean {
        if (analysis.problems.isNotEmpty() || sim.jammed || task.targets.isEmpty()) return false
        return task.targets.all { t ->
            val w = sim.omega[t.axleId] ?: return@all false
            t.axleId in pieces && (t.direction == null || w.sign == t.direction) && (t.ratio == null || w.abs() == t.ratio)
        }
    }

    /**
     * Whether the action itself is allowed: a free axle that is empty and an inventory part that is not already on the field.
     * This says nothing about whether the result is correct; correctness is judged only by [evaluate] on the final check.
     */
    fun canSeat(task: GearTask, placed: Map<Int, String>, pieceId: String, axleId: Int): Boolean {
        val axle = task.axles.firstOrNull { it.id == axleId } ?: return false
        return axle.role == AxleRole.FREE && axleId !in placed && task.piece(pieceId) != null && pieceId !in placed.values
    }

    /** Solver-side test: whether [pieceId] may be put on [axleId] now: free axle, unused piece, and the whole train stays geometrically sound. */
    fun canPlace(task: GearTask, placed: Map<Int, String>, pieceId: String, axleId: Int): Boolean {
        val axle = task.axles.firstOrNull { it.id == axleId } ?: return false
        if (axle.role != AxleRole.FREE || axleId in placed || task.piece(pieceId) == null || pieceId in placed.values) return false
        return analyze(task, piecesOn(task, placed + (axleId to pieceId))).problems.isEmpty()
    }

    /** Why a placement was refused, for gentle feedback; null when it is allowed. */
    fun refusal(task: GearTask, placed: Map<Int, String>, pieceId: String, axleId: Int): GearProblemKind? {
        if (canPlace(task, placed, pieceId, axleId)) return null
        val axle = task.axles.firstOrNull { it.id == axleId }
        if (axle == null || axle.role != AxleRole.FREE || axleId in placed) return GearProblemKind.COLLISION
        return analyze(task, piecesOn(task, placed + (axleId to pieceId))).problems.firstOrNull { it.axleA == axleId || it.axleB == axleId }?.kind
            ?: GearProblemKind.COLLISION
    }
}
