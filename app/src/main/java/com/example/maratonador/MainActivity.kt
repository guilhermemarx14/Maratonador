package com.example.maratonador

import android.os.Bundle
import android.widget.LinearLayout
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.example.maratonador.data.watched.WatchedMoviesStore
import com.example.maratonador.ui.media.MediaTabsFragment
import com.example.maratonador.ui.stats.StatsFragment
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        lifecycleScope.launch { WatchedMoviesStore.refresh(this@MainActivity) }

        val viewPager = findViewById<ViewPager2>(R.id.view_pager)
        viewPager.isUserInputEnabled = false
        viewPager.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount(): Int = 3
            override fun createFragment(position: Int): Fragment =
                if (position == 2) StatsFragment() else MediaTabsFragment.newInstance(shows = position == 1)
        }

        if (savedInstanceState == null) {
            viewPager.setCurrentItem(1, false)
        }

        val tabLayout = findViewById<TabLayout>(R.id.tab_layout)
        TabLayoutMediator(tabLayout, viewPager) { tab, position ->
            when (position) {
                0 -> tab.setText(R.string.tab_movies)
                1 -> tab.setText(R.string.tab_series)
                else -> {
                    tab.setText(R.string.tab_stats)
                    tab.contentDescription = getString(R.string.tab_stats_description)
                }
            }
        }.attach()

        tabLayout.getTabAt(STATS_POSITION)?.view?.let { statsTab ->
            val density = resources.displayMetrics.density
            statsTab.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.MATCH_PARENT,
                0f,
            )
            val horizontal = (STATS_TAB_PADDING_DP * density).toInt()
            statsTab.setPadding(horizontal, statsTab.paddingTop, horizontal, statsTab.paddingBottom)
            statsTab.minimumWidth = 0
        }
    }

    private companion object {
        const val STATS_POSITION = 2
        const val STATS_TAB_PADDING_DP = 14f
    }
}
