package engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.Serializable

class TimelineTest {
    @Test
    fun lostThenGotItAndSilentStudent() {
        val topic = Topic("t1", "Loops", startedAt = 0, endedAt = 60_000)
        val events = listOf(
            StatusEvent("a", "t1", Status.LOST, at = 10_000),
            StatusEvent("a", "t1", Status.GOT_IT, at = 40_000),
        )
        val timeline = buildTimeline(topic, setOf("a", "b"), events, nowMs = 60_000)

        assertEquals(4, timeline.size)
        assertEquals(1, timeline[0].counts[Status.LOST])
        assertEquals(1, timeline[1].counts[Status.LOST])
        assertEquals(1, timeline[2].counts[Status.GOT_IT])
        assertEquals(1, timeline[3].counts[Status.GOT_IT])
        assertEquals(1, timeline[0].counts[Status.NEUTRAL])
    }

    @Test
    fun lateJoinerIsNotCountedBeforeJoining() {
        val topic = Topic("t1", "Loops", startedAt = 0, endedAt = 60_000)
        val tl = buildTimeline(
            topic, setOf("a", "b"), emptyList(), nowMs = 60_000,
            presence = mapOf("a" to listOf(Interval(0)), "b" to listOf(Interval(40_000))),
        )
        assertEquals(1, tl[0].counts[Status.NEUTRAL])
        assertEquals(2, tl[3].counts[Status.NEUTRAL])
    }

    @Test
    fun leftStudentIsNotCountedAfterLeaving() {
        val topic = Topic("t1", "Loops", startedAt = 0, endedAt = 60_000)
        val tl = buildTimeline(
            topic, setOf("a", "b"), emptyList(), nowMs = 60_000,
            presence = mapOf("a" to listOf(Interval(0)), "b" to listOf(Interval(0, 20_000))),
        )
        assertEquals(2, tl[0].counts[Status.NEUTRAL])
        assertEquals(1, tl[3].counts[Status.NEUTRAL])
    }

    @Test
    fun studentWhoLeavesAndReturnsIsNotCountedDuringTheGap() {
        val topic = Topic("t1", "Loops", startedAt = 0, endedAt = 60_000)
        val tl = buildTimeline(
            topic, setOf("a", "b"), emptyList(), nowMs = 60_000,
            presence = mapOf(
                "a" to listOf(Interval(0)),
                "b" to listOf(Interval(0, 10_000), Interval(50_000)),
            ),
        )
        assertEquals(1, tl[0].counts[Status.NEUTRAL])
        assertEquals(1, tl[1].counts[Status.NEUTRAL])
        assertEquals(1, tl[2].counts[Status.NEUTRAL])
        assertEquals(2, tl[3].counts[Status.NEUTRAL])
    }
}
