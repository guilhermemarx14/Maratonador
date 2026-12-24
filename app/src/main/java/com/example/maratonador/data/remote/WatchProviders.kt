package com.example.maratonador.data.remote

import com.example.maratonador.data.model.TmdbWatchProvider
import com.example.maratonador.data.model.TmdbWatchProvidersResponse
import com.example.maratonador.data.model.WatchProviderInfo
import kotlinx.coroutines.CancellationException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object WatchProviders {

    private val cache = ConcurrentHashMap<String, WatchProviderInfo>()
    private val empty = ConcurrentHashMap<String, Boolean>()

    val region: String
        get() = Locale.getDefault().country.takeIf { it.length == 2 }?.uppercase() ?: "US"

    suspend fun movie(tmdbId: Int): WatchProviderInfo? =
        load("movie:$tmdbId") { TmdbClient.api.getMovieWatchProviders(tmdbId) }

    suspend fun show(tmdbId: Int): WatchProviderInfo? =
        load("tv:$tmdbId") { TmdbClient.api.getTvWatchProviders(tmdbId) }

    private suspend fun load(
        key: String,
        request: suspend () -> TmdbWatchProvidersResponse,
    ): WatchProviderInfo? {
        val region = region
        val cacheKey = "$key:$region"
        cache[cacheKey]?.let { return it }
        if (empty.containsKey(cacheKey)) return null
        return try {
            val entry = request().results?.get(region)
            val info = entry?.let {
                WatchProviderInfo(
                    region = region,
                    link = it.link,
                    stream = it.flatrate.sorted(),
                    free = it.free.sorted(),
                    ads = it.ads.sorted(),
                    rent = it.rent.sorted(),
                    buy = it.buy.sorted(),
                )
            }?.takeUnless { it.isEmpty }
            if (info != null) cache[cacheKey] = info else empty[cacheKey] = true
            info
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
    }

    private fun List<TmdbWatchProvider>?.sorted(): List<TmdbWatchProvider> =
        orEmpty().sortedBy { it.displayPriority }
}
