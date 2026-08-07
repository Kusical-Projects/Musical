package com.music.innertube.utils

import android.util.Log

object PerformanceLogger {
    private const val TAG = "Innertube"
    private var batchStartTime: Long = 0L

    fun startBatch() {
        batchStartTime = System.currentTimeMillis()
    }

    fun logTiming(operation: String, startMs: Long) {
        val elapsed = System.currentTimeMillis() - startMs
        Log.d(TAG, "[TIMING] $operation took ${elapsed}ms")
    }

    fun logBatchSummary(operation: String, itemCount: Int) {
        if (batchStartTime > 0) {
            val elapsed = System.currentTimeMillis() - batchStartTime
            Log.d(TAG, "[TIMING] Batch $operation: ${itemCount} items in ${elapsed}ms")
            batchStartTime = 0L
        }
    }

    fun measure(operation: String, block: () -> Unit) {
        val start = System.currentTimeMillis()
        try {
            block()
        } finally {
            logTiming(operation, start)
        }
    }

    suspend fun <T> measureSuspend(operation: String, block: suspend () -> T): T {
        val start = System.currentTimeMillis()
        return try {
            block()
        } finally {
            logTiming(operation, start)
        }
    }
}
