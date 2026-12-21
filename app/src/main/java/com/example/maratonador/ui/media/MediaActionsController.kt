package com.example.maratonador.ui.media

import android.content.Context
import android.view.View
import android.widget.PopupMenu
import android.widget.Toast
import com.example.maratonador.R
import com.example.maratonador.data.auth.TraktAuthRepository
import com.example.maratonador.data.model.CollectionPart
import com.example.maratonador.data.model.TraktSyncRequest
import com.example.maratonador.data.model.toSyncRequest
import com.example.maratonador.data.remote.TraktClient
import com.example.maratonador.data.watched.WatchedMoviesStore
import com.example.maratonador.ui.lists.ListPickerDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class MediaActionsController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onWatchlistChanged: (CollectionPart, Boolean) -> Unit = { _, _ -> },
    private val onWatched: (CollectionPart) -> Unit = {},
    private val onHide: ((CollectionPart) -> Unit)? = null,
    private val onUnhide: ((CollectionPart) -> Unit)? = null,
    private val shows: Boolean = false,
) {

    private val auth = TraktAuthRepository(context.applicationContext)

    val watchlistTmdbIds = mutableSetOf<Int>()

    suspend fun refreshWatchlist() {
        val token = auth.validAccessToken() ?: return
        try {
            val bearer = "Bearer $token"
            val ids = if (shows) {
                TraktClient.api.getShowWatchlist(bearer, extended = null).mapNotNull { it.show?.ids?.tmdb }
            } else {
                TraktClient.api.getMovieWatchlist(bearer, extended = null).mapNotNull { it.movie?.ids?.tmdb }
            }
            watchlistTmdbIds.clear()
            watchlistTmdbIds.addAll(ids)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
        }
    }

    fun show(anchor: View, part: CollectionPart) {
        val inWatchlist = part.id in watchlistTmdbIds
        PopupMenu(anchor.context, anchor).apply {
            if (!part.isShow) menu.add(0, MENU_WATCHED, 0, R.string.menu_mark_watched)
            menu.add(
                0,
                MENU_WATCHLIST,
                1,
                if (inWatchlist) R.string.menu_remove_watchlist else R.string.menu_add_watchlist,
            )
            menu.add(0, MENU_LISTS, 2, R.string.menu_manage_lists)
            if (onHide != null) menu.add(0, MENU_HIDE, 3, R.string.menu_hide)
            if (onUnhide != null) menu.add(0, MENU_HIDE, 3, R.string.menu_unhide)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    MENU_HIDE -> {
                        if (onUnhide != null) {
                            onUnhide.invoke(part)
                            toast(context.getString(R.string.action_unhidden))
                        } else {
                            onHide?.invoke(part)
                            toast(context.getString(R.string.action_hidden))
                        }
                    }
                    MENU_LISTS -> ListPickerDialog(context, scope, part).show()
                    MENU_WATCHED -> markWatched(part)
                    MENU_WATCHLIST -> if (inWatchlist) removeFromWatchlist(part) else addToWatchlist(part)
                }
                true
            }
            show()
        }
    }

    private fun markWatched(part: CollectionPart) {
        perform(R.string.action_marked_watched) { token, body ->
            TraktClient.api.addToHistory(token, body)
            WatchedMoviesStore.add(part.id)
            onWatched(part)
        }(part)
    }

    private fun addToWatchlist(part: CollectionPart) {
        perform(R.string.action_added_watchlist) { token, body ->
            TraktClient.api.addToWatchlist(token, body)
            watchlistTmdbIds.add(part.id)
            onWatchlistChanged(part, true)
        }(part)
    }

    private fun removeFromWatchlist(part: CollectionPart) {
        perform(R.string.action_removed_watchlist) { token, body ->
            TraktClient.api.removeFromWatchlist(token, body)
            watchlistTmdbIds.remove(part.id)
            onWatchlistChanged(part, false)
        }(part)
    }

    private fun perform(
        successMessage: Int,
        call: suspend (String, TraktSyncRequest) -> Unit,
    ): (CollectionPart) -> Unit = { part ->
        scope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                toast(context.getString(R.string.action_sign_in_required))
                return@launch
            }
            val body = part.toSyncRequest()
            try {
                call("Bearer $token", body)
                toast(context.getString(successMessage))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                toast(
                    context.getString(
                        R.string.action_failed,
                        error.localizedMessage ?: error.javaClass.simpleName,
                    ),
                )
            }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    private companion object {
        const val MENU_WATCHED = 1
        const val MENU_WATCHLIST = 2
        const val MENU_HIDE = 3
        const val MENU_LISTS = 4
    }
}
