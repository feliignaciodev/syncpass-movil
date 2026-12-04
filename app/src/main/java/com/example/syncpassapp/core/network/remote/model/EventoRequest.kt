package com.example.syncpassapp.core.network.remote.model

/**
 * Solicitud para crear un evento con ubicación en un curso del backend (`POST /api/cursos/{cursoId}/eventos`).
 */
data class EventoRequest(
    val nombre: String,
    val fechaHora: Long,
    val cuposMaximos: Int,
    val quorumMinimo: Int,
    val recinto: String,
    val direccion: String,
    val latitud: Double,
    val longitud: Double,
    val radioMetros: Int
)
