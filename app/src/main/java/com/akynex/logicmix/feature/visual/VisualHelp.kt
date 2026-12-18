package com.akynex.logicmix.feature.visual

import com.akynex.logicmix.domain.help.HelpTopics
import com.akynex.logicmix.domain.visual.key.KeyV3Catalog

/** The help topic of whichever Visual Logic mechanic is on screen. Legacy and v2 variants of a concept share one topic. */
internal fun visualHelpTopic(state: VisualUiState): String = when {
    state.key != null -> if (KeyV3Catalog.isV3(state.key.task)) HelpTopics.KEYHOLE_V3 else HelpTopics.geo(com.akynex.logicmix.domain.visual.geo.GeoFamily.KEYHOLE)
    state.mx != null -> HelpTopics.MATRIX_V2
    state.geo != null -> HelpTopics.geo(state.geo.puzzle.family)
    state.family != null -> HelpTopics.interactive(state.family)
    state.paradox != null -> HelpTopics.interactive(com.akynex.logicmix.domain.visual.place.InteractiveFamily.PARADOX)
    state.mosaic != null -> HelpTopics.interactive(com.akynex.logicmix.domain.visual.place.InteractiveFamily.MOSAIC)
    state.dissect != null -> HelpTopics.interactive(com.akynex.logicmix.domain.visual.place.InteractiveFamily.DISSECTION)
    state.seq != null -> HelpTopics.geo(com.akynex.logicmix.domain.visual.geo.GeoFamily.SEQUENCE)
    state.odd != null -> HelpTopics.geo(com.akynex.logicmix.domain.visual.geo.GeoFamily.ODD_ONE)
    state.comp != null -> HelpTopics.geo(com.akynex.logicmix.domain.visual.geo.GeoFamily.COMPOSE)
    else -> HelpTopics.VISUAL_CLASSIC
}
