package com.example.maratonador

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.maratonador.data.model.Movie
import com.example.maratonador.data.model.MovieCollection
import com.example.maratonador.data.model.MovieImage
import com.example.maratonador.data.timeline.TimelineRepository
import com.example.maratonador.ui.timeline.TimelinePreviewAdapter
import com.example.maratonador.data.model.TraktMovieDetail
import com.example.maratonador.data.model.TraktMovieStats
import com.example.maratonador.data.remote.TmdbClient
import com.example.maratonador.data.remote.WatchProviders
import com.example.maratonador.ui.providers.WatchProvidersSection
import com.example.maratonador.data.remote.TraktClient
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.card.MaterialCardView
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class MovieDetailActivity : AppCompatActivity() {

    private lateinit var toolbar: MaterialToolbar
    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var movieScroll: View
    private lateinit var backdropImage: ImageView
    private lateinit var posterImage: ImageView
    private lateinit var logoCard: View
    private lateinit var logoImage: ImageView
    private lateinit var titleText: TextView
    private lateinit var taglineText: TextView
    private lateinit var metadataText: TextView
    private lateinit var ratingText: TextView
    private lateinit var genresText: TextView
    private lateinit var overviewText: TextView
    private lateinit var galleryHeader: View
    private lateinit var galleryScroll: View
    private lateinit var galleryContainer: LinearLayout
    private lateinit var collectionHeader: View
    private lateinit var collectionCard: View
    private lateinit var collectionBackdropImage: ImageView
    private lateinit var collectionPosterCard: View
    private lateinit var collectionPosterImage: ImageView
    private lateinit var collectionNameText: TextView
    private lateinit var statsSection: View
    private lateinit var timelineProgress: View
    private lateinit var watchStatusText: TextView
    private lateinit var timelineRecycler: RecyclerView
    private lateinit var timelineRepository: TimelineRepository
    private var timelineJob: Job? = null
    private val timelineAdapter = TimelinePreviewAdapter()
    private lateinit var statsText: TextView
    private lateinit var engagementText: TextView
    private lateinit var trailerHeader: View
    private lateinit var trailerCard: View
    private lateinit var trailerPlayerView: YouTubePlayerView
    private lateinit var trailerExternalButton: Button
    private var youTubePlayer: YouTubePlayer? = null
    private var pendingVideoId: String? = null
    private var playerInitialized = false

    private var movieId: Int = INVALID_MOVIE_ID
    private var traktId: Int = INVALID_MOVIE_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_movie_detail)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.detail_root)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        movieId = intent.getIntExtra(EXTRA_MOVIE_ID, INVALID_MOVIE_ID)
        traktId = intent.getIntExtra(EXTRA_TRAKT_ID, INVALID_MOVIE_ID)
        val initialTitle = intent.getStringExtra(EXTRA_MOVIE_TITLE).orEmpty()

        bindViews(initialTitle)
        if (movieId == INVALID_MOVIE_ID) {
            finish()
            return
        }
        loadMovie(movieId)
    }

    private fun bindViews(initialTitle: String) {
        toolbar = findViewById(R.id.toolbar)
        toolbar.title = initialTitle
        toolbar.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        progressBar = findViewById(R.id.progress_bar)
        errorContainer = findViewById(R.id.error_container)
        errorText = findViewById(R.id.tv_error)
        movieScroll = findViewById(R.id.movie_scroll)
        backdropImage = findViewById(R.id.iv_movie_backdrop)
        posterImage = findViewById(R.id.iv_movie_poster)
        logoCard = findViewById(R.id.card_movie_logo)
        logoImage = findViewById(R.id.iv_movie_logo)
        titleText = findViewById(R.id.tv_movie_title)
        taglineText = findViewById(R.id.tv_movie_tagline)
        metadataText = findViewById(R.id.tv_movie_metadata)
        ratingText = findViewById(R.id.tv_movie_rating)
        genresText = findViewById(R.id.tv_movie_genres)
        overviewText = findViewById(R.id.tv_movie_overview)
        galleryHeader = findViewById(R.id.tv_gallery_header)
        galleryScroll = findViewById(R.id.gallery_scroll)
        galleryContainer = findViewById(R.id.ll_gallery_container)
        collectionHeader = findViewById(R.id.tv_collection_header)
        collectionCard = findViewById(R.id.card_collection)
        collectionBackdropImage = findViewById(R.id.iv_collection_backdrop)
        collectionPosterCard = findViewById(R.id.card_collection_poster)
        collectionPosterImage = findViewById(R.id.iv_collection_poster)
        collectionNameText = findViewById(R.id.tv_collection_name)
        statsSection = findViewById(R.id.stats_section)
        timelineProgress = findViewById(R.id.timeline_progress)
        watchStatusText = findViewById(R.id.tv_movie_watch_status)
        timelineRecycler = findViewById(R.id.rv_timeline_preview)
        timelineRecycler.adapter = timelineAdapter
        timelineRepository = TimelineRepository(this)
        statsText = findViewById(R.id.tv_movie_stats)
        engagementText = findViewById(R.id.tv_movie_engagement)
        trailerHeader = findViewById(R.id.tv_trailer_header)
        trailerCard = findViewById(R.id.card_trailer)
        trailerPlayerView = findViewById(R.id.youtube_player_view)
        trailerExternalButton = findViewById(R.id.btn_trailer_external)
        lifecycle.addObserver(trailerPlayerView)

        findViewById<Button>(R.id.btn_retry).setOnClickListener {
            if (movieId != INVALID_MOVIE_ID) {
                loadMovie(movieId)
            }
        }
    }

    private fun loadMovie(id: Int) {
        showLoading()
        lifecycleScope.launch {
            runCatching {
                coroutineScope {
                    val tmdbMovie = async {
                        TmdbClient.api.getMovie(
                            movieId = id,
                            appendToResponse = APPEND_IMAGES,
                            language = LANGUAGE_EN_US,
                            includeImageLanguage = INCLUDE_IMAGE_LANGUAGE,
                        )
                    }
                    val traktEarly = if (traktEnabled && traktId != INVALID_MOVIE_ID) {
                        async { fetchTrakt(traktId.toString()) }
                    } else {
                        null
                    }

                    val movie = tmdbMovie.await()
                    val traktKey = when {
                        !traktEnabled -> null
                        traktId != INVALID_MOVIE_ID -> traktId.toString()
                        else -> resolveTraktKey(movie)
                    }
                    val trakt = when {
                        !traktEnabled -> null
                        traktEarly != null -> traktEarly.await()
                        else -> traktKey?.let { fetchTrakt(it) }
                    }
                    Triple(movie, trakt, traktKey)
                }
            }.onSuccess { (movie, trakt, traktKey) ->
                showMovie(movie, trakt)
                bindTimeline(movie, trakt, traktKey)
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
                showError(throwable.localizedMessage ?: throwable.javaClass.simpleName)
            }
        }
    }

    private val traktEnabled: Boolean
        get() = BuildConfig.TRAKT_CLIENT_ID.isNotBlank()

    private suspend fun resolveTraktKey(movie: Movie): String? {
        movie.imdbId?.takeIf { it.isNotBlank() }?.let { return it }
        return safeCall { TraktClient.api.searchByTmdbId(movie.id) }
            ?.firstNotNullOfOrNull { it.movie?.ids?.trakt }
            ?.toString()
    }

    private suspend fun fetchTrakt(key: String): TraktInfo? = coroutineScope {
        val detail = async { safeCall { TraktClient.api.getMovie(key) } }
        val stats = async { safeCall { TraktClient.api.getMovieStats(key) } }
        val info = TraktInfo(detail.await(), stats.await())
        info.takeIf { it.detail != null || it.stats != null }
    }

    private suspend fun <T> safeCall(block: suspend () -> T): T? =
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }

    private data class TraktInfo(
        val detail: TraktMovieDetail?,
        val stats: TraktMovieStats?,
    )

    private fun showLoading() {
        progressBar.isVisible = true
        errorContainer.isVisible = false
        movieScroll.isVisible = false
    }

    private fun bindTimeline(movie: Movie, trakt: TraktInfo?, resolvedKey: String?) {
        val traktKey = trakt?.detail?.ids?.trakt?.toString() ?: resolvedKey
        timelineJob?.cancel()
        watchStatusText.isVisible = false
        timelineProgress.isVisible = false
        timelineRecycler.isVisible = false
        if (traktKey == null) return

        val originCountries = movie.originCountry
            .ifEmpty { movie.productionCountries.take(1).map { it.iso31661 } }
            .ifEmpty { listOfNotNull(trakt?.detail?.country) }
            .filter { it.isNotBlank() }

        timelineProgress.isVisible = true
        timelineJob = lifecycleScope.launch {
            val timeline = try {
                timelineRepository.load(traktKey, originCountries.toSet())
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
            timelineProgress.isVisible = false
            if (timeline != null && timeline.historyAvailable) bindWatchStatus(timeline.watchCount)
            if (timeline == null || timeline.events.isEmpty()) return@launch

            timelineAdapter.submitList(timeline.events)
            timelineRecycler.isVisible = true
        }
    }

    private fun bindWatchStatus(watchCount: Int) {
        val watched = watchCount > 0
        watchStatusText.text = when {
            watchCount > 1 -> getString(R.string.status_watched_times, watchCount)
            watched -> getString(R.string.status_watched)
            else -> getString(R.string.status_not_watched)
        }
        watchStatusText.setBackgroundResource(
            if (watched) R.drawable.bg_status_watched else R.drawable.bg_status_not_watched,
        )
        watchStatusText.isVisible = true
    }

    private fun showMovie(movie: Movie, trakt: TraktInfo?) {
        progressBar.isVisible = false
        errorContainer.isVisible = false
        movieScroll.isVisible = true
        toolbar.title = movie.title

        val backdropPath = movie.images?.backdrops?.firstOrNull()?.filePath ?: movie.backdropPath
        val backdropUrl = TmdbClient.imageUrl(backdropPath, size = "w780")
        backdropImage.isVisible = backdropUrl != null
        backdropImage.contentDescription = getString(R.string.movie_backdrop_description, movie.title)
        backdropUrl?.let { url ->
            backdropImage.load(url) {
                crossfade(true)
            }
        }
        backdropImage.setOnClickListener(
            fullscreenClick(TmdbClient.imageUrl(backdropPath, size = ORIGINAL_SIZE), backdropImage.contentDescription),
        )

        val posterPath = movie.images?.posters?.firstOrNull()?.filePath ?: movie.posterPath
        val posterUrl = TmdbClient.imageUrl(posterPath, size = "w342")
        posterImage.contentDescription = getString(R.string.movie_poster_description, movie.title)
        posterUrl?.let { url ->
            posterImage.load(url) {
                crossfade(true)
            }
        }
        posterImage.setOnClickListener(
            fullscreenClick(TmdbClient.imageUrl(posterPath, size = ORIGINAL_SIZE), posterImage.contentDescription),
        )

        val logoPath = movie.images?.logos?.firstOrNull()?.filePath
        val logoUrl = TmdbClient.imageUrl(logoPath, size = "w500")
        logoCard.isVisible = logoUrl != null
        logoImage.contentDescription = getString(R.string.movie_logo_description, movie.title)
        logoUrl?.let { url ->
            logoImage.load(url) {
                crossfade(true)
            }
        }
        logoImage.setOnClickListener(
            fullscreenClick(TmdbClient.imageUrl(logoPath, size = ORIGINAL_SIZE), logoImage.contentDescription),
        )

        titleText.text = movie.title

        val tagline = movie.tagline?.takeIf { it.isNotBlank() }
            ?: trakt?.detail?.tagline?.takeIf { it.isNotBlank() }
        taglineText.text = tagline
        taglineText.isVisible = tagline != null

        val metadata = listOfNotNull(
            (movie.releaseDate.takeIf { it.isNotBlank() } ?: trakt?.detail?.year?.toString())
                ?.let { getString(R.string.movie_release_format, it) },
            movie.runtime?.takeIf { it > 0 }
                ?.let { getString(R.string.movie_runtime_format, it) },
            trakt?.detail?.certification?.takeIf { it.isNotBlank() }
                ?.let { getString(R.string.movie_certification_format, it) },
        )
        metadataText.text = metadata.joinToString(separator = " • ")
        metadataText.isVisible = metadata.isNotEmpty()

        bindRating(movie, trakt?.detail)
        genresText.text = movie.genres.joinToString(separator = " • ") { it.name }
        genresText.isVisible = movie.genres.isNotEmpty()
        overviewText.text = movie.overview.takeIf { it.isNotBlank() }
            ?: trakt?.detail?.overview.orEmpty()

        bindTrailer(trakt?.detail?.trailer)
        bindStats(trakt?.stats)
        bindGallery(movie.title, movie.images?.backdrops.orEmpty())
        bindCollection(movie.belongsToCollection)
        bindWatchProviders(movie.id, movie.title)
    }

    private fun bindWatchProviders(movieId: Int, title: String) {
        val section = WatchProvidersSection(findViewById(R.id.watch_providers_section)) {
            startActivity(WatchProvidersActivity.createIntent(this, movieId, false, title))
        }
        lifecycleScope.launch { section.bind(WatchProviders.movie(movieId)) }
    }

    private fun bindRating(movie: Movie, detail: TraktMovieDetail?) {
        val sources = listOfNotNull(
            (movie.voteAverage to movie.voteCount).takeIf { it.second > 0 },
            detail?.let { d ->
                val rating = d.rating
                val votes = d.votes
                if (rating != null && votes != null && votes > 0) rating to votes else null
            },
        )
        val totalVotes = sources.sumOf { it.second }
        if (totalVotes > 0) {
            val average = sources.sumOf { it.first * it.second } / totalVotes
            ratingText.text = getString(R.string.movie_rating_format, average, totalVotes)
            ratingText.isVisible = true
            return
        }
        val fallback = movie.voteAverage.takeIf { it > 0 } ?: detail?.rating
        ratingText.isVisible = fallback != null
        fallback?.let { ratingText.text = getString(R.string.movie_rating_only_format, it) }
    }

    private fun bindTrailer(trailer: String?) {
        val videoId = trailer?.let(::extractYouTubeId)
        val hasTrailer = videoId != null
        trailerHeader.isVisible = hasTrailer
        trailerCard.isVisible = hasTrailer
        trailerExternalButton.isVisible = hasTrailer

        if (videoId == null) {
            pendingVideoId = null
            youTubePlayer?.pause()
            return
        }

        trailerExternalButton.setOnClickListener {
            try {
                startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$videoId")),
                )
            } catch (_: ActivityNotFoundException) {
            }
        }

        pendingVideoId = videoId
        val player = youTubePlayer
        if (player != null) {
            player.cueVideo(videoId, 0f)
            return
        }
        if (playerInitialized) return
        playerInitialized = true
        trailerPlayerView.initialize(
            object : AbstractYouTubePlayerListener() {
                override fun onReady(youTubePlayer: YouTubePlayer) {
                    this@MovieDetailActivity.youTubePlayer = youTubePlayer
                    pendingVideoId?.let { youTubePlayer.cueVideo(it, 0f) }
                }
            },
            true,
            IFramePlayerOptions.Builder(this).controls(1).build(),
        )
    }

    private fun extractYouTubeId(url: String): String? {
        val uri = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return null
        val host = uri.host?.removePrefix("www.")?.removePrefix("m.") ?: return null
        val id = when {
            host == "youtu.be" -> uri.pathSegments.firstOrNull()
            host.endsWith("youtube.com") || host.endsWith("youtube-nocookie.com") ->
                uri.getQueryParameter("v")
                    ?: uri.pathSegments.takeIf { it.size >= 2 && it[0] in EMBED_PATHS }?.get(1)
            else -> null
        }
        return id?.takeIf { YOUTUBE_ID_REGEX.matches(it) }
    }

    private fun bindStats(stats: TraktMovieStats?) {
        statsText.setTextOrHide(
            stats?.let { getString(R.string.movie_stats_format, it.watchers, it.plays, it.collectors) },
        )
        engagementText.setTextOrHide(
            stats?.let { getString(R.string.movie_engagement_format, it.comments, it.lists, it.favorited) },
        )
        statsSection.isVisible = statsText.isVisible || engagementText.isVisible
    }

    private fun TextView.setTextOrHide(value: String?) {
        text = value
        isVisible = !value.isNullOrBlank()
    }

    private fun bindCollection(collection: MovieCollection?) {
        val hasCollection = collection != null
        collectionHeader.isVisible = hasCollection
        collectionCard.isVisible = hasCollection
        if (collection == null) return

        collectionNameText.text = collection.name

        val openCollection = View.OnClickListener {
            startActivity(CollectionActivity.createIntent(this, collection.id, collection.name))
        }
        collectionCard.setOnClickListener(openCollection)
        val backdropUrl = TmdbClient.imageUrl(collection.backdropPath, size = "w780")
        collectionBackdropImage.isVisible = backdropUrl != null
        collectionBackdropImage.contentDescription =
            getString(R.string.movie_collection_backdrop_description, collection.name)
        backdropUrl?.let { url ->
            collectionBackdropImage.load(url) {
                crossfade(true)
            }
        }

        val posterUrl = TmdbClient.imageUrl(collection.posterPath, size = "w342")
        collectionPosterCard.isVisible = posterUrl != null
        collectionPosterImage.contentDescription =
            getString(R.string.movie_collection_poster_description, collection.name)
        posterUrl?.let { url ->
            collectionPosterImage.load(url) {
                crossfade(true)
            }
        }
    }

    private fun bindGallery(movieTitle: String, backdrops: List<MovieImage>) {
        galleryContainer.removeAllViews()
        val items = backdrops.take(MAX_GALLERY_ITEMS)
        val hasItems = items.isNotEmpty()
        galleryHeader.isVisible = hasItems
        galleryScroll.isVisible = hasItems
        if (!hasItems) return

        val density = resources.displayMetrics.density
        val cardWidth = (220 * density).toInt()
        val cardHeight = (124 * density).toInt()
        val spacingEnd = (12 * density).toInt()
        val cornerRadius = 12f * density

        items.forEachIndexed { index, image ->
            val url = TmdbClient.imageUrl(image.filePath, size = "w500") ?: return@forEachIndexed
            val card = MaterialCardView(this).apply {
                radius = cornerRadius
                cardElevation = 2f * density
                strokeWidth = 0
                layoutParams = LinearLayout.LayoutParams(cardWidth, cardHeight).apply {
                    if (index < items.lastIndex) {
                        marginEnd = spacingEnd
                    }
                }
            }
            val imageView = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.MATCH_PARENT,
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = getString(R.string.movie_gallery_item_description, movieTitle)
            }
            imageView.load(url) {
                crossfade(true)
            }
            imageView.setOnClickListener(
                fullscreenClick(
                    TmdbClient.imageUrl(image.filePath, size = ORIGINAL_SIZE),
                    imageView.contentDescription,
                ),
            )
            card.addView(imageView)
            galleryContainer.addView(card)
        }
    }

    private fun fullscreenClick(url: String?, description: CharSequence?): View.OnClickListener =
        View.OnClickListener {
            url ?: return@OnClickListener
            startActivity(FullscreenImageActivity.createIntent(this, url, description?.toString()))
        }

    private fun showError(message: String) {
        progressBar.isVisible = false
        errorContainer.isVisible = true
        movieScroll.isVisible = false
        errorText.text = getString(R.string.movie_error, message)
    }

    companion object {
        private const val EXTRA_MOVIE_ID = "extra_movie_id"
        private const val EXTRA_MOVIE_TITLE = "extra_movie_title"
        private const val EXTRA_TRAKT_ID = "extra_trakt_id"
        private const val INVALID_MOVIE_ID = -1
        private const val APPEND_IMAGES = "images"
        private const val LANGUAGE_EN_US = "en-US"
        private const val INCLUDE_IMAGE_LANGUAGE = "en-US,null"
        private const val MAX_GALLERY_ITEMS = 10
        private const val ORIGINAL_SIZE = "original"
        private val EMBED_PATHS = setOf("embed", "v", "shorts")
        private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")

        fun createIntent(
            context: Context,
            movieId: Int,
            movieTitle: String? = null,
            traktId: Int? = null,
        ): Intent =
            Intent(context, MovieDetailActivity::class.java).apply {
                putExtra(EXTRA_MOVIE_ID, movieId)
                putExtra(EXTRA_MOVIE_TITLE, movieTitle)
                traktId?.let { putExtra(EXTRA_TRAKT_ID, it) }
            }
    }
}
