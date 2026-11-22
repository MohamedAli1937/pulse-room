package engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

actual suspend fun discoverHost(code: String): DiscoveredHost? = withContext(Dispatchers.IO) {
    try {
        DatagramSocket().use { socket ->
            socket.broadcast = true
            socket.soTimeout = 2_500
            val query = "PULSE?$code".toByteArray()
            val target = InetAddress.getByName("255.255.255.255")
            for (p in DISCOVERY_PORTS) {
                socket.send(DatagramPacket(query, query.size, target, p))
            }
            val buffer = ByteArray(128)
            val reply = DatagramPacket(buffer, buffer.size)
            socket.receive(reply)
            val text = String(reply.data, 0, reply.length)
            val port = if (text.startsWith("PULSE!")) text.removePrefix("PULSE!").toIntOrNull() else null
            val host = reply.address.hostAddress
            if (port != null && host != null) DiscoveredHost(host, port) else null
        }
    } catch (e: Exception) {
        null
    }
}
