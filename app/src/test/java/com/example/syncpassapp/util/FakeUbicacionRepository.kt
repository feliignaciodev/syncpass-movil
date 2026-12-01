package com.example.syncpassapp.util

import com.example.syncpassapp.core.common.location.Coordenada
import com.example.syncpassapp.core.common.location.ResultadoUbicacion
import com.example.syncpassapp.core.database.repository.UbicacionRepository
import kotlinx.coroutines.CompletableDeferred

/**
 * Ubicación en memoria para tests: devuelve [resultado] (por defecto sin fix) o, si se
 * asigna [pendiente], queda esperando hasta que el test lo complete.
 */
class FakeUbicacionRepository(
    var resultado: ResultadoUbicacion = ResultadoUbicacion.NoDisponible
) : UbicacionRepository {

    var pendiente: CompletableDeferred<ResultadoUbicacion>? = null

    var llamadas: Int = 0
        private set

    override suspend fun obtenerUbicacionActual(): ResultadoUbicacion {
        llamadas++
        return pendiente?.await() ?: resultado
    }

    companion object {
        fun fix(latitud: Double, longitud: Double, precisionMetros: Float? = 8f) =
            ResultadoUbicacion.Obtenida(Coordenada(latitud, longitud, precisionMetros))
    }
}
