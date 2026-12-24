package com.example.maratonador.data.remote

import com.example.maratonador.data.model.CollectionDetails
import com.example.maratonador.data.model.Movie
import com.example.maratonador.data.model.TmdbWatchProvidersResponse
import com.example.maratonador.data.model.TrendingMoviesResponse
import com.example.maratonador.data.model.TvSeason
import com.example.maratonador.data.model.TvShow
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {

    @GET("trending/movie/{time_window}")
    suspend fun getTrendingMovies(
        @Path("time_window") timeWindow: String = "day",
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1,
    ): TrendingMoviesResponse

    @GET("movie/{movie_id}")
    suspend fun getMovie(
        @Path("movie_id") movieId: Int,
        @Query("append_to_response") appendToResponse: String? = null,
        @Query("language") language: String? = null,
        @Query("include_image_language") includeImageLanguage: String? = null,
    ): Movie

    @GET("tv/{tv_id}")
    suspend fun getTvShow(
        @Path("tv_id") tvId: Int,
        @Query("language") language: String = "en-US",
    ): TvShow

    @GET("tv/{tv_id}/season/{season_number}")
    suspend fun getTvSeason(
        @Path("tv_id") tvId: Int,
        @Path("season_number") seasonNumber: Int,
        @Query("language") language: String = "en-US",
    ): TvSeason

    @GET("movie/{movie_id}/watch/providers")
    suspend fun getMovieWatchProviders(
        @Path("movie_id") movieId: Int,
    ): TmdbWatchProvidersResponse

    @GET("tv/{tv_id}/watch/providers")
    suspend fun getTvWatchProviders(
        @Path("tv_id") tvId: Int,
    ): TmdbWatchProvidersResponse

    @GET("collection/{collection_id}")
    suspend fun getCollection(
        @Path("collection_id") collectionId: Int,
        @Query("language") language: String = "en-US",
    ): CollectionDetails
}
