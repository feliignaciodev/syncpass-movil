package com.example.syncpassapp.core.common.location

import com.example.syncpassapp.core.database.local.entities.EventoEntity
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Valores de `estadoValidacion` que acepta el backend (enum EstadoValidacion). */
enum class EstadoValidacion { VALIDO, FUERA_DE_RADIO, SIN_UBICACION }

/** Lo que se guarda en la asistencia: coordenadas, distancia al evento y estado. */
data class ResultadoValidacion(
    val latitud: Double?,
    val longitud: Double?,
    val distanciaMetros: Double?,
    val estado: EstadoValidacion
)

/**
 * Validación de la ubicación de una asistencia contra el recinto del evento.
 *
 * Lógica pura (sin Android): se prueba en JVM. Usa la misma fórmula y el mismo radio
 * terrestre que el backend, que de todos modos recalcula distancia y estado con las
 * coordenadas recibidas (es la fuente de verdad).
 */
object ValidacionUbicacion {

    /** Radio medio de la Tierra en metros (igual que `Geolocalizacion` del backend). */
    const val RADIO_TIERRA_METROS = 6_371_000.0

    /** Distancia en metros entre dos coordenadas (fórmula de Haversine). */
    fun distanciaMetros(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * RADIO_TIERRA_METROS * atan2(sqrt(a), sqrt(1 - a))
    }

    /** VALIDO si la distancia no supera el radio del evento (borde incluido); si no, FUERA_DE_RADIO. */
    fun estado(distanciaMetros: Double, radioMetros: Int): EstadoValidacion =
        if (distanciaMetros <= radioMetros) EstadoValidacion.VALIDO else EstadoValidacion.FUERA_DE_RADIO

    /**
     * Valida una coordenada opcional contra un evento del catálogo local.
     *
     * - Sin coordenada (sin permiso, GPS apagado o timeout): SIN_UBICACION y todo en null.
     * - Con coordenada y evento: distancia Haversine y VALIDO / FUERA_DE_RADIO.
     * - Con coordenada pero sin el evento en el catálogo local (caso borde): no se puede
     *   medir la distancia; se conservan latitud y longitud (siempre juntas) para que el
     *   backend calcule distancia y estado, y localmente queda SIN_UBICACION.
     */
    fun validar(coordenada: Coordenada?, evento: EventoEntity?): ResultadoValidacion {
        if (coordenada == null) return sinUbicacion()
        if (evento == null) {
            return ResultadoValidacion(
                latitud = coordenada.latitud,
                longitud = coordenada.longitud,
                distanciaMetros = null,
                estado = EstadoValidacion.SIN_UBICACION
            )
        }
        return validar(coordenada, evento.latitud, evento.longitud, evento.radioMetros)
    }

    fun validar(
        coordenada: Coordenada?,
        latitudEvento: Double,
        longitudEvento: Double,
        radioMetros: Int
    ): ResultadoValidacion {
        if (coordenada == null) return sinUbicacion()
        val distancia = distanciaMetros(
            coordenada.latitud, coordenada.longitud, latitudEvento, longitudEvento
        )
        return ResultadoValidacion(
            latitud = coordenada.latitud,
            longitud = coordenada.longitud,
            distanciaMetros = distancia,
            estado = estado(distancia, radioMetros)
        )
    }

    /**
     * Texto breve para avisos (Toast / mensajes), p. ej. "VALIDO (35 m del evento)" o
     * "SIN_UBICACION (permiso de ubicación denegado)".
     */
    fun describir(validacion: ResultadoValidacion, ubicacion: ResultadoUbicacion?): String {
        val distancia = validacion.distanciaMetros
        if (distancia != null) {
            return "${validacion.estado.name} (${distancia.roundToInt()} m del evento)"
        }
        val motivo = ubicacion?.motivoSinUbicacion
            ?: if (validacion.latitud != null) {
                "evento no descargado; el servidor calculará la distancia"
            } else {
                "sin ubicación"
            }
        return "${validacion.estado.name} ($motivo)"
    }

    private fun sinUbicacion() = ResultadoValidacion(
        latitud = null,
        longitud = null,
        distanciaMetros = null,
        estado = EstadoValidacion.SIN_UBICACION
    )
}
