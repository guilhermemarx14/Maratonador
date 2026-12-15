package com.example.maratonador

import android.content.Context
import android.content.Intent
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
import coil.load
import com.example.maratonador.data.model.Movie
import com.example.maratonador.data.model.MovieCollection
import com.example.maratonador.data.model.MovieImage
import com.example.maratonador.data.remote.TmdbClient
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.card.MaterialCardView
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

    private var movieId: Int = INVALID_MOVIE_ID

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
                TmdbClient.api.getMovie(
                    movieId = id,
                    appendToResponse = APPEND_IMAGES,
                    language = LANGUAGE_EN_US,
                    includeImageLanguage = INCLUDE_IMAGE_LANGUAGE,
                )
            }.onSuccess { movie ->
                showMovie(movie)
            }.onFailure { throwable ->
                showError(throwable.localizedMessage ?: throwable.javaClass.simpleName)
            }
        }
    }

    private fun showLoading() {
        progressBar.isVisible = true
        errorContainer.isVisible = false
        movieScroll.isVisible = false
    }

    private fun showMovie(movie: Movie) {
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

        val posterPath = movie.images?.posters?.firstOrNull()?.filePath ?: movie.posterPath
        val posterUrl = TmdbClient.imageUrl(posterPath, size = "w342")
        posterImage.contentDescription = getString(R.string.movie_poster_description, movie.title)
        posterUrl?.let { url ->
            posterImage.load(url) {
                crossfade(true)
            }
        }

        val logoUrl = TmdbClient.imageUrl(movie.images?.logos?.firstOrNull()?.filePath, size = "w500")
        logoCard.isVisible = logoUrl != null
        logoImage.contentDescription = getString(R.string.movie_logo_description, movie.title)
        logoUrl?.let { url ->
            logoImage.load(url) {
                crossfade(true)
            }
        }

        titleText.text = movie.title
        taglineText.text = movie.tagline
        taglineText.isVisible = !movie.tagline.isNullOrBlank()

        metadataText.text = if (movie.runtime != null) {
            getString(R.string.movie_release_runtime_format, movie.releaseDate, movie.runtime)
        } else {
            getString(R.string.movie_release_only_format, movie.releaseDate)
        }

        ratingText.text = getString(R.string.movie_rating_format, movie.voteAverage, movie.voteCount)
        genresText.text = movie.genres.joinToString(separator = " • ") { it.name }
        genresText.isVisible = movie.genres.isNotEmpty()
        overviewText.text = movie.overview

        bindGallery(movie.title, movie.images?.backdrops.orEmpty())
        bindCollection(movie.belongsToCollection)
    }

    private fun bindCollection(collection: MovieCollection?) {
        val hasCollection = collection != null
        collectionHeader.isVisible = hasCollection
        collectionCard.isVisible = hasCollection
        if (collection == null) return

        collectionNameText.text = collection.name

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
            card.addView(imageView)
            galleryContainer.addView(card)
        }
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
        private const val INVALID_MOVIE_ID = -1
        private const val APPEND_IMAGES = "images"
        private const val LANGUAGE_EN_US = "en-US"
        private const val INCLUDE_IMAGE_LANGUAGE = "en-US,null"
        private const val MAX_GALLERY_ITEMS = 10

        fun createIntent(context: Context, movieId: Int, movieTitle: String? = null): Intent =
            Intent(context, MovieDetailActivity::class.java).apply {
                putExtra(EXTRA_MOVIE_ID, movieId)
                putExtra(EXTRA_MOVIE_TITLE, movieTitle)
            }
    }
}
