package com.example.syncpassapp.core.datasource.local

import android.content.Context
import com.example.syncpassapp.feature.notificaciones.NotificationService
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Datasource de las notificaciones push (ntfy): arranca o detiene el servicio en primer
 * plano [NotificationService], que necesita un `Context`. Es la única clase que lo hace.
 *
 * Es una interfaz (como [UbicacionLocalDataSource]) porque la implementación real necesita el
 * sistema Android: en las pruebas JVM se reemplaza por un fake.
 */
interface NotificacionesLocalDataSource {
    fun iniciarEscucha(email: String)

    fun detenerEscucha()
}

@Singleton
class AndroidNotificacionesLocalDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) : NotificacionesLocalDataSource {

    override fun iniciarEscucha(email: String) = NotificationService.start(context, email)

    override fun detenerEscucha() = NotificationService.stop(context)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class NotificacionesDataSourceModule {

    @Binds
    @Singleton
    abstract fun bindNotificacionesLocalDataSource(
        impl: AndroidNotificacionesLocalDataSource
    ): NotificacionesLocalDataSource
}
