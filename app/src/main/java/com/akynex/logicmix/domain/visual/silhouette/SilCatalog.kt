package com.akynex.logicmix.domain.visual.silhouette

import com.akynex.logicmix.domain.visual.mosaic.MPt
import com.akynex.logicmix.domain.visual.x.GenOut
import com.akynex.logicmix.domain.visual.x.VxMechanic
import com.akynex.logicmix.domain.visual.x.VxMechanicDef
import kotlin.random.Random

/** Mechanic definition: tasks come from SVG templates, never from a random generator; the generic self checks of the kernel still apply. */
object SilGen : VxMechanicDef<SilPuzzle, SilState, SilAct>(VxMechanic.TANGRAM, SilRules) {
    override fun generateOnce(d: Int, rnd: Random, id: String, genVersion: Int): GenOut<SilPuzzle> = GenOut.reject("Silhouette tasks come from templates")

    override fun problems(p: SilPuzzle): List<String> = SilValidator.check(p)
}

/** A catalog entry: the template text is produced lazily, so listing the catalog costs nothing. */
class SilSpec(val id: String, val difficulty: Int, val templateId: String, val rotStep: Int, val mirror: Boolean, val guide: Int, val svg: () -> String)

/**
 * Temporary technical catalog: five tasks, one per difficulty, used only to exercise the core (curves, concave pieces, rotation, mirroring, congruent
 * pieces, hints, save/restore). They are NOT artwork. The 20 authored SVG templates replace them by adding [SilSpec]s with their own SVG text;
 * nothing in the core changes. Debug test mode only.
 */
object SilCatalog {
    private const val DOME = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 80 80">
  <path id="silhouette" d="M0 80 L0 40 A40 40 0 0 1 80 40 L80 80 Z"/>
  <path id="piece-1" fill="#3A86FF" d="M0 40 A40 40 0 0 1 40 0 L40 40 Z"/>
  <path id="piece-2" fill="#FF6B6B" d="M40 0 A40 40 0 0 1 80 40 L40 40 Z"/>
  <path id="piece-3" fill="#FFB703" d="M0 40 L30 40 L30 80 L0 80 Z"/>
  <path id="piece-4" fill="#2EC4B6" d="M30 40 L80 40 L80 80 L30 80 Z"/>
</svg>"""

    private const val BRIDGE = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 90 60">
  <path id="silhouette" d="M0 0 H90 V60 H0 Z"/>
  <path id="piece-1" fill="#9B5DE5" d="M15 0 A30 30 0 0 0 45 30 A30 30 0 0 0 75 0 Z"/>
  <path id="piece-2" fill="#3A86FF" d="M0 0 L15 0 A30 30 0 0 0 45 30 L0 60 Z"/>
  <path id="piece-3" fill="#FF6B6B" d="M0 60 L45 30 L45 60 Z"/>
  <path id="piece-4" fill="#FFB703" d="M75 0 L90 0 L90 30 L45 60 L45 30 A30 30 0 0 0 75 0 Z"/>
  <path id="piece-5" fill="#2EC4B6" d="M45 60 L90 30 L90 60 Z"/>
</svg>"""

    private const val PILL = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 120 60">
  <path id="silhouette" d="M30 0 L90 0 A30 30 0 0 1 90 60 L30 60 A30 30 0 0 1 30 0 Z"/>
  <path id="piece-1" fill="#3A86FF" d="M30 60 A30 30 0 0 1 30 0 Z"/>
  <path id="piece-2" fill="#FF6B6B" d="M90 0 A30 30 0 0 1 90 60 Z"/>
  <path id="piece-3" fill="#FFB703" d="M30 0 L90 0 L60 30 Z"/>
  <path id="piece-4" fill="#2EC4B6" d="M90 0 L90 60 L60 30 Z"/>
  <path id="piece-5" fill="#9B5DE5" d="M30 60 L30 0 L60 30 Z"/>
  <path id="piece-6" fill="#F15BB5" d="M60 30 L60 60 L30 60 Z"/>
  <path id="piece-7" fill="#80B918" d="M60 30 L90 60 L60 60 Z"/>
</svg>"""

    /** Convex polygon cut by deterministic chords into [count] pieces; every chord end sits at k/8 of an edge, so pieces never become slivers. */
    internal fun cutSvg(hull: List<MPt>, count: Int, seed: Int, minShare: Double): String {
        val rnd = Random(seed)
        var pieces = listOf(hull)
        fun area(p: List<MPt>) = kotlin.math.abs(p.indices.sumOf { p[it].x * p[(it + 1) % p.size].y - p[(it + 1) % p.size].x * p[it].y }) / 2
        var guard = 0
        while (pieces.size < count && guard++ < 4000) {
            val src = pieces.maxByOrNull { area(it) }!!
            val n = src.size
            val a = rnd.nextInt(n); var b = rnd.nextInt(n)
            if (b == a || (b + 1) % n == a || (a + 1) % n == b) b = (a + 2 + rnd.nextInt(maxOf(1, n - 3))) % n
            if (b == a || (b + 1) % n == a || (a + 1) % n == b) continue
            val ta = (2 + rnd.nextInt(5)) / 8.0; val tb = (2 + rnd.nextInt(5)) / 8.0
            val pa = src[a] + (src[(a + 1) % n] - src[a]) * ta
            val pb = src[b] + (src[(b + 1) % n] - src[b]) * tb
            val first = ArrayList<MPt>(); first += pa
            var i = (a + 1) % n
            while (i != (b + 1) % n) { first += src[i]; i = (i + 1) % n }
            first += pb
            val second = ArrayList<MPt>(); second += pb
            i = (b + 1) % n
            while (i != (a + 1) % n) { second += src[i]; i = (i + 1) % n }
            second += pa
            val total = area(src)
            if (area(first) < minShare * total || area(second) < minShare * total) continue
            pieces = pieces.filter { it !== src } + listOf(first, second)
        }
        fun path(p: List<MPt>) = "M" + p.joinToString(" L") { "%.3f %.3f".format(java.util.Locale.ROOT, it.x, it.y) } + " Z"
        val sorted = pieces.sortedWith(compareBy({ it.minOf { p -> p.y }.let { y -> (y / 20).toInt() } }, { it.minOf { p -> p.x } }))
        return buildString {
            append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 100 100\">\n")
            append("  <path id=\"silhouette\" d=\"").append(path(hull)).append("\"/>\n")
            for ((k, p) in sorted.withIndex()) append("  <path id=\"piece-%02d\" d=\"".format(k + 1)).append(path(p)).append("\"/>\n")
            append("</svg>")
        }
    }

    private val HEXAGON = listOf(MPt(10.0, 25.0), MPt(40.0, 5.0), MPt(85.0, 15.0), MPt(95.0, 55.0), MPt(60.0, 90.0), MPt(15.0, 70.0))
    private val OCTAGON = listOf(MPt(25.0, 5.0), MPt(70.0, 8.0), MPt(95.0, 30.0), MPt(90.0, 70.0), MPt(65.0, 95.0), MPt(30.0, 92.0), MPt(8.0, 65.0), MPt(12.0, 28.0))

    /** Technical tasks that exercise the core (used by tests only); they are not offered in the debug panel. */
    val techSpecs: List<SilSpec> = listOf(
        SilSpec("sil-001", 1, "tech-dome", 90, false, 3) { DOME },
        SilSpec("sil-002", 2, "tech-bridge", 90, false, 2) { BRIDGE },
        SilSpec("sil-003", 3, "tech-pill", 45, false, 1) { PILL },
        SilSpec("sil-004", 4, "tech-hexagon", 30, true, 1) { cutSvg(HEXAGON, 9, 4404, 0.12) },
        SilSpec("sil-005", 5, "tech-octagon", 15, true, 0) { cutSvg(OCTAGON, 12, 5505, 0.1) },
    )

    private fun resource(name: String): String =
        (SilCatalog::class.java.getResourceAsStream("/silhouette/$name.svg") ?: throw SilImportException("missing template $name"))
            .bufferedReader(Charsets.UTF_8).use { it.readText() }

    /**
     * The 20 authored templates (4 per level), loaded lazily from `resources/silhouette/<name>.svg` only when a task is opened.
     * Rotation step, mirroring and guide level are per-level: harder levels turn in finer steps and show fewer inner guides.
     */
    val specs: List<SilSpec> = run {
        val names = listOf(
            1 to listOf("D1_1_house", "D1_2_mushroom", "D1_3_fish", "D1_4_sailboat"),
            2 to listOf("D2_1_cat", "D2_2_butterfly", "D2_3_tulip", "D2_4_duck"),
            3 to listOf("D3_1_fox", "D3_2_owl", "D3_3_dolphin", "D3_4_car"),
            4 to listOf("D4_1_eagle", "D4_2_horse", "D4_3_dragon", "D4_4_motorcycle"),
            5 to listOf("D5_1_peacock", "D5_2_deer", "D5_3_castle", "D5_4_ship"),
        )
        val rot = intArrayOf(90, 90, 45, 30, 15)
        val guide = intArrayOf(3, 2, 1, 1, 0)
        var n = 0
        names.flatMap { (d, list) -> list.map { name -> SilSpec("sil-%03d".format(++n), d, name.substringAfter('_').substringAfter('_'), rot[d - 1], false, guide[d - 1]) { resource(name) } } }
    }

    /** Imports and validates one spec; the problems list is empty for a usable task. */
    fun build(spec: SilSpec): Pair<SilPuzzle?, List<String>> = try {
        val p = SilBuilder.fromTemplate(spec.id, spec.templateId, spec.difficulty, SilSvg.parse(spec.svg()), spec.rotStep, spec.mirror, spec.guide)
        val problems = SilValidator.check(p)
        (if (problems.isEmpty()) p else null) to problems
    } catch (e: SilImportException) {
        null to listOf(e.message ?: "import failed")
    }

    private val cache = object : LinkedHashMap<String, SilPuzzle>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SilPuzzle>) = size > 4
    }

    /** Builds (or returns the cached) task; the cache is bounded to a few entries. Call off the main thread. */
    @Synchronized
    fun puzzle(index: Int): SilPuzzle? {
        return load(specs.getOrNull(index))
    }

    @Synchronized
    fun techPuzzle(index: Int): SilPuzzle? = load(techSpecs.getOrNull(index))

    private fun load(spec: SilSpec?): SilPuzzle? {
        spec ?: return null
        cache[spec.id]?.let { return it }
        return build(spec).first?.also { cache[spec.id] = it }
    }
}
