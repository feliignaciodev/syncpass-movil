package com.example.syncpassapp.core.database.repository

import com.example.syncpassapp.core.datasource.local.NotificacionesLocalDataSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Suscripción del usuario a las notificaciones remotas (ntfy).
 *
 * Los ViewModels piden "activar para este usuario" o "desactivar" a este repositorio;
 * el detalle de Android (el servicio en primer plano, que necesita un Context) queda en
 * [NotificacionesLocalDataSource]. Así ningún ViewModel ni repositorio recibe un Context
 * y en las pruebas se usa un fake.
 */
interface NotificacionesRepository {
    /** Empieza a escuchar los temas del usuario (los suyos y los generales). */
    fun activarPara(email: String?)

    /** Deja de escuchar (al cerrar sesión o si la sesión ya no es válida). */
    fun desactivar()
}

@Singleton
class NotificacionesRepositoryImpl @Inject constructor(
    private val local: NotificacionesLocalDataSource
) : NotificacionesRepository {

    /** Sin correo no hay tema que escuchar: no se arranca el servicio. */
    override fun activarPara(email: String?) {
        if (!email.isNullOrBlank()) local.iniciarEscucha(email)
    }

    override fun desactivar() = local.detenerEscucha()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class NotificacionesModule {

    @Binds
    @Singleton
    abstract fun bindNotificacionesRepository(impl: NotificacionesRepositoryImpl): NotificacionesRepository
}
