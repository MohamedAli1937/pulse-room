package engine

class CompositeTransport(private val parts: List<HostTransport>) : HostTransport {
    override val port: Int get() = parts.map { it.port }.firstOrNull { it != 0 } ?: 0
    override fun send(connectionId: String, message: ServerMessage) = parts.forEach { it.send(connectionId, message) }
    override fun broadcast(message: ServerMessage) = parts.forEach { it.broadcast(message) }
    override fun close(connectionId: String) = parts.forEach { it.close(connectionId) }
    override fun addresses(): List<String> = parts.flatMap { it.addresses() }
}
