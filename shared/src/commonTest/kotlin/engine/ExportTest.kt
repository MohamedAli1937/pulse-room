package engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private fun sample(name: String, startedAt: Long = 1_000L) = LessonSnapshot(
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

class ExportTest {
    @Test
    fun markdownMentionsNameAndHardestTopic() {
        val md = reportToMarkdown(sample("Math-GL3/1"))
        assertTrue(md.contains("# Math-GL3/1"))
        assertTrue(md.contains("Hardest topic: Equations"))
    }

    @Test
    fun htmlEscapesTheLessonName() {
        val html = reportToHtml(sample("<b>x</b>"))
        assertTrue(html.contains("&lt;b&gt;x&lt;/b&gt;"))
        assertTrue(!html.contains("<b>x</b>"))
        assertTrue(html.contains("<svg"))
    }

    @Test
    fun fileNamesAreSafe() {
        val name = exportBaseName(sample("Math GL3/1"))
        assertTrue(name.none { it == '/' || it == ' ' })
        assertTrue(name.startsWith("Math-GL3-1_"))
    }
}
