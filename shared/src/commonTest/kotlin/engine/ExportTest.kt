package engine

import kotlin.test.Test
import kotlin.test.assertTrue

class ExportTest {
    @Test
    fun markdownMentionsNameAndHardestTopic() {
        val md = reportToMarkdown(sampleSnapshot("Math-GL3/1"))
        assertTrue(md.contains("# Math-GL3/1"))
        assertTrue(md.contains("Hardest topic: Equations"))
    }

    @Test
    fun htmlEscapesTheLessonName() {
        val html = reportToHtml(sampleSnapshot("<b>x</b>"))
        assertTrue(html.contains("&lt;b&gt;x&lt;/b&gt;"))
        assertTrue(!html.contains("<b>x</b>"))
        assertTrue(html.contains("<svg"))
    }

    @Test
    fun fileNamesAreSafe() {
        val name = exportBaseName(sampleSnapshot("Math GL3/1"))
        assertTrue(name.none { it == '/' || it == ' ' })
        assertTrue(name.startsWith("Math-GL3-1_"))
    }
}
