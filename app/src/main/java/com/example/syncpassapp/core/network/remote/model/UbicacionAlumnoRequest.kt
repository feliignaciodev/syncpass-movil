package com.example.syncpassapp.core.network.remote.model

/** Coordenada que el dispositivo del alumno reporta al backend para un evento. */
data class UbicacionAlumnoRequest(
    val eventoId: Long,
    val participanteId: String,
    val latitud: Double,
    val longitud: Double
)
