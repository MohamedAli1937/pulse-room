package engine

interface ReportExporter {
    fun exportMarkdown(fileName: String, content: String): String
    fun exportHtml(fileName: String, content: String): String
}
