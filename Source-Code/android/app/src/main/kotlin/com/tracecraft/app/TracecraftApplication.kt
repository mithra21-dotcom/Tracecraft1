package com.tracecraft.app

import android.app.Application
import com.tracecraft.app.core.di.AppContainer

class TracecraftApplication : Application() {
    val appContainer: AppContainer by lazy { AppContainer(applicationContext) }
}
