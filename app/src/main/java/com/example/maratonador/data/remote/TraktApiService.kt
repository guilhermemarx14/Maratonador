package com.example.maratonador.data.remote

import com.example.maratonador.data.model.TraktMovieDetail
import com.example.maratonador.data.model.TraktMovieStats
import com.example.maratonador.data.model.TraktRelease
import com.example.maratonador.data.model.TraktHistoryItem
import com.example.maratonador.data.model.TraktSearchResult
import com.example.maratonador.data.model.TraktTrendingMovieItem
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

interface TraktApiService {

    @GET("movies/trending")
    suspend fun getTrendingMovies(
        @Query("extended") extended: String = "full",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 40,
    ): List<TraktTrendingMovieItem>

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
