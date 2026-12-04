package com.example.ai_assistive_navigation_app

import android.app.Application

class AssistiveApp : Application() {

    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
