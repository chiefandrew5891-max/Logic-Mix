package com.akynex.logicmix.core.balance

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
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
    fun finish(scope: CoroutineScope, settle: suspend () -> Unit = {}, block: suspend () -> Unit) {
        val previous = finishing
        finishing = scope.launch {
            previous?.join()
            // [settle] (director bookkeeping) runs even when recording fails or the screen is closed, so the slot is never left behind.
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // a failed record must not crash the screen nor block "next"
            } finally {
                withContext(NonCancellable) { runCatching { settle() } }
            }
        }
    }

    /** Runs [block] after any pending [finish]; returns false (and does nothing) while a previous "next" is still running. */
    fun next(scope: CoroutineScope, block: suspend () -> Unit): Boolean {
        if (advancing?.isActive == true) return false
        val pending = finishing
        advancing = scope.launch {
            pending?.join()
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // next failed: the tap is released so the player can retry
            }
        }
        return true
    }
}
