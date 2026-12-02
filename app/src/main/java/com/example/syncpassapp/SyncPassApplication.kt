package com.example.syncpassapp

import android.app.Application
import com.example.syncpassapp.core.database.repository.ConectividadRepository
import com.example.syncpassapp.core.database.repository.SyncRepository
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * App base: además de Hilt registra el reintento automático de sincronización.
 *
 * Cuando el dispositivo recupera una red con internet validado, se vuelven a
 * enviar los registros pendientes. El botón de la pantalla Perfil sigue
 * disponible como mecanismo manual explícito exigido por la rúbrica.
 *
 * La red se observa con [ConectividadRepository] (el `ConnectivityManager` vive en
 * `core/datasource/local/ConectividadLocalDataSource`) y la subida la hace [SyncRepository].
 */
@HiltAndroidApp
class SyncPassApplication : Application() {

    @Inject
    lateinit var syncRepository: SyncRepository

    @Inject
    lateinit var conectividadRepository: ConectividadRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            syncRepository.sincronizarCadaVezQueVuelvaLaRed(conectividadRepository.redDisponible())
        }
    }
}
