package com.example

import android.app.Application
import com.example.game.CrashReporter

class IronFrontApp : Application() {
    override fun onCreate() {
        CrashReporter.install(this)
        super.onCreate()
    }
}
