package com.music.innertube.utils

import android.util.LruCache

class RequestCache<K, V>(
    maxSize: Int = 50,
    private val defaultTtlMs: Long = 300_000L // 5 minutes
) {
    private data class Entry<V>(
        val value: V,
        val createdAt: Long = System.currentTimeMillis()
    )

    private val cache = object : LruCache<K, Entry<V>>(maxSize) {
        override fun sizeOf(key: K, entry: Entry<V>) = 1
    }

    fun get(key: K): V? {
        val entry = cache.get(key) ?: return null
        if (System.currentTimeMillis() - entry.createdAt > defaultTtlMs) {
            cache.remove(key)
            return null
        }
        return entry.value
    }

    fun put(key: K, value: V, ttlMs: Long = defaultTtlMs) {
        cache.put(key, Entry(value))
    }

    fun remove(key: K) {
        cache.remove(key)
    }

    fun clear() {
        cache.evictAll()
    }
}
