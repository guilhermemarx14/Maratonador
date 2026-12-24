package com.example.maratonador.data.model

import com.google.gson.annotations.SerializedName

data class TmdbWatchProvidersResponse(
    @SerializedName("results")
    val results: Map<String, TmdbWatchRegion>? = null,
)

data class TmdbWatchRegion(
    @SerializedName("link")
    val link: String? = null,
    @SerializedName("flatrate")
    val flatrate: List<TmdbWatchProvider>? = null,
    @SerializedName("free")
    val free: List<TmdbWatchProvider>? = null,
    @SerializedName("ads")
    val ads: List<TmdbWatchProvider>? = null,
    @SerializedName("rent")
    val rent: List<TmdbWatchProvider>? = null,
    @SerializedName("buy")
    val buy: List<TmdbWatchProvider>? = null,
)

data class TmdbWatchProvider(
    @SerializedName("provider_id")
    val providerId: Int,
    @SerializedName("provider_name")
    val providerName: String = "",
    @SerializedName("logo_path")
    val logoPath: String? = null,
    @SerializedName("display_priority")
    val displayPriority: Int = 0,
)

data class WatchProviderInfo(
    val region: String,
    val link: String?,
    val stream: List<TmdbWatchProvider>,
    val free: List<TmdbWatchProvider>,
    val ads: List<TmdbWatchProvider>,
    val rent: List<TmdbWatchProvider>,
    val buy: List<TmdbWatchProvider>,
) {
    val isEmpty: Boolean get() = stream.isEmpty() && free.isEmpty() && ads.isEmpty() && rent.isEmpty() && buy.isEmpty()

    fun streamAll(): List<TmdbWatchProvider> =
        (stream + free + ads).distinctBy { it.providerId }.sortedBy { it.displayPriority }

    fun previewLogos(): List<String> {
        val streaming = streamAll()
        val source = streaming.ifEmpty { (rent + buy).distinctBy { it.providerId }.sortedBy { it.displayPriority } }
        return source.mapNotNull { it.logoPath }
    }

    fun streamingLogos(): List<String> =
        (stream + free + ads)
            .distinctBy { it.providerId }
            .sortedBy { it.displayPriority }
            .mapNotNull { it.logoPath }
}
