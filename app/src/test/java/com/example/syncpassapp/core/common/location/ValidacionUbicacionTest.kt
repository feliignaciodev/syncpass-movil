package com.example.syncpassapp.core.common.location

import com.example.syncpassapp.core.database.local.entities.EventoEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidacionUbicacionTest {

    /** Metros de un grado de arco con el radio terrestre usado (R·π/180). */
    private val metrosPorGrado = ValidacionUbicacion.RADIO_TIERRA_METROS * Math.PI / 180

    private fun evento(
        latitud: Double = -33.4489,
        longitud: Double = -70.6693,
        radioMetros: Int = 100
    ) = EventoEntity(
        id = 1L,
        proyectoId = 1L,
        nombre = "Evento",
        fechaHora = 0L,
        cuposMaximos = 10,
        quorumMinimo = 1,
        recinto = "Recinto",
        direccion = "Dirección",
        latitud = latitud,
        longitud = longitud,
        radioMetros = radioMetros
    )

    // --- Haversine ---

    @Test
    fun `misma coordenada esta a cero metros`() {
        assertEquals(0.0, ValidacionUbicacion.distanciaMetros(-33.4489, -70.6693, -33.4489, -70.6693), 1e-9)
    }

    @Test
    fun `un grado de latitud sobre un meridiano mide R por pi sobre 180`() {
        val d = ValidacionUbicacion.distanciaMetros(-33.0, -70.0, -34.0, -70.0)
        assertEquals(metrosPorGrado, d, 1e-6)
        assertEquals(111_194.93, d, 0.01)
    }

    @Test
    fun `un grado de longitud en el ecuador mide lo mismo que uno de latitud`() {
        assertEquals(metrosPorGrado, ValidacionUbicacion.distanciaMetros(0.0, 0.0, 0.0, 1.0), 1e-6)
    }

    @Test
    fun `cuarto de circunferencia y antipodas`() {
        val r = ValidacionUbicacion.RADIO_TIERRA_METROS
        assertEquals(Math.PI * r / 2, ValidacionUbicacion.distanciaMetros(0.0, 0.0, 0.0, 90.0), 1e-6)
        assertEquals(Math.PI * r, ValidacionUbicacion.distanciaMetros(0.0, 0.0, 0.0, 180.0), 1e-6)
        assertEquals(Math.PI * r, ValidacionUbicacion.distanciaMetros(90.0, 0.0, -90.0, 0.0), 1e-6)
    }

    @Test
    fun `la distancia es simetrica`() {
        val ida = ValidacionUbicacion.distanciaMetros(-33.4489, -70.6693, -33.0472, -71.6127)
        val vuelta = ValidacionUbicacion.distanciaMetros(-33.0472, -71.6127, -33.4489, -70.6693)
        assertEquals(ida, vuelta, 1e-6)
        // Santiago - Valparaíso: unos 98 km en línea recta.
        assertTrue(ida in 97_000.0..100_000.0)
    }

    // --- Estado y borde del radio ---

    @Test
    fun `el borde del radio cuenta como VALIDO`() {
        assertEquals(EstadoValidacion.VALIDO, ValidacionUbicacion.estado(100.0, 100))
        assertEquals(EstadoValidacion.VALIDO, ValidacionUbicacion.estado(99.99, 100))
        assertEquals(EstadoValidacion.FUERA_DE_RADIO, ValidacionUbicacion.estado(100.0001, 100))
    }

    @Test
    fun `validar dentro del radio es VALIDO con coordenadas y distancia`() {
        // 0,0005° al norte ≈ 55,6 m
        val coordenada = Coordenada(-33.4484, -70.6693, precisionMetros = 5f)

        val r = ValidacionUbicacion.validar(coordenada, evento(radioMetros = 100))

        assertEquals(EstadoValidacion.VALIDO, r.estado)
        assertEquals(-33.4484, r.latitud!!, 0.0)
        assertEquals(-70.6693, r.longitud!!, 0.0)
        assertEquals(0.0005 * metrosPorGrado, r.distanciaMetros!!, 0.01)
    }

    @Test
    fun `validar fuera del radio es FUERA_DE_RADIO`() {
        // 0,002° al norte ≈ 222 m
        val r = ValidacionUbicacion.validar(Coordenada(-33.4469, -70.6693), evento(radioMetros = 100))

        assertEquals(EstadoValidacion.FUERA_DE_RADIO, r.estado)
        assertEquals(0.002 * metrosPorGrado, r.distanciaMetros!!, 0.01)
        assertEquals(-33.4469, r.latitud!!, 0.0)
        assertEquals(-70.6693, r.longitud!!, 0.0)
    }

    @Test
    fun `validar justo alrededor del radio usa el borde inclusivo`() {
        val coordenada = Coordenada(-33.4480, -70.6680)
        val ev = evento()
        val d = ValidacionUbicacion.distanciaMetros(coordenada.latitud, coordenada.longitud, ev.latitud, ev.longitud)

        val dentro = ValidacionUbicacion.validar(coordenada, ev.copy(radioMetros = d.toInt() + 1))
        val fuera = ValidacionUbicacion.validar(coordenada, ev.copy(radioMetros = d.toInt()))

        assertEquals(EstadoValidacion.VALIDO, dentro.estado)
        assertEquals(EstadoValidacion.FUERA_DE_RADIO, fuera.estado)
    }

    @Test
    fun `sin coordenada es SIN_UBICACION con todo en null`() {
        val r = ValidacionUbicacion.validar(null, evento())

        assertEquals(EstadoValidacion.SIN_UBICACION, r.estado)
        assertNull(r.latitud)
        assertNull(r.longitud)
        assertNull(r.distanciaMetros)
    }

    @Test
    fun `sin coordenada ni evento tambien es SIN_UBICACION`() {
        val r = ValidacionUbicacion.validar(null, null as EventoEntity?)

        assertEquals(EstadoValidacion.SIN_UBICACION, r.estado)
        assertNull(r.latitud)
        assertNull(r.longitud)
    }

    @Test
    fun `con coordenada pero sin evento local conserva lat y lon juntas para el servidor`() {
        val r = ValidacionUbicacion.validar(Coordenada(-33.45, -70.66), null as EventoEntity?)

        assertEquals(EstadoValidacion.SIN_UBICACION, r.estado)
        assertEquals(-33.45, r.latitud!!, 0.0)
        assertEquals(-70.66, r.longitud!!, 0.0)
        assertNull(r.distanciaMetros)
    }

    // --- Textos para la UI ---

    @Test
    fun `describir incluye estado y distancia redondeada`() {
        val r = ValidacionUbicacion.validar(Coordenada(-33.4484, -70.6693), evento())

        assertEquals("VALIDO (56 m del evento)", ValidacionUbicacion.describir(r, null))
    }

    @Test
    fun `describir explica el motivo de SIN_UBICACION`() {
        val sinUbicacion = ValidacionUbicacion.validar(null, evento())

        assertEquals(
            "SIN_UBICACION (permiso de ubicación denegado)",
            ValidacionUbicacion.describir(sinUbicacion, ResultadoUbicacion.SinPermiso)
        )
        assertEquals(
            "SIN_UBICACION (la ubicación del teléfono está desactivada)",
            ValidacionUbicacion.describir(sinUbicacion, ResultadoUbicacion.ServiciosDesactivados)
        )
        assertEquals(
            "SIN_UBICACION (no se obtuvo señal de ubicación a tiempo)",
            ValidacionUbicacion.describir(sinUbicacion, ResultadoUbicacion.NoDisponible)
        )
        assertEquals("SIN_UBICACION (sin ubicación)", ValidacionUbicacion.describir(sinUbicacion, null))
    }

    @Test
    fun `describir sin evento local avisa que valida el servidor`() {
        val coordenada = Coordenada(-33.45, -70.66)
        val r = ValidacionUbicacion.validar(coordenada, null as EventoEntity?)

        val texto = ValidacionUbicacion.describir(r, ResultadoUbicacion.Obtenida(coordenada))

        assertTrue(texto.startsWith("SIN_UBICACION ("))
        assertTrue(texto.contains("servidor"))
    }

    @Test
    fun `resultado de ubicacion expone coordenada y motivo`() {
        val coordenada = Coordenada(1.0, 2.0, 3f)
        val obtenida = ResultadoUbicacion.Obtenida(coordenada)

        assertSame(coordenada, obtenida.coordenada)
        assertNull(obtenida.motivoSinUbicacion)
        assertNull(ResultadoUbicacion.SinPermiso.coordenada)
        assertNull(ResultadoUbicacion.NoDisponible.coordenada)
        assertNull(ResultadoUbicacion.ServiciosDesactivados.coordenada)
    }
}
