package com.akynex.logicmix.domain.wordlogic.seed

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.content.ContentLanguage.*
import com.akynex.logicmix.domain.wordlogic.dict.DictBuilder
import com.akynex.logicmix.domain.wordlogic.dict.DictEntry
import com.akynex.logicmix.domain.wordlogic.dict.InMemoryWordDictionary
import com.akynex.logicmix.domain.wordlogic.dict.SourceInfo
import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.engine.ContentSource
import com.akynex.logicmix.domain.wordlogic.gen.CryptoText
import com.akynex.logicmix.domain.wordlogic.gen.Lexicon
import com.akynex.logicmix.domain.wordlogic.mech.ProverbEntry

/**
 * Small hand-written seed data (AKYneX studio original, plus traditional sayings that are public-domain folk
 * expressions). It exists to exercise the generators and validators in every language; it is NOT the production
 * word list. Every language list must be reviewed by a native speaker before it is shipped (see docs).
 */
object SeedLanguageData {
    val source = SourceInfo("akynex-original", "ORIGINAL", "seed-1")
    private val author = ContentSource("AKYneX studio (seed data)", "ORIGINAL")
    private val folk = ContentSource("Traditional saying", "PUBLIC-DOMAIN")

    /** Ladder words: "word/band" pairs. Real common words only. */
    private val ladderWords: Map<ContentLanguage, String> = mapOf(
        EN to "cat/1 cot/1 cog/2 dog/1 dot/1 hot/1 hat/1 bat/1 bag/1 big/1 dig/1 dug/2 bug/1 rug/1 rig/2 pig/1 pit/1 pat/1 pot/1 pet/1 net/1 nut/1 cut/1 hut/2 but/1 bit/1 sit/1 sat/1 mat/1 map/1 cap/1 cop/2 top/1 tap/1 tip/1 hip/2 hop/2 mop/2 man/1 pan/1 pen/1 ten/1 tan/2 fan/1 fun/1 sun/1 run/1 ran/1 can/1 cod/2 rod/2 rot/2 rat/1 " +
            "cold/1 cord/2 card/1 ward/2 warm/1 word/1 worm/2 wore/2 more/1 mare/2 male/2 mile/1 mole/3 pole/2 pale/2 pile/2 pine/2 fine/1 line/1 lane/2 cane/3 cone/2 bone/1 bore/3 core/2 care/1 cure/2 pure/2",
        UK to "ніч/1 піч/1 піт/2 кіт/1 кит/2 кут/1 рак/1 мак/1 лак/2 бак/2 лис/1 ліс/1 лід/1 дім/1 дід/1 бік/2",
        RU to "мак/1 рак/1 рок/2 рот/1 лак/2 лот/3 кот/1 ток/2 тон/2 том/1 дом/1 дым/1 дар/2 жар/2 шар/1 пар/1 пан/3 пол/1 пот/2 бок/2",
        IT to "casa/1 cosa/1 rosa/1 rose/1 pose/2 cola/2 colo/2 polo/2 pelo/1 velo/2 vela/2 tela/2 tale/2 sale/1 male/1 mela/1 mele/2 mare/1",
        ES to "mesa/1 misa/2 mira/1 mora/2 moda/1 modo/1 mano/1 mono/2 cama/1 cana/2 capa/1 copa/1 sopa/1 pato/1 palo/2 pelo/1 pero/1",
        DE to "hund/1 hand/1 land/1 sand/1 wand/1 wind/1 rind/2 kind/1 band/2 bank/1 bald/1 halt/1 hart/2 fast/1 last/1 mast/3 mist/2 list/2 lust/2",
        FR to "pain/1 main/1 vain/2 bain/1 gain/2 rain/3 sain/2 pont/1 mont/2 fond/1 bond/2 mur/1 dur/1 pur/1 sur/1 mer/1 fer/1 ver/2",
        ZH_CN to "",
    )

    val lexicons: Map<ContentLanguage, Lexicon> = mapOf(
        EN to lex("animals: dog cat horse cow sheep goat; fruits: apple pear plum grape lemon peach; colors: red blue green yellow black white; tools: hammer saw drill wrench pliers chisel; body: hand foot knee elbow neck wrist", "lemon yellow"),
        UK to lex("тварини: собака кіт кінь корова вівця коза; фрукти: яблуко груша слива виноград лимон персик; кольори: червоний синій зелений жовтий чорний білий; інструменти: молоток пилка дриль ключ кліщі зубило; тіло: рука нога коліно лікоть шия плече", "лимон жовтий"),
        RU to lex("животные: собака кошка лошадь корова овца коза; фрукты: яблоко груша слива виноград лимон персик; цвета: красный синий зелёный жёлтый чёрный белый; инструменты: молоток пила дрель ключ клещи стамеска; тело: рука нога колено локоть шея плечо", "лимон жёлтый"),
        IT to lex("animali: cane gatto cavallo mucca pecora capra; frutta: mela pera prugna uva limone pesca; colori: rosso blu verde giallo nero bianco; attrezzi: martello sega trapano chiave pinza scalpello; corpo: mano piede ginocchio gomito collo spalla", "limone giallo"),
        ES to lex("animales: perro gato caballo vaca oveja cabra; frutas: manzana pera ciruela uva limón melocotón; colores: rojo azul verde amarillo negro blanco; herramientas: martillo sierra taladro llave alicates cincel; cuerpo: mano pie rodilla codo cuello hombro", "limón amarillo"),
        DE to lex("Tiere: Hund Katze Pferd Kuh Schaf Ziege; Obst: Apfel Birne Pflaume Traube Zitrone Pfirsich; Farben: rot blau grün gelb schwarz weiß; Werkzeug: Hammer Säge Bohrer Schlüssel Zange Meißel; Körper: Hand Fuß Knie Ellbogen Hals Schulter", "Zitrone gelb"),
        FR to lex("animaux: chien chat cheval vache mouton chèvre; fruits: pomme poire prune raisin citron pêche; couleurs: rouge bleu vert jaune noir blanc; outils: marteau scie perceuse clé pince ciseau; corps: main pied genou coude cou épaule", "citron jaune"),
        ZH_CN to lex("动物: 狗 猫 马 牛 羊 鸡; 水果: 苹果 梨 李子 葡萄 柠檬 桃子; 颜色: 红 蓝 绿 黄 黑 白; 工具: 锤子 锯子 钻头 扳手 钳子 凿子; 身体: 手 脚 膝盖 手肘 脖子 肩膀", "柠檬 黄"),
    )

    private fun lex(cats: String, assoc: String): Lexicon =
        Lexicon(
            cats.split(";").associate { part -> part.substringBefore(":").trim() to part.substringAfter(":").trim().split(" ") },
            mapOf(assoc.replace(" ", " + ") to assoc.split(" ")),
        )

    private fun p(t: String, m: String) = ProverbEntry(t, m, folk)

    val proverbs: Map<ContentLanguage, List<ProverbEntry>> = mapOf(
        EN to listOf(
            p("a stitch in time saves nine", "Fixing a small problem early prevents a bigger one."),
            p("actions speak louder than words", "What you do matters more than what you say."),
            p("every cloud has a silver lining", "Even bad situations have something good in them."),
            p("better late than never", "It is better to do something late than not at all."),
            p("practice makes perfect", "Repeating something again and again makes you skilled."),
            p("knowledge is power", "Knowing things gives you strength and influence."),
        ),
        UK to listOf(
            p("тиха вода греблі рве", "Спокійна на вигляд людина може виявитися небезпечною."),
            p("без труда нема плода", "Без зусиль не буде результату."),
            p("сім разів відміряй один раз відріж", "Перш ніж діяти, добре все обміркуй."),
            p("де згода там і перемога", "Разом легше досягти успіху."),
            p("хто рано встає тому бог дає", "Працьовитий і ранній виграє."),
            p("не май сто рублів а май сто друзів", "Друзі важливіші за гроші."),
        ),
        RU to listOf(
            p("семь раз отмерь один раз отрежь", "Прежде чем действовать, тщательно всё проверь."),
            p("тише едешь дальше будешь", "Не торопясь, добьёшься большего."),
            p("без труда не вытащишь и рыбку из пруда", "Без усилий не получить результата."),
            p("лучше поздно чем никогда", "Сделать поздно лучше, чем не сделать вовсе."),
            p("не всё то золото что блестит", "Внешний блеск не всегда означает ценность."),
            p("одна голова хорошо а две лучше", "Вместе решать задачу легче."),
        ),
        IT to listOf(
            p("chi dorme non piglia pesci", "Chi non si impegna non ottiene risultati."),
            p("chi va piano va sano e va lontano", "Procedere con calma porta più lontano."),
            p("l'unione fa la forza", "Insieme si è più forti."),
            p("chi la dura la vince", "Chi persevera alla fine vince."),
            p("meglio tardi che mai", "Fare una cosa in ritardo è meglio che non farla."),
            p("tra il dire e il fare c'è di mezzo il mare", "Dire è facile, fare è difficile."),
        ),
        ES to listOf(
            p("a caballo regalado no le mires el diente", "No se debe criticar un regalo."),
            p("más vale tarde que nunca", "Es mejor hacer algo tarde que no hacerlo."),
            p("al que madruga dios le ayuda", "Quien se levanta temprano tiene ventaja."),
            p("camarón que se duerme se lo lleva la corriente", "Quien se descuida pierde su oportunidad."),
            p("en boca cerrada no entran moscas", "Hablar menos evita problemas."),
            p("quien bien te quiere te hará llorar", "Quien te aprecia dice verdades difíciles."),
        ),
        DE to listOf(
            p("übung macht den meister", "Wer viel übt, wird gut."),
            p("morgenstund hat gold im mund", "Früh aufstehen lohnt sich."),
            p("wer rastet der rostet", "Wer nicht aktiv bleibt, verliert Fähigkeiten."),
            p("ohne fleiß kein preis", "Ohne Anstrengung gibt es keinen Erfolg."),
            p("alles hat ein ende nur die wurst hat zwei", "Alles ist einmal vorbei."),
            p("aller anfang ist schwer", "Der Beginn einer Sache ist mühsam."),
        ),
        FR to listOf(
            p("petit à petit l'oiseau fait son nid", "Avec patience, on réussit peu à peu."),
            p("qui sème le vent récolte la tempête", "Les actes imprudents ont de graves conséquences."),
            p("pierre qui roule n'amasse pas mousse", "Qui change sans cesse ne s'enrichit pas."),
            p("l'habit ne fait pas le moine", "L'apparence ne montre pas la valeur."),
            p("mieux vaut tard que jamais", "Mieux vaut faire tard que ne pas faire."),
            p("à chaque jour suffit sa peine", "Ne t'inquiète pas trop de demain."),
        ),
        ZH_CN to listOf(
            p("三人行必有我师", "与他人同行，总能从中学到东西。"),
            p("千里之行始于足下", "再大的事业也从第一步开始。"),
            p("有志者事竟成", "有决心的人终能成功。"),
            p("活到老学到老", "学习没有终点。"),
            p("失败是成功之母", "从失败中吸取教训才能成功。"),
            p("不入虎穴焉得虎子", "不冒风险就得不到成果。"),
        ),
    )

    /** Chengyu used as cryptogram material for zh-CN (four distinct characters each; cryptogram texts pair two of them). */
    val chengyu = listOf("画蛇添足", "守株待兔", "亡羊补牢", "掩耳盗铃", "井底之蛙", "对牛弹琴")

    fun cryptoTexts(lang: ContentLanguage): List<CryptoText> =
        if (lang == ZH_CN) (0..2).map { CryptoText(chengyu[it] + " " + chengyu[(it + 3) % chengyu.size], folk) } else proverbs.getValue(lang).map { CryptoText(it.text, it.source) }

    /** Ladder words, lexicon words (tagged with their category) and proverb words, built through the normal quality pipeline. */
    fun dictionary(lang: ContentLanguage): WordDictionary {
        val byWord = LinkedHashMap<String, DictEntry>()
        fun put(e: DictEntry) { byWord.putIfAbsent(e.word.lowercase(), e) }
        ladderWords.getValue(lang).split(" ").filter { it.isNotBlank() }.forEach {
            put(DictEntry(it.substringBefore("/"), lang, it.substringAfter("/").toInt(), source = source))
        }
        lexicons.getValue(lang).categories.forEach { (cat, ws) -> ws.forEach { w -> put(DictEntry(w, lang, 2, categories = setOf(cat), source = source)) } }
        // Tag words already present from the ladder list with their category as well.
        val tagged = byWord.mapValues { (k, e) ->
            val cats = lexicons.getValue(lang).categories.filterValues { ws -> ws.any { it.lowercase() == k } }.keys
            if (cats.isEmpty()) e else e.copy(categories = cats)
        }
        val tokens = (proverbs.getValue(lang).map { it.text } + if (lang == ZH_CN) chengyu else emptyList())
            .flatMap { if (lang == ZH_CN) listOf(it) else it.split(" ") }.map { it.trim('\'') }
        val all = ArrayList(tagged.values)
        tokens.forEach { t -> if (t.lowercase() !in tagged) all += DictEntry(t, lang, 3, source = source) }
        return InMemoryWordDictionary(lang, DictBuilder.build(lang, all).kept, "seed-1")
    }

    val authorSource get() = author
}
