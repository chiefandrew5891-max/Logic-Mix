package com.akynex.logicmix.domain.content

import com.akynex.logicmix.core.locale.AppLanguage
import com.akynex.logicmix.domain.wordlogic.WordLogicPacks

/** Declaration order is the display order on the home screen; ids are persisted by name. */
enum class GameCategory {
    MATCHSTICK, NUMBER_SEQUENCE, WORD_LOGIC, MINI_CROSSWORD, VISUAL_LOGIC, WORD_SEARCH, SUDOKU, MECHANIC_LOGIC, LOGIC_QUEST, ORB_LINES, TWO_DOTS;

    /** Casual games live in their own home block and never take part in Arcade. */
    val isCasual: Boolean get() = this == ORB_LINES || this == TWO_DOTS

    /** Name of the optional PNG in res/drawable-nodpi; see IMAGE_ASSETS.md. */
    val imageName: String
        get() = when (this) {
            MATCHSTICK -> "game_matchsticks"
            NUMBER_SEQUENCE -> "game_number_sequences"
            WORD_LOGIC -> "game_word_logic"
            MINI_CROSSWORD -> "game_mini_crosswords"
            VISUAL_LOGIC -> "game_visual_logic"
            WORD_SEARCH -> "game_fillwords"
            SUDOKU -> "game_sudoku"
            MECHANIC_LOGIC -> "game_mechanic_logic"
            LOGIC_QUEST -> "game_logic_quest"
            ORB_LINES -> "game_orb_lines"
            TWO_DOTS -> "game_two_dots"
        }

    companion object {
        /** Logic puzzle categories in display order. */
        val puzzles: List<GameCategory> get() = entries.filterNot { it.isCasual }

        /** Categories Arcade may draw from: playable logic puzzles only. */
        val arcade: List<GameCategory> get() = entries.filter { it.isPlayable && !it.isCasual }

        /** Casual games in display order; add a new casual game by marking it in [isCasual]. */
        val casual: List<GameCategory> get() = entries.filter { it.isCasual }
    }

    /** Categories with a real playable screen; the rest open the localized coming-soon screen. */
    val isPlayable: Boolean get() = this == NUMBER_SEQUENCE || this == WORD_LOGIC || this == MINI_CROSSWORD || this == VISUAL_LOGIC || this == WORD_SEARCH || this == SUDOKU || this == MATCHSTICK || this == ORB_LINES || this == TWO_DOTS
}

/**
 * Which UI languages a category is offered for. A hidden category has no entry point at all.
 * Chinese word search and mini crosswords need their own character-based mechanics, so they are off until that exists:
 * remove CHINESE_SIMPLIFIED from the set below and add a ContentLanguage dictionary to enable it.
 */
object CategoryAvailability {
    private val unavailable: Map<GameCategory, Set<AppLanguage>> = mapOf(
        GameCategory.WORD_SEARCH to setOf(AppLanguage.CHINESE_SIMPLIFIED),
        GameCategory.MINI_CROSSWORD to setOf(AppLanguage.CHINESE_SIMPLIFIED),
    )

    fun isAvailable(category: GameCategory, language: AppLanguage): Boolean =
        language !in unavailable[category].orEmpty()

    fun available(language: AppLanguage): Set<GameCategory> =
        GameCategory.entries.filter { isAvailable(it, language) }.toSet()

    /**
     * Whether the category has puzzles to play in the language right now. Only Word Logic is content-gated:
     * it needs an installed language pack and never falls back to English. Evaluated on every call, so it
     * recovers by itself when a valid pack appears or the app language changes.
     */
    fun hasContent(category: GameCategory, language: AppLanguage): Boolean = when (category) {
        GameCategory.WORD_LOGIC -> {
            val lang = ContentLanguage.forInterface(language)
            WordLogicPacks.resolve(lang).puzzles.isNotEmpty() ||
                com.akynex.logicmix.domain.wordlogic.engine.MechanicType.entries.any {
                    com.akynex.logicmix.domain.wordlogic.engine.MechanicPolicy.allows(it, lang)
                }
        }
        else -> true
    }

    /** Categories Arcade may use: available in the language, playable, not casual and with puzzles to play. */
    fun arcadeAvailable(language: AppLanguage): Set<GameCategory> =
        available(language).filter { it in GameCategory.arcade && hasContent(it, language) }.toSet()

    /** Available categories in display order. */
    fun ordered(language: AppLanguage): List<GameCategory> =
        GameCategory.entries.filter { isAvailable(it, language) }

    /** Same as [ordered] without announced-but-unplayable categories; used by selection lists. */
    fun orderedPlayable(language: AppLanguage): List<GameCategory> =
        ordered(language).filter { it.isPlayable }
}
