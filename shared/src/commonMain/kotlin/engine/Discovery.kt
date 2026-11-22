package engine

data class DiscoveredHost(val host: String, val port: Int)

expect suspend fun discoverHost(code: String): DiscoveredHost?