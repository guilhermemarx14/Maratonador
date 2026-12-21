package com.example.maratonador.ui.lists

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.R
import com.example.maratonador.data.auth.TraktAuthRepository
import com.example.maratonador.data.model.CollectionPart
import com.example.maratonador.data.model.TraktList
import com.example.maratonador.data.model.toSyncRequest
import com.example.maratonador.data.remote.TraktClient
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class ListPickerDialog(
    private val context: Context,
    private val scope: CoroutineScope,
    private val part: CollectionPart,
) {

    class Row(val list: TraktList, var checked: Boolean)

    private val auth = TraktAuthRepository(context.applicationContext)
    private val adapter = PickerAdapter { row, checked -> toggle(row, checked) }

    private lateinit var progress: ProgressBar
    private lateinit var emptyText: TextView
    private lateinit var recycler: RecyclerView

    fun show() {
        val content = LayoutInflater.from(context).inflate(R.layout.dialog_pick_list, null)
        progress = content.findViewById(R.id.picker_progress)
        emptyText = content.findViewById(R.id.picker_empty)
        recycler = content.findViewById(R.id.picker_recycler)
        recycler.layoutManager = LinearLayoutManager(context)
        recycler.adapter = adapter

        content.findViewById<View>(R.id.picker_new_list).setOnClickListener {
            NewListDialog.show(context, scope) { created ->
                scope.launch {
                    val id = listId(created)
                    val token = auth.validAccessToken()
                    if (id != null && token != null) {
                        runCatching { TraktClient.api.addToList("Bearer $token", id, body()) }
                    }
                    load()
                }
            }
        }

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.list_picker_title)
            .setView(content)
            .setNegativeButton(R.string.list_picker_close, null)
            .show()
        load()
    }

    private fun load() {
        progress.isVisible = true
        emptyText.isVisible = false
        recycler.isVisible = false
        scope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                showMessage(context.getString(R.string.action_sign_in_required))
                return@launch
            }
            try {
                val bearer = "Bearer $token"
                val rows = coroutineScope {
                    TraktClient.api.getMyLists(bearer).map { list ->
                        async { Row(list, containsMovie(bearer, list)) }
                    }.awaitAll()
                }
                if (rows.isEmpty()) {
                    showMessage(context.getString(R.string.list_picker_empty))
                } else {
                    showRows(rows)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                showMessage(
                    context.getString(
                        R.string.lists_error,
                        error.localizedMessage ?: error.javaClass.simpleName,
                    ),
                )
            }
        }
    }

    private suspend fun containsMovie(bearer: String, list: TraktList): Boolean {
        val id = listId(list) ?: return false
        return try {
            val type = if (part.isShow) "shows" else "movies"
            TraktClient.api.getListItemsByType(bearer, id, type).any {
                (if (part.isShow) it.show else it.movie)?.ids?.tmdb == part.id
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            false
        }
    }

    private fun toggle(row: Row, checked: Boolean) {
        val id = listId(row.list) ?: return
        row.checked = checked
        scope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                revert(row, checked)
                toast(context.getString(R.string.action_sign_in_required))
                return@launch
            }
            try {
                if (checked) {
                    TraktClient.api.addToList("Bearer $token", id, body())
                    toast(context.getString(R.string.list_picker_added, row.list.name))
                } else {
                    TraktClient.api.removeFromList("Bearer $token", id, body())
                    toast(context.getString(R.string.list_picker_removed, row.list.name))
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                revert(row, checked)
                toast(
                    context.getString(
                        R.string.action_failed,
                        error.localizedMessage ?: error.javaClass.simpleName,
                    ),
                )
            }
        }
    }

    private fun revert(row: Row, attempted: Boolean) {
        row.checked = !attempted
        adapter.notifyDataSetChanged()
    }

    private fun body() = part.toSyncRequest()

    private fun listId(list: TraktList): String? = list.ids?.slug ?: list.ids?.trakt?.toString()

    private fun showRows(rows: List<Row>) {
        progress.isVisible = false
        emptyText.isVisible = false
        recycler.isVisible = true
        val maxHeight = (MAX_VISIBLE_ROWS * ROW_HEIGHT_DP * context.resources.displayMetrics.density).toInt()
        recycler.layoutParams = recycler.layoutParams.apply {
            height = if (rows.size > MAX_VISIBLE_ROWS) maxHeight else ViewGroup.LayoutParams.WRAP_CONTENT
        }
        adapter.rows = rows
        adapter.notifyDataSetChanged()
    }

    private fun showMessage(message: String) {
        progress.isVisible = false
        recycler.isVisible = false
        emptyText.isVisible = true
        emptyText.text = message
    }

    private fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    private class PickerAdapter(
        private val onToggle: (Row, Boolean) -> Unit,
    ) : RecyclerView.Adapter<PickerAdapter.ViewHolder>() {

        var rows: List<Row> = emptyList()

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_list_picker, parent, false)
            return ViewHolder(view as MaterialCheckBox)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val row = rows[position]
            val box = holder.checkBox
            box.setOnCheckedChangeListener(null)
            box.text = box.resources.getQuantityString(
                R.plurals.list_picker_row,
                row.list.itemCount,
                row.list.name,
                row.list.itemCount,
            )
            box.isChecked = row.checked
            box.setOnCheckedChangeListener { _, isChecked -> onToggle(row, isChecked) }
        }

        override fun getItemCount(): Int = rows.size

        class ViewHolder(val checkBox: MaterialCheckBox) : RecyclerView.ViewHolder(checkBox)
    }

    private companion object {
        const val MAX_VISIBLE_ROWS = 5
        const val ROW_HEIGHT_DP = 52
    }
}
