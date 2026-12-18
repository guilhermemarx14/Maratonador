package com.example.maratonador.data.remote

import com.example.maratonador.data.model.CollectionDetails
import com.example.maratonador.data.model.Movie
import com.example.maratonador.data.model.TrendingMoviesResponse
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

    @GET("collection/{collection_id}")
    suspend fun getCollection(
        @Path("collection_id") collectionId: Int,
        @Query("language") language: String = "en-US",
    ): CollectionDetails
}
