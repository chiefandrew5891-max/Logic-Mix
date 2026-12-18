package com.akynex.logicmix.domain.help

/** Minimal key/value storage the intro ledger needs; backed by SharedPreferences on Android and by a map in tests. */
interface HelpKv {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

enum class HelpIntroState { SEEN, SKIPPED }

/**
 * First-run state of every mechanic, kept per stable mechanic id (never per category) and per instruction version.
 * When [persist] is false (debug / test mode) nothing is written to [kv]; the session only remembers in memory, so the
 * player's real data is never touched.
 */
class HelpIntroLedger(private val kv: HelpKv) {
    private val session = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** Variants of one mechanic (e.g. the Matches equation / figure / shape tasks) share one intro entry. */
    private fun key(id: String) = "help.intro.${introGroup(id)}"

    fun state(topic: HelpTopic, persist: Boolean): HelpIntroState? {
        val raw = (if (persist) kv.get(key(topic.id)) else session[key(topic.id)]) ?: return null
        val parts = raw.split(':')
        val version = parts.getOrNull(0)?.toIntOrNull() ?: return null
        if (version < topic.version) return null
        return when (parts.getOrNull(1)) { "seen" -> HelpIntroState.SEEN; "skipped" -> HelpIntroState.SKIPPED; else -> null }
    }

    /**
     * The dialog opens by itself only for a mechanic (or a new instruction version) the player has never been shown.
     * Debug / test mode ([persist] = false) never opens it automatically; the "?" button stays available there.
     */
    fun shouldAutoShow(topic: HelpTopic, persist: Boolean): Boolean = persist && state(topic, persist) == null

    /** A skipped intro earns a soft, short highlight of the help button, never another automatic dialog. */
    fun shouldHighlight(topic: HelpTopic, persist: Boolean): Boolean = persist && state(topic, persist) == HelpIntroState.SKIPPED

    fun mark(topic: HelpTopic, state: HelpIntroState, persist: Boolean) {
        val raw = "${topic.version}:${if (state == HelpIntroState.SEEN) "seen" else "skipped"}"
        if (persist) kv.put(key(topic.id), raw) else session[key(topic.id)] = raw
    }
}

/** Maps a topic id to the stable mechanic whose first-run state it belongs to. */
fun introGroup(topicId: String): String = if (topicId.startsWith("match.")) "match" else topicId
