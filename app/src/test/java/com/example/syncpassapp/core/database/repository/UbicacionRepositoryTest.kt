package com.example.syncpassapp.core.database.repository

import com.example.syncpassapp.core.common.location.Coordenada
import com.example.syncpassapp.core.common.location.ResultadoUbicacion
import com.example.syncpassapp.core.datasource.local.UbicacionLocalDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class UbicacionRepositoryTest {

    private class FakeUbicacionLocalDataSource(var resultado: ResultadoUbicacion) : UbicacionLocalDataSource {
        var llamadas = 0
        override suspend fun obtenerUbicacionActual(): ResultadoUbicacion {
            llamadas++
            return resultado
        }
    }

    @Test
    fun `entrega el fix del datasource`() = runTest {
        val fix = ResultadoUbicacion.Obtenida(Coordenada(-33.45, -70.66, 12f))
        val local = FakeUbicacionLocalDataSource(fix)

        assertEquals(fix, UbicacionRepositoryImpl(local).obtenerUbicacionActual())
        assertEquals(1, local.llamadas)
    }

    @Test
    fun `entrega los motivos sin ubicacion sin transformarlos`() = runTest {
        val local = FakeUbicacionLocalDataSource(ResultadoUbicacion.SinPermiso)
        val repository = UbicacionRepositoryImpl(local)

        assertEquals(ResultadoUbicacion.SinPermiso, repository.obtenerUbicacionActual())
        local.resultado = ResultadoUbicacion.ServiciosDesactivados
        assertEquals(ResultadoUbicacion.ServiciosDesactivados, repository.obtenerUbicacionActual())
        local.resultado = ResultadoUbicacion.NoDisponible
        assertEquals(ResultadoUbicacion.NoDisponible, repository.obtenerUbicacionActual())
    }
}
