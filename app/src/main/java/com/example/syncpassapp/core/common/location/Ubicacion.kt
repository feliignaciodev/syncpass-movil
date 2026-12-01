package com.example.syncpassapp.core.common.location

/**
 * Posición real del teléfono entregada por el sistema (GPS, red o proveedor fusionado).
 *
 * @property precisionMetros radio de confianza del fix (68 %), si el proveedor lo informa.
 */
data class Coordenada(
    val latitud: Double,
    val longitud: Double,
    val precisionMetros: Float? = null
)

/** Resultado de pedir la ubicación actual. Solo [Obtenida] trae coordenadas. */
sealed interface ResultadoUbicacion {

    data class Obtenida(val coordenada: Coordenada) : ResultadoUbicacion

    /** El usuario no concedió ACCESS_FINE_LOCATION ni ACCESS_COARSE_LOCATION. */
    data object SinPermiso : ResultadoUbicacion

    /** La ubicación del teléfono (GPS/red) está desactivada en los ajustes. */
    data object ServiciosDesactivados : ResultadoUbicacion

    /** No llegó un fix a tiempo (timeout) ni había una última ubicación reciente. */
    data object NoDisponible : ResultadoUbicacion
}

/** Coordenada obtenida, o null si no hubo ubicación. */
val ResultadoUbicacion.coordenada: Coordenada?
    get() = (this as? ResultadoUbicacion.Obtenida)?.coordenada

/** Motivo breve (para la UI) por el que no hay ubicación; null si se obtuvo. */
val ResultadoUbicacion.motivoSinUbicacion: String?
    get() = when (this) {
        is ResultadoUbicacion.Obtenida -> null
        ResultadoUbicacion.SinPermiso -> "permiso de ubicación denegado"
        ResultadoUbicacion.ServiciosDesactivados -> "la ubicación del teléfono está desactivada"
        ResultadoUbicacion.NoDisponible -> "no se obtuvo señal de ubicación a tiempo"
    }
