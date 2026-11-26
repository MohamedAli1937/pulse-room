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
    val closed = mutableListOf<String>()
    override fun send(connectionId: String, message: ServerMessage) { sent += connectionId to message }
    override fun broadcast(message: ServerMessage) { broadcasts += message }
    override fun close(connectionId: String) { closed += connectionId }
    override fun addresses() = listOf("192.168.1.5")
}

class LessonHostTest {
    private var t = 0L

    private fun newHost(floodJoins: Int = 40): Pair<LessonHost, FakeTransport> {
        val host = LessonHost(CoroutineScope(Job()), now = { t }, floodJoins = floodJoins)
        val transport = FakeTransport()
        host.attach(transport)
        return host to transport
    }

    private fun lastReply(transport: FakeTransport, connection: String) =
        transport.sent.last { it.first == connection }.second

    private fun join(host: LessonHost, transport: FakeTransport, conn: String, device: String): ServerMessage.Joined {
        host.onMessage(conn, ClientMessage.Join(host.state.value.code, device))
        return lastReply(transport, conn) as ServerMessage.Joined
    }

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
        join(host, transport, "c1", "device")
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
        join(host, transport, "c1", "device")
        t = 60_000
        host.onMessage("c1", ClientMessage.SetStatus(Status.LOST))
        assertTrue(lastReply(transport, "c1") is ServerMessage.Rejected)
    }

    @Test
    fun sameDeviceRejoiningIsOneStudent() {
        val (host, transport) = newHost()
        join(host, transport, "c1", "device")
        host.onDisconnected("c1")
        assertEquals(0, host.state.value.participants)

        t = 5_000
        join(host, transport, "c2", "device")
        assertEquals(1, host.state.value.participants)

        host.startTopic("A")
        val snapshot = host.endLesson()
        assertEquals(1, snapshot.participants.size)
        assertEquals(2, snapshot.presence.values.first().size)
    }

    @Test
    fun lateDisconnectOfAnOldConnectionDoesNotRemoveTheReturningStudent() {
        val (host, transport) = newHost()
        join(host, transport, "c1", "device")
        join(host, transport, "c2", "device")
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

    @Test
    fun everyStudentGetsADistinctNickname() {
        val (host, transport) = newHost()
        val names = (1..30).map { join(host, transport, "c$it", "d$it").nickname }.toSet()
        assertEquals(30, names.size)
    }

    @Test
    fun lockedRoomRejectsNewStudentsButNotReturningOnes() {
        val (host, transport) = newHost()
        join(host, transport, "c1", "d1")
        host.setLocked(true)

        host.onMessage("c2", ClientMessage.Join(host.state.value.code, "d2"))
        assertTrue(lastReply(transport, "c2") is ServerMessage.Rejected)

        host.onDisconnected("c1")
        assertTrue(lastReply(transport, "c1") is ServerMessage.Joined)
        join(host, transport, "c3", "d1")
        assertEquals(1, host.state.value.participants)
    }

    @Test
    fun fullRoomRejectsNewStudents() {
        val (host, transport) = newHost()
        host.setMaxStudents(1)
        join(host, transport, "c1", "d1")
        host.onMessage("c2", ClientMessage.Join(host.state.value.code, "d2"))
        val reply = lastReply(transport, "c2") as ServerMessage.Rejected
        assertEquals("This room is full.", reply.reason)
    }

    @Test
    fun removedStudentIsToldAndDisconnectedButMayReturn() {
        val (host, transport) = newHost()
        val joined = join(host, transport, "c1", "d1")
        host.remove(joined.participantId)

        assertTrue(transport.sent.any { it.first == "c1" && it.second is ServerMessage.Removed })
        assertTrue("c1" in transport.closed)
        assertEquals(0, host.state.value.participants)

        join(host, transport, "c2", "d1")
        assertEquals(1, host.state.value.participants)
    }

    @Test
    fun blockedStudentCannotReturnAndTheirAnswersAreLeftOutOfTheReport() {
        val (host, transport) = newHost()
        val joined = join(host, transport, "c1", "d1")
        host.startTopic("A")
        t = 20_000
        host.onMessage("c1", ClientMessage.SetStatus(Status.LOST))

        host.block(joined.participantId)
        assertEquals(1, host.state.value.blockedList.size)
        host.onMessage("c2", ClientMessage.Join(host.state.value.code, "d1"))
        assertTrue(lastReply(transport, "c2") is ServerMessage.Rejected)

        val snapshot = host.endLesson()
        assertTrue(snapshot.participants.isEmpty())
        assertTrue(snapshot.events.isEmpty())
    }

    @Test
    fun unblockedStudentCanReturnAndTheirAnswersCountAgain() {
        val (host, transport) = newHost()
        val joined = join(host, transport, "c1", "d1")
        host.startTopic("A")
        t = 20_000
        host.onMessage("c1", ClientMessage.SetStatus(Status.LOST))
        host.block(joined.participantId)

        host.unblock(joined.participantId)
        assertEquals(0, host.state.value.blockedList.size)
        val again = join(host, transport, "c2", "d1")
        assertEquals(joined.participantId, again.participantId)

        val snapshot = host.endLesson()
        assertEquals(1, snapshot.participants.size)
        assertEquals(1, snapshot.events.size)
    }

    @Test
    fun joinBurstRaisesAWarningAndRemoveRecentJoinsClearsIt() {
        val (host, transport) = newHost(floodJoins = 3)
        join(host, transport, "c1", "d1")
        join(host, transport, "c2", "d2")
        assertEquals(false, host.state.value.joinBurst)
        join(host, transport, "c3", "d3")
        assertTrue(host.state.value.joinBurst)

        host.removeRecentJoins(5)
        assertEquals(0, host.state.value.participants)
        assertEquals(false, host.state.value.joinBurst)

        host.onMessage("c9", ClientMessage.Join(host.state.value.code, "d1"))
        assertTrue(lastReply(transport, "c9") is ServerMessage.Rejected)

        host.unblockAll()
        join(host, transport, "c10", "d1")
        assertEquals(1, host.state.value.participants)
    }

    @Test
    fun lessonNameAndEndedStateAreReported() {
        val (host, transport) = newHost()
        host.setLessonName("  Math-GL3/1 ")
        join(host, transport, "c1", "d1")
        host.startTopic("Fractions")
        assertEquals(1, host.state.value.topicsStarted)
        assertEquals(false, host.state.value.ended)

        val snapshot = host.endLesson()
        assertEquals("Math-GL3/1", snapshot.name)
        assertTrue(host.state.value.ended)
        assertEquals(snapshot, host.lastSnapshot())
    }

    @Test
    fun endedLessonRejectsNewJoins() {
        val (host, transport) = newHost()
        host.startTopic("A")
        host.endLesson()
        host.onMessage("c1", ClientMessage.Join(host.state.value.code, "d1"))
        assertTrue(lastReply(transport, "c1") is ServerMessage.Rejected)
    }
}
