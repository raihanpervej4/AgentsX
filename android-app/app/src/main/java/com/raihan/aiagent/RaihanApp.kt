package com.raihan.aiagent

import android.app.Application
import com.raihan.aiagent.core.AppContainer

class RaihanApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
