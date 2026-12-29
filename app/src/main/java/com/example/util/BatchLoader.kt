package com.example.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Many cards on one screen each ask for a small thing (the rating of one hotel). Everything asked within
 * [waitMs] goes out as one request, and two cards asking for the same hotel share the answer.
 *
 * [fetch] answers for all the ids it got; an id missing in the answer gives null.
 */
class BatchLoader<K, V : Any>(
    private val scope: CoroutineScope,
    private val waitMs: Long = 25,
    private val maxBatch: Int = 50,
    private val fetch: suspend (List<K>) -> Map<K, V>
) {
    private val lock = Any()
    private val waiting = LinkedHashMap<K, CompletableDeferred<V?>>()
    private val running = HashMap<K, CompletableDeferred<V?>>()

    suspend fun load(id: K): V? {
        val answer = synchronized(lock) {
            running[id] ?: waiting[id] ?: CompletableDeferred<V?>().also {
                waiting[id] = it
                if (waiting.size == 1) scope.launch { delay(waitMs); send() }
            }
        }
        return answer.await()
    }

    private fun send() {
        val all = synchronized(lock) { waiting.toMap().also { running.putAll(it); waiting.clear() } }
        all.entries.chunked(maxBatch).forEach { part ->
            scope.launch {
                var found: Map<K, V> = emptyMap()
                try {
                    found = fetch(part.map { it.key })
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // nobody waits for ever: no answer is null, and the next time it is asked again
                } finally {
                    synchronized(lock) { part.forEach { running.remove(it.key) } }
                    part.forEach { it.value.complete(found[it.key]) }
                }
            }
        }
    }
}
