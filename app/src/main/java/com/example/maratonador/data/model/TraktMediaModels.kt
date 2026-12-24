package com.example.maratonador.data.model

import com.google.gson.annotations.SerializedName
import java.time.LocalDate

data class TraktTrendingMovieItem(
    @SerializedName("watchers")
    val watchers: Int = 0,
    @SerializedName("movie")
    val movie: TraktMedia,
)

data class TraktTrendingShowItem(
    @SerializedName("watchers")
    val watchers: Int = 0,
    @SerializedName("show")
    val show: TraktMedia,
)

data class TraktWatchlistItem(
    @SerializedName("listed_at")
    val listedAt: String? = null,
    @SerializedName("movie")
    val movie: TraktMedia? = null,
    @SerializedName("show")
    val show: TraktMedia? = null,
)

data class TraktListItem(
    @SerializedName("type")
    val type: String? = null,
    @SerializedName("listed_at")
    val listedAt: String? = null,
    @SerializedName("movie")
    val movie: TraktMedia? = null,
    @SerializedName("show")
    val show: TraktMedia? = null,
)

data class TraktWatchedItem(
    @SerializedName("movie")
    val movie: TraktMedia?,
)

data class TraktEpisode(
    @SerializedName("season")
    val season: Int? = null,
    @SerializedName("number")
    val number: Int? = null,
)

data class TraktHistoryEntry(
    @SerializedName("watched_at")
    val watchedAt: String?,
    @SerializedName("movie")
    val movie: TraktMedia? = null,
    @SerializedName("show")
    val show: TraktMedia? = null,
    @SerializedName("episode")
    val episode: TraktEpisode? = null,
)

data class TraktMedia(
    @SerializedName("title")
    val title: String?,
    @SerializedName("year")
    val year: Int?,
    @SerializedName("rating")
    val rating: Double?,
    @SerializedName("released")
    val released: String? = null,
    @SerializedName("overview")
    val overview: String? = null,
    @SerializedName("first_aired")
    val firstAired: String? = null,
    @SerializedName("ids")
    val ids: TraktMediaIds?,
    @SerializedName("images")
    val images: TraktImages?,
    @SerializedName("network")
    val network: String? = null,
    @SerializedName("runtime")
    val runtime: Int? = null,
)

data class TraktMediaIds(
    @SerializedName("trakt")
    val trakt: Int?,
    @SerializedName("slug")
    val slug: String? = null,
    @SerializedName("imdb")
    val imdb: String? = null,
    @SerializedName("tmdb")
    val tmdb: Int?,
)

data class TraktImages(
    @SerializedName("poster")
    val poster: List<String>?,
)

data class TrendingMediaUi(
    val tmdbId: Int,
    val traktId: Int?,
    val title: String,
    val year: Int?,
    val rating: Double?,
    val posterUrl: String?,
    val providerLogos: List<String>? = null,
)

fun TraktTrendingMovieItem.toUi(): TrendingMediaUi? = movie.toTrendingUi()

fun TraktWatchlistItem.toCollectionPart(): Pair<CollectionPart, Int?>? {
    val released = movie?.takeIf { it.isReleased() } ?: return null
    val ui = released.toTrendingUi() ?: return null
    val part = CollectionPart(
        id = ui.tmdbId,
        title = ui.title,
        overview = released.overview,
        posterPath = ui.posterUrl,
        releaseDate = released.released,
        voteAverage = ui.rating ?: 0.0,
    )
    return part to ui.traktId
}

private fun TraktMedia.isReleased(): Boolean {
    val date = released?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() } ?: return false
    return !date.isAfter(LocalDate.now())
}

fun TraktHistoryEntry.toHistoryPart(): Pair<CollectionPart, Int?>? {
    val isShow = show != null && movie == null
    val source = (if (isShow) show else movie) ?: return null
    val ui = source.toTrendingUi() ?: return null
    val episodeText = episode
        ?.takeIf { isShow && it.season != null && it.number != null }
        ?.let { "S%02dE%02d".format(it.season, it.number) }
    val part = CollectionPart(
        id = ui.tmdbId,
        title = ui.title,
        overview = episodeText,
        posterPath = ui.posterUrl,
        releaseDate = source.released ?: source.firstAired ?: source.year?.toString(),
        voteAverage = ui.rating ?: 0.0,
        mediaType = if (isShow) "show" else "movie",
    )
    return part to ui.traktId
}

fun TraktSearchResult.toUi(): TrendingMediaUi? = movie?.toTrendingUi()

fun TraktSearchResult.toShowUi(): TrendingMediaUi? = show?.toTrendingUi()

fun TraktWatchlistItem.toShowPart(): Pair<CollectionPart, Int?>? {
    val aired = show?.takeIf { it.hasAired() } ?: return null
    val ui = aired.toTrendingUi() ?: return null
    val part = CollectionPart(
        id = ui.tmdbId,
        title = ui.title,
        overview = aired.overview,
        posterPath = ui.posterUrl,
        releaseDate = aired.firstAired ?: aired.year?.toString(),
        voteAverage = ui.rating ?: 0.0,
        mediaType = "show",
    )
    return part to ui.traktId
}

private fun TraktMedia.hasAired(): Boolean {
    val date = firstAired?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() } ?: return false
    return !date.isAfter(LocalDate.now())
}

fun CollectionPart.toSyncRequest(): TraktSyncRequest {
    val item = listOf(TraktSyncItem(TraktSyncIds(id)))
    return if (isShow) TraktSyncRequest(shows = item) else TraktSyncRequest(movies = item)
}

fun TraktListItem.toListPart(): Pair<CollectionPart, Int?>? {
    val isShow = show != null && movie == null
    val source = (if (isShow) show else movie) ?: return null
    val ui = source.toTrendingUi() ?: return null
    val part = CollectionPart(
        id = ui.tmdbId,
        title = ui.title,
        overview = source.overview,
        posterPath = ui.posterUrl,
        releaseDate = source.released ?: source.year?.toString(),
        voteAverage = ui.rating ?: 0.0,
        mediaType = if (isShow) "show" else "movie",
    )
    return part to ui.traktId
}

fun TraktTrendingShowItem.toUi(): TrendingMediaUi? = show.toTrendingUi()

private fun TraktMedia.toTrendingUi(): TrendingMediaUi? {
    val tmdbId = ids?.tmdb ?: return null
    val title = title?.takeIf { it.isNotBlank() } ?: return null
    val poster = images?.poster?.firstOrNull()?.takeIf { it.isNotBlank() }
    return TrendingMediaUi(
        tmdbId = tmdbId,
        traktId = ids.trakt,
        title = title,
        year = year,
        rating = rating,
        posterUrl = poster?.let { if (it.startsWith("http")) it else "https://$it" },
    )
}

data class TraktSyncRequest(
    @SerializedName("movies")
    val movies: List<TraktSyncItem>? = null,
    @SerializedName("shows")
    val shows: List<TraktSyncItem>? = null,
    @SerializedName("episodes")
    val episodes: List<TraktSyncItem>? = null,
)

data class TraktSyncItem(
    @SerializedName("ids")
    val ids: TraktSyncIds,
    @SerializedName("seasons")
    val seasons: List<TraktSyncSeason>? = null,
)

data class TraktSyncSeason(
    @SerializedName("number")
    val number: Int,
    @SerializedName("episodes")
    val episodes: List<TraktSyncEpisode>? = null,
)

data class TraktSyncEpisode(
    @SerializedName("number")
    val number: Int,
)

data class TraktSyncResult(
    @SerializedName("added")
    val added: TraktSyncCounts? = null,
)

data class TraktSyncCounts(
    @SerializedName("episodes")
    val episodes: Int = 0,
    @SerializedName("movies")
    val movies: Int = 0,
)

data class TraktSyncIds(
    @SerializedName("tmdb")
    val tmdb: Int? = null,
    @SerializedName("trakt")
    val trakt: Int? = null,
)

data class TraktList(
    @SerializedName("name")
    val name: String,
    @SerializedName("description")
    val description: String? = null,
    @SerializedName("item_count")
    val itemCount: Int = 0,
    @SerializedName("ids")
    val ids: TraktListIds? = null,
)

data class TraktListIds(
    @SerializedName("trakt")
    val trakt: Int? = null,
    @SerializedName("slug")
    val slug: String? = null,
)

data class TraktCreateListRequest(
    @SerializedName("name")
    val name: String,
    @SerializedName("description")
    val description: String? = null,
    @SerializedName("privacy")
    val privacy: String = "private",
)

data class TraktEpisodeInfo(
    @SerializedName("season")
    val season: Int? = null,
    @SerializedName("number")
    val number: Int? = null,
    @SerializedName("title")
    val title: String? = null,
    @SerializedName("ids")
    val ids: TraktMediaIds? = null,
)

data class TraktHiddenItem(
    @SerializedName("show")
    val show: TraktMedia? = null,
)

fun TraktHiddenItem.toHiddenPart(): Pair<CollectionPart, Int?>? {
    val source = show ?: return null
    val ui = source.toTrendingUi() ?: return null
    val part = CollectionPart(
        id = ui.tmdbId,
        title = ui.title,
        overview = source.overview,
        posterPath = ui.posterUrl,
        releaseDate = source.firstAired ?: source.year?.toString(),
        voteAverage = ui.rating ?: 0.0,
        mediaType = "show",
    )
    return part to ui.traktId
}

data class TraktShowProgress(
    @SerializedName("aired")
    val aired: Int = 0,
    @SerializedName("completed")
    val completed: Int = 0,
    @SerializedName("next_episode")
    val nextEpisode: TraktEpisodeInfo? = null,
    @SerializedName("seasons")
    val seasons: List<TraktSeasonProgress> = emptyList(),
)

data class TraktSeasonProgress(
    @SerializedName("number")
    val number: Int = 0,
    @SerializedName("episodes")
    val episodes: List<TraktEpisodeProgress> = emptyList(),
)

data class TraktEpisodeProgress(
    @SerializedName("number")
    val number: Int = 0,
    @SerializedName("completed")
    val completed: Boolean = false,
)

fun TraktShowProgress.watchedKeys(): Set<Pair<Int, Int>> =
    seasons.flatMap { season ->
        season.episodes.filter { it.completed }.map { season.number to it.number }
    }.toSet()

fun TraktWatchlistItem.toNextEpisodePart(
    episode: TraktEpisodeInfo,
    progress: TraktShowProgress? = null,
): Pair<CollectionPart, Int?>? = show?.toNextEpisodePart(episode, progress)

fun TraktMedia.toNextEpisodePart(
    episode: TraktEpisodeInfo,
    progress: TraktShowProgress? = null,
): Pair<CollectionPart, Int?>? {
    val source = this
    val ui = source.toTrendingUi() ?: return null
    val part = CollectionPart(
        id = ui.tmdbId,
        title = ui.title,
        overview = null,
        posterPath = ui.posterUrl,
        releaseDate = source.firstAired ?: source.year?.toString(),
        voteAverage = ui.rating ?: 0.0,
        mediaType = "show",
        watchedCount = progress?.completed,
        totalCount = progress?.aired,
    )
    return part to ui.traktId
}

data class TraktCalendarItem(
    @SerializedName("first_aired")
    val firstAired: String? = null,
    @SerializedName("episode")
    val episode: TraktEpisodeInfo? = null,
    @SerializedName("show")
    val show: TraktMedia? = null,
)

data class TraktAnticipatedShowItem(
    @SerializedName("list_count")
    val listCount: Int = 0,
    @SerializedName("show")
    val show: TraktMedia? = null,
)

fun TraktAnticipatedShowItem.toUpcomingEpisode(): UpcomingEpisode? {
    val source = show ?: return null
    val ui = source.toTrendingUi() ?: return null
    val airDate = source.firstAired
        ?.let { runCatching { java.time.Instant.parse(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }.getOrNull() }
        ?: return null
    return UpcomingEpisode(
        showTmdbId = ui.tmdbId,
        showTraktId = ui.traktId,
        title = ui.title,
        posterUrl = ui.posterUrl,
        episodeLabel = "",
        airDate = airDate,
        network = source.network?.takeIf { it.isNotBlank() },
    )
}

data class UpcomingEpisode(
    val showTmdbId: Int,
    val showTraktId: Int?,
    val title: String,
    val posterUrl: String?,
    val episodeLabel: String,
    val episodeTitle: String? = null,
    val airDate: LocalDate,
    val airTime: java.time.LocalTime? = null,
    val network: String? = null,
)

fun TraktCalendarItem.toUpcomingEpisode(): UpcomingEpisode? {
    val source = show ?: return null
    val ui = source.toTrendingUi() ?: return null
    val airDateTime = firstAired
        ?.let { runCatching { java.time.Instant.parse(it).atZone(java.time.ZoneId.systemDefault()) }.getOrNull() }
        ?: return null
    val season = episode?.season
    val number = episode?.number
    val label = if (season != null && number != null) "S%02dE%02d".format(season, number) else ""
    return UpcomingEpisode(
        showTmdbId = ui.tmdbId,
        showTraktId = ui.traktId,
        title = ui.title,
        posterUrl = ui.posterUrl,
        episodeLabel = label,
        episodeTitle = episode?.title?.takeIf { it.isNotBlank() },
        airDate = airDateTime.toLocalDate(),
        airTime = airDateTime.toLocalTime().withSecond(0).withNano(0),
        network = source.network?.takeIf { it.isNotBlank() },
    )
}
