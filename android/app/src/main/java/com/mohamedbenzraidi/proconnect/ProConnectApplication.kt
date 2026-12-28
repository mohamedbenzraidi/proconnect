package com.mohamedbenzraidi.proconnect

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.mohamedbenzraidi.proconnect.data.remote.AuthInterceptor
import okhttp3.OkHttpClient
import android.app.Application
import androidx.lifecycle.viewmodel.CreationExtras
import com.mohamedbenzraidi.proconnect.push.PushNotifications
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY

class ProConnectApplication : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        PushNotifications.createChannels(this)
    }

    /** Les photos demandent d'être connecté. Pas de cache sur disque : une photo changée ou retirée ne survit pas au redémarrage. */
    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components {
            add(OkHttpNetworkFetcherFactory(callFactory = {
                OkHttpClient.Builder().addInterceptor(AuthInterceptor(container.sessionStore)).build()
            }))
        }
        .diskCache(null)
        .build()
}

/** Accès au conteneur depuis les fabriques de ViewModel. */
val CreationExtras.appContainer: AppContainer
    get() = (this[APPLICATION_KEY] as ProConnectApplication).container
