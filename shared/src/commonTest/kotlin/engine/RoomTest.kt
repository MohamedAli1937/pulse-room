package engine

import kotlin.test.Test
import kotlin.test.assertEquals

class RoomTest {
    @Test
    fun cooldownIsEnforced() {
        val room = Room("ABC123", cooldownMs = 30_000, firstDelayMs = 20_000)
        room.join("a", nowMs = 0)
        room.startTopic("Loops", nowMs = 0)

        assertEquals(SetStatusResult.TooSoon(15_000), room.setStatus("a", Status.LOST, 5_000))
        assertEquals(SetStatusResult.Accepted(50_000), room.setStatus("a", Status.LOST, 20_000))
        assertEquals(SetStatusResult.TooSoon(20_000), room.setStatus("a", Status.GOT_IT, 30_000))
        assertEquals(SetStatusResult.Accepted(80_000), room.setStatus("a", Status.GOT_IT, 50_000))
    }

    @Test
    fun noTopicMeansNoStatus() {
        val room = Room("ABC123")
        room.join("a", nowMs = 0)
        assertEquals(SetStatusResult.NoActiveTopic, room.setStatus("a", Status.LOST, 100_000))
    }

    @Test
    fun newTopicClosesOldOneAndResetsWait() {
        val room = Room("ABC123", cooldownMs = 30_000, firstDelayMs = 20_000)
        room.join("a", nowMs = 0)
        room.startTopic("Loops", nowMs = 0)
        room.setStatus("a", Status.LOST, 20_000)
        room.startTopic("Functions", nowMs = 40_000)

        assertEquals(40_000L, room.topics[0].endedAt)
        assertEquals("Functions", room.currentTopic?.name)
        assertEquals(SetStatusResult.TooSoon(10_000), room.setStatus("a", Status.GOT_IT, 50_000))
    }
}