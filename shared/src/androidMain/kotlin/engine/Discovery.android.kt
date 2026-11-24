package engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

actual suspend fun discoverHosts(): List<DiscoveredHost> = withContext(Dispatchers.IO) {
    val found = mutableListOf<DiscoveredHost>()
    try {
        DatagramSocket().use { socket ->
            socket.broadcast = true
            socket.soTimeout = 500
            val query = "PULSE?".toByteArray()
            val target = InetAddress.getByName("255.255.255.255")
            for (p in DISCOVERY_PORTS) socket.send(DatagramPacket(query, query.size, target, p))
            val deadline = System.currentTimeMillis() + 1_500
            val buffer = ByteArray(128)
            while (System.currentTimeMillis() < deadline) {
                try {
                    val reply = DatagramPacket(buffer, buffer.size)
                    socket.receive(reply)
                    val text = String(reply.data, 0, reply.length)
                    val port = if (text.startsWith("PULSE!")) text.removePrefix("PULSE!").toIntOrNull() else null
                    val host = reply.address.hostAddress
                    if (port != null && host != null) {
                        val h = DiscoveredHost(host, port)
                        if (h !in found) found += h
                    }
                } catch (e: SocketTimeoutException) {
                    // keep listening until the deadline
                }
            }
        }
    } catch (e: Exception) {
        // no network, or broadcast not allowed
    }
    found
}
