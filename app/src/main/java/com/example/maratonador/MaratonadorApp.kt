package com.example.maratonador

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.example.maratonador.data.hidden.DroppedShowsStore
import com.example.maratonador.data.hidden.HiddenShowsStore

class MaratonadorApp : Application() {

    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        HiddenShowsStore.store.init(this)
        DroppedShowsStore.store.init(this)
    }
}
