package com.example.maratonador.data.model

import com.google.gson.annotations.SerializedName

data class TraktUserStats(
    @SerializedName("movies")
    val movies: TraktStatsGroup? = null,
    @SerializedName("shows")
    val shows: TraktStatsGroup? = null,
    @SerializedName("episodes")
    val episodes: TraktStatsGroup? = null,
    @SerializedName("network")
    val network: TraktStatsNetwork? = null,
    @SerializedName("ratings")
    val ratings: TraktStatsRatings? = null,
)

data class TraktStatsGroup(
    @SerializedName("plays")
    val plays: Int = 0,
    @SerializedName("watched")
    val watched: Int = 0,
    @SerializedName("minutes")
    val minutes: Long = 0,
    @SerializedName("collected")
    val collected: Int = 0,
    @SerializedName("ratings")
    val ratings: Int = 0,
    @SerializedName("comments")
    val comments: Int = 0,
)

data class TraktStatsNetwork(
    @SerializedName("friends")
    val friends: Int = 0,
    @SerializedName("followers")
    val followers: Int = 0,
    @SerializedName("following")
    val following: Int = 0,
)

data class TraktStatsRatings(
    @SerializedName("total")
    val total: Int = 0,
)
