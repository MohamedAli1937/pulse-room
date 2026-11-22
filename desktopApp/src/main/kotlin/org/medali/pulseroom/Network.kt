package org.medali.pulseroom

import java.net.Inet4Address
import java.net.NetworkInterface

private val ignoredAdapters = listOf(
    "virtual", "vmware", "vbox", "hyper-v", "vethernet", "wsl", "docker",
    "bluetooth", "tap-windows", "wireguard", "tailscale", "zerotier",
)

private fun rank(ip: String) = when {
    ip.startsWith("192.168.") -> 0
    ip.startsWith("10.") -> 1
    ip.startsWith("172.") -> 2
    else -> 3
}

fun localAddresses(): List<String> =
    (NetworkInterface.getNetworkInterfaces()?.toList() ?: emptyList())
        .filter { nic ->
            val name = nic.displayName.lowercase()
            nic.isUp && !nic.isLoopback && ignoredAdapters.none { name.contains(it) }
        }
        .flatMap { it.inetAddresses.toList() }
        .filterIsInstance<Inet4Address>()
        .filter { !it.isLinkLocalAddress }
        .mapNotNull { it.hostAddress }
        .sortedBy { rank(it) }
