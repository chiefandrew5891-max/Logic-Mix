package com.akynex.logicmix.domain.help

/** The seven approved UI languages, in the fixed order used by every [Loc]. */
object HelpLanguages {
    val ALL = listOf("en", "uk", "ru", "it", "es", "de", "fr")

    /** A supported tag, or English for anything else. */
    fun normalize(tag: String?): String = tag?.takeIf { it in ALL } ?: "en"
}

/** A text in the seven languages (en, uk, ru, it, es, de, fr). */
class Loc(val values: List<String>) {
    init { require(values.size == HelpLanguages.ALL.size) { "a Loc needs exactly ${HelpLanguages.ALL.size} texts" } }

    operator fun get(tag: String): String = values[HelpLanguages.ALL.indexOf(HelpLanguages.normalize(tag))]
}

fun loc(en: String, uk: String, ru: String, it: String, es: String, de: String, fr: String) = Loc(listOf(en, uk, ru, it, es, de, fr))

/** Small teaching pictures that are not tied to the current task; drawn by the UI layer on demand. */
enum class HelpExample {
    MX_COUNT, MX_SHAPE, MX_SIZE, MX_FILL, MX_ROTATION, MX_ORDER,
    MX_UNION, MX_INTERSECTION, MX_DIFFERENCE, MX_XOR, MX_MASK_ROTATE, MX_COMBINED,
    GEAR_MESH, GEAR_REVERSE, GEAR_COMPOUND,
    LEVER_BALANCE, LEVER_ARMS, LEVER_LINKED,
    CLOCK_INTERVAL, CLOCK_ANGLE, CLOCK_SPEED, CLOCK_SYNC,
    LIGHT_BEAM, LIGHT_CUTS, LIGHT_HEIGHT,
    HYD_FORCE, HYD_FILL, HYD_VALVE,
    LM_FLOW, LM_OVERFLOW,
}

class HelpSection(val title: Loc, val body: Loc, val examples: List<HelpExample> = emptyList())

/**
 * One instruction. [id] is the stable mechanic id (never reused), [version] grows when the rules change in a way that
 * deserves showing the instruction again to players who already saw an older one.
 */
class HelpTopic(val id: String, val version: Int, val title: Loc, val sections: List<HelpSection>)

/** Section headings shared by most topics. */
object HelpTitles {
    val GOAL = loc("Goal", "Мета", "Цель", "Obiettivo", "Objetivo", "Ziel", "But")
    val HOW = loc("How to play", "Як грати", "Как играть", "Come si gioca", "Cómo jugar", "So wird gespielt", "Comment jouer")
    val TIPS = loc("Tips", "Поради", "Советы", "Consigli", "Consejos", "Tipps", "Conseils")
}

/** Texts of the help dialog itself. */
object HelpUiText {
    val HEADING = loc("How to play?", "Як грати?", "Как играть?", "Come si gioca?", "¿Cómo jugar?", "Wie wird gespielt?", "Comment jouer ?")
    val CLOSE = loc("Close", "Закрити", "Закрыть", "Chiudi", "Cerrar", "Schließen", "Fermer")
    val GOT_IT = loc("Got it", "Зрозуміло", "Понятно", "Ho capito", "Entendido", "Verstanden", "Compris")
    val SKIP = loc("Skip", "Пропустити", "Пропустить", "Salta", "Omitir", "Überspringen", "Passer")
    val BUTTON = loc("How to play", "Як грати", "Как играть", "Come si gioca", "Cómo jugar", "So wird gespielt", "Comment jouer")
    val FREE_NOTE = loc(
        "Help is free: it does not use hints or attempts and does not change your progress.",
        "Довідка безкоштовна: вона не витрачає підказки чи спроби й не змінює ваш прогрес.",
        "Справка бесплатна: она не тратит подсказки и попытки и не меняет ваш прогресс.",
        "La guida è gratuita: non consuma aiuti né tentativi e non modifica i tuoi progressi.",
        "La ayuda es gratuita: no gasta pistas ni intentos y no cambia tu progreso.",
        "Die Hilfe ist kostenlos: Sie verbraucht keine Tipps oder Versuche und ändert deinen Fortschritt nicht.",
        "L'aide est gratuite : elle n'utilise ni indices ni essais et ne modifie pas votre progression.",
    )
}
