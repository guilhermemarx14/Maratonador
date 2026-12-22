package com.example.maratonador.data.hidden

import android.content.Context
import com.example.maratonador.data.model.CollectionPart
import com.example.maratonador.data.model.TraktHiddenItem
import com.example.maratonador.data.model.TraktSyncIds
import com.example.maratonador.data.model.TraktSyncItem
import com.example.maratonador.data.model.TraktSyncRequest
import com.example.maratonador.data.model.toHiddenPart
import com.example.maratonador.data.remote.TraktClient
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException

data class LocalShow(
    val part: CollectionPart,
    val traktId: Int?,
    val pending: Boolean = false,
)

private data class LocalShowSnapshot(
    val shows: List<LocalShow> = emptyList(),
    val removals: List<Int> = emptyList(),
)

class LocalShowStore(private val prefsName: String) {

    private val gson = Gson()
    private var appContext: Context? = null
    private var shows: List<LocalShow> = emptyList()
    private var removals: Set<Int> = emptySet()

    @Synchronized
    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        val json = prefs()?.getString(KEY_SNAPSHOT, null) ?: return
        val snapshot = runCatching { gson.fromJson(json, LocalShowSnapshot::class.java) }.getOrNull() ?: return
        shows = snapshot.shows.orEmpty().map { it.withoutOverview() }
        removals = snapshot.removals.orEmpty().toSet()
    }

    @Synchronized
    fun all(): List<LocalShow> = shows

    @Synchronized
    fun traktIds(): Set<Int> = shows.mapNotNull { it.traktId }.toSet()

    @Synchronized
    fun pendingAdds(): List<LocalShow> = shows.filter { it.pending && it.traktId != null }

    @Synchronized
    fun pendingRemovals(): Set<Int> = removals

    @Synchronized
    fun add(show: LocalShow) {
        shows = listOf(show.withoutOverview()) + shows.filterNot { it.part.id == show.part.id }
        show.traktId?.let { removals = removals - it }
        persist()
    }

    @Synchronized
    fun remove(partId: Int) {
        val removed = shows.firstOrNull { it.part.id == partId } ?: return
        shows = shows.filterNot { it.part.id == partId }
        removed.traktId?.let { removals = removals + it }
        persist()
    }

    @Synchronized
    fun markSynced(partIds: Collection<Int>) {
        shows = shows.map { if (it.part.id in partIds) it.copy(pending = false) else it }
        persist()
    }

    @Synchronized
    fun clearRemovals(traktIds: Collection<Int>) {
        removals = removals - traktIds.toSet()
        persist()
    }

    @Synchronized
    fun replace(newShows: List<LocalShow>) {
        shows = newShows
        persist()
    }

    @Synchronized
    fun updateParts(parts: List<CollectionPart>) {
        val byId = parts.associateBy { it.id }
        shows = shows.map { show -> byId[show.part.id]?.let { show.copy(part = it) } ?: show }
        persist()
    }

    private fun persist() {
        val snapshot = LocalShowSnapshot(shows, removals.toList())
        prefs()?.edit()?.putString(KEY_SNAPSHOT, gson.toJson(snapshot))?.apply()
    }

    private fun prefs() = appContext?.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    private companion object {
        const val KEY_SNAPSHOT = "snapshot"
    }
}

object HiddenShowsStore {
    val store = LocalShowStore("local_hidden_shows")
}

object DroppedShowsStore {
    val store = LocalShowStore("local_dropped_shows")
}

suspend fun LocalShowStore.pushPending(
    add: suspend (TraktSyncRequest) -> Unit,
    remove: suspend (TraktSyncRequest) -> Unit,
) {
    val removals = pendingRemovals()
    if (removals.isNotEmpty()) {
        if (attempt { remove(removals.toRequest()) }) clearRemovals(removals)
    }
    val adds = pendingAdds()
    if (adds.isNotEmpty()) {
        val ids = adds.mapNotNull { it.traktId }
        if (attempt { add(ids.toRequest()) }) markSynced(adds.map { it.part.id })
    }
}

suspend fun LocalShowStore.sync(
    add: suspend (TraktSyncRequest) -> Unit,
    remove: suspend (TraktSyncRequest) -> Unit,
    fetch: suspend () -> List<TraktHiddenItem>,
): List<LocalShow> {
    pushPending(add, remove)
    val stillRemoved = pendingRemovals()
    val remote = fetch()
        .mapNotNull { it.toHiddenPart() }
        .filter { (_, traktId) -> traktId == null || traktId !in stillRemoved }
        .map { (part, traktId) ->
            val existing = all().firstOrNull { it.part.id == part.id }
            LocalShow(
                part = part.copy(
                    overview = null,
                    watchedCount = existing?.part?.watchedCount,
                    totalCount = existing?.part?.totalCount,
                ),
                traktId = traktId,
            )
        }
    val remoteIds = remote.map { it.part.id }.toSet()
    val localOnly = all().filter { it.pending && it.part.id !in remoteIds }
    val merged = remote + localOnly
    replace(merged)
    return merged
}

private fun Collection<Int>.toRequest() =
    TraktSyncRequest(shows = map { TraktSyncItem(TraktSyncIds(trakt = it)) })

private suspend fun attempt(block: suspend () -> Unit): Boolean =
    try {
        block()
        true
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        false
    }

suspend fun HiddenShowsStore.sync(bearer: String): List<LocalShow> =
    store.sync(
        add = { TraktClient.api.hideFromProgress(bearer, it) },
        remove = { TraktClient.api.unhideFromProgress(bearer, it) },
        fetch = { TraktClient.api.getHiddenProgress(bearer, extended = "full") },
    )

suspend fun DroppedShowsStore.sync(bearer: String): List<LocalShow> =
    store.sync(
        add = { TraktClient.api.dropShow(bearer, it) },
        remove = { TraktClient.api.undropShow(bearer, it) },
        fetch = { TraktClient.api.getDropped(bearer, extended = "full") },
    )

suspend fun HiddenShowsStore.push(bearer: String) =
    store.pushPending(
        add = { TraktClient.api.hideFromProgress(bearer, it) },
        remove = { TraktClient.api.unhideFromProgress(bearer, it) },
    )

suspend fun DroppedShowsStore.push(bearer: String) =
    store.pushPending(
        add = { TraktClient.api.dropShow(bearer, it) },
        remove = { TraktClient.api.undropShow(bearer, it) },
    )

private fun LocalShow.withoutOverview() = if (part.overview == null) this else copy(part = part.copy(overview = null))
