package com.mohamedbenzraidi.proconnect

import android.app.Application
import androidx.lifecycle.viewmodel.CreationExtras
import com.mohamedbenzraidi.proconnect.push.PushNotifications
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY

class ProConnectApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        PushNotifications.createChannels(this)
    }
}

/** Accès au conteneur depuis les fabriques de ViewModel. */
val CreationExtras.appContainer: AppContainer
    get() = (this[APPLICATION_KEY] as ProConnectApplication).container
