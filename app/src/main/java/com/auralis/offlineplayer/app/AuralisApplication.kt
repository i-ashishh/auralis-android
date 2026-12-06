package com.auralis.offlineplayer.app

import android.app.Application

class AuralisApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
