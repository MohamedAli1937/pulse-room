package org.medali.pulseroom.relay

import kotlin.test.Test
import kotlin.test.assertEquals

class RateLimiterTest {
    @Test
    fun countsHitsInsideTheWindowOnly() {
        val limiter = RateLimiter(60_000)
        assertEquals(1, limiter.hit("a", now = 0))
        assertEquals(2, limiter.hit("a", now = 30_000))
        assertEquals(1, limiter.hit("b", now = 30_000))
        assertEquals(2, limiter.hit("a", now = 70_000))
    }

    @Test
    fun clientIpComesFromTheProxyHeaderOnlyForLocalRequests() {
        assertEquals("203.0.113.9", pickClientIp("localhost", "203.0.113.9"))
        assertEquals("203.0.113.9", pickClientIp("127.0.0.1", "1.2.3.4, 203.0.113.9"))
        assertEquals("192.168.1.8", pickClientIp("192.168.1.8", "1.2.3.4"))
        assertEquals("localhost", pickClientIp("localhost", null))
    }
}
