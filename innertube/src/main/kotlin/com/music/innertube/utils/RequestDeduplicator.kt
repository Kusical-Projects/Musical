package com.music.innertube.utils

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RequestDeduplicator {
    private val inFlight = mutableMapOf<String, CompletableDeferred<Any>>()
    private val mutex = Mutex()

    suspend fun <T> deduplicate(key: String, block: suspend () -> T): T {
        val deferred = CompletableDeferred<T>()

        val existing = mutex.withLock {
            val existing = inFlight[key]
            if (existing == null) {
                inFlight[key] = deferred as CompletableDeferred<Any>
                null
            } else {
                existing
            }
        }

        if (existing != null) {
            @Suppress("UNCHECKED_CAST")
            return (existing.await() as T)
        }

        try {
            val result = block()
            deferred.complete(result)
            return result
        } catch (e: Exception) {
            deferred.completeExceptionally(e)
            throw e
        } finally {
            mutex.withLock {
                inFlight.remove(key)
            }
        }
    }

    suspend fun clear() {
        mutex.withLock {
            inFlight.clear()
        }
    }
}
