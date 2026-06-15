package io.kstreamer.protocol

/**
 * Where protocols register themselves. Adding RTMP/DASH later is a one-liner:
 * `ProtocolRegistry.register(RtmpProtocol())`. The pipeline asks the registry
 * which protocol can handle a URL.
 */
object ProtocolRegistry {
    private val protocols = mutableListOf<StreamProtocol>()

    fun register(protocol: StreamProtocol) {
        protocols.removeAll { it.id == protocol.id }
        protocols.add(protocol)
    }

    fun all(): List<StreamProtocol> = protocols.toList()

    fun forUrl(url: String): StreamProtocol? = protocols.firstOrNull { it.canHandle(url) }
}
