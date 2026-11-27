package engine

internal fun sampleSnapshot(name: String, startedAt: Long = 1_000L) = LessonSnapshot(
    name = name,
    startedAtMs = startedAt,
    demo = false,
    topics = listOf(Topic("t1", "Fractions", 0, 60_000), Topic("t2", "Equations", 60_000, 120_000)),
    events = listOf(
        StatusEvent("a", "t1", Status.GOT_IT, 20_000),
        StatusEvent("a", "t2", Status.LOST, 80_000),
        StatusEvent("b", "t2", Status.LOST, 85_000),
    ),
    participants = setOf("a", "b"),
    presence = mapOf("a" to listOf(Interval(0)), "b" to listOf(Interval(0))),
)
