package app.memo.android.data

import android.os.Trace

internal object MemoPerf {
    inline fun <T> section(name: String, block: () -> T): T {
        Trace.beginSection(name)
        return try { block() } finally { Trace.endSection() }
    }

    // Async sections may span coroutine suspension and thread changes.
    private val next = java.util.concurrent.atomic.AtomicInteger()
    suspend fun <T> suspendSection(name: String, block: suspend () -> T): T {
        val cookie = next.incrementAndGet()
        Trace.beginAsyncSection(name, cookie)
        return try { block() } finally { Trace.endAsyncSection(name, cookie) }
    }
}
