package com.akynex.logicmix.domain.visual.mosaic

/**
 * Loader for the prepared artistic compositions (resources `mosaic/art/<key>.mz`, produced offline by tools/mosaic_art_prepare.py).
 *
 * Format (text, one record per line):
 *  - `MZ1 <w> <h>`: format version and the source viewBox size;
 *  - `e x0 y0 (c1x c1y c2x c2y x y)+`: one shared border edge as consecutive cubic Beziers;
 *  - `f RRGGBB r1 r2 ...`: one glass piece, a closed ring of signed 1-based edge references (negative = the edge walked backwards).
 * Both neighbours of a border reference the same edge record, so shared borders are identical by construction.
 * The board is scaled to [WIDTH] units wide, which is the scale all matching tolerances of the mechanic are tuned for.
 */
object MosaicArtData {
    const val WIDTH = 120.0

    fun load(key: String): MosaicComposition {
        val stream = MosaicArtData::class.java.getResourceAsStream("/mosaic/art/$key.mz") ?: error("missing mosaic art $key")
        return parse(stream.bufferedReader().use { it.readText() })
    }

    fun parse(text: String): MosaicComposition {
        val lines = text.lineSequence().filter { it.isNotBlank() }.iterator()
        val head = lines.next().split(' ')
        require(head[0] == "MZ1" && head.size == 3) { "bad mosaic header" }
        val srcW = head[1].toDouble(); val srcH = head[2].toDouble()
        val k = WIDTH / srcW
        val edges = ArrayList<MosaicEdge>()
        val faces = ArrayList<Pair<Int, List<EdgeRef>>>()
        for (line in lines) {
            val t = line.split(' ')
            when (t[0]) {
                "e" -> {
                    val v = t.drop(1).map { it.toDouble() }
                    require(v.size >= 8 && (v.size - 2) % 6 == 0) { "bad edge" }
                    fun pt(i: Int) = MPt(v[i] * WIDTH / srcW, v[i + 1] * WIDTH / srcW)
                    val segs = ArrayList<MCubic>()
                    var i = 2
                    var p0 = pt(0)
                    while (i < v.size) { val p3 = pt(i + 4); segs += MCubic(p0, pt(i), pt(i + 2), p3); p0 = p3; i += 6 }
                    edges += MosaicEdge(edges.size, segs)
                }
                "f" -> faces += (0xFF000000.toInt() or t[1].toInt(16)) to t.drop(2).map { val r = it.toInt(); EdgeRef(kotlin.math.abs(r) - 1, r > 0) }
            }
        }
        val pieces = faces.mapIndexed { i, (c, refs) -> MosaicPiece(i, c, refs, edges) }
        return MosaicComposition(WIDTH, srcH * WIDTH / srcW, edges, pieces)
    }
}
