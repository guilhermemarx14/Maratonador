package com.example.maratonador

import android.os.Bundle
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
        viewPager.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount(): Int = 2
            override fun createFragment(position: Int): Fragment =
                MediaTabsFragment.newInstance(shows = position == 1)
        }

        if (savedInstanceState == null) {
            viewPager.setCurrentItem(1, false)
        }

        TabLayoutMediator(findViewById<TabLayout>(R.id.tab_layout), viewPager) { tab, position ->
            tab.setText(if (position == 0) R.string.tab_movies else R.string.tab_series)
        }.attach()
    }
}
