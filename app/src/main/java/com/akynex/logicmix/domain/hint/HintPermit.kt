package com.akynex.logicmix.domain.hint

/** Why a hint request produced no new paid hint. Shared by every category. */
enum class HintDenial { SOLVED, LIMIT, NOTHING_USEFUL, NOT_PERMITTED }

/** What the permit is asked about; a future rewarded-video permit can look at [nextLevel] and decide asynchronously. */
data class HintRequest(val puzzleId: String, val nextLevel: Int)

/**
 * Permission to deliver a hint. Today it is always granted locally; a rewarded-video implementation will be plugged in here
 * later without touching any mechanic. It is asked only after a useful hint exists, so nobody is offered an ad for nothing.
 */
fun interface HintPermit {
    fun allow(request: HintRequest): Boolean

    companion object { val Local = HintPermit { true } }
}
