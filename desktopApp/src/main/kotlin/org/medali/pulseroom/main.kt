package org.medali.pulseroom

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.material3.MaterialTheme

import engine.Room

fun main() {
    val room = Room(code = "ABC123")
    val server = RoomServer(room)

    server.startTopic("Test topic")
    server.start()

    application {
        Window(
            onCloseRequest = {
                server.stop()
                exitApplication()
            },
            title = "pulse-room",
        ) {
            MaterialTheme { TeacherScreen(server, room.code) }
        }
    }
}
