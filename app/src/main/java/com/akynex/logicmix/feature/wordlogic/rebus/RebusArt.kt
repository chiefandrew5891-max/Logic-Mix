package com.akynex.logicmix.feature.wordlogic.rebus

import com.akynex.logicmix.domain.content.ContentLanguage
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Fixed palette roles of the rebus vector art; the renderer maps them to colours. */
enum class ArtRole { MAIN, ACCENT, LIGHT, DARK, OUTLINE }

/**
 * One path of a drawing. [d] is SVG path data in a 0..100 box (absolute commands M L H V C S Q T A Z).
 * [stroke] draws it as a round-capped 4-wide outline in [role] instead of filling it.
 */
class ArtPiece(val d: String, val role: ArtRole, val stroke: Boolean = false)

/** Programmatic vector drawings for the "pic:word" terms of the rebus packs. */
object RebusArt {
    /** Concept id (english snake_case) -> drawing in painter's order. */
    val concepts: Map<String, List<ArtPiece>> = buildMap {
        nature()
        animals()
        food()
        body()
        home()
        wear()
        tools()
        vehicles()
        extras()
    }

    /** Concept id of the picture "pic:word" in [language], or null when it is not drawable. */
    fun conceptOf(language: ContentLanguage, pictureId: String): String? =
        wordToConcept["${language.tag}:$pictureId"]

    /** "lang:pic:word" -> why the object cannot be drawn recognisably. Empty since Stage 4D: every picture id now has a drawing. */
    val unsupported: Map<String, String> = emptyMap()

    /** Debug gallery data: concept id -> sorted "lang:word" names that map to it. */
    fun namesByConcept(): Map<String, List<String>> =
        wordToConcept.entries.groupBy({ it.value }, { it.key.replace(":pic:", ":") }).mapValues { it.value.sorted() }

    private val wordToConcept: Map<String, String> = buildMap {
        // concept(id, "lang:word", ...): ids are "pic:<word>" in each language
        fun concept(id: String, vararg words: String) {
            for (w in words) {
                val (lang, word) = w.split(':', limit = 2)
                put("$lang:pic:$word", id)
            }
        }
        concept("apple", "de:apfel", "fr:pomme", "it:mela", "ru:яблоко", "zh-CN:苹果")
        concept("pear", "es:pera", "it:pera", "ru:груша")
        concept("lemon", "es:limón", "ru:лимон")
        concept("grapes", "es:uva", "it:uva")
        concept("plum", "it:prugna")
        concept("rose", "de:rose", "fr:rose", "it:rosa", "ru:роза")
        concept("flower", "fr:fleur", "it:fiore", "uk:квітка")
        concept("leaf", "it:foglia", "ru:лист", "uk:листок", "zh-CN:树叶")
        concept("snow", "de:schnee", "it:neve", "uk:сніг", "zh-CN:雪花")
        concept("lake", "de:see", "fr:lac")
        concept("sea", "en:sea", "es:mar", "fr:mer")
        concept("wave", "es:ola")
        concept("rain", "en:rain", "fr:pluie", "it:pioggia")
        concept("ice", "de:eis", "en:ice")
        concept("fire", "fr:feu")
        concept("sun", "es:sol", "fr:soleil", "it:sole", "ru:солнце")
        concept("moon", "es:luna", "fr:lune", "it:luna")
        concept("star", "de:stern", "en:star", "zh-CN:星星")
        concept("cloud", "de:wolke", "en:cloud", "es:nube", "zh-CN:云朵")
        concept("stone", "es:roca", "fr:pierre")
        concept("mountain", "zh-CN:高山")
        concept("hill", "de:hügel", "en:hill")
        concept("sand", "de:sand", "es:arena", "fr:sable")
        concept("gold", "en:gold", "es:oro", "fr:or", "it:oro")
        concept("road", "en:road", "it:strada")
        concept("bread", "de:brot", "es:pan", "fr:pain", "it:pane", "ru:хлеб")
        concept("saw", "es:sierra", "ru:пила", "uk:пилка")
        concept("snake", "ru:змей", "uk:змій", "en:snake")
        concept("pen", "en:pen", "ru:ручка")
        concept("pencil", "de:stift", "es:lápiz", "uk:олівець")
        concept("crown", "ru:корона")
        concept("die", "fr:dé")
        concept("net", "de:netz", "en:net", "es:red")
        concept("clock", "de:uhr", "es:reloj", "ru:часы")
        concept("cup", "en:cup", "es:taza", "fr:tasse")
        concept("pot", "en:pot", "es:olla", "fr:pot", "it:pentola")
        concept("cart", "en:cart", "it:carro")
        concept("car", "fr:voiture", "it:auto", "uk:машина")
        concept("hat", "de:hut", "en:hat", "es:sombrero")
        concept("glove", "zh-CN:手套", "uk:рукавичка")
        concept("plane", "es:avión", "uk:літак", "zh-CN:飞机")
        concept("train", "zh-CN:火车")
        concept("ship", "ru:корабль")
        concept("kite", "zh-CN:风筝")
        concept("umbrella", "zh-CN:雨伞")
        concept("panda", "zh-CN:熊猫")
        concept("elephant", "zh-CN:大象")
        concept("frog", "es:rana", "zh-CN:青蛙")
        concept("dog", "de:hund", "en:dog", "es:perro", "fr:chien", "zh-CN:小狗")
        concept("cat", "de:katze", "en:cat", "es:gato", "fr:chat", "it:gatto", "ru:кот", "zh-CN:小猫")
        concept("hen", "de:huhn", "en:hen", "fr:poule")
        concept("bird", "ru:птица", "uk:птах")
        concept("foot", "en:foot", "es:pie")
        concept("seed", "es:semilla", "fr:graine", "it:seme")
        concept("berry", "ru:ягода")
        concept("nut", "en:nut", "es:nuez", "it:noce")
        concept("milk", "en:milk", "fr:lait", "uk:молоко")
        concept("egg", "de:ei", "es:huevo", "fr:oeuf", "it:uovo", "ru:яйцо", "uk:яйце")
        concept("bone", "it:osso")
        concept("shell", "de:muschel", "fr:coquille", "it:conchiglia")
        concept("drum", "de:trommel")
        concept("harp", "fr:harpe", "it:arpa")
        concept("guitar", "ru:гитара")
        concept("bell", "it:campana")
        concept("house", "de:haus", "ru:дом", "uk:хата")
        concept("roof", "de:dach", "es:techo")
        concept("castle", "de:burg", "en:castle")
        concept("tower", "es:torre", "fr:tour", "uk:вежа", "en:tower")
        concept("door", "de:tür", "it:porta", "uk:двері")
        concept("window", "uk:вікно")
        concept("wall", "de:mauer", "fr:mur", "it:muro")
        concept("bridge", "es:puente", "fr:pont", "ru:мост", "uk:міст")
        concept("bed", "es:cama", "fr:lit", "it:letto", "uk:ліжко", "en:bed")
        concept("chair", "es:silla", "fr:chaise", "uk:стілець")
        concept("table", "es:mesa", "ru:стол", "uk:стіл", "fr:table")
        concept("lamp", "de:lampe", "es:lámpara", "it:lampada")
        concept("mirror", "es:espejo", "fr:miroir")
        concept("book", "de:buch", "it:libro", "es:libro")
        concept("bag", "de:tasche", "fr:sac", "it:borsa")
        concept("shoe", "de:schuh", "it:scarpa", "en:shoe")
        concept("shirt", "en:shirt")
        concept("coat", "en:coat")
        concept("belt", "es:cinturón", "it:cintura")
        concept("ring", "fr:bague", "en:ring", "de:ring")
        concept("key", "es:llave")
        concept("hammer", "es:martillo")
        concept("axe", "es:hacha", "fr:hache", "it:ascia", "ru:топор")
        concept("knife", "it:coltello", "ru:нож", "uk:ніж")
        concept("fork", "de:gabel", "fr:fourchette", "ru:вилка", "en:fork")
        concept("spoon", "de:löffel", "es:cuchara", "ru:ложка", "en:spoon")
        concept("plate", "es:plato")
        concept("bowl", "fr:bol", "it:ciotola")
        concept("pan", "en:pan")
        concept("bucket", "uk:відро")
        concept("ladder", "de:leiter", "fr:échelle", "en:ladder")
        concept("stairs", "en:stairs")
        concept("flag", "es:bandera", "uk:прапор", "en:flag")
        concept("ball", "it:palla", "ru:мяч", "en:ball", "de:ball")
        concept("doll", "de:puppe", "es:muñeca", "en:doll")
        concept("brush", "es:pincel", "fr:pinceau")
        concept("comb", "en:comb")
        concept("needle", "it:ago", "ru:игла", "en:needle")
        concept("thread", "de:faden", "fr:fil", "it:filo")
        concept("rope", "de:seil", "it:corda", "ru:верёвка")
        concept("map", "it:mappa", "en:map")
        concept("nail", "fr:clou")
        concept("bike", "ru:велосипед", "en:bike")
        concept("bus", "en:bus", "fr:bus")
        concept("mushroom", "uk:гриб")
        concept("cheese", "ru:сыр", "uk:сир")
        concept("cake", "it:torta", "en:cake")
        concept("bean", "en:bean")
        concept("pea", "en:pea")
        concept("rice", "en:rice")
        concept("hand", "fr:main", "it:mano", "ru:рука", "uk:рука", "en:hand", "de:hand")
        concept("eye", "de:auge", "es:ojo", "ru:глаз", "uk:око")
        concept("ear", "de:ohr", "fr:oreille", "ru:ухо", "en:ear")
        concept("nose", "de:nase", "ru:нос", "uk:ніс")
        concept("tooth", "de:zahn", "es:diente", "ru:зуб", "en:tooth", "it:dente")
        concept("heart", "de:herz", "es:corazón", "fr:coeur", "it:cuore", "en:heart")
        concept("leg", "en:leg", "ru:нога")
        concept("wing", "es:ala", "it:ala", "ru:крыло")
        concept("tail", "en:tail", "uk:хвіст")
        concept("hair", "en:hair")
        concept("arm", "en:arm")
        concept("tree", "de:baum", "uk:дерево")
        concept("fox", "de:fuchs", "it:volpe", "uk:лисиця", "en:fox")
        concept("wolf", "ru:волк", "uk:вовк", "en:wolf")
        concept("bear", "de:bär", "es:oso", "fr:ours", "it:orso", "en:bear")
        concept("mouse", "de:maus", "fr:souris")
        concept("rat", "en:rat")
        concept("hare", "de:hase")
        concept("pig", "de:schwein", "en:pig")
        concept("cow", "de:kuh", "fr:vache", "ru:корова", "uk:корова", "en:cow")
        concept("sheep", "de:schaf")
        concept("goat", "ru:коза")
        concept("horse", "de:pferd", "es:caballo", "it:cavallo", "ru:конь", "uk:кінь")
        concept("hedgehog", "ru:ёж")
        concept("duck", "de:ente", "es:pato", "ru:утка", "en:duck")
        concept("eagle", "de:adler")
        concept("owl", "de:eule", "ru:сова", "uk:сова")
        concept("fly", "ru:муха")
        concept("bee", "fr:abeille", "it:ape", "en:bee")
        concept("ant", "fr:fourmi", "it:formica", "en:ant")
        concept("fish", "es:pez", "ru:рыба", "uk:риба", "en:fish")
        concept("whale", "de:wal", "ru:кит", "uk:кит")
        concept("crab", "es:cangrejo", "fr:crabe", "it:granchio")
        concept("bat", "en:bat")
        concept("pearl", "en:pearl")
        concept("nest", "de:nest", "en:nest")
        concept("horn", "en:horn")
    }
}

private val GLUED_COMMAND = Regex("([A-Za-z])(?=[-\\d])")

private class Art {
    val pieces = mutableListOf<ArtPiece>()
    fun fill(role: ArtRole, d: String) { pieces += ArtPiece(d.replace(GLUED_COMMAND, "$1 "), role) }
    fun ink(d: String) { pieces += ArtPiece(d.replace(GLUED_COMMAND, "$1 "), ArtRole.OUTLINE, true) }
    fun solid(role: ArtRole, d: String) { fill(role, d); ink(d) }

    /** The shape and its left-right mirror image. */
    fun twin(role: ArtRole, d: String) { solid(role, d); solid(role, mirror(d)) }
    fun twinFill(role: ArtRole, d: String) { fill(role, d); fill(role, mirror(d)) }
    fun twinInk(d: String) { ink(d); ink(mirror(d)) }
}

/** Mirrors path data across the vertical axis x = 50. */
private fun mirror(d: String): String {
    val out = ArrayList<String>()
    var cmd = ' '
    var idx = 0
    for (tok in d.replace(GLUED_COMMAND, "$1 ").split(' ').filter { it.isNotEmpty() }) {
        if (tok[0].isLetter()) {
            cmd = tok[0]; idx = 0; out += tok
            continue
        }
        val v = tok.toInt()
        out += when (cmd) {
            'H' -> 100 - v
            'V' -> v
            'A' -> when (idx % 7) { 4 -> 1 - v; 5 -> 100 - v; else -> v }
            else -> if (idx % 2 == 0) 100 - v else v
        }.toString()
        idx++
    }
    return out.joinToString(" ")
}

private typealias Drawings = MutableMap<String, List<ArtPiece>>

private fun Drawings.draw(id: String, block: Art.() -> Unit) { this[id] = Art().apply(block).pieces }

private val MAIN = ArtRole.MAIN
private val ACCENT = ArtRole.ACCENT
private val LIGHT = ArtRole.LIGHT
private val DARK = ArtRole.DARK

private fun circ(cx: Int, cy: Int, r: Int) = ell(cx, cy, r, r)

private fun ell(cx: Int, cy: Int, rx: Int, ry: Int) =
    "M ${cx - rx} $cy A $rx $ry 0 1 0 ${cx + rx} $cy A $rx $ry 0 1 0 ${cx - rx} $cy Z"

private fun rr(x: Int, y: Int, w: Int, h: Int, r: Int) =
    "M ${x + r} $y H ${x + w - r} A $r $r 0 0 1 ${x + w} ${y + r} V ${y + h - r} " +
        "A $r $r 0 0 1 ${x + w - r} ${y + h} H ${x + r} A $r $r 0 0 1 $x ${y + h - r} V ${y + r} " +
        "A $r $r 0 0 1 ${x + r} $y Z"

private fun poly(vararg v: Int): String {
    val sb = StringBuilder()
    for (i in v.indices step 2) sb.append(if (i == 0) "M " else " L ").append(v[i]).append(' ').append(v[i + 1])
    return sb.append(" Z").toString()
}

private fun pt(cx: Int, cy: Int, r: Double, deg: Double): String {
    val a = Math.toRadians(deg)
    return "${(cx + r * cos(a)).roundToInt()} ${(cy + r * sin(a)).roundToInt()}"
}

private fun starPath(cx: Int, cy: Int, ro: Int, ri: Int, n: Int, rot: Double = -90.0): String {
    val sb = StringBuilder()
    for (i in 0 until n * 2) {
        val r = if (i % 2 == 0) ro else ri
        sb.append(if (i == 0) "M " else " L ").append(pt(cx, cy, r.toDouble(), rot + i * 180.0 / n))
    }
    return sb.append(" Z").toString()
}

/** Rotated rectangle (thick line) from (x1,y1) to (x2,y2). */
private fun bar(x1: Int, y1: Int, x2: Int, y2: Int, w: Int): String {
    val dx = (x2 - x1).toDouble()
    val dy = (y2 - y1).toDouble()
    val len = kotlin.math.sqrt(dx * dx + dy * dy)
    val nx = -dy / len * w / 2
    val ny = dx / len * w / 2
    fun p(x: Int, y: Int, s: Double) = "${(x + nx * s).roundToInt()} ${(y + ny * s).roundToInt()}"
    return "M ${p(x1, y1, 1.0)} L ${p(x2, y2, 1.0)} L ${p(x2, y2, -1.0)} L ${p(x1, y1, -1.0)} Z"
}

/** Water drop with its tip at (x, y) and height h. */
private fun drop(x: Int, y: Int, h: Int): String {
    val w = h * 2 / 5
    return "M $x $y C $x ${y + h / 3} ${x - w} ${y + h / 2} ${x - w} ${y + h * 3 / 4} " +
        "A $w $w 0 0 0 ${x + w} ${y + h * 3 / 4} C ${x + w} ${y + h / 2} $x ${y + h / 3} $x $y Z"
}

private fun Drawings.nature() {
    draw("apple") {
        solid(MAIN, "M50 30 C 30 18 10 32 12 55 C 14 78 32 92 50 86 C 68 92 86 78 88 55 C 90 32 70 18 50 30 Z")
        fill(LIGHT, ell(26, 52, 3, 8))
        ink("M50 30 C 50 22 52 16 56 12")
        solid(ACCENT, "M54 24 C 60 8 76 8 82 14 C 76 28 62 30 54 24 Z")
    }
    draw("pear") {
        solid(ACCENT, "M50 14 C 58 14 58 28 60 38 C 62 48 80 56 80 70 C 80 86 66 92 50 92 C 34 92 20 86 20 70 C 20 56 38 48 40 38 C 42 28 42 14 50 14 Z")
        fill(LIGHT, ell(34, 72, 3, 8))
        ink("M50 16 C 50 10 54 6 58 4")
    }
    draw("lemon") {
        solid(LIGHT, "M6 50 Q 14 44 20 36 C 34 18 66 18 80 36 Q 86 44 94 50 Q 86 56 80 64 C 66 82 34 82 20 64 Q 14 56 6 50 Z")
        ink("M30 40 C 36 34 42 32 48 32")
        solid(ACCENT, "M52 24 C 54 10 66 8 74 12 C 70 22 60 26 52 24 Z")
    }
    draw("grapes") {
        solid(ACCENT, "M50 22 C 50 12 58 8 66 8 C 66 18 60 24 50 22 Z")
        for ((x, y) in listOf(28 to 36, 50 to 36, 72 to 36, 39 to 54, 61 to 54, 50 to 72)) {
            solid(MAIN, circ(x, y, 11))
            fill(LIGHT, circ(x - 4, y - 4, 2))
        }
    }
    draw("plum") {
        solid(DARK, "M50 20 C 78 16 90 40 86 60 C 82 82 64 92 50 92 C 36 92 18 82 14 60 C 10 40 22 16 50 20 Z")
        fill(LIGHT, ell(28, 50, 3, 9))
        fill(LIGHT, "M48 24 C 54 44 54 66 48 88 L 53 88 C 59 66 59 44 53 24 Z")
        solid(ACCENT, "M52 18 C 58 4 74 4 80 10 C 74 22 60 24 52 18 Z")
    }
    draw("rose") {
        fill(ACCENT, rr(47, 48, 6, 50, 2))
        solid(ACCENT, "M52 74 C 62 62 76 64 82 70 C 74 84 60 84 52 74 Z")
        solid(ACCENT, "M48 66 C 38 56 24 58 18 64 C 26 78 40 78 48 66 Z")
        solid(MAIN, "M24 22 C 22 6 78 6 76 22 C 76 40 64 52 50 52 C 36 52 24 40 24 22 Z")
        ink("M32 20 C 42 30 58 30 68 20")
        ink("M50 52 C 42 40 42 28 50 22 C 58 28 58 40 50 52")
    }
    draw("flower") {
        fill(ACCENT, rr(47, 50, 6, 48, 2))
        solid(ACCENT, "M52 78 C 62 66 78 68 84 74 C 76 88 60 88 52 78 Z")
        for ((x, y) in listOf(50 to 19, 66 to 31, 60 to 50, 40 to 50, 34 to 31)) solid(MAIN, circ(x, y, 12))
        solid(LIGHT, circ(50, 36, 9))
    }
    draw("leaf") {
        solid(ACCENT, "M18 82 C 10 40 44 12 86 14 C 88 56 62 90 18 82 Z")
        ink("M18 82 C 36 62 56 42 72 28")
        ink("M44 54 L 42 36")
        ink("M58 44 L 74 48")
    }
    draw("tree") {
        solid(MAIN, "M43 56 H57 L60 94 H40 Z")
        solid(ACCENT, "M30 66 C 6 66 4 38 26 34 C 24 12 54 4 68 20 C 92 16 98 48 76 58 C 72 70 42 72 30 66 Z")
    }
    draw("sun") {
        solid(LIGHT, starPath(50, 50, 48, 32, 12))
        solid(MAIN, circ(50, 50, 24))
    }
    draw("moon") {
        solid(LIGHT, "M62 8 C 30 12 12 40 20 66 C 28 90 62 98 86 82 C 58 86 40 64 46 40 C 50 26 56 16 62 8 Z")
        solid(MAIN, starPath(78, 34, 10, 4, 5))
        solid(MAIN, starPath(60, 66, 7, 3, 5))
    }
    draw("star") {
        solid(MAIN, starPath(50, 54, 46, 20, 5))
        fill(LIGHT, poly(40, 42, 46, 32, 49, 44))
    }
    draw("cloud") {
        solid(LIGHT, "M24 76 C 6 76 4 52 24 50 C 24 30 50 22 62 38 C 80 30 96 50 82 62 C 94 76 82 76 76 76 Z")
    }
    draw("rain") {
        solid(LIGHT, "M26 52 C 8 52 6 30 26 28 C 26 10 50 4 60 20 C 78 12 94 30 82 42 C 92 54 82 52 76 52 Z")
        for ((x, y) in listOf(26 to 62, 50 to 62, 74 to 62, 38 to 78, 62 to 78)) solid(ACCENT, drop(x, y, 18))
    }
    draw("snow") {
        val sb = StringBuilder()
        for (k in 0 until 6) {
            val a = k * 60.0 - 90
            val tip = pt(50, 50, 44.0, a).split(' ').map { it.toInt() }
            val mid = pt(50, 50, 26.0, a).split(' ').map { it.toInt() }
            val l = pt(mid[0], mid[1], 14.0, a - 50).split(' ').map { it.toInt() }
            val r = pt(mid[0], mid[1], 14.0, a + 50).split(' ').map { it.toInt() }
            sb.append(bar(50, 50, tip[0], tip[1], 6)).append(' ')
            sb.append(bar(mid[0], mid[1], l[0], l[1], 5)).append(' ')
            sb.append(bar(mid[0], mid[1], r[0], r[1], 5)).append(' ')
        }
        fill(ACCENT, sb.toString().trim())
        fill(LIGHT, circ(50, 50, 6))
    }
    draw("ice") {
        solid(ACCENT, rr(44, 10, 46, 46, 10))
        solid(LIGHT, rr(8, 40, 54, 54, 12))
        ink("M18 56 C 18 52 20 50 24 50 M72 22 C 72 20 74 18 76 18")
        solid(ACCENT, drop(78, 62, 30))
    }
    draw("fire") {
        solid(MAIN, "M50 6 C 56 26 82 38 82 62 C 82 82 68 94 50 94 C 32 94 18 82 18 62 C 18 48 28 40 34 30 C 36 40 42 44 44 44 C 40 30 42 16 50 6 Z")
        solid(LIGHT, "M50 50 C 54 62 66 66 66 78 C 66 88 58 92 50 92 C 42 92 34 88 34 78 C 34 66 46 60 50 50 Z")
    }
    draw("wave") {
        solid(ACCENT, "M4 92 C 6 56 30 24 62 22 C 82 20 96 34 90 50 C 86 60 74 58 72 50 C 70 44 76 40 80 42 C 78 34 66 34 58 42 C 48 52 50 78 62 92 Z")
        fill(LIGHT, "M62 22 C 82 20 96 34 90 50 C 86 60 74 58 72 50 C 70 44 76 40 80 42 C 78 34 66 34 58 42 C 56 34 58 26 62 22 Z")
        ink("M62 22 C 82 20 96 34 90 50 C 86 60 74 58 72 50 C 70 44 76 40 80 42 C 78 34 66 34 58 42")
    }
    draw("sea") {
        solid(MAIN, "M26 52 A 24 24 0 0 1 74 52 Z")
        solid(ACCENT, "M4 52 H96 V92 H4 Z")
        ink("M14 66 Q 22 60 30 66 T 46 66 T 62 66 T 78 66 T 94 66")
        ink("M10 82 Q 18 76 26 82 T 42 82 T 58 82 T 74 82 T 90 82")
    }
}
/** Tapering ribbon along a cubic Bezier chain: x0 y0, then (c1x c1y c2x c2y x y) per segment. */
private fun ribbon(w0: Int, w1: Int, vararg p: Int): String {
    val segs = (p.size / 2 - 1) / 3
    val steps = 12
    val left = ArrayList<String>()
    val right = ArrayList<String>()
    for (s in 0 until segs) for (i in 0..steps) {
        if (s > 0 && i == 0) continue
        val t = i / steps.toDouble()
        val u = 1 - t
        val b = s * 6
        fun at(k: Int) = u * u * u * p[b + k] + 3 * u * u * t * p[b + 2 + k] + 3 * u * t * t * p[b + 4 + k] + t * t * t * p[b + 6 + k]
        fun dv(k: Int) = 3 * u * u * (p[b + 2 + k] - p[b + k]) + 6 * u * t * (p[b + 4 + k] - p[b + 2 + k]) +
            3 * t * t * (p[b + 6 + k] - p[b + 4 + k])
        val x = at(0)
        val y = at(1)
        val len = kotlin.math.sqrt(dv(0) * dv(0) + dv(1) * dv(1)).coerceAtLeast(0.001)
        val w = w0 + (w1 - w0) * (s * steps + i) / (segs * steps).toDouble()
        val nx = -dv(1) / len * w / 2
        val ny = dv(0) / len * w / 2
        left += "${(x + nx).roundToInt()} ${(y + ny).roundToInt()}"
        right += "${(x - nx).roundToInt()} ${(y - ny).roundToInt()}"
    }
    return "M " + left.joinToString(" L ") + " L " + right.reversed().joinToString(" L ") + " Z"
}

private fun Drawings.animals() {
    draw("cat") {
        solid(MAIN, poly(14, 50, 14, 10, 44, 28))
        solid(MAIN, poly(86, 50, 86, 10, 56, 28))
        fill(LIGHT, poly(21, 38, 21, 22, 33, 30))
        fill(LIGHT, poly(79, 38, 79, 22, 67, 30))
        solid(MAIN, ell(50, 60, 38, 30))
        ink("M44 34 V42 M50 32 V42 M56 34 V42")
        for (x in listOf(34, 66)) {
            fill(LIGHT, ell(x, 56, 8, 9))
            fill(DARK, ell(x, 57, 3, 7))
        }
        fill(DARK, poly(46, 66, 54, 66, 50, 71))
        ink("M50 71 V75 M50 75 C 46 80 41 79 39 77 M50 75 C 54 80 59 79 61 77")
        ink("M10 62 L 28 66 M10 72 L 28 70 M90 62 L 72 66 M90 72 L 72 70")
    }
    draw("dog") {
        twin(MAIN, "M28 18 C 6 18 2 56 12 80 C 24 82 32 62 36 40 Z")
        solid(LIGHT, ell(50, 54, 27, 34))
        fill(MAIN, circ(36, 44, 9))
        fill(DARK, circ(36, 44, 4))
        fill(DARK, circ(64, 44, 4))
        solid(LIGHT, ell(50, 72, 16, 13))
        fill(DARK, ell(50, 64, 8, 6))
        ink("M50 68 V73 M42 78 C 46 82 50 78 50 73 C 50 78 54 82 58 78")
        solid(MAIN, "M45 80 C 45 94 55 94 55 80 Z")
    }
    draw("fox") {
        twin(MAIN, poly(8, 46, 12, 4, 42, 30))
        twinFill(DARK, poly(16, 34, 16, 16, 28, 27))
        val head = "M6 44 C 20 32 80 32 94 44 C 92 64 68 84 50 96 C 32 84 8 64 6 44 Z"
        fill(MAIN, head)
        fill(LIGHT, "M6 44 C 20 58 38 60 50 58 C 62 60 80 58 94 44 C 92 64 68 84 50 96 C 32 84 8 64 6 44 Z")
        ink(head)
        fill(DARK, ell(32, 49, 5, 4))
        fill(DARK, ell(68, 49, 5, 4))
        fill(DARK, circ(50, 92, 5))
    }
    draw("wolf") {
        solid(ACCENT, "M8 50 L 40 36 L 46 30 L 52 6 L 64 28 L 80 30 L 96 46 L 88 56 L 98 70 L 86 76 L 90 94 L 70 84 L 56 80 L 40 62 L 14 60 Z")
        fill(LIGHT, "M9 52 L 30 46 L 40 62 L 14 60 Z")
        ink("M30 46 L 40 62")
        fill(DARK, circ(10, 50, 4))
        fill(LIGHT, poly(40, 44, 54, 46, 50, 52, 42, 50))
        fill(DARK, circ(47, 48, 2))
        ink("M38 40 L 54 44")
        fill(LIGHT, poly(18, 60, 22, 66, 26, 60))
    }
    draw("bear") {
        for (x in listOf(20, 80)) {
            solid(MAIN, circ(x, 24, 13))
            fill(LIGHT, circ(x, 24, 6))
        }
        solid(MAIN, ell(50, 56, 38, 36))
        solid(LIGHT, ell(50, 70, 17, 14))
        fill(DARK, ell(50, 63, 7, 5))
        ink("M50 67 V73 M50 73 C 46 78 42 77 40 75 M50 73 C 54 78 58 77 60 75")
        fill(DARK, circ(34, 48, 4))
        fill(DARK, circ(66, 48, 4))
    }
    draw("panda") {
        solid(LIGHT, ell(50, 56, 38, 34))
        for (x in listOf(18, 82)) solid(DARK, circ(x, 24, 13))
        fill(DARK, ell(33, 50, 9, 12))
        fill(DARK, ell(67, 50, 9, 12))
        fill(LIGHT, circ(34, 49, 3))
        fill(LIGHT, circ(66, 49, 3))
        fill(DARK, ell(50, 66, 7, 5))
        ink("M50 70 V75 M50 75 C 46 80 42 79 40 77 M50 75 C 54 80 58 79 60 77")
    }
    draw("mouse") {
        for (x in listOf(20, 80)) {
            solid(LIGHT, circ(x, 28, 16))
            fill(MAIN, circ(x, 28, 9))
        }
        solid(LIGHT, "M50 22 C 76 22 88 50 74 74 C 68 86 58 94 50 94 C 42 94 32 86 26 74 C 12 50 24 22 50 22 Z")
        fill(DARK, circ(37, 52, 4))
        fill(DARK, circ(63, 52, 4))
        fill(MAIN, circ(50, 82, 6))
        ink("M50 88 V92 M2 66 L 28 70 M2 80 L 28 76 M98 66 L 72 70 M98 80 L 72 76")
    }
    draw("rat") {
        fill(MAIN, ribbon(8, 3, 84, 70, 98, 70, 98, 48, 90, 40))
        solid(ACCENT, "M4 66 C 8 58 20 54 30 46 C 44 30 74 30 84 52 C 90 62 86 80 74 82 L 30 82 C 16 82 4 76 4 66 Z")
        solid(MAIN, ell(44, 44, 8, 11))
        fill(DARK, circ(22, 58, 3))
        fill(DARK, circ(5, 66, 3))
        fill(MAIN, bar(30, 82, 28, 90, 6))
        fill(MAIN, bar(68, 82, 70, 90, 6))
        ink("M10 68 L 2 74 M10 72 L 4 80")
    }
    draw("hare") {
        solid(LIGHT, ell(34, 26, 10, 26))
        fill(MAIN, ell(34, 28, 4, 18))
        solid(LIGHT, ell(66, 26, 10, 26))
        fill(MAIN, ell(66, 28, 4, 18))
        solid(LIGHT, ell(50, 68, 28, 26))
        fill(DARK, circ(38, 62, 4))
        fill(DARK, circ(62, 62, 4))
        fill(MAIN, poly(45, 72, 55, 72, 50, 78))
        solid(LIGHT, rr(44, 82, 6, 10, 2))
        solid(LIGHT, rr(50, 82, 6, 10, 2))
        ink("M50 78 V82 M4 72 L 24 74 M96 72 L 76 74")
    }
    draw("pig") {
        twin(MAIN, poly(18, 40, 12, 10, 42, 26))
        solid(LIGHT, ell(50, 56, 38, 34))
        solid(MAIN, ell(50, 66, 18, 14))
        fill(DARK, ell(43, 66, 3, 5))
        fill(DARK, ell(57, 66, 3, 5))
        fill(DARK, circ(32, 46, 4))
        fill(DARK, circ(68, 46, 4))
    }
    draw("cow") {
        twin(LIGHT, "M30 22 C 30 6 14 4 10 14 C 16 12 22 18 24 28 Z")
        twin(LIGHT, "M24 38 C 14 30 4 32 2 40 C 8 48 18 48 26 46 Z")
        twinFill(MAIN, "M20 40 C 14 36 8 37 7 40 C 10 43 16 44 22 43 Z")
        solid(LIGHT, "M28 20 C 38 14 62 14 72 20 C 76 40 72 60 70 70 L 30 70 C 28 60 24 40 28 20 Z")
        fill(DARK, ell(36, 36, 9, 10))
        fill(LIGHT, circ(36, 36, 2))
        fill(DARK, circ(64, 38, 4))
        solid(MAIN, ell(50, 78, 24, 18))
        twinFill(DARK, ell(40, 78, 3, 5))
    }
    draw("sheep") {
        for (x in listOf(32, 44, 62, 74)) solid(DARK, bar(x, 66, x, 92, 5))
        solid(LIGHT, "M22 54 C 8 52 8 30 24 30 C 26 16 46 12 54 22 C 62 14 80 20 76 36 C 88 42 82 62 70 62 C 66 74 50 76 44 70 C 36 78 20 74 22 54 Z")
        solid(DARK, ell(86, 46, 9, 13))
        solid(DARK, "M80 36 C 70 30 66 38 72 44 Z")
        fill(LIGHT, circ(88, 42, 2))
    }
    draw("goat") {
        twin(MAIN, "M38 22 C 32 4 12 4 8 18 C 18 12 28 18 32 30 Z")
        twin(LIGHT, poly(30, 40, 4, 38, 28, 52))
        solid(LIGHT, "M28 22 C 28 16 72 16 72 22 C 76 44 66 66 58 84 L 42 84 C 34 66 24 44 28 22 Z")
        solid(LIGHT, poly(42, 84, 58, 84, 50, 98))
        twinFill(DARK, ell(38, 44, 6, 3))
        twinFill(DARK, ell(45, 76, 2, 3))
    }
    draw("horse") {
        solid(MAIN, "M58 6 L 70 18 C 86 34 92 66 92 98 L 56 98 C 58 86 52 78 44 76 L 28 88 C 18 92 8 86 8 76 C 8 68 14 62 22 54 C 36 38 46 24 58 6 Z")
        fill(ACCENT, "M70 18 C 86 34 92 66 92 98 L 78 98 C 78 62 70 40 56 26 Z")
        ink("M70 18 C 86 34 92 66 92 98")
        fill(DARK, circ(44, 46, 3))
        fill(DARK, circ(16, 76, 3))
    }
    draw("elephant") {
        twin(ACCENT, "M30 30 C 6 20 -2 56 10 76 C 22 84 34 70 34 52 Z")
        twin(LIGHT, "M36 58 C 26 66 24 78 32 84 C 30 76 34 68 42 62 Z")
        solid(ACCENT, "M30 20 C 40 8 60 8 70 20 C 78 40 66 56 62 60 L 38 60 C 34 56 22 40 30 20 Z")
        solid(ACCENT, ribbon(24, 12, 50, 52, 50, 70, 40, 92, 56, 94))
        fill(DARK, circ(40, 38, 3))
        fill(DARK, circ(60, 38, 3))
    }
    draw("hedgehog") {
        solid(MAIN, "M20 80 L 10 62 L 20 58 L 14 44 L 28 44 L 26 28 L 40 32 L 46 16 L 56 28 L 66 16 L 70 30 L 84 26 L 80 42 L 94 46 L 84 58 L 94 72 L 80 76 L 80 80 Z")
        solid(LIGHT, "M4 80 C 4 64 16 52 32 56 C 40 60 44 70 42 80 Z")
        fill(DARK, circ(5, 74, 4))
        fill(DARK, circ(24, 66, 3))
        fill(MAIN, bar(34, 80, 34, 90, 8))
        fill(MAIN, bar(68, 80, 68, 90, 8))
    }
    draw("hen") {
        solid(ACCENT, "M70 60 C 78 46 88 34 96 38 C 98 52 92 68 82 76 Z")
        solid(LIGHT, "M20 24 C 24 14 38 14 40 26 C 42 36 40 42 46 46 C 70 38 80 48 84 58 C 90 74 78 90 56 90 C 36 90 22 76 24 58 C 22 46 14 36 20 24 Z")
        solid(MAIN, "M24 18 C 20 6 28 4 30 12 C 30 2 38 2 38 12 C 44 8 46 16 38 22 Z")
        solid(MAIN, poly(20, 30, 6, 34, 20, 38))
        solid(MAIN, "M22 40 C 18 52 28 54 28 42 Z")
        fill(DARK, circ(28, 28, 2))
        solid(ACCENT, "M44 62 C 56 54 72 60 74 74 C 62 80 46 76 44 62 Z")
        fill(MAIN, bar(46, 88, 44, 98, 4))
        fill(MAIN, bar(64, 88, 66, 98, 4))
    }
    draw("duck") {
        solid(LIGHT, "M12 54 C 12 40 28 44 34 46 C 42 30 30 14 18 20 C 8 26 14 38 26 36 C 30 28 40 28 46 34 C 70 32 80 40 84 52 L 98 40 L 92 64 C 90 78 70 84 50 84 C 26 84 12 72 12 54 Z")
        solid(MAIN, "M14 24 C 6 22 2 28 4 32 C 10 36 16 34 18 30 Z")
        solid(ACCENT, "M44 56 C 56 50 72 56 74 68 C 62 74 46 70 44 56 Z")
        fill(DARK, circ(24, 24, 2))
        solid(ACCENT, "M2 90 Q 10 84 18 90 T 34 90 T 50 90 T 66 90 T 82 90 T 98 90 V 98 H 2 Z")
    }
    draw("bird") {
        fill(MAIN, bar(8, 92, 92, 88, 5))
        solid(ACCENT, poly(66, 62, 96, 76, 92, 86, 62, 76))
        solid(MAIN, "M20 44 C 20 24 48 20 58 34 C 78 36 82 58 70 72 C 60 82 34 82 24 68 C 20 62 20 54 20 44 Z")
        solid(LIGHT, "M24 56 C 30 74 52 80 64 72 C 56 70 40 70 24 56 Z")
        solid(ACCENT, "M44 50 C 54 44 68 50 66 62 C 56 66 44 62 44 50 Z")
        solid(ACCENT, poly(22, 36, 6, 42, 22, 46))
        fill(DARK, circ(32, 38, 3))
        fill(MAIN, bar(44, 80, 44, 90, 3))
        fill(MAIN, bar(56, 80, 56, 90, 3))
    }
    draw("eagle") {
        twin(ACCENT, "M46 34 C 30 18 12 20 2 32 L 10 38 L 5 50 L 16 52 L 14 64 L 27 60 C 38 60 44 54 46 48 Z")
        solid(ACCENT, "M40 64 H60 L 64 96 L 50 90 L 36 96 Z")
        solid(ACCENT, ell(50, 52, 12, 24))
        solid(LIGHT, circ(50, 24, 13))
        solid(MAIN, "M42 22 C 34 22 28 28 30 36 C 34 30 40 32 44 32 Z")
        fill(DARK, circ(52, 21, 3))
    }
    draw("owl") {
        twin(MAIN, poly(18, 40, 12, 8, 40, 24))
        solid(MAIN, "M50 14 C 80 14 90 36 88 62 C 86 90 70 96 50 96 C 30 96 14 90 12 62 C 10 36 20 14 50 14 Z")
        solid(LIGHT, "M50 60 C 66 60 76 72 72 86 C 66 94 34 94 28 86 C 24 72 34 60 50 60 Z")
        ink("M42 70 L 50 76 L 58 70 M40 80 L 50 86 L 60 80")
        for (x in listOf(32, 68)) {
            solid(LIGHT, circ(x, 40, 15))
            fill(DARK, circ(x, 40, 6))
        }
        solid(ACCENT, poly(44, 46, 56, 46, 50, 58))
    }
    draw("fly") {
        for (s in listOf(false, true)) {
            val w = "M46 54 C 20 44 10 18 28 10 C 46 8 52 38 48 52 Z"
            solid(LIGHT, if (s) mirror(w) else w)
        }
        solid(ACCENT, ell(50, 66, 12, 24))
        solid(ACCENT, circ(50, 34, 10))
        fill(MAIN, circ(42, 30, 6))
        fill(MAIN, circ(58, 30, 6))
        fill(ACCENT, bar(40, 62, 18, 70, 3))
        fill(ACCENT, bar(60, 62, 82, 70, 3))
        fill(ACCENT, bar(40, 74, 20, 88, 3))
        fill(ACCENT, bar(60, 74, 80, 88, 3))
    }
    draw("bee") {
        for (s in listOf(false, true)) {
            val w = "M44 48 C 20 40 8 16 26 10 C 44 8 50 34 46 46 Z"
            solid(LIGHT, if (s) mirror(w) else w)
        }
        solid(MAIN, ell(50, 66, 20, 26))
        ink("M32 58 H68 M31 70 H69 M36 82 H64")
        solid(ACCENT, circ(50, 36, 12))
        fill(DARK, circ(45, 34, 2))
        fill(DARK, circ(55, 34, 2))
        ink("M44 24 L 38 14 M56 24 L 62 14")
        fill(DARK, poly(46, 90, 54, 90, 50, 98))
    }
    draw("ant") {
        for ((x, dx) in listOf(44 to -14, 54 to 2, 64 to 16)) {
            fill(MAIN, bar(x, 52, x + dx, 22, 3))
            fill(MAIN, bar(x, 52, x + dx, 82, 3))
        }
        fill(MAIN, bar(84, 40, 92, 20, 3))
        fill(MAIN, bar(88, 46, 98, 32, 3))
        solid(MAIN, ell(22, 52, 19, 15))
        solid(MAIN, ell(54, 52, 13, 10))
        solid(MAIN, circ(80, 50, 10))
        fill(DARK, circ(84, 47, 2))
    }
    draw("snake") {
        solid(ACCENT, ribbon(4, 18, 20, 92, 60, 100, 92, 80, 70, 62, 50, 46, 20, 56, 26, 38, 30, 22, 50, 18, 58, 16))
        solid(ACCENT, ell(64, 16, 14, 10))
        fill(LIGHT, circ(66, 12, 4))
        fill(DARK, circ(67, 12, 2))
        fill(MAIN, poly(78, 16, 90, 12, 90, 22))
    }
    draw("fish") {
        solid(ACCENT, "M6 50 C 20 24 56 24 72 44 L 94 28 L 94 72 L 72 56 C 56 76 20 76 6 50 Z")
        solid(MAIN, "M36 32 C 44 12 62 14 66 36 Z")
        fill(LIGHT, circ(24, 46, 6))
        fill(DARK, circ(23, 46, 3))
        ink("M36 40 C 42 48 42 54 36 60")
        ink("M50 46 C 54 50 58 50 60 46 M50 56 C 54 60 58 60 60 56")
    }
    draw("whale") {
        fill(ACCENT, drop(30, 6, 14))
        fill(ACCENT, drop(42, 8, 12))
        solid(ACCENT, "M4 62 C 4 40 30 28 54 30 C 76 32 88 48 84 66 C 78 84 40 90 20 82 C 10 78 4 70 4 62 Z")
        solid(ACCENT, "M80 62 C 92 58 94 44 88 34 C 82 30 80 22 80 18 C 88 20 92 24 94 30 C 96 24 98 20 98 14 C 100 28 98 46 92 62 C 90 70 84 68 80 62 Z")
        fill(LIGHT, "M12 74 C 30 84 60 80 78 68 C 60 88 24 90 12 74 Z")
        fill(DARK, circ(22, 58, 3))
        ink("M10 68 C 16 70 22 70 26 68")
    }
    draw("crab") {
        for (s in listOf(false, true)) {
            fun m(d: String) = if (s) mirror(d) else d
            solid(MAIN, m("M26 52 C 6 50 -2 30 12 14 C 14 24 20 28 26 28 C 28 22 34 24 32 32 Z"))
            fill(MAIN, m(bar(30, 62, 6, 62, 4)))
            fill(MAIN, m(bar(30, 68, 8, 76, 4)))
            fill(MAIN, m(bar(34, 74, 14, 90, 4)))
            fill(MAIN, m(bar(40, 28, 36, 40, 3)))
        }
        solid(MAIN, ell(50, 62, 28, 20))
        fill(LIGHT, circ(40, 26, 6))
        fill(LIGHT, circ(60, 26, 6))
        fill(DARK, circ(40, 26, 3))
        fill(DARK, circ(60, 26, 3))
        ink("M42 66 C 46 70 54 70 58 66")
    }
    draw("frog") {
        solid(ACCENT, ell(50, 66, 40, 26))
        for (x in listOf(28, 72)) {
            solid(ACCENT, circ(x, 36, 14))
            fill(LIGHT, circ(x, 36, 9))
            fill(DARK, circ(x, 36, 4))
        }
        ink("M14 68 C 34 84 66 84 86 68")
        fill(DARK, circ(46, 56, 2))
        fill(DARK, circ(54, 56, 2))
        fill(MAIN, ell(26, 74, 5, 4))
        fill(MAIN, ell(74, 74, 5, 4))
    }
    draw("bat") {
        solid(ACCENT, "M50 40 C 40 28 20 24 4 36 C 12 42 14 52 12 64 C 20 56 28 56 34 66 C 38 58 44 56 50 60 C 56 56 62 58 66 66 C 72 56 80 56 88 64 C 86 52 88 42 96 36 C 80 24 60 28 50 40 Z")
        solid(DARK, poly(42, 32, 40, 18, 48, 28))
        solid(DARK, poly(58, 32, 60, 18, 52, 28))
        solid(DARK, ell(50, 50, 9, 18))
        solid(DARK, circ(50, 36, 9))
        fill(LIGHT, circ(46, 35, 2))
        fill(LIGHT, circ(54, 35, 2))
    }
    draw("bone") {
        solid(LIGHT, "M30 40 H70 C 70 30 84 26 88 34 C 96 34 98 48 90 52 C 98 56 94 70 86 68 C 84 76 70 72 70 62 H30 C 30 72 16 76 14 68 C 6 70 2 56 10 52 C 2 48 4 34 12 34 C 16 26 30 30 30 40 Z")
    }
    draw("shell") {
        solid(MAIN, rr(38, 84, 24, 12, 4))
        solid(MAIN, "M50 88 C 18 84 2 54 12 34 C 20 20 36 24 40 16 C 46 22 54 22 60 16 C 64 24 80 20 88 34 C 98 54 82 84 50 88 Z")
        ink("M50 86 L 16 36 M50 86 L 34 24 M50 86 L 50 22 M50 86 L 66 24 M50 86 L 84 36")
    }
    draw("pearl") {
        for (k in 0 until 7) {
            val a = Math.toRadians(45.0 + k * 15.0)
            val x = (50 + 62 * cos(a)).roundToInt()
            val y = (10 + 62 * sin(a)).roundToInt()
            solid(LIGHT, circ(x, y, 9))
            fill(ACCENT, circ(x - 3, y - 3, 2))
        }
        solid(MAIN, poly(50, 84, 42, 92, 50, 100, 58, 92))
    }
}

private fun Drawings.food() {
    draw("egg") {
        solid(LIGHT, "M50 8 C 72 8 84 40 84 60 C 84 82 68 92 50 92 C 32 92 16 82 16 60 C 16 40 28 8 50 8 Z")
        ink("M32 58 C 33 46 38 36 44 28")
    }
    draw("milk") {
        solid(LIGHT, "M24 34 H62 V94 H24 Z")
        solid(LIGHT, "M62 34 L 80 26 V86 L 62 94 Z")
        solid(LIGHT, "M24 34 L 36 12 H 50 L 62 34 Z")
        solid(LIGHT, "M62 34 L 50 12 L 66 8 L 80 26 Z")
        solid(ACCENT, rr(30, 50, 26, 28, 4))
        fill(LIGHT, drop(43, 55, 18))
    }
    draw("cheese") {
        solid(LIGHT, "M6 58 L 94 30 L 80 20 L 22 44 Z")
        solid(MAIN, "M6 58 L 94 30 V 82 H 6 Z")
        fill(LIGHT, circ(28, 70, 7))
        fill(LIGHT, circ(56, 54, 6))
        fill(LIGHT, circ(72, 70, 8))
        fill(LIGHT, circ(46, 74, 4))
    }
    draw("bread") {
        solid(MAIN, "M10 62 C 2 40 24 22 50 22 C 76 22 98 40 90 62 L 88 82 H 12 Z")
        fill(LIGHT, bar(30, 34, 40, 52, 5))
        fill(LIGHT, bar(48, 30, 58, 50, 5))
        fill(LIGHT, bar(66, 34, 74, 52, 5))
    }
    draw("cake") {
        solid(LIGHT, rr(4, 86, 92, 8, 4))
        solid(MAIN, rr(12, 60, 76, 26, 5))
        solid(LIGHT, "M20 38 H80 C 84 38 86 44 86 48 V62 H14 V48 C 14 44 16 38 20 38 Z")
        ink("M14 52 Q 22 60 30 52 T 46 52 T 62 52 T 78 52 T 86 52")
        for (x in listOf(34, 50, 66)) {
            solid(ACCENT, rr(x - 3, 20, 6, 18, 2))
            fill(MAIN, drop(x, 6, 12))
        }
    }
    draw("nut") {
        solid(LIGHT, "M50 6 C 72 6 76 26 66 40 C 62 46 62 52 66 58 C 78 70 74 94 50 94 C 26 94 22 70 34 58 C 38 52 38 46 34 40 C 24 26 28 6 50 6 Z")
        ink("M42 20 L 46 24 M54 16 L 58 20 M64 28 L 60 32 M38 30 L 42 34 M52 30 L 56 34")
        ink("M34 72 L 38 76 M48 66 L 52 70 M60 76 L 64 80 M44 82 L 48 86 M62 64 L 66 68")
    }
    draw("mushroom") {
        solid(LIGHT, "M36 54 C 36 70 32 82 28 92 H 72 C 68 82 64 70 64 54 Z")
        solid(MAIN, "M6 56 C 6 24 30 8 50 8 C 70 8 94 24 94 56 C 94 60 90 62 86 62 H14 C10 62 6 60 6 56 Z")
        fill(LIGHT, circ(28, 38, 7))
        fill(LIGHT, circ(52, 24, 7))
        fill(LIGHT, circ(72, 42, 8))
    }
    draw("bean") {
        solid(MAIN, "M22 30 C 34 8 78 12 86 40 C 92 60 74 68 62 62 C 50 58 44 74 34 86 C 22 98 4 84 8 66 C 10 54 16 42 22 30 Z")
        fill(LIGHT, ell(40, 26, 10, 3))
        ink("M30 52 C 34 56 38 56 42 54")
    }
    draw("pea") {
        solid(ACCENT, "M4 52 C 18 24 82 24 96 52 C 82 80 18 80 4 52 Z")
        for (x in listOf(24, 41, 58, 75)) solid(LIGHT, circ(x, 52, 9))
        ink("M96 52 C 98 46 98 40 94 36")
    }
    draw("berry") {
        solid(MAIN, "M50 94 C 30 80 10 58 12 38 C 14 22 34 20 50 26 C 66 20 86 22 88 38 C 90 58 70 80 50 94 Z")
        for ((x, y) in listOf(34 to 44, 50 to 40, 66 to 44, 40 to 60, 58 to 60, 50 to 76)) fill(LIGHT, ell(x, y, 2, 4))
        solid(ACCENT, starPath(50, 26, 24, 9, 6))
        fill(ACCENT, bar(50, 24, 54, 8, 5))
    }
    draw("rice") {
        fill(ACCENT, bar(50, 44, 82, 6, 4))
        fill(ACCENT, bar(60, 46, 94, 12, 4))
        solid(LIGHT, "M16 56 C 16 28 84 28 84 56 Z")
        ink("M36 44 L 40 41 M50 38 L 54 40 M62 46 L 66 43 M42 50 L 46 48 M56 50 L 60 49")
        solid(MAIN, "M10 54 H90 C 88 78 72 92 50 92 C 28 92 12 78 10 54 Z")
    }
    draw("seed") {
        solid(MAIN, "M6 94 C 14 70 86 70 94 94 Z")
        fill(ACCENT, bar(50, 76, 50, 44, 5))
        solid(ACCENT, "M50 56 C 36 56 22 48 20 32 C 36 32 48 40 50 56 Z")
        solid(ACCENT, "M50 48 C 56 30 72 22 84 26 C 82 42 66 50 50 48 Z")
        solid(LIGHT, ell(50, 86, 8, 5))
    }
}

private fun Drawings.body() {
    draw("hand") {
        solid(LIGHT, "M34 96 L 32 72 C 24 66 14 56 12 46 C 12 40 20 38 24 44 L 32 54 L 30 22 C 30 14 40 14 40 22 L 42 44 L 44 10 C 44 2 54 2 54 10 L 56 44 L 58 14 C 58 6 68 6 68 14 L 68 46 L 72 26 C 74 20 82 22 82 28 L 78 62 C 78 80 70 86 68 96 Z")
    }
    draw("eye") {
        solid(LIGHT, "M4 54 C 22 26 78 26 96 54 C 78 82 22 82 4 54 Z")
        solid(ACCENT, circ(50, 54, 19))
        fill(DARK, circ(50, 54, 9))
        fill(LIGHT, circ(44, 48, 4))
        ink("M10 36 L 6 26 M30 28 L 26 16 M50 24 V12 M70 28 L 74 16 M90 36 L 94 26")
    }
    draw("ear") {
        solid(LIGHT, "M52 6 C 82 6 92 34 82 56 C 76 68 68 72 66 82 C 62 96 40 98 34 84 C 32 80 36 76 38 74 C 24 68 22 50 26 34 C 30 16 40 6 52 6 Z")
        ink("M54 20 C 74 20 76 40 68 52 C 62 60 52 62 54 76")
        ink("M44 36 C 38 44 40 58 50 62")
    }
    draw("nose") {
        solid(LIGHT, ell(50, 52, 40, 44))
        for (x in listOf(34, 66)) {
            fill(DARK, circ(x, 34, 4))
            ink("M${x - 8} 24 L ${x + 8} 22")
        }
        fill(MAIN, ell(26, 60, 7, 5))
        fill(MAIN, ell(74, 60, 7, 5))
        ink("M50 30 C 48 46 46 56 42 62 C 38 68 44 74 50 72 C 56 74 62 68 58 62 C 54 56 52 46 50 30")
        fill(DARK, ell(45, 70, 2, 2))
        fill(DARK, ell(55, 70, 2, 2))
        ink("M38 84 C 46 90 54 90 62 84")
    }
    draw("tooth") {
        solid(LIGHT, "M22 18 C 32 8 44 14 50 16 C 56 14 68 8 78 18 C 88 30 78 52 74 66 C 72 82 68 94 60 94 C 52 94 52 76 50 70 C 48 76 48 94 40 94 C 32 94 28 82 26 66 C 22 52 12 30 22 18 Z")
        fill(ACCENT, starPath(78, 28, 8, 3, 4))
    }
    draw("heart") {
        solid(MAIN, "M50 90 C 14 62 4 40 10 26 C 18 8 42 10 50 28 C 58 10 82 8 90 26 C 96 40 86 62 50 90 Z")
        fill(LIGHT, ell(26, 32, 4, 8))
    }
    draw("leg") {
        solid(ACCENT, "M30 2 H70 L 68 34 H 32 Z")
        solid(LIGHT, "M34 34 H66 C 66 50 64 60 62 66 H 38 C 36 60 34 50 34 34 Z")
        solid(MAIN, "M37 64 H63 L 62 80 H 38 Z")
        solid(MAIN, "M36 78 H62 L 64 86 C 84 86 96 90 96 96 H 30 C 28 90 32 84 36 78 Z")
    }
    draw("wing") {
        solid(LIGHT, "M8 84 C 4 44 28 16 66 10 C 86 8 96 14 92 24 C 82 24 74 30 70 36 C 82 36 90 42 86 50 C 76 50 68 56 64 60 C 74 62 80 68 76 76 C 62 78 40 88 8 84 Z")
        ink("M26 74 C 40 56 56 40 78 30")
        ink("M44 76 C 54 62 66 52 80 46")
        ink("M20 62 C 32 48 46 36 62 26")
    }
    draw("tail") {
        solid(MAIN, "M44 72 C 28 42 48 12 84 8 C 98 24 90 58 62 74 C 56 78 48 78 44 72 Z")
        solid(LIGHT, "M84 8 C 98 24 96 36 90 46 C 82 36 72 26 62 20 C 68 12 76 8 84 8 Z")
        solid(MAIN, ell(26, 78, 24, 18))
        solid(DARK, bar(14, 90, 14, 98, 5))
        solid(DARK, bar(34, 92, 34, 98, 5))
    }
    draw("hair") {
        solid(LIGHT, ell(50, 60, 24, 30))
        solid(MAIN, "M24 62 C 8 24 30 4 52 6 C 76 6 94 26 76 62 C 78 44 70 32 50 30 C 32 32 26 44 24 62 Z")
        solid(MAIN, "M24 62 C 22 76 18 86 10 92 C 24 94 32 84 32 70 Z")
        solid(MAIN, "M76 62 C 78 76 82 86 90 92 C 76 94 68 84 68 70 Z")
        twinFill(DARK, circ(40, 58, 3))
        ink("M42 76 C 48 82 54 82 60 76")
    }
    draw("foot") {
        solid(LIGHT, ell(52, 68, 20, 24))
        for ((x, y, r) in listOf(Triple(34, 34, 9), Triple(51, 28, 7), Triple(63, 31, 6), Triple(72, 38, 6), Triple(78, 48, 5))) solid(LIGHT, circ(x, y, r))
        fill(LIGHT, ell(52, 68, 18, 22))
    }
    draw("arm") {
        solid(LIGHT, "M4 94 L 4 68 C 8 54 20 52 28 54 C 32 36 52 32 62 44 L 64 26 C 62 10 70 4 80 6 C 92 8 94 20 90 30 L 88 44 C 86 58 92 72 86 84 C 82 92 70 94 60 94 Z")
        ink("M66 16 H 88 M66 24 H 88")
        ink("M28 54 C 34 60 44 60 52 56")
    }
}

/** Polygon rotated by [deg] around the centre of the box. */
private fun rotPoly(deg: Int, vararg v: Int): String {
    val a = Math.toRadians(deg.toDouble())
    val out = IntArray(v.size)
    for (i in v.indices step 2) {
        val dx = v[i] - 50.0
        val dy = v[i + 1] - 50.0
        out[i] = (50 + dx * cos(a) - dy * sin(a)).roundToInt()
        out[i + 1] = (50 + dx * sin(a) + dy * cos(a)).roundToInt()
    }
    return poly(*out)
}

/** Ring with a hole, wound so the hole stays empty under any fill rule. */
private fun torus(cx: Int, cy: Int, ro: Int, ri: Int) =
    circ(cx, cy, ro) + " M ${cx - ri} $cy A $ri $ri 0 1 1 ${cx + ri} $cy A $ri $ri 0 1 1 ${cx - ri} $cy Z"

/** Diagonal hatching clipped to the rectangle (x0,y0)-(x1,y1): lines of slope +1 or -1 every [step]. */
private fun hatch(x0: Int, y0: Int, x1: Int, y1: Int, step: Int, down: Boolean): String {
    val sb = StringBuilder()
    var c = -(y1 - y0)
    while (c <= x1 - x0) {
        // Line in local coordinates: y = x - c (down) or y = (x1 - x0) - x - c ... mirrored for the other slope.
        val w = x1 - x0
        val h = y1 - y0
        val xa = maxOf(0, c)
        val xb = minOf(w, h + c)
        if (xb > xa) {
            if (down) sb.append("M ${x0 + xa} ${y0 + xa - c} L ${x0 + xb} ${y0 + xb - c} ")
            else sb.append("M ${x0 + w - xa} ${y0 + xa - c} L ${x0 + w - xb} ${y0 + xb - c} ")
        }
        c += step
    }
    return sb.toString().trim()
}

private fun Drawings.home() {
    draw("house") {
        solid(MAIN, rr(66, 14, 12, 26, 2))
        solid(LIGHT, "M18 44 H82 V92 H18 Z")
        solid(MAIN, "M6 50 L 50 10 L 94 50 Z")
        solid(ACCENT, "M42 92 V68 C 42 58 58 58 58 68 V92 Z")
        solid(ACCENT, rr(24, 58, 12, 12, 2))
        solid(ACCENT, rr(64, 58, 12, 12, 2))
    }
    draw("roof") {
        solid(MAIN, rr(66, 16, 12, 30, 2))
        solid(MAIN, "M4 80 L 50 22 L 96 80 Z")
        fill(LIGHT, "M18 72 H82 V78 H18 Z M30 58 H70 V64 H30 Z M40 44 H60 V50 H40 Z")
    }
    draw("castle") {
        solid(LIGHT, "M6 94 V40 H12 V46 H18 V40 H24 V46 H30 V94 Z")
        solid(LIGHT, "M70 94 V40 H76 V46 H82 V40 H88 V46 H94 V94 Z")
        solid(LIGHT, "M30 94 V50 H70 V94 Z")
        solid(LIGHT, "M34 94 V16 H42 V22 H48 V16 H54 V22 H60 V16 H66 V94 Z")
        solid(ACCENT, "M42 94 V76 C 42 66 58 66 58 76 V94 Z")
        fill(ACCENT, rr(47, 30, 6, 12, 3))
        fill(ACCENT, rr(14, 58, 6, 12, 3))
        fill(ACCENT, rr(80, 58, 6, 12, 3))
        fill(MAIN, bar(50, 16, 50, 2, 3))
        solid(MAIN, poly(50, 2, 50, 12, 66, 7))
    }
    draw("tower") {
        solid(LIGHT, "M30 40 H70 L 74 94 H26 Z")
        solid(MAIN, "M22 42 L 50 4 L 78 42 Z")
        solid(ACCENT, "M44 94 V76 C 44 66 56 66 56 76 V94 Z")
        solid(ACCENT, "M44 56 V50 C 44 42 56 42 56 50 V56 Z")
        ink("M28 62 H72")
    }
    draw("door") {
        solid(MAIN, "M22 94 V36 C 22 4 78 4 78 36 V94 Z")
        ink("M34 40 C 34 24 66 24 66 40 V54 H34 Z M34 66 H66 V84 H34 Z")
        fill(LIGHT, circ(66, 62, 4))
        fill(LIGHT, rr(4, 94, 92, 4, 2))
    }
    draw("window") {
        solid(LIGHT, rr(10, 6, 80, 80, 6))
        solid(ACCENT, rr(20, 16, 28, 28, 3))
        solid(ACCENT, rr(52, 16, 28, 28, 3))
        solid(ACCENT, rr(20, 48, 28, 28, 3))
        solid(ACCENT, rr(52, 48, 28, 28, 3))
        fill(LIGHT, bar(26, 38, 34, 22, 3))
        fill(LIGHT, bar(58, 38, 66, 22, 3))
        solid(LIGHT, rr(4, 86, 92, 10, 3))
    }
    draw("wall") {
        solid(MAIN, rr(4, 12, 92, 76, 3))
        ink("M4 31 H96 M4 50 H96 M4 69 H96")
        ink("M34 12 V31 M66 12 V31 M20 31 V50 M50 31 V50 M80 31 V50 M34 50 V69 M66 50 V69 M20 69 V88 M50 69 V88 M80 69 V88")
    }
    draw("bridge") {
        fill(ACCENT, rr(0, 76, 100, 22, 2))
        solid(LIGHT, "M2 50 H98 V84 H80 C 80 64 64 58 50 58 C 36 58 20 64 20 84 H2 Z")
        solid(MAIN, rr(2, 40, 96, 12, 3))
        for (x in listOf(12, 30, 50, 70, 88)) fill(MAIN, rr(x - 3, 22, 6, 20, 2))
        solid(MAIN, rr(2, 18, 96, 6, 3))
        ink("M10 92 Q 18 88 26 92 T 42 92 T 58 92 T 74 92 T 90 92")
    }
    draw("road") {
        solid(ACCENT, "M0 36 H100 V100 H0 Z")
        fill(MAIN, circ(76, 20, 9))
        solid(LIGHT, "M45 36 H55 L 96 100 H4 Z")
        fill(MAIN, poly(49, 42, 51, 42, 52, 50, 48, 50))
        fill(MAIN, poly(48, 60, 52, 60, 53, 74, 47, 74))
        fill(MAIN, poly(46, 84, 54, 84, 56, 100, 44, 100))
    }
    draw("bed") {
        solid(MAIN, "M4 24 H16 V92 H4 Z")
        solid(MAIN, "M84 54 H96 V92 H84 Z")
        solid(LIGHT, rr(12, 56, 76, 22, 6))
        solid(ACCENT, rr(16, 44, 26, 14, 7))
        solid(ACCENT, "M44 56 H86 V80 H44 Z")
        solid(MAIN, rr(4, 78, 92, 10, 3))
    }
    draw("chair") {
        solid(MAIN, "M20 8 H32 V92 H20 Z")
        solid(MAIN, "M66 54 H78 V92 H66 Z")
        solid(MAIN, rr(20, 28, 12, 6, 2))
        solid(ACCENT, rr(16, 48, 66, 12, 4))
        ink("M32 18 H44 M32 30 H44")
    }
    draw("table") {
        solid(MAIN, "M14 40 H26 V94 H14 Z")
        solid(MAIN, "M74 40 H86 V94 H74 Z")
        solid(MAIN, rr(4, 28, 92, 14, 4))
        solid(ACCENT, rr(8, 42, 84, 8, 2))
    }
    draw("lamp") {
        fill(ACCENT, bar(20, 58, 10, 68, 4))
        fill(ACCENT, bar(80, 58, 90, 68, 4))
        fill(ACCENT, bar(50, 56, 50, 68, 4))
        solid(LIGHT, rr(46, 46, 8, 36, 3))
        solid(LIGHT, rr(30, 82, 40, 12, 5))
        solid(MAIN, "M26 8 H74 L 88 46 H12 Z")
    }
    draw("mirror") {
        solid(MAIN, "M44 62 H56 L 59 96 H41 Z")
        solid(MAIN, circ(50, 38, 34))
        solid(LIGHT, circ(50, 38, 25))
        fill(ACCENT, bar(36, 50, 52, 22, 5))
        fill(ACCENT, bar(48, 56, 60, 36, 3))
    }
    draw("clock") {
        solid(MAIN, circ(50, 50, 44))
        solid(LIGHT, circ(50, 50, 34))
        ink("M50 22 V28 M78 50 H72 M50 78 V72 M22 50 H28")
        ink("M50 50 V32 M50 50 L 64 58")
        fill(MAIN, circ(50, 50, 4))
    }
    draw("book") {
        solid(MAIN, "M2 28 C 22 18 42 20 50 28 C 58 20 78 18 98 28 V 92 C 78 84 58 86 50 94 C 42 86 22 84 2 92 Z")
        solid(LIGHT, "M8 24 C 24 16 42 18 50 26 V 86 C 42 78 24 76 8 84 Z")
        twin(LIGHT, "M8 24 C 24 16 42 18 50 26 V 86 C 42 78 24 76 8 84 Z")
        twinInk("M16 38 C 24 34 34 36 42 40 M16 50 C 24 46 34 48 42 52 M16 62 C 24 58 34 60 42 64")
        fill(ACCENT, rr(44, 6, 12, 32, 2))
    }
}

private fun Drawings.wear() {
    draw("bag") {
        solid(MAIN, ribbon(8, 8, 32, 44, 32, 2, 68, 2, 68, 44))
        solid(MAIN, "M10 40 H90 L 82 92 H18 Z")
        ink("M13 54 C 36 68 64 68 87 54")
        solid(LIGHT, circ(50, 64, 6))
    }
    draw("shoe") {
        solid(MAIN, "M6 70 C 4 56 18 54 28 52 C 38 50 44 44 46 34 L 48 14 H 88 V 70 Z")
        solid(ACCENT, "M48 14 H88 V26 H48 Z")
        ink("M40 42 L 52 46 M42 32 L 54 36")
        solid(LIGHT, rr(4, 68, 88, 14, 6))
    }
    draw("hat") {
        solid(MAIN, ell(50, 72, 46, 14))
        solid(MAIN, "M26 72 C 26 42 28 24 50 24 C 72 24 74 42 74 72 Z")
        solid(ACCENT, "M26 56 H74 V70 H26 Z")
        ink("M36 28 C 44 36 56 36 64 28")
    }
    draw("glove") {
        solid(MAIN, "M24 94 V44 C 24 14 56 6 64 30 C 68 40 68 50 66 60 V94 Z")
        solid(MAIN, "M26 62 C 10 54 8 38 18 34 C 26 32 30 44 32 52 Z")
        solid(LIGHT, rr(20, 74, 50, 22, 4))
        ink("M32 76 V94 M44 76 V94 M56 76 V94")
    }
    draw("shirt") {
        solid(MAIN, "M30 12 C 38 20 62 20 70 12 L 96 28 L 84 48 L 74 42 V 92 H 26 V 42 L 16 48 L 4 28 Z")
        fill(ACCENT, "M30 12 C 38 20 62 20 70 12 L 66 8 C 58 14 42 14 34 8 Z")
        ink("M30 12 C 38 20 62 20 70 12")
        ink("M26 80 H74")
    }
    draw("coat") {
        solid(ACCENT, "M24 14 L 38 8 L 50 20 L 62 8 L 76 14 L 94 34 L 86 52 L 76 46 L 80 96 H 20 L 24 46 L 14 52 L 6 34 Z")
        solid(LIGHT, poly(38, 8, 50, 20, 44, 46))
        solid(LIGHT, poly(62, 8, 50, 20, 56, 46))
        ink("M50 22 V96")
        fill(MAIN, circ(42, 64, 4))
        fill(MAIN, circ(58, 64, 4))
        fill(MAIN, circ(42, 80, 4))
        fill(MAIN, circ(58, 80, 4))
    }
    draw("belt") {
        solid(MAIN, rr(4, 38, 92, 24, 6))
        for (x in listOf(62, 72, 82)) fill(LIGHT, circ(x, 50, 3))
        solid(LIGHT, rr(14, 28, 28, 44, 5))
        solid(MAIN, rr(20, 36, 16, 28, 3))
        ink("M28 50 H 56")
    }
    draw("crown") {
        solid(MAIN, "M8 82 L 8 28 L 30 52 L 50 16 L 70 52 L 92 28 L 92 82 Z")
        solid(LIGHT, rr(8, 68, 84, 16, 3))
        for (x in listOf(8, 50, 92)) solid(LIGHT, circ(x, if (x == 50) 14 else 26, 6))
        for (x in listOf(30, 50, 70)) solid(ACCENT, circ(x, 76, 4))
    }
    draw("ring") {
        solid(MAIN, torus(50, 64, 32, 19))
        solid(LIGHT, "M38 20 L 44 6 H56 L 62 20 L 50 36 Z")
        ink("M38 20 H62")
    }
    draw("key") {
        solid(MAIN, torus(24, 50, 22, 10))
        solid(MAIN, rr(40, 44, 54, 12, 3))
        solid(MAIN, "M72 56 H80 V72 H72 Z")
        solid(MAIN, "M84 56 H92 V68 H84 Z")
    }
}

private fun Drawings.tools() {
    draw("hammer") {
        solid(MAIN, rr(44, 30, 12, 66, 3))
        solid(ACCENT, "M6 10 H72 C 84 10 92 16 94 22 C 92 30 84 34 72 34 H6 Z")
        ink("M62 10 V34")
    }
    draw("axe") {
        solid(MAIN, rr(60, 8, 10, 88, 3))
        solid(ACCENT, "M62 14 C 50 8 30 6 12 6 C 22 20 22 34 12 48 C 30 48 50 44 62 38 Z")
    }
    draw("saw") {
        solid(ACCENT, "M4 46 L 66 22 V 56 L 58 66 L 52 56 L 46 66 L 40 56 L 34 66 L 28 56 L 22 66 L 16 56 L 10 66 L 4 56 Z")
        solid(MAIN, rr(64, 14, 32, 52, 8))
        solid(LIGHT, ell(80, 40, 6, 14))
    }
    draw("knife") {
        solid(LIGHT, "M4 62 C 16 42 36 38 60 38 V 64 C 40 64 20 64 4 62 Z")
        solid(MAIN, rr(60, 38, 36, 26, 7))
        fill(LIGHT, circ(72, 51, 3))
        fill(LIGHT, circ(86, 51, 3))
    }
    draw("fork") {
        solid(LIGHT, rr(44, 50, 12, 46, 6))
        solid(LIGHT, "M28 6 H36 V34 H40 V6 H48 V34 H52 V6 H60 V34 H64 V6 H72 V36 C 72 52 60 56 56 56 H44 C 40 56 28 52 28 36 Z")
    }
    draw("spoon") {
        solid(LIGHT, rr(44, 46, 12, 50, 6))
        solid(LIGHT, ell(50, 28, 22, 26))
        ink("M36 20 C 38 14 42 12 46 12")
    }
    draw("cup") {
        solid(MAIN, ribbon(10, 10, 72, 46, 96, 42, 96, 74, 70, 70))
        solid(MAIN, "M16 34 H72 V74 C 72 86 64 92 52 92 H36 C 24 92 16 86 16 74 Z")
        solid(LIGHT, ell(44, 34, 28, 6))
        ink("M34 6 C 30 14 38 18 34 24 M52 6 C 48 14 56 18 52 24")
        solid(LIGHT, ell(44, 96, 40, 4))
    }
    draw("plate") {
        solid(LIGHT, circ(50, 50, 32))
        ink(circ(50, 50, 21))
        solid(LIGHT, "M6 10 H10 V26 H12 V10 H16 V26 H18 V10 H22 V30 C 22 36 18 38 16 38 V90 H12 V38 C 10 38 6 36 6 30 Z")
        solid(LIGHT, "M80 10 C 94 24 94 50 86 58 V90 H80 Z")
    }
    draw("bowl") {
        solid(ACCENT, "M6 44 H94 C 94 74 76 92 50 92 C 24 92 6 74 6 44 Z")
        solid(LIGHT, ell(50, 44, 44, 9))
        ink("M18 62 H82")
        fill(MAIN, rr(32, 90, 36, 8, 3))
    }
    draw("pot") {
        solid(LIGHT, rr(2, 52, 14, 8, 4))
        solid(LIGHT, rr(84, 52, 14, 8, 4))
        solid(MAIN, rr(12, 42, 76, 48, 8))
        solid(ACCENT, "M8 42 C 8 28 92 28 92 42 Z")
        solid(LIGHT, rr(42, 20, 16, 8, 4))
        ink("M30 8 C 26 14 34 18 30 24 M70 8 C 66 14 74 18 70 24")
    }
    draw("pan") {
        solid(MAIN, rr(60, 44, 38, 12, 6))
        fill(LIGHT, circ(90, 50, 3))
        solid(ACCENT, circ(36, 50, 32))
        solid(DARK, circ(36, 50, 23))
        fill(LIGHT, bar(22, 40, 30, 32, 3))
    }
    draw("bucket") {
        solid(MAIN, ribbon(5, 5, 18, 34, 20, 4, 80, 4, 82, 34))
        solid(ACCENT, "M16 36 H84 L 76 92 H24 Z")
        solid(LIGHT, ell(50, 36, 34, 7))
        ink("M20 58 H80")
    }
    draw("ladder") {
        solid(MAIN, "M22 4 H34 V96 H22 Z")
        solid(MAIN, "M66 4 H78 V96 H66 Z")
        for (y in listOf(14, 34, 54, 74)) solid(LIGHT, rr(34, y, 32, 8, 2))
    }
    draw("stairs") {
        solid(MAIN, "M4 94 V74 H26 V54 H48 V34 H70 V14 H94 V94 Z")
        for ((x, y) in listOf(4 to 74, 26 to 54, 48 to 34, 70 to 14)) fill(LIGHT, rr(x, y - 2, 24, 7, 2))
        ink("M4 74 H26 V54 H48 V34 H70 V14 H94")
    }
    draw("flag") {
        solid(MAIN, "M18 12 C 36 4 50 22 70 14 C 80 10 88 12 92 14 V 56 C 88 54 80 52 70 56 C 50 64 36 46 18 54 Z")
        solid(LIGHT, starPath(54, 34, 12, 5, 5))
        solid(LIGHT, rr(12, 6, 6, 92, 3))
        solid(ACCENT, circ(15, 6, 5))
    }
    draw("bell") {
        solid(MAIN, "M50 10 C 24 14 22 40 20 56 C 18 68 10 74 8 80 H92 C 90 74 82 68 80 56 C 78 40 76 14 50 10 Z")
        solid(LIGHT, circ(50, 90, 8))
        solid(ACCENT, circ(50, 8, 6))
        fill(LIGHT, ell(36, 40, 3, 12))
    }
    draw("drum") {
        solid(MAIN, "M8 38 H92 V72 C 92 90 8 90 8 72 Z")
        ink("M14 48 L 26 80 L 38 50 L 50 82 L 62 50 L 74 80 L 86 48")
        solid(LIGHT, ell(50, 38, 42, 12))
        fill(ACCENT, bar(22, 6, 54, 32, 5))
        fill(ACCENT, bar(78, 6, 46, 32, 5))
    }
    draw("harp") {
        solid(MAIN, "M82 94 H66 V30 C 52 30 34 42 24 94 H10 C 20 40 42 10 72 10 H82 Z")
        ink("M62 40 V92 M54 50 V92 M46 62 V92 M38 74 V92 M30 86 V92")
    }
    draw("guitar") {
        solid(MAIN, rr(44, 4, 12, 40, 2))
        solid(ACCENT, rr(42, 0, 16, 12, 3))
        solid(MAIN, "M50 34 C 64 34 70 44 66 52 C 78 54 82 66 78 78 C 74 92 62 96 50 96 C 38 96 26 92 22 78 C 18 66 22 54 34 52 C 30 44 36 34 50 34 Z")
        fill(DARK, circ(50, 68, 8))
        solid(LIGHT, rr(40, 84, 20, 6, 2))
        ink("M48 10 V84 M52 10 V84")
    }
    draw("ball") {
        solid(LIGHT, circ(50, 50, 42))
        ink("M50 36 L 50 10 M63 46 L 88 38 M58 62 L 72 84 M42 62 L 28 84 M37 46 L 12 38")
        solid(DARK, poly(50, 36, 63, 46, 58, 62, 42, 62, 37, 46))
    }
    draw("kite") {
        solid(MAIN, "M50 4 L 84 40 L 50 84 L 16 40 Z")
        fill(ACCENT, poly(50, 4, 84, 40, 50, 40))
        fill(ACCENT, poly(50, 40, 16, 40, 50, 84))
        ink("M50 4 L 84 40 L 50 84 L 16 40 Z M50 4 V84 M16 40 H84")
        ink("M50 84 C 36 90 64 94 50 98")
        fill(MAIN, poly(40, 90, 46, 94, 40, 98))
        fill(MAIN, poly(60, 90, 54, 94, 60, 98))
    }
    draw("umbrella") {
        fill(ACCENT, bar(50, 44, 50, 88, 4))
        solid(ACCENT, ribbon(5, 5, 50, 88, 50, 100, 36, 100, 36, 90))
        solid(MAIN, "M4 50 C 4 20 28 6 50 6 C 72 6 96 20 96 50 C 90 44 80 44 73 50 C 66 44 57 44 50 50 C 43 44 34 44 27 50 C 20 44 10 44 4 50 Z")
        fill(LIGHT, "M50 6 C 38 20 32 36 27 50 C 34 44 43 44 50 50 Z")
        fill(LIGHT, "M50 6 C 62 20 68 36 73 50 C 66 44 57 44 50 50 Z")
        ink("M50 6 V50 M50 6 C 38 20 32 36 27 50 M50 6 C 62 20 68 36 73 50")
    }
    draw("doll") {
        fill(LIGHT, bar(38, 46, 16, 66, 7))
        fill(LIGHT, bar(62, 46, 84, 66, 7))
        fill(LIGHT, bar(42, 82, 42, 94, 8))
        fill(LIGHT, bar(58, 82, 58, 94, 8))
        solid(MAIN, rr(34, 92, 16, 8, 3))
        solid(MAIN, rr(50, 92, 16, 8, 3))
        solid(MAIN, circ(22, 30, 9))
        solid(MAIN, circ(78, 30, 9))
        solid(ACCENT, "M38 42 H62 L 80 84 H20 Z")
        solid(LIGHT, circ(50, 26, 16))
        solid(MAIN, "M33 28 C 28 4 72 4 67 28 C 62 18 38 18 33 28 Z")
        fill(DARK, circ(44, 30, 2))
        fill(DARK, circ(56, 30, 2))
        ink("M45 36 C 48 39 52 39 55 36")
    }
    draw("die") {
        solid(LIGHT, "M50 8 L 88 28 L 50 48 L 12 28 Z")
        solid(LIGHT, "M12 28 L 50 48 V 92 L 12 72 Z")
        solid(LIGHT, "M88 28 L 50 48 V 92 L 88 72 Z")
        fill(MAIN, ell(50, 28, 6, 4))
        for ((x, y) in listOf(20 to 44, 31 to 60, 42 to 76, 60 to 50, 78 to 70)) fill(DARK, circ(x, y, 4))
    }
    draw("brush") {
        solid(ACCENT, "M45 54 H55 L 57 96 H43 Z")
        solid(LIGHT, rr(41, 40, 18, 14, 2))
        solid(MAIN, "M42 40 C 42 24 48 10 50 2 C 52 10 58 24 58 40 Z")
    }
    draw("pencil") {
        solid(ACCENT, rotPoly(45, 38, 6, 62, 6, 62, 16, 38, 16))
        solid(LIGHT, rotPoly(45, 38, 16, 62, 16, 62, 26, 38, 26))
        solid(MAIN, rotPoly(45, 38, 26, 62, 26, 62, 76, 38, 76))
        solid(LIGHT, rotPoly(45, 38, 76, 62, 76, 50, 96))
        fill(DARK, rotPoly(45, 46, 90, 54, 90, 50, 96))
        ink(rotPoly(45, 50, 26, 50, 76))
    }
    draw("pen") {
        solid(ACCENT, rotPoly(45, 38, 4, 62, 4, 62, 22, 38, 22))
        solid(MAIN, rotPoly(45, 38, 22, 62, 22, 62, 66, 38, 66))
        solid(LIGHT, rotPoly(45, 40, 66, 60, 66, 56, 84, 50, 98, 44, 84))
        fill(DARK, circ(50, 66, 0))
        ink(rotPoly(45, 50, 80, 50, 96))
        fill(LIGHT, bar(66, 20, 76, 60, 3))
    }
    draw("comb") {
        for (x in listOf(10, 22, 34, 46, 58, 70, 82)) solid(MAIN, rr(x, 26, 8, 62, 3))
        solid(MAIN, rr(4, 10, 92, 22, 6))
    }
    draw("needle") {
        solid(LIGHT, "M52 4 C 56 4 58 8 58 12 V 82 L 53 98 L 48 82 V12 C 48 8 50 4 52 4 Z")
        fill(MAIN, ell(53, 16, 2, 5))
        fill(MAIN, ribbon(6, 3, 53, 16, 0, 40, 90, 20, 40, 60))
    }
    draw("thread") {
        solid(MAIN, rr(26, 16, 48, 68, 3))
        ink("M26 30 L 74 22 M26 46 L 74 38 M26 62 L 74 54 M26 78 L 74 70")
        solid(LIGHT, rr(18, 6, 64, 12, 4))
        solid(LIGHT, rr(18, 82, 64, 12, 4))
        fill(MAIN, ribbon(5, 3, 74, 70, 94, 70, 84, 94, 60, 96))
    }
    draw("rope") {
        solid(LIGHT, torus(50, 44, 40, 20))
        val sb = StringBuilder()
        for (k in 0 until 20) {
            val a = k * 18.0
            sb.append("M ").append(pt(50, 44, 22.0, a)).append(" L ").append(pt(50, 44, 38.0, a + 14)).append(' ')
        }
        ink(sb.toString().trim())
        solid(LIGHT, ribbon(14, 14, 76, 80, 90, 88, 70, 98, 50, 94))
    }
    draw("net") {
        solid(ACCENT, rr(8, 22, 84, 70, 6))
        ink(hatch(8, 22, 92, 92, 14, true))
        ink(hatch(8, 22, 92, 92, 14, false))
        solid(MAIN, rr(4, 16, 92, 10, 5))
        for (x in listOf(18, 50, 82)) solid(LIGHT, circ(x, 14, 8))
    }
    draw("map") {
        solid(LIGHT, "M4 20 L 34 10 L 66 22 L 96 12 V 80 L 66 90 L 34 78 L 4 88 Z")
        ink("M34 10 V78 M66 22 V90")
        fill(ACCENT, ell(50, 58, 10, 8))
        ink("M12 70 C 24 56 24 44 40 40 S 60 44 70 34")
        fill(MAIN, bar(72, 26, 88, 42, 5))
        fill(MAIN, bar(88, 26, 72, 42, 5))
    }
    draw("nail") {
        solid(MAIN, rr(4, 64, 92, 32, 3))
        ink("M12 76 C 30 72 40 80 60 76 M30 88 C 50 84 70 90 88 86")
        solid(LIGHT, "M44 12 H56 V74 H44 Z")
        solid(LIGHT, rr(30, 4, 40, 10, 4))
    }
    draw("cart") {
        solid(MAIN, "M6 30 H78 L 70 66 H 14 Z")
        ink("M10 46 H74 M12 56 H72")
        solid(MAIN, rr(76, 30, 20, 6, 3))
        solid(ACCENT, torus(44, 72, 22, 5))
        fill(ACCENT, bar(44, 52, 44, 92, 3))
        fill(ACCENT, bar(24, 72, 64, 72, 3))
    }
    draw("gold") {
        for ((x, y) in listOf(4 to 92, 50 to 92, 27 to 68)) {
            solid(LIGHT, poly(x + 6, y - 16, x + 30, y - 16, x + 36, y - 24, x + 12, y - 24))
            solid(MAIN, poly(x, y, x + 36, y, x + 30, y - 16, x + 6, y - 16))
        }
        solid(LIGHT, starPath(84, 22, 13, 4, 4))
    }
    draw("sand") {
        fill(MAIN, circ(76, 24, 12))
        solid(MAIN, "M0 74 C 24 40 50 56 70 62 C 84 66 94 62 100 58 V100 H0 Z")
        solid(LIGHT, "M0 90 C 20 66 54 70 78 84 C 88 90 96 88 100 86 V100 H0 Z")
        ink("M22 66 C 30 62 38 62 44 66 M60 74 C 66 72 72 72 78 74")
    }
    draw("lake") {
        solid(MAIN, poly(4, 56, 28, 24, 52, 56))
        solid(MAIN, poly(36, 56, 62, 30, 90, 56))
        solid(ACCENT, ell(50, 70, 46, 22))
        ink("M30 68 Q 38 62 46 68 T 62 68 M44 78 Q 52 72 60 78 T 76 78")
        fill(LIGHT, bar(10, 84, 8, 62, 3))
        fill(LIGHT, bar(18, 86, 18, 66, 3))
    }
    draw("stone") {
        solid(ACCENT, "M8 84 L 4 60 L 24 36 L 52 24 L 78 34 L 96 58 L 92 84 Z")
        fill(LIGHT, "M24 36 L 52 24 L 56 44 L 34 52 Z")
        fill(MAIN, "M56 44 L 78 34 L 96 58 L 80 62 Z")
        ink("M34 52 L 30 72 L 8 84 M56 44 L 60 70 L 92 84")
    }
    draw("hill") {
        fill(MAIN, circ(78, 22, 10))
        solid(ACCENT, "M0 94 C 8 52 40 36 68 44 C 84 48 96 70 100 94 Z")
        fill(LIGHT, circ(34, 70, 4))
        fill(LIGHT, circ(56, 62, 4))
        fill(LIGHT, circ(72, 76, 4))
    }
    draw("mountain") {
        solid(ACCENT, "M2 92 L 40 14 L 78 92 Z")
        solid(MAIN, "M52 92 L 76 40 L 98 92 Z")
        solid(LIGHT, "M40 14 L 30 36 L 37 32 L 41 40 L 47 32 L 51 36 Z")
        solid(LIGHT, "M76 40 L 68 56 L 74 52 L 78 58 L 82 52 L 86 56 Z")
    }
}

private fun Drawings.vehicles() {
    draw("car") {
        solid(MAIN, "M24 46 L 34 24 H66 L 78 46 Z")
        solid(MAIN, rr(4, 44, 92, 26, 7))
        fill(LIGHT, "M32 44 L 38 28 H48 V44 Z")
        fill(LIGHT, "M52 28 H63 L 72 44 H52 Z")
        solid(DARK, circ(26, 72, 12))
        solid(DARK, circ(74, 72, 12))
        fill(LIGHT, circ(26, 72, 5))
        fill(LIGHT, circ(74, 72, 5))
    }
    draw("bus") {
        solid(ACCENT, rr(4, 18, 92, 58, 8))
        for (x in listOf(10, 30, 50)) solid(LIGHT, rr(x, 26, 16, 18, 3))
        solid(LIGHT, rr(70, 26, 20, 34, 3))
        fill(MAIN, rr(4, 56, 66, 8, 2))
        solid(DARK, circ(26, 78, 11))
        solid(DARK, circ(74, 78, 11))
        fill(LIGHT, circ(26, 78, 4))
        fill(LIGHT, circ(74, 78, 4))
    }
    draw("bike") {
        solid(ACCENT, torus(24, 68, 22, 18))
        solid(ACCENT, torus(76, 68, 22, 18))
        for ((x1, y1, x2, y2) in listOf(
            listOf(24, 68, 50, 68), listOf(24, 68, 40, 34), listOf(40, 34, 50, 68),
            listOf(40, 34, 70, 36), listOf(50, 68, 70, 36), listOf(70, 36, 76, 68),
        )) fill(MAIN, bar(x1, y1, x2, y2, 5))
        fill(MAIN, bar(64, 26, 80, 30, 4))
        solid(LIGHT, rr(30, 26, 20, 7, 3))
    }
    draw("train") {
        solid(ACCENT, poly(22, 36, 26, 16, 38, 16, 42, 36))
        fill(LIGHT, circ(30, 10, 6))
        fill(LIGHT, circ(40, 5, 5))
        solid(MAIN, rr(14, 34, 56, 30, 10))
        solid(ACCENT, rr(62, 20, 30, 48, 3))
        solid(LIGHT, rr(68, 28, 16, 14, 2))
        solid(ACCENT, rr(8, 62, 88, 10, 2))
        solid(MAIN, poly(14, 64, 2, 76, 14, 76))
        solid(DARK, circ(28, 78, 12))
        solid(DARK, circ(54, 80, 10))
        solid(DARK, circ(80, 78, 12))
        for ((x, y) in listOf(28 to 78, 54 to 80, 80 to 78)) fill(LIGHT, circ(x, y, 4))
    }
    draw("plane") {
        twin(MAIN, "M42 34 L 4 62 V 70 L 42 56 Z")
        twin(MAIN, "M44 80 L 28 92 V 96 L 44 90 Z")
        solid(LIGHT, "M50 2 C 56 2 58 10 58 20 V 76 L 56 96 H 44 L 42 76 V 20 C 42 10 44 2 50 2 Z")
        fill(ACCENT, "M46 14 C 46 8 54 8 54 14 V 20 H46 Z")
    }
    draw("ship") {
        solid(ACCENT, rr(44, 14, 12, 24, 2))
        fill(MAIN, rr(44, 18, 12, 6, 1))
        solid(LIGHT, rr(28, 36, 44, 22, 3))
        for (x in listOf(36, 50, 64)) fill(ACCENT, circ(x, 47, 4))
        solid(MAIN, "M4 56 H96 L 84 84 H 16 Z")
        for (x in listOf(24, 40, 56, 72)) fill(LIGHT, circ(x, 68, 4))
        solid(ACCENT, "M0 86 Q 8 80 16 86 T 32 86 T 48 86 T 64 86 T 80 86 T 96 86 V 100 H0 Z")
    }
}

private fun Drawings.extras() {
    draw("nest") {
        solid(MAIN, "M6 56 C 6 84 28 92 50 92 C 72 92 94 84 94 56 C 80 66 20 66 6 56 Z")
        solid(LIGHT, ell(36, 52, 11, 15))
        solid(LIGHT, ell(64, 52, 11, 15))
        solid(MAIN, "M4 56 C 20 70 80 70 96 56 C 96 52 90 50 84 54 C 70 62 30 62 16 54 C 10 50 4 52 4 56 Z")
        ink("M24 78 C 40 84 60 84 76 78")
    }
    draw("horn") {
        solid(LIGHT, "M10 90 C 8 50 30 14 84 6 C 62 22 56 40 54 56 C 54 70 44 90 10 90 Z")
        fill(MAIN, "M10 90 C 9 76 12 66 18 56 C 34 56 46 62 54 56 C 54 70 44 90 10 90 Z")
        ink("M18 56 C 34 56 46 62 54 56")
    }
}
