package com.example.maratonador.data.timeline

import android.content.Context
import com.example.maratonador.R
import com.example.maratonador.data.auth.TraktAuthRepository
import com.example.maratonador.data.model.TimelineEvent
import com.example.maratonador.data.model.TraktHistoryItem
import com.example.maratonador.data.model.TraktRelease
import com.example.maratonador.data.remote.TraktClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

class TimelineRepository(context: Context) {

    private val appContext = context.applicationContext
    private val auth = TraktAuthRepository(appContext)

    data class Timeline(
        val events: List<TimelineEvent>,
        val historyAvailable: Boolean,
    ) {
        val watchCount: Int get() = events.count { it.kind == TimelineEvent.Kind.WATCH }
    }

    suspend fun load(traktKey: String, originCountries: Set<String>): Timeline = coroutineScope {
        val releases = async { TraktClient.api.getMovieReleases(traktKey) }
        val history = async { loadHistory(traktKey) }
        val historyItems = history.await()
        val events = buildEvents(releases.await(), historyItems.orEmpty(), originCountries)
        Timeline(events = events, historyAvailable = historyItems != null)
    }

    private suspend fun loadHistory(traktKey: String): List<TraktHistoryItem>? {
        val token = auth.validAccessToken() ?: return null
        return try {
            TraktClient.api.getMovieHistory(traktKey, "Bearer $token")
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
    }

    private fun buildEvents(
        releases: List<TraktRelease>,
        history: List<TraktHistoryItem>,
        originCountries: Set<String>,
    ): List<TimelineEvent> {
        val normalized = originCountries.map { it.lowercase(Locale.ROOT) }.toSet()
        val releaseEvents = releases
            .filter { normalized.isEmpty() || it.country?.lowercase(Locale.ROOT) in normalized }
            .mapNotNull { it.toEvent() }
        val watchEvents = history.map { it.toEvent() }
            .sortedBy { it.sortKey }
            .mapIndexed { index, event ->
                event.copy(title = appContext.getString(R.string.timeline_watch_format, ordinal(index + 1)))
            }
        return (releaseEvents + watchEvents).sortedBy { it.sortKey }
    }

    private fun TraktRelease.toEvent(): TimelineEvent? {
        val date = releaseDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        val type = releaseType?.replaceFirstChar { it.titlecase(Locale.ENGLISH) } ?: "Release"
        val detail = listOfNotNull(
            country?.uppercase(Locale.ROOT),
            certification?.takeIf { it.isNotBlank() },
            note?.takeIf { it.isNotBlank() },
        ).joinToString(" \u2022 ").ifBlank { null }
        return TimelineEvent(
            id = "release-$country-$releaseType-$releaseDate",
            kind = TimelineEvent.Kind.RELEASE,
            title = appContext.getString(R.string.timeline_release_format, type),
            dateText = DATE_FORMAT.format(date),
            detail = detail,
            sortKey = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        )
    }

    private fun TraktHistoryItem.toEvent(): TimelineEvent {
        val instant = watchedAt?.let(::parseInstant)?.takeIf { it.toEpochMilli() > MIN_VALID_WATCH_MILLIS }
        if (instant == null) {
            return TimelineEvent(
                id = "watch-$id",
                kind = TimelineEvent.Kind.WATCH,
                title = appContext.getString(R.string.timeline_watch_format, ordinal(1)),
                dateText = appContext.getString(R.string.timeline_unknown_date),
                detail = null,
                sortKey = Long.MAX_VALUE,
                dateKnown = false,
            )
        }
        val local = instant.atZone(ZoneId.systemDefault())
        return TimelineEvent(
            id = "watch-$id",
            kind = TimelineEvent.Kind.WATCH,
            title = appContext.getString(R.string.timeline_watch_format, ordinal(1)),
            dateText = DATE_FORMAT.format(local),
            detail = null,
            sortKey = instant.toEpochMilli(),
        )
    }

    private fun ordinal(number: Int): String {
        val suffix = when {
            number % 100 in 11..13 -> "th"
            number % 10 == 1 -> "st"
            number % 10 == 2 -> "nd"
            number % 10 == 3 -> "rd"
            else -> "th"
        }
        return "$number$suffix"
    }

    private fun parseInstant(value: String): Instant? =
        runCatching { Instant.parse(value) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
            ?: runCatching { LocalDate.parse(value.take(10)).atStartOfDay(ZoneId.systemDefault()).toInstant() }
                .getOrNull()

    private companion object {
        const val MIN_VALID_WATCH_MILLIS = 31_536_000_000L

        val DATE_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.ENGLISH)
    }
}
