package com.example.maratonador.data.watched

import android.content.Context
import android.util.Log
import com.example.maratonador.data.auth.TraktAuthRepository
import com.example.maratonador.data.remote.TraktClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object WatchedMoviesStore {

    private val state = MutableStateFlow<Set<Int>>(emptySet())

    val watched: StateFlow<Set<Int>> = state.asStateFlow()

    @Volatile
    var hasLoaded: Boolean = false
        private set

    fun isWatched(tmdbId: Int): Boolean = tmdbId in state.value

    fun add(tmdbId: Int) {
        state.value = state.value + tmdbId
    }

    private val refreshLock = Mutex()

    suspend fun ensureLoaded(context: Context) {
        if (hasLoaded) return
        refreshLock.withLock {
            if (!hasLoaded) doRefresh(context)
        }
    }

    suspend fun refresh(context: Context) {
        if (!refreshLock.tryLock()) return
        try {
            doRefresh(context)
        } finally {
            refreshLock.unlock()
        }
    }

    private suspend fun doRefresh(context: Context) {
        val auth = TraktAuthRepository(context.applicationContext)
        repeat(MAX_ATTEMPTS) { attempt ->
            val token = auth.validAccessToken() ?: return
            try {
                val ids = fetchAllWatchedIds("Bearer $token")
                state.value = ids
                hasLoaded = true
                return
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Failed to load watched movies (attempt ${attempt + 1})", error)
                if (attempt < MAX_ATTEMPTS - 1) delay(RETRY_DELAY_MS)
            }
        }
    }

    suspend fun fetchAllWatchedIds(bearer: String): Set<Int> {
        val ids = mutableSetOf<Int>()
        var page = 1
        var pageCount = 1
        while (page <= pageCount && page <= MAX_PAGES) {
            val response = TraktClient.api.getWatchedMovies(bearer, page = page)
            if (!response.isSuccessful) throw retrofit2.HttpException(response)
            val items = response.body().orEmpty()
            items.mapNotNullTo(ids) { it.movie?.ids?.tmdb }
            pageCount = response.headers()["X-Pagination-Page-Count"]?.toIntOrNull() ?: 1
            page++
        }
        return ids
    }

    private const val MAX_PAGES = 50
    private const val TAG = "WatchedMoviesStore"
    private const val MAX_ATTEMPTS = 3
    private const val RETRY_DELAY_MS = 2_000L
}
