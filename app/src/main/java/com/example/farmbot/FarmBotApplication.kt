package com.example.farmbot

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner

// Created before any screen and kept while the app is running. Holds the AppContainer.
// It is named in AndroidManifest.xml (android:name).
class FarmBotApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // P7: when the whole app stops being visible, the vehicle stops.
        // ProcessLifecycleOwner does not react to turning the phone, unlike the Activity.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                container.robotRepository.stopVehicleIfMoving()
            }
        })
    }
}
