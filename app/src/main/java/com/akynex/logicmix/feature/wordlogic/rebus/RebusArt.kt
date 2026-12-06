package com.akynex.logicmix.feature.wordlogic.rebus

import com.akynex.logicmix.domain.content.ContentLanguage

/**
 * Maps the "pic:word" terms of the rebus packs to visual concepts. The pictures themselves are professional vector assets
 * (see [RebusVectorCatalog]); a concept without an asset, or with a use restriction, makes its puzzles undrawable and keeps
 * them out of the active pool until a suitable licensed picture exists.
 */
object RebusArt {
    /** Concepts that have a vector picture, in the catalogue order. */
    val concepts: Set<String> get() = RebusVectorCatalog.entries.keys

    /** Concept id of the picture "pic:word" in [language], or null when it has no usable picture. */
    fun conceptOf(language: ContentLanguage, pictureId: String): String? =
        wordToConcept["${language.tag}:$pictureId"]?.takeIf { RebusVectorCatalog.entries[it]?.restriction == null && it in RebusVectorCatalog.entries }

    /** Concept of the picture regardless of restrictions (gallery statistics). */
    fun rawConceptOf(language: ContentLanguage, pictureId: String): String? = wordToConcept["${language.tag}:$pictureId"]

    /** "lang:pic:word" -> concept that has no (usable) picture. */
    val unsupported: Map<String, String> by lazy {
        wordToConcept.filter { (_, c) -> RebusVectorCatalog.entries[c]?.restriction != null || c !in RebusVectorCatalog.entries }
            .mapValues { (_, c) -> RebusVectorCatalog.entries[c]?.restriction ?: "no licensed picture" }
    }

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
        // Stage 4D.1 lexicon: authored per language, never overrides an existing word.
        for (e in RebusLexicon.entries) {
            val (id, words) = e.split('|')
            for (w in words.split(',')) putIfAbsent(w.replaceFirst(":", ":pic:"), id)
        }
    }
}
