package org.medali.pulseroom

import engine.ReportExporter
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

class DesktopReportExporter : ReportExporter {
    override fun exportMarkdown(fileName: String, content: String): String {
        val dialog = FileDialog(null as Frame?, "Save report", FileDialog.SAVE).apply {
            file = fileName
            isVisible = true
        }
        val name = dialog.file ?: return "Export cancelled."
        val target = File(dialog.directory, name)
        return runCatching { target.writeText(content); "Saved to ${target.path}" }
            .getOrElse { "Could not save: ${it.message}" }
    }

    override fun exportHtml(fileName: String, content: String): String {
        val dir = File(System.getProperty("user.home"), ".pulse-room/exports").apply { mkdirs() }
        val file = File(dir, fileName)
        return runCatching {
            file.writeText(content)
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(file.toURI())
                "Opened in your browser. Use Print, then Save as PDF."
            } else {
                "Saved to ${file.path}. Open it in a browser and print it to PDF."
            }
        }.getOrElse { "Could not export: ${it.message}" }
    }
}
