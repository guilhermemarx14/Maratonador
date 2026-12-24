package com.example.maratonador.ui.media

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.example.maratonador.R
import com.example.maratonador.ui.history.HistoryFragment
import com.example.maratonador.ui.lists.ListsFragment
import com.example.maratonador.ui.search.SearchFragment
import com.example.maratonador.ui.towatch.ToWatchFragment
import com.example.maratonador.ui.trending.TrendingFragment
import com.example.maratonador.ui.watchlist.WatchlistFragment
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator

class MediaTabsFragment : Fragment(R.layout.fragment_media_tabs) {

    private val isShows: Boolean
        get() = arguments?.getBoolean(ARG_SHOWS) == true

    private var mediator: TabLayoutMediator? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val viewPager = view.findViewById<ViewPager2>(R.id.sub_view_pager)
        viewPager.isUserInputEnabled = false
        viewPager.adapter = object : FragmentStateAdapter(childFragmentManager, viewLifecycleOwner.lifecycle) {
            override fun getItemCount(): Int = if (isShows) SHOW_TABS.size else SUB_TABS.size
            override fun createFragment(position: Int): Fragment =
                if (isShows) {
                    when (position) {
                        0 -> TrendingFragment.newInstance(isSeries = true)
                        1 -> WatchlistFragment.newInstance(shows = true)
                        2 -> ToWatchFragment()
                        3 -> HistoryFragment.newInstance(shows = true)
                        else -> SearchFragment.newInstance(shows = true)
                    }
                } else {
                    when (position) {
                        0 -> TrendingFragment.newInstance(isSeries = false)
                        1 -> WatchlistFragment.newInstance(shows = false)
                        2 -> HistoryFragment.newInstance(shows = false)
                        3 -> ListsFragment()
                        else -> SearchFragment.newInstance(shows = false)
                    }
                }
        }

        if (savedInstanceState == null) {
            viewPager.setCurrentItem(if (isShows) TO_WATCH_POSITION else WATCHLIST_POSITION, false)
        }

        val tabLayout = view.findViewById<TabLayout>(R.id.sub_tab_layout)
        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) = applyEmojiSize(tab, selected = true)
            override fun onTabUnselected(tab: TabLayout.Tab) = applyEmojiSize(tab, selected = false)
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })

        mediator = TabLayoutMediator(tabLayout, viewPager) { tab, position ->
            val tabView = LayoutInflater.from(requireContext()).inflate(R.layout.tab_sub, null)
            val tabs = if (isShows) SHOW_TABS else SUB_TABS
            tabView.findViewById<ImageView>(R.id.tab_emoji).setImageResource(tabs[position].first)
            tabView.findViewById<TextView>(R.id.tab_label).setText(tabs[position].second)
            tab.customView = tabView
        }.also { it.attach() }

        for (index in 0 until tabLayout.tabCount) {
            tabLayout.getTabAt(index)?.let { applyEmojiSize(it, it.isSelected) }
        }
    }

    private fun applyEmojiSize(tab: TabLayout.Tab, selected: Boolean) {
        val icon = tab.customView?.findViewById<ImageView>(R.id.tab_emoji) ?: return
        val padding = ((if (selected) SELECTED_ICON_PADDING_DP else UNSELECTED_ICON_PADDING_DP) *
            icon.resources.displayMetrics.density).toInt()
        icon.setPadding(padding, padding, padding, padding)
    }

    override fun onDestroyView() {
        mediator?.detach()
        mediator = null
        super.onDestroyView()
    }

    companion object {
        private const val ARG_SHOWS = "shows"

        fun newInstance(shows: Boolean) = MediaTabsFragment().apply {
            arguments = Bundle().apply { putBoolean(ARG_SHOWS, shows) }
        }

        private const val WATCHLIST_POSITION = 1
        private const val TO_WATCH_POSITION = 2
        private const val SELECTED_ICON_PADDING_DP = 4f
        private const val UNSELECTED_ICON_PADDING_DP = 10f

        private val SUB_TABS = listOf(
            R.drawable.ic_tab_trending to R.string.tab_trending,
            R.drawable.ic_tab_watchlist to R.string.tab_watchlist,
            R.drawable.ic_tab_history to R.string.tab_history,
            R.drawable.ic_tab_lists to R.string.tab_lists,
            R.drawable.ic_tab_search to R.string.tab_search,
        )

        private val SHOW_TABS = listOf(
            R.drawable.ic_tab_trending to R.string.tab_trending,
            R.drawable.ic_tab_watchlist to R.string.tab_watchlist,
            R.drawable.ic_tab_to_watch to R.string.tab_to_watch,
            R.drawable.ic_tab_history to R.string.tab_history,
            R.drawable.ic_tab_search to R.string.tab_search,
        )
    }
}
