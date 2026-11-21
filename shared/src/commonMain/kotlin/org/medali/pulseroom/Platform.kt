package org.medali.pulseroom

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform