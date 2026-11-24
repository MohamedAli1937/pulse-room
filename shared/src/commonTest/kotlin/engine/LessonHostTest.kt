package engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class FakeTransport : HostTransport {
    override val port = 1234
    val sent = mutableListOf<Pair<String, ServerMessage>>()
    val broadcasts = mutableListOf<ServerMessage>()
    override fun send(connectionId: String, message: ServerMessage) { sent += connectionId to message }
    override fun broadcast(message: ServerMessage) { broadcasts += message }
    override fun addresses() = listOf("192.168.1.5")
}

class LessonHostTest {
    private var t = 0L

    private fun newHost(): Pair<LessonHost, FakeTransport> {
        val host = LessonHost(CoroutineScope(Job()), now = { t })
        val transport = FakeTransport()
        host.attach(transport)
        return host to transport
    }

    private fun lastReply(transport: FakeTransport, connection: String) =
        transport.sent.last { it.first == connection }.second

    @Test
    fun wrongCodeIsRejected() {
        val (host, transport) = newHost()
        host.onMessage("c1", ClientMessage.Join("WRONG", "device"))
        assertTrue(lastReply(transport, "c1") is ServerMessage.Rejected)
        assertEquals(0, host.state.value.participants)
    }

    @Test
    fun statusIsAcceptedOnlyAfterTheFirstDelay() {
        val (host, transport) = newHost()
        host.onMessage("c1", ClientMessage.Join(host.state.value.code, "device"))
        assertTrue(lastReply(transport, "c1") is ServerMessage.Joined)
        host.startTopic("Loops")

        host.onMessage("c1", ClientMessage.SetStatus(Status.LOST))
        assertTrue(lastReply(transport, "c1") is ServerMessage.Rejected)

        t = 20_000
        host.onMessage("c1", ClientMessage.SetStatus(Status.LOST))
        assertTrue(lastReply(transport, "c1") is ServerMessage.StatusAccepted)
        assertEquals(1, host.state.value.counts[Status.LOST])
    }

    @Test
    fun statusBeforeAnyTopicIsRejected() {
        val (host, transport) = newHost()
        host.onMessage("c1", ClientMessage.Join(host.state.value.code, "device"))
        t = 60_000
        host.onMessage("c1", ClientMessage.SetStatus(Status.LOST))
        assertTrue(lastReply(transport, "c1") is ServerMessage.Rejected)
    }

    @Test
    fun sameDeviceRejoiningIsOneStudent() {
        val (host, _) = newHost()
        val code = host.state.value.code
        host.onMessage("c1", ClientMessage.Join(code, "device"))
        host.onDisconnected("c1")
        assertEquals(0, host.state.value.participants)

        t = 5_000
        host.onMessage("c2", ClientMessage.Join(code, "device"))
        assertEquals(1, host.state.value.participants)

        host.startTopic("A")
        val snapshot = host.endLesson()
        assertEquals(1, snapshot.participants.size)
        assertEquals(2, snapshot.presence.values.first().size)
    }

    @Test
    fun lateDisconnectOfAnOldConnectionDoesNotRemoveTheReturningStudent() {
        val (host, _) = newHost()
        val code = host.state.value.code
        host.onMessage("c1", ClientMessage.Join(code, "device"))
        host.onMessage("c2", ClientMessage.Join(code, "device"))
        host.onDisconnected("c1")
        assertEquals(1, host.state.value.participants)
    }

    @Test
    fun topicChangeAndEndLessonAreBroadcast() {
        val (host, transport) = newHost()
        host.startTopic("A")
        assertTrue(transport.broadcasts.first() is ServerMessage.TopicChanged)
        host.endLesson()
        assertTrue(transport.broadcasts.last() is ServerMessage.RoomClosed)
    }

    @Test
    fun joinLinkCarriesCodeAddressAndPort() {
        val (host, _) = newHost()
        assertEquals(
            JoinLink(host.state.value.code, listOf("192.168.1.5"), 1234).toUri(),
            host.joinLink(),
        )
    }
}
