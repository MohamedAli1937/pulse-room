package org.medali.pulseroom

import java.net.Inet4Address
import java.net.NetworkInterface

fun localAddresses(): List<String> =
    (NetworkInterface.getNetworkInterfaces()?.toList() ?: emptyList())
        .filter { it.isUp && !it.isLoopback }
        .flatMap { it.inetAddresses.toList() }
        .filterIsInstance<Inet4Address>()
        .mapNotNull { it.hostAddress }