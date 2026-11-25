package org.medali.pulseroom.relay

import java.util.concurrent.ConcurrentHashMap

internal class RateLimiter(private val windowMs: Long) {
    private val events = ConcurrentHashMap<String, MutableList<Long>>()

    fun hit(key: String, now: Long = System.currentTimeMillis()): Int {
        val list = events.computeIfAbsent(key) { mutableListOf() }
        synchronized(list) {
            list.add(now)
            list.removeAll { it < now - windowMs }
            return list.size
        }
    }

    fun cleanup(now: Long = System.currentTimeMillis()) {
        events.entries.removeIf { (_, list) ->
            synchronized(list) {
                list.removeAll { it < now - windowMs }
                list.isEmpty()
            }
        }
    }
}

private val LOOPBACK = setOf("localhost", "127.0.0.1", "::1", "0:0:0:0:0:0:0:1")

internal fun pickClientIp(remoteHost: String, forwardedFor: String?): String {
    if (remoteHost in LOOPBACK) {
        val last = forwardedFor?.split(",")?.map { it.trim() }?.lastOrNull { it.isNotEmpty() }
        if (last != null) return last
    }
    return remoteHost
}
