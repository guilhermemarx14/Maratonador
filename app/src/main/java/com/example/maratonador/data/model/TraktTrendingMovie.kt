package com.example.maratonador.data.model

import com.google.gson.annotations.SerializedName

data class TraktTrendingMovieItem(
    @SerializedName("watchers")
    val watchers: Int = 0,
    @SerializedName("movie")
    val movie: TraktMovie,
)

data class TraktMovie(
    @SerializedName("title")
    val title: String?,
    @SerializedName("year")
    val year: Int?,
    @SerializedName("rating")
    val rating: Double?,
    @SerializedName("ids")
    val ids: TraktMovieIds?,
    @SerializedName("images")
    val images: TraktImages?,
)

data class TraktMovieIds(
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

data class TrendingMovieUi(
    val tmdbId: Int,
    val traktId: Int?,
    val title: String,
    val year: Int?,
    val rating: Double?,
    val posterUrl: String?,
)

fun TraktTrendingMovieItem.toUi(): TrendingMovieUi? {
    val tmdbId = movie.ids?.tmdb ?: return null
    val title = movie.title?.takeIf { it.isNotBlank() } ?: return null
    val poster = movie.images?.poster?.firstOrNull()?.takeIf { it.isNotBlank() }
    return TrendingMovieUi(
        tmdbId = tmdbId,
        traktId = movie.ids?.trakt,
        title = title,
        year = movie.year,
        rating = movie.rating,
        posterUrl = poster?.let { if (it.startsWith("http")) it else "https://$it" },
    )
}
