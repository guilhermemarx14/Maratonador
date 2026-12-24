package com.example.maratonador.ui.lists

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.ListDetailActivity
import com.example.maratonador.R
import com.example.maratonador.data.auth.TraktAuthRepository
import com.example.maratonador.data.model.TraktCreateListRequest
import com.example.maratonador.data.model.TraktList
import com.example.maratonador.data.remote.TraktClient
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class ListsFragment : Fragment(R.layout.fragment_lists) {

    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var recyclerView: RecyclerView

    private val adapter = ListsAdapter(
        onListClick = { list ->
            val id = list.ids?.slug ?: list.ids?.trakt?.toString()
            if (id != null) {
                startActivity(ListDetailActivity.createIntent(requireContext(), id, list.name))
            }
        },
        onMenuClick = { list, anchor -> showListMenu(list, anchor) },
    )
    private val auth by lazy { TraktAuthRepository(requireContext().applicationContext) }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        progressBar = view.findViewById(R.id.progress_bar)
        errorContainer = view.findViewById(R.id.error_container)
        errorText = view.findViewById(R.id.tv_error)
        recyclerView = view.findViewById(R.id.rv_trending)

        recyclerView.updatePadding(bottom = (88 * resources.displayMetrics.density).toInt())
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = adapter

        view.findViewById<Button>(R.id.btn_retry).setOnClickListener { load() }
        view.findViewById<FloatingActionButton>(R.id.fab_new_list).setOnClickListener { showNewListDialog() }
        load()
    }

    private var skipNextResume = true

    override fun onResume() {
        super.onResume()
        if (skipNextResume) {
            skipNextResume = false
        } else {
            load(silent = true)
        }
    }

    private fun load(silent: Boolean = false) {
        if (!silent) {
            progressBar.isVisible = true
            errorContainer.isVisible = false
            recyclerView.isVisible = false
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                if (!silent) showMessage(getString(R.string.lists_sign_in_required))
                return@launch
            }
            runCatching {
                TraktClient.api.getMyLists("Bearer $token")
            }.onSuccess { lists ->
                if (lists.isEmpty()) {
                    showMessage(getString(R.string.lists_empty))
                } else {
                    showLists(lists)
                }
            }.onFailure { throwable ->
                if (silent) return@onFailure
                showMessage(
                    getString(
                        R.string.lists_error,
                        throwable.localizedMessage ?: throwable.javaClass.simpleName,
                    ),
                )
            }
        }
    }

    private fun showNewListDialog() {
        NewListDialog.show(requireContext(), viewLifecycleOwner.lifecycleScope) { load(silent = true) }
    }

    private fun showListMenu(list: TraktList, anchor: View) {
        PopupMenu(requireContext(), anchor).apply {
            menu.add(0, MENU_DELETE, 0, R.string.menu_delete_list)
            setOnMenuItemClickListener { item ->
                if (item.itemId == MENU_DELETE) confirmDelete(list)
                true
            }
            show()
        }
    }

    private fun confirmDelete(list: TraktList) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.list_delete_title)
            .setMessage(getString(R.string.list_delete_message, list.name))
            .setNegativeButton(R.string.lists_cancel, null)
            .setPositiveButton(R.string.list_delete_confirm) { _, _ -> deleteList(list) }
            .show()
    }

    private fun deleteList(list: TraktList) {
        val id = list.ids?.trakt?.toString() ?: list.ids?.slug
        if (id == null) {
            toast(getString(R.string.action_failed, "missing list id"))
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                toast(getString(R.string.action_sign_in_required))
                return@launch
            }
            try {
                TraktClient.api.deleteList("Bearer $token", id)
                toast(getString(R.string.list_deleted))
                val remaining = adapter.currentList.filterNot { it === list }
                if (remaining.isEmpty()) showMessage(getString(R.string.lists_empty)) else adapter.submitList(remaining)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                toast(getString(R.string.action_failed, error.localizedMessage ?: error.javaClass.simpleName))
            }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    private fun showLists(lists: List<TraktList>) {
        progressBar.isVisible = false
        errorContainer.isVisible = false
        recyclerView.isVisible = true
        adapter.submitList(lists)
    }

    private fun showMessage(message: String) {
        progressBar.isVisible = false
        errorContainer.isVisible = true
        recyclerView.isVisible = false
        errorText.text = message
    }

    private companion object {
        const val MENU_DELETE = 1
    }
}
