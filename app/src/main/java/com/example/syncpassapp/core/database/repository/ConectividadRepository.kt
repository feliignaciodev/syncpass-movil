package com.example.syncpassapp.core.database.repository

import com.example.syncpassapp.core.datasource.local.ConectividadLocalDataSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Estado de la red para la sincronización automática: quien lo use (la [android.app.Application])
 * nunca toca `ConnectivityManager`, solo este repositorio.
 */
interface ConectividadRepository {
    /** Emite cada vez que vuelve una red con internet validado. */
    fun redDisponible(): Flow<Unit>
}

@Singleton
class ConectividadRepositoryImpl @Inject constructor(
    private val local: ConectividadLocalDataSource
) : ConectividadRepository {

    override fun redDisponible(): Flow<Unit> = local.redDisponible()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ConectividadRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindConectividadRepository(impl: ConectividadRepositoryImpl): ConectividadRepository
}
