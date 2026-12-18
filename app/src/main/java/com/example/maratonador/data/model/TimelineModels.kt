package com.example.maratonador.data.model

import com.google.gson.annotations.SerializedName

data class TraktRelease(
    @SerializedName("country")
    val country: String?,
    @SerializedName("certification")
    val certification: String?,
    @SerializedName("release_date")
    val releaseDate: String?,
    @SerializedName("release_type")
    val releaseType: String?,
    @SerializedName("note")
    val note: String?,
)

data class TraktHistoryItem(
    @SerializedName("id")
    val id: Long,
    @SerializedName("watched_at")
    val watchedAt: String?,
    @SerializedName("action")
    val action: String?,
)

data class TimelineEvent(
    val id: String,
    val kind: Kind,
    val title: String,
    val dateText: String,
    val detail: String?,
    val sortKey: Long,
    val dateKnown: Boolean = true,
) {
    enum class Kind { RELEASE, WATCH }
}
