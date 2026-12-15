package com.example.maratonador

import com.example.maratonador.data.remote.TmdbApiService
import com.example.maratonador.data.remote.TmdbClient
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class TmdbMovieUnitTest {

    @Test
    fun getTrendingMovies_parsesTrendingResponseAndSendsBearerToken() = runBlocking {
        assertTrue(BuildConfig.TMDB_BEARER_TOKEN.isNotBlank())

        var capturedAuthHeader: String? = null
        var capturedUrl: String? = null
        var capturedMethod: String? = null

        val api = createMockApi(SAMPLE_TRENDING_MOVIES_JSON) { auth, url, method ->
            capturedAuthHeader = auth
            capturedUrl = url
            capturedMethod = method
        }

        val response = api.getTrendingMovies(timeWindow = "day", language = "en-US")

        assertEquals("GET", capturedMethod)
        assertEquals(
            "https://api.themoviedb.org/3/trending/movie/day?language=en-US&page=1",
            capturedUrl,
        )
        assertEquals("Bearer ${BuildConfig.TMDB_BEARER_TOKEN}", capturedAuthHeader)

        assertEquals(1, response.page)
        assertEquals(1, response.results.size)
        val firstMovie = response.results.first()
        assertEquals(1003596, firstMovie.id)
        assertEquals("Avengers: Doomsday", firstMovie.title)
        assertEquals("2026-12-15", firstMovie.releaseDate)
        assertEquals(7.6, firstMovie.voteAverage, 0.001)
    }

    @Test
    fun getMovie550WithImages_parsesMovieAndImagesAndSendsQueryParams() = runBlocking {
        assertTrue(BuildConfig.TMDB_BEARER_TOKEN.isNotBlank())

        var capturedAuthHeader: String? = null
        var capturedUrl: String? = null
        var capturedMethod: String? = null

        val api = createMockApi(SAMPLE_MOVIE_550_JSON) { auth, url, method ->
            capturedAuthHeader = auth
            capturedUrl = url
            capturedMethod = method
        }

        val movie = api.getMovie(
            movieId = 550,
            appendToResponse = "images",
            language = "en-US",
            includeImageLanguage = "en-US,null",
        )

        assertEquals("GET", capturedMethod)
        assertEquals(
            "https://api.themoviedb.org/3/movie/550?append_to_response=images&language=en-US&include_image_language=en-US%2Cnull",
            capturedUrl,
        )
        assertEquals("Bearer ${BuildConfig.TMDB_BEARER_TOKEN}", capturedAuthHeader)

        assertEquals(550, movie.id)
        assertEquals("Fight Club", movie.title)
        assertEquals("1999-10-15", movie.releaseDate)
        assertEquals(139, movie.runtime)
        assertNotNull(movie.images)
        assertEquals(1, movie.images?.backdrops?.size)
        assertEquals(1, movie.images?.logos?.size)
        assertEquals(1, movie.images?.posters?.size)
        assertEquals(
            "https://image.tmdb.org/t/p/w780/c6OLXfKAk5BKeR6broC8pYiCquX.jpg",
            TmdbClient.imageUrl(movie.images?.backdrops?.firstOrNull()?.filePath, size = "w780"),
        )
        assertNull(TmdbClient.imageUrl(null))
    }

    private fun createMockApi(
        responseJson: String,
        onCapture: (auth: String?, url: String, method: String) -> Unit,
    ): TmdbApiService {
        val fakeNetworkClient = OkHttpClient.Builder()
            .addInterceptor(
                Interceptor { chain ->
                    val request = chain.request()
                        .newBuilder()
                        .addHeader("Authorization", "Bearer ${BuildConfig.TMDB_BEARER_TOKEN}")
                        .addHeader("Accept", "application/json")
                        .build()

                    onCapture(
                        request.header("Authorization"),
                        request.url.toString(),
                        request.method,
                    )

                    Response.Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(responseJson.toResponseBody("application/json".toMediaType()))
                        .build()
                },
            )
            .build()

        return Retrofit.Builder()
            .baseUrl("https://api.themoviedb.org/3/")
            .client(fakeNetworkClient)
            .addConverterFactory(GsonConverterFactory.create(Gson()))
            .build()
            .create(TmdbApiService::class.java)
    }

    private companion object {
        const val SAMPLE_TRENDING_MOVIES_JSON = """
            {
              "page": 1,
              "results": [
                {
                  "adult": false,
                  "backdrop_path": "/tXNt66khUBZcusc22INKCeGRr4l.jpg",
                  "genre_ids": [878, 28, 12],
                  "id": 1003596,
                  "title": "Avengers: Doomsday",
                  "original_language": "en",
                  "original_title": "Avengers: Doomsday",
                  "overview": "Beloved heroes from three distinct universes are set on a deadly collision course.",
                  "popularity": 410.705,
                  "poster_path": "/bh2OuKvq19jBHsloUVCfPSZZw81.jpg",
                  "release_date": "2026-12-15",
                  "video": false,
                  "vote_average": 7.6,
                  "vote_count": 38,
                  "media_type": "movie"
                }
              ],
              "total_pages": 500,
              "total_results": 10000
            }
        """

        const val SAMPLE_MOVIE_550_JSON = """
            {
              "adult": false,
              "backdrop_path": "/c6OLXfKAk5BKeR6broC8pYiCquX.jpg",
              "belongs_to_collection": null,
              "budget": 63000000,
              "genres": [
                {"id": 18, "name": "Drama"},
                {"id": 53, "name": "Thriller"}
              ],
              "homepage": "https://www.20thcenturystudios.com/movies/fight-club",
              "id": 550,
              "imdb_id": "tt0137523",
              "origin_country": ["US"],
              "original_language": "en",
              "original_title": "Fight Club",
              "overview": "A ticking-time-bomb insomniac and a slippery soap salesman channel primal male aggression into a shocking new form of therapy.",
              "popularity": 44.3296,
              "poster_path": "/jSziioSwPVrOy9Yow3XhWIBDjq1.jpg",
              "production_companies": [
                {"id": 711, "logo_path": "/tEiIH5QesdheJmDAqQwvtN60727.png", "name": "Fox 2000 Pictures", "origin_country": "US"}
              ],
              "production_countries": [
                {"iso_3166_1": "US", "name": "United States"}
              ],
              "release_date": "1999-10-15",
              "revenue": 100853753,
              "runtime": 139,
              "spoken_languages": [
                {"english_name": "English", "iso_639_1": "en", "name": "English"}
              ],
              "status": "Released",
              "tagline": "Mischief. Mayhem. Soap.",
              "title": "Fight Club",
              "video": false,
              "vote_average": 8.438,
              "vote_count": 33595,
              "images": {
                "backdrops": [
                  {
                    "aspect_ratio": 1.778,
                    "height": 1440,
                    "iso_3166_1": null,
                    "iso_639_1": null,
                    "file_path": "/c6OLXfKAk5BKeR6broC8pYiCquX.jpg",
                    "vote_average": 5.928,
                    "vote_count": 35,
                    "width": 2560
                  }
                ],
                "logos": [
                  {
                    "aspect_ratio": 4.638,
                    "height": 389,
                    "iso_3166_1": "US",
                    "iso_639_1": "en",
                    "file_path": "/7Uqhv24pGJs4Ns31NoOPWFJGWNG.png",
                    "vote_average": 5.786,
                    "vote_count": 7,
                    "width": 1804
                  }
                ],
                "posters": [
                  {
                    "aspect_ratio": 0.667,
                    "height": 3000,
                    "iso_3166_1": "US",
                    "iso_639_1": "en",
                    "file_path": "/jSziioSwPVrOy9Yow3XhWIBDjq1.jpg",
                    "vote_average": 4.194,
                    "vote_count": 18,
                    "width": 2000
                  }
                ]
              }
            }
        """
    }
}
