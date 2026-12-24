package com.example.maratonador.data.model

import com.google.gson.annotations.SerializedName

data class CollectionDetails(
    @SerializedName("id")
    val id: Int,
    @SerializedName("name")
    val name: String,
    @SerializedName("overview")
    val overview: String? = null,
    @SerializedName("parts")
    val parts: List<CollectionPart> = emptyList(),
)

data class CollectionPart(
    @SerializedName("id")
    val id: Int,
    @SerializedName("title")
    val title: String,
    @SerializedName("overview")
    val overview: String? = null,
    @SerializedName("poster_path")
    val posterPath: String? = null,
    @SerializedName("release_date")
    val releaseDate: String? = null,
    @SerializedName("vote_average")
    val voteAverage: Double = 0.0,
    val mediaType: String = "movie",
    val watchedCount: Int? = null,
    val totalCount: Int? = null,
    val footnote: String? = null,
    val providerLogos: List<String>? = null,
) {
    val isShow: Boolean get() = mediaType == "show"
}
