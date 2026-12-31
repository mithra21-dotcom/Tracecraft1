package com.tracecraft.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.tracecraft.app.core.di.AppContainer
import com.tracecraft.app.feature.notifications.service.TracecraftNotificationChannel

class TracecraftApplication : Application() {
    val appContainer: AppContainer by lazy { AppContainer(applicationContext) }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                TracecraftNotificationChannel.ID,
                TracecraftNotificationChannel.NAME,
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }
}
