package engine

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class ProtocolTest {
    @Test
    fun setStatusRoundTrip() {
        val msg: ClientMessage = ClientMessage.SetStatus(Status.LOST)
        val text = Json.encodeToString(ClientMessage.serializer(), msg)
        val back = Json.decodeFromString(ClientMessage.serializer(), text)
        assertEquals(msg, back)
    }
}