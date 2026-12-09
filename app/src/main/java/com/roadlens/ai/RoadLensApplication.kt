package com.roadlens.ai

import android.app.Application
import com.roadlens.ai.di.AppContainer

class RoadLensApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
