package engine

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class RelayProtocolTest {
    @Test
    fun hostFramesRoundTrip() {
        listOf(
            HostFrame.Register("K7M2QX9R"), HostFrame.To("c1", "{}"),
            HostFrame.All("{}"), HostFrame.Close("c1"),
        ).forEach { f ->
            val text = Json.encodeToString(HostFrame.serializer(), f)
            assertEquals(f, Json.decodeFromString(HostFrame.serializer(), text))
        }
    }

    @Test
    fun relayFramesRoundTrip() {
        listOf(
            RelayFrame.Registered(true), RelayFrame.Registered(false, "code in use"),
            RelayFrame.From("c1", "{}"), RelayFrame.Gone("c1"),
        ).forEach { f ->
            val text = Json.encodeToString(RelayFrame.serializer(), f)
            assertEquals(f, Json.decodeFromString(RelayFrame.serializer(), text))
        }
    }
}
