package com.bongplay.app.streaming

/**
 * Only sources with an authorized, tested resolver should be registered as enabled.
 * Provider names supplied as examples are intentionally not activated: a name alone
 * is not a working or permissioned endpoint.
 */
object SourceRegistry {
    private val registered = mutableListOf<StreamingSource>()

    fun register(source: StreamingSource) {
        registered.removeAll { it.descriptor.id == source.descriptor.id }
        registered += source
    }

    fun eligible(request: PlaybackRequest): List<StreamingSource> =
        registered.filter {
            it.descriptor.enabled &&
                request.kind in it.descriptor.supportedKinds &&
                (request.kind != ContentKind.ANIME || it.descriptor.supportsAnime) &&
                !(request.kind == ContentKind.SERIES && it.descriptor.movieOnly)
        }

    fun allDescriptors(): List<SourceDescriptor> = registered.map { it.descriptor }
}
