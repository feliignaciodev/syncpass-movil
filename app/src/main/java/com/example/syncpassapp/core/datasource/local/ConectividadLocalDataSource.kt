package com.example.syncpassapp.core.datasource.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.core.content.ContextCompat
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Datasource del estado de la red del teléfono. Es la única clase que toca `ConnectivityManager`.
 *
 * Es una interfaz (como [UbicacionLocalDataSource]) porque la implementación real necesita el
 * sistema Android: en las pruebas JVM se reemplaza por un fake.
 */
interface ConectividadLocalDataSource {
    /** Emite cada vez que el teléfono obtiene una red con internet validado. */
    fun redDisponible(): Flow<Unit>
}

/**
 * Implementación con `ConnectivityManager.registerNetworkCallback` (API nativa de Android).
 * El callback se registra al empezar a recolectar el flujo y se quita al cancelarlo.
 */
@Singleton
class AndroidConectividadLocalDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) : ConectividadLocalDataSource {

    override fun redDisponible(): Flow<Unit> = callbackFlow {
        val connectivityManager = ContextCompat.getSystemService(context, ConnectivityManager::class.java)
        if (connectivityManager == null) {
            close()
            return@callbackFlow
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            .build()

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(Unit)
            }
        }

        connectivityManager.registerNetworkCallback(request, callback)
        awaitClose { connectivityManager.unregisterNetworkCallback(callback) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ConectividadDataSourceModule {

    @Binds
    @Singleton
    abstract fun bindConectividadLocalDataSource(
        impl: AndroidConectividadLocalDataSource
    ): ConectividadLocalDataSource
}
