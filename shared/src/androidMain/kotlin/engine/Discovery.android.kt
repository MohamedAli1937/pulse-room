package engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

actual suspend fun discoverHost(code: String): String? = withContext(Dispatchers.IO) {
    try {
        DatagramSocket().use { socket ->
            socket.broadcast = true
            socket.soTimeout = 2_500
            val query = "PULSE?$code".toByteArray()
            socket.send(DatagramPacket(query, query.size, InetAddress.getByName("255.255.255.255"), DISCOVERY_PORT))
            val buffer = ByteArray(128)
            val reply = DatagramPacket(buffer, buffer.size)
            socket.receive(reply)
            val text = String(reply.data, 0, reply.length)
            if (text.startsWith("PULSE!")) reply.address.hostAddress else null
        }
    } catch (e: Exception) {
        null
    }
}
