package com.example.maratonador.data.model

import com.google.gson.annotations.SerializedName

data class TvShow(
    @SerializedName("id")
    val id: Int,
    @SerializedName("name")
    val name: String,
    @SerializedName("original_name")
    val originalName: String? = null,
    @SerializedName("overview")
    val overview: String? = null,
    @SerializedName("tagline")
    val tagline: String? = null,
    @SerializedName("first_air_date")
    val firstAirDate: String? = null,
    @SerializedName("last_air_date")
    val lastAirDate: String? = null,
    @SerializedName("status")
    val status: String? = null,
    @SerializedName("poster_path")
    val posterPath: String? = null,
    @SerializedName("backdrop_path")
    val backdropPath: String? = null,
    @SerializedName("vote_average")
    val voteAverage: Double = 0.0,
    @SerializedName("vote_count")
    val voteCount: Int = 0,
    @SerializedName("number_of_seasons")
    val numberOfSeasons: Int = 0,
    @SerializedName("number_of_episodes")
    val numberOfEpisodes: Int = 0,
    @SerializedName("episode_run_time")
    val episodeRunTime: List<Int> = emptyList(),
    @SerializedName("genres")
    val genres: List<Genre> = emptyList(),
    @SerializedName("networks")
    val networks: List<TvNetwork> = emptyList(),
    @SerializedName("seasons")
    val seasons: List<TvSeasonSummary> = emptyList(),
)

data class TvNetwork(
    @SerializedName("name")
    val name: String? = null,
)

data class TvSeasonSummary(
    @SerializedName("season_number")
    val seasonNumber: Int,
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("episode_count")
    val episodeCount: Int = 0,
    @SerializedName("air_date")
    val airDate: String? = null,
)

data class TvSeason(
    @SerializedName("season_number")
    val seasonNumber: Int,
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("episodes")
    val episodes: List<TvEpisode> = emptyList(),
)

data class TvEpisode(
    @SerializedName("id")
    val id: Int = 0,
    @SerializedName("season_number")
    val seasonNumber: Int = 0,
    @SerializedName("episode_number")
    val episodeNumber: Int = 0,
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("overview")
    val overview: String? = null,
    @SerializedName("air_date")
    val airDate: String? = null,
    @SerializedName("runtime")
    val runtime: Int? = null,
    @SerializedName("still_path")
    val stillPath: String? = null,
    @SerializedName("vote_average")
    val voteAverage: Double = 0.0,
    @SerializedName("vote_count")
    val voteCount: Int = 0,
)
