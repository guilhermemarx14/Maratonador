package com.example.maratonador.data.hidden

import android.content.Context
import com.example.maratonador.data.model.CollectionPart
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class HiddenMedia(
    val part: CollectionPart,
    val traktId: Int?,
)

object HiddenMediaStore {

    private const val PREFS_NAME = "hidden_movies"
    private const val KEY_MOVIES = "movies"

    private val gson = Gson()
    private val listType = object : TypeToken<List<HiddenMedia>>() {}.type

    private val state = MutableStateFlow<List<HiddenMedia>>(emptyList())
    private var appContext: Context? = null

    private val staleVersion = MutableStateFlow(0)

    val hidden: StateFlow<List<HiddenMedia>> = state.asStateFlow()
    val watchlistVersion: StateFlow<Int> = staleVersion.asStateFlow()

    fun invalidateWatchlist() {
        staleVersion.value += 1
    }

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        val json = prefs()?.getString(KEY_MOVIES, null) ?: return
        val loaded = runCatching { gson.fromJson<List<HiddenMedia>>(json, listType) }.getOrNull()
        state.value = loaded.orEmpty()
    }

    fun isHidden(tmdbId: Int): Boolean = state.value.any { it.part.id == tmdbId }

    fun hide(movie: HiddenMedia) {
        val current = state.value.filterNot { it.part.id == movie.part.id }
        update(listOf(movie) + current)
    }

    fun unhide(tmdbId: Int) {
        if (!isHidden(tmdbId)) return
        update(state.value.filterNot { it.part.id == tmdbId })
    }

    private fun update(movies: List<HiddenMedia>) {
        state.value = movies
        prefs()?.edit()?.putString(KEY_MOVIES, gson.toJson(movies))?.apply()
    }

    private fun prefs() = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
