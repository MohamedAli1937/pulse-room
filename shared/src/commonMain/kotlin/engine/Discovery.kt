package engine

data class DiscoveredHost(val host: String, val port: Int)

expect suspend fun discoverHosts(): List<DiscoveredHost>
