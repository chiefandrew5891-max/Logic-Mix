// LogicMIX / Light Path: self-contained reference math, no Android dependency.
// Parse gem_models.json with the project's existing JSON library into Mesh/Palette.
// This source is intentionally unintegrated: adapt the package and caching to LogicMIX.
import kotlin.math.*

data class V3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(b: V3) = V3(x+b.x,y+b.y,z+b.z)
    operator fun times(s: Double) = V3(x*s,y*s,z*s)
    fun dot(b: V3) = x*b.x+y*b.y+z*b.z
}
data class V2(val x: Double,val y: Double)
data class Facet(val vertices: List<Int>, val normal: V3)
data class Mesh(val vertices: List<V3>,val faces: List<Facet>)
data class Palette(val base: Int, val light: Int, val dark: Int)
data class ProjectedFace(val faceIndex: Int, val points: List<V2>, val argb: Int, val depth: Double)
data class ProjectedMesh(val faces: List<ProjectedFace>, val projectedVertices: List<V2>)
object GemProjection {
    const val DEFAULT_YAW = 20.0
    private val camera = V3(1/sqrt(3.0),1/sqrt(3.0),1/sqrt(3.0))
    private val light = V3(-.85,-.35,.90).let { it * (1/sqrt(it.dot(it))) }
    private val cos30 = sqrt(3.0)/2.0

    fun rotateYaw(v: V3, deg: Double): V3 {
        val a = deg * PI / 180.0
        return V3(v.x*cos(a)-v.y*sin(a),v.x*sin(a)+v.y*cos(a),v.z)
    }
    fun project(v: V3, cx: Double, cy: Double, scale: Double) =
        V2(cx+scale*cos30*(v.x-v.y),cy+scale*(.5*(v.x+v.y)-v.z))

    fun build(mesh: Mesh, palette: Palette, yaw: Double = DEFAULT_YAW,
              cx: Double = 128.0, cy: Double = 128.0, scale: Double = 82.0): ProjectedMesh {
        val v = mesh.vertices.map { rotateYaw(it,yaw) }
        val points = v.map { project(it,cx,cy,scale) }
        val faces = mesh.faces.mapIndexedNotNull { i,f ->
            val n = rotateYaw(f.normal,yaw)
            if (n.dot(camera) <= 1e-7) null
            else ProjectedFace(i,f.vertices.map { points[it] },shade(n,palette),
                f.vertices.map { v[it].dot(camera) }.average())
        }.sortedBy { it.depth }
        return ProjectedMesh(faces, points)
    }

    private fun shade(n: V3,p: Palette): Int {
        val rim = max(0.0,1.0-abs(n.dot(camera)))
        val bounce = .12*sin(2*atan2(n.y,n.x)+.3)
        val q = if (n.z>.98) -.20 else (1.02*n.dot(light)+.08*rim+bounce-.08).coerceIn(-.88,.96)
        return blend(p.base,if(q>=0) p.light else p.dark,abs(q))
    }
    private fun blend(a: Int,b: Int,t: Double): Int {
        fun channel(shift: Int): Int {
            val x=(a ushr shift) and 255
            val y=(b ushr shift) and 255
            return (x*(1-t)+y*t).roundToInt().coerceIn(0,255)
        }
        return (255 shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }
}
