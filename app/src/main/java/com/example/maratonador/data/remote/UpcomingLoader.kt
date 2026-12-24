package com.example.maratonador.data.remote

import com.example.maratonador.data.model.UpcomingEpisode
import com.example.maratonador.data.model.toUpcomingEpisode
import kotlinx.coroutines.CancellationException
import java.time.LocalDate

object UpcomingLoader {

    private const val MAX_CALENDAR_DAYS = 33L

    suspend fun load(bearer: String, onePerShow: Boolean): List<UpcomingEpisode> {
        val today = LocalDate.now()
        val end = today.plusDays(MAX_CALENDAR_DAYS - 1)
        val mine = runCatching {
            TraktClient.api.getMyShowsCalendar(bearer, today.toString(), MAX_CALENDAR_DAYS.toInt())
                .mapNotNull { it.toUpcomingEpisode() }
        }
        val anticipated = try {
            TraktClient.api.getAnticipatedShows().mapNotNull { it.toUpcomingEpisode() }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            emptyList()
        }
        val mineItems = mine.getOrNull().orEmpty()
        val mineShows = mineItems.map { it.showTmdbId }.toSet()
        val newShows = anticipated.filter { it.showTmdbId !in mineShows }
        val merged = (mineItems + newShows)
            .filter { !it.airDate.isBefore(today) && !it.airDate.isAfter(end) }
            .sortedWith(compareBy({ it.airDate }, { it.title.lowercase() }, { it.episodeLabel }))
        if (merged.isEmpty()) mine.exceptionOrNull()?.let { throw it }
        return if (onePerShow) merged.distinctBy { it.showTmdbId } else merged
    }
}
