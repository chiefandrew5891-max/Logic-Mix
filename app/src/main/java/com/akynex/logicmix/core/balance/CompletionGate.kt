package com.akynex.logicmix.core.balance

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Orders "puzzle finished" and "go to next puzzle" for one screen. A win is shown at once, but recording it (XP, solved id,
 * director slot) takes a moment; "next" must never select a puzzle before that is done, otherwise the director still holds
 * the solved puzzle and hands it out again. Repeated taps on "next" while one is running are ignored.
 */
class CompletionGate {
    private var finishing: Job? = null
    private var advancing: Job? = null

    /** Runs the recording of a win; later [next] calls wait for it. */
    fun finish(scope: CoroutineScope, block: suspend () -> Unit) {
        val previous = finishing
        finishing = scope.launch {
            previous?.join()
            block()
        }
    }

    /** Runs [block] after any pending [finish]; returns false (and does nothing) while a previous "next" is still running. */
    fun next(scope: CoroutineScope, block: suspend () -> Unit): Boolean {
        if (advancing?.isActive == true) return false
        val pending = finishing
        advancing = scope.launch {
            pending?.join()
            block()
        }
        return true
    }
}
