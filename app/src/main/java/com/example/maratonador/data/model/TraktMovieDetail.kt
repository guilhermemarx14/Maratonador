package com.example.maratonador.data.model

import com.google.gson.annotations.SerializedName

data class TraktMovieDetail(
    @SerializedName("title")
    val title: String?,
    @SerializedName("year")
    val year: Int?,
    @SerializedName("tagline")
    val tagline: String?,
    @SerializedName("overview")
    val overview: String?,
    @SerializedName("trailer")
    val trailer: String?,
    @SerializedName("certification")
    val certification: String?,
    @SerializedName("status")
    val status: String?,
    @SerializedName("rating")
    val rating: Double?,
    @SerializedName("votes")
    val votes: Int?,
    @SerializedName("country")
    val country: String? = null,
    @SerializedName("ids")
    val ids: TraktMediaIds? = null,
)

data class TraktMovieStats(
    @SerializedName("watchers")
    val watchers: Int = 0,
    @SerializedName("plays")
    val plays: Int = 0,
    @SerializedName("collectors")
    val collectors: Int = 0,
    @SerializedName("comments")
    val comments: Int = 0,
    @SerializedName("lists")
    val lists: Int = 0,
    @SerializedName("favorited")
    val favorited: Int = 0,
)

data class TraktSearchResult(
    @SerializedName("type")
    val type: String?,
    @SerializedName("movie")
    val movie: TraktMedia? = null,
    @SerializedName("show")
    val show: TraktMedia? = null,
)
