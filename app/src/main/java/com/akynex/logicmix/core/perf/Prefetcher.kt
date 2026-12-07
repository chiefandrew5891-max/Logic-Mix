package com.akynex.logicmix.core.perf

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Prepares immutable puzzle definitions by id ahead of time. It is deliberately unaware of the director, XP, HP or
 * progress: [load] must be a pure "definition by id" function. Activation of a puzzle happens elsewhere.
 *
 * Bounded: results live in a [BoundedCache], at most [maxParallel] loads run at once (default 1), and only the
 * [maxPending] most recent requests are kept in flight. Cancel with [cancelAll] (language, category or mode change)
 * or by cancelling the owning scope (screen closed, app in background).
 */
class Prefetcher<T : Any>(
    private val cache: BoundedCache<String, T>,
    private val maxParallel: Int = 1,
    private val maxPending: Int = 3,
    private val load: (String) -> T?,
) {
    private val gate = Semaphore(maxParallel)
    private val pending = LinkedHashMap<String, Deferred<T?>>()

    @Synchronized private fun launchLoad(scope: CoroutineScope, id: String): Deferred<T?> {
        pending[id]?.let { if (it.isActive) return it }
        while (pending.size >= maxPending) {
            val oldest = pending.entries.first()
            oldest.value.cancel()
            pending.remove(oldest.key)
        }
        val job = scope.async(Dispatchers.Default, start = CoroutineStart.LAZY) {
            gate.withPermit { cache.get(id) ?: runCatching { load(id) }.getOrNull()?.also { cache.put(id, it) } }
        }
        pending[id] = job
        job.invokeOnCompletion { synchronized(this) { if (pending[id] === job) pending.remove(id) } }
        job.start()
        return job
    }

    /** Fire and forget; safe to call repeatedly for the same id. */
    fun prefetch(scope: CoroutineScope, id: String) {
        if (cache.get(id) == null) launchLoad(scope, id)
    }

    /** Returns the prepared definition, joining an in-flight load; falls back to loading directly. */
    suspend fun get(scope: CoroutineScope, id: String): T? {
        cache.get(id)?.let { return it }
        return try {
            launchLoad(scope, id).await()
        } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive() // the caller itself was cancelled -> propagate
            loadDirect(id)
        }
    }

    private suspend fun loadDirect(id: String): T? =
        withContext(Dispatchers.Default) { cache.get(id) ?: load(id)?.also { cache.put(id, it) } }

    @Synchronized fun cancelAll() {
        pending.values.forEach { it.cancel() }
        pending.clear()
    }

    /** Frees prepared data (low memory, leaving the category). */
    fun release() { cancelAll(); cache.clear() }

    /** Drops the data of a finished puzzle once the next one is active. */
    fun drop(id: String) = cache.remove(id)
}
