package com.example.maratonador.data.model

import com.example.maratonador.data.remote.TraktClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

object ShowProgressLoader {

    private const val MAX_PARALLEL_REQUESTS = 6

    suspend fun withProgress(
        bearer: String,
        shows: List<Pair<CollectionPart, Int?>>,
    ): List<CollectionPart> {
        val semaphore = Semaphore(MAX_PARALLEL_REQUESTS)
        return coroutineScope {
            shows.map { (part, traktId) ->
                async {
                    if (traktId == null) {
                        part
                    } else {
                        semaphore.withPermit { applyProgress(bearer, part, traktId) }
                    }
                }
            }.awaitAll()
        }
    }

    private suspend fun applyProgress(bearer: String, part: CollectionPart, traktId: Int): CollectionPart =
        try {
            val progress = TraktClient.api.getShowProgress(bearer, traktId.toString(), hidden = true)
            part.copy(
                overview = null,
                watchedCount = progress.completed,
                totalCount = progress.aired,
            )
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            part
        }
}
