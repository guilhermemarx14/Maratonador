package com.example.maratonador

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class MaratonadorApp : Application() {

    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
    }
}
