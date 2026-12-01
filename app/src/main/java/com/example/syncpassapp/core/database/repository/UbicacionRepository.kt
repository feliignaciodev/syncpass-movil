package com.example.syncpassapp.core.database.repository

import com.example.syncpassapp.core.common.location.ResultadoUbicacion
import com.example.syncpassapp.core.datasource.local.UbicacionLocalDataSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Acceso a la ubicación real del teléfono para validar asistencias.
 *
 * Los ViewModels dependen de esta interfaz (nunca de `Context`); en las pruebas se usa un fake
 * que devuelve un fix o la ausencia de ubicación.
 */
interface UbicacionRepository {
    /** Ubicación actual o el motivo por el que no se pudo obtener (sin permiso, GPS apagado, timeout). */
    suspend fun obtenerUbicacionActual(): ResultadoUbicacion
}

@Singleton
class UbicacionRepositoryImpl @Inject constructor(
    private val local: UbicacionLocalDataSource
) : UbicacionRepository {

    override suspend fun obtenerUbicacionActual(): ResultadoUbicacion = local.obtenerUbicacionActual()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class UbicacionRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindUbicacionRepository(impl: UbicacionRepositoryImpl): UbicacionRepository
}
