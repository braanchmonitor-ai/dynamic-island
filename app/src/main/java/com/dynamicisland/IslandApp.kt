package com.dynamicisland

import android.app.Application
import com.dynamicisland.settings.SettingsStore

class IslandApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SettingsStore.init(this)
    }
}
