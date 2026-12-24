package com.example.maratonador.data.remote

import com.example.maratonador.data.model.TraktAnticipatedShowItem
import com.example.maratonador.data.model.TraktCalendarItem
import com.example.maratonador.data.model.TraktCreateListRequest
import com.example.maratonador.data.model.TraktHiddenItem
import com.example.maratonador.data.model.TraktHistoryEntry
import com.example.maratonador.data.model.TraktList
import com.example.maratonador.data.model.TraktListItem
import com.example.maratonador.data.model.TraktMovieDetail
import com.example.maratonador.data.model.TraktMovieStats
import com.example.maratonador.data.model.TraktRelease
import com.example.maratonador.data.model.TraktHistoryItem
import com.example.maratonador.data.model.TraktSearchResult
import com.example.maratonador.data.model.TraktShowProgress
import com.example.maratonador.data.model.TraktSyncRequest
import com.example.maratonador.data.model.TraktSyncResult
import com.example.maratonador.data.model.TraktTrendingMovieItem
import com.example.maratonador.data.model.TraktTrendingShowItem
import com.example.maratonador.data.model.TraktUserStats
import com.example.maratonador.data.model.TraktWatchedItem
import com.example.maratonador.data.model.TraktWatchlistItem
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface TraktApiService {

    @GET("movies/trending")
    suspend fun getTrendingMovies(
        @Query("extended") extended: String = "full",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 40,
    ): List<TraktTrendingMovieItem>

    @GET("shows/trending")
    suspend fun getTrendingShows(
        @Query("extended") extended: String = "full",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 40,
    ): List<TraktTrendingShowItem>

    @GET("shows/anticipated")
    suspend fun getAnticipatedShows(
        @Query("extended") extended: String = "full",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 40,
    ): List<TraktAnticipatedShowItem>

    @GET("sync/watchlist/movies/rank")
    suspend fun getMovieWatchlist(
        @Header("Authorization") authorization: String,
        @Query("extended") extended: String? = "full",
    ): List<TraktWatchlistItem>

    @GET("sync/watched/movies")
    suspend fun getWatchedMovies(
        @Header("Authorization") authorization: String,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 1000,
    ): retrofit2.Response<List<TraktWatchedItem>>

    @GET("sync/history/movies")
    suspend fun getWatchedHistory(
        @Header("Authorization") authorization: String,
        @Query("extended") extended: String = "full",
        @Query("limit") limit: Int = 50,
    ): List<TraktHistoryEntry>

    @GET("users/me/stats")
    suspend fun getUserStats(
        @Header("Authorization") authorization: String,
    ): TraktUserStats

    @GET("users/me/lists")
    suspend fun getMyLists(
        @Header("Authorization") authorization: String,
    ): List<TraktList>

    @GET("users/me/lists/{id}/items")
    suspend fun getListItems(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
        @Query("extended") extended: String = "full",
    ): List<TraktListItem>

    @GET("users/me/lists/{id}/items/{type}")
    suspend fun getListItemsByType(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
        @Path("type") type: String,
    ): List<TraktListItem>

    @POST("users/me/lists/{id}/items")
    suspend fun addToList(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
        @Body body: TraktSyncRequest,
    )

    @POST("users/me/lists/{id}/items/remove")
    suspend fun removeFromList(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
        @Body body: TraktSyncRequest,
    )

    @DELETE("users/me/lists/{id}")
    suspend fun deleteList(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
    )

    @POST("users/me/lists")
    suspend fun createList(
        @Header("Authorization") authorization: String,
        @Body body: TraktCreateListRequest,
    ): TraktList

    @POST("sync/history")
    suspend fun addToHistoryWithResult(
        @Header("Authorization") authorization: String,
        @Body body: TraktSyncRequest,
    ): TraktSyncResult

    @POST("sync/history")
    suspend fun addToHistory(
        @Header("Authorization") authorization: String,
        @Body body: TraktSyncRequest,
    )

    @POST("sync/watchlist")
    suspend fun addToWatchlist(
        @Header("Authorization") authorization: String,
        @Body body: TraktSyncRequest,
    )

    @POST("sync/watchlist/remove")
    suspend fun removeFromWatchlist(
        @Header("Authorization") authorization: String,
        @Body body: TraktSyncRequest,
    )

    @GET("search/movie")
    suspend fun searchMovies(
        @Query("query") query: String,
        @Query("extended") extended: String = "full",
        @Query("limit") limit: Int = 40,
    ): List<TraktSearchResult>

    @GET("search/show")
    suspend fun searchShows(
        @Query("query") query: String,
        @Query("extended") extended: String = "full",
        @Query("limit") limit: Int = 40,
    ): List<TraktSearchResult>

    @GET("sync/watchlist/shows/rank")
    suspend fun getShowWatchlist(
        @Header("Authorization") authorization: String,
        @Query("extended") extended: String? = "full",
    ): List<TraktWatchlistItem>

    @GET("calendars/my/shows/{start_date}/{days}")
    suspend fun getMyShowsCalendar(
        @Header("Authorization") authorization: String,
        @Path("start_date") startDate: String,
        @Path("days") days: Int,
        @Query("extended") extended: String = "full",
    ): List<TraktCalendarItem>

    @GET("shows/{id}/progress/watched")
    suspend fun getShowProgress(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
        @Query("hidden") hidden: Boolean = false,
        @Query("specials") specials: Boolean = false,
        @Query("count_specials") countSpecials: Boolean = false,
    ): TraktShowProgress

    @GET("users/hidden/progress_watched")
    suspend fun getHiddenProgress(
        @Header("Authorization") authorization: String,
        @Query("type") type: String = "show",
        @Query("limit") limit: Int = 1000,
        @Query("extended") extended: String? = null,
    ): List<TraktHiddenItem>

    @POST("users/hidden/progress_watched/remove")
    suspend fun unhideFromProgress(
        @Header("Authorization") authorization: String,
        @Body body: TraktSyncRequest,
    )

    @POST("users/hidden/progress_watched")
    suspend fun hideFromProgress(
        @Header("Authorization") authorization: String,
        @Body body: TraktSyncRequest,
    )

    @GET("users/hidden/dropped")
    suspend fun getDropped(
        @Header("Authorization") authorization: String,
        @Query("type") type: String = "show",
        @Query("limit") limit: Int = 1000,
        @Query("extended") extended: String? = null,
    ): List<TraktHiddenItem>

    @POST("users/hidden/dropped")
    suspend fun dropShow(
        @Header("Authorization") authorization: String,
        @Body body: TraktSyncRequest,
    )

    @POST("users/hidden/dropped/remove")
    suspend fun undropShow(
        @Header("Authorization") authorization: String,
        @Body body: TraktSyncRequest,
    )

    @GET("sync/history/shows")
    suspend fun getShowHistory(
        @Header("Authorization") authorization: String,
        @Query("extended") extended: String = "full",
        @Query("limit") limit: Int = 100,
    ): List<TraktHistoryEntry>

    @GET("movies/{id}")
    suspend fun getMovie(
        @Path("id") id: String,
        @Query("extended") extended: String = "full",
    ): TraktMovieDetail

    @GET("movies/{id}/stats")
    suspend fun getMovieStats(@Path("id") id: String): TraktMovieStats

    @GET("movies/{id}/releases")
    suspend fun getMovieReleases(@Path("id") id: String): List<TraktRelease>

    @GET("sync/history/movies/{id}")
    suspend fun getMovieHistory(
        @Path("id") id: String,
        @Header("Authorization") authorization: String,
        @Query("limit") limit: Int = 100,
    ): List<TraktHistoryItem>

    @GET("search/tmdb/{tmdb_id}")
    suspend fun searchByTmdbId(
        @Path("tmdb_id") tmdbId: Int,
        @Query("type") type: String = "movie",
    ): List<TraktSearchResult>
}
