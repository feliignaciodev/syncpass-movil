package com.example.syncpassapp.util

import com.example.syncpassapp.core.datasource.local.ConectividadLocalDataSource
import com.example.syncpassapp.core.datasource.local.NotificacionesLocalDataSource
import com.example.syncpassapp.core.network.remote.CursoApi
import com.example.syncpassapp.core.network.remote.model.CursoCreateRequest
import com.example.syncpassapp.core.network.remote.model.EventoDto
import com.example.syncpassapp.core.network.remote.model.EventoRequest
import com.example.syncpassapp.core.network.remote.model.ProyectoDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/** Registra qué pidió el repositorio al servicio de notificaciones (sin Android). */
class FakeNotificacionesLocalDataSource : NotificacionesLocalDataSource {
    val escuchasIniciadas = mutableListOf<String>()
    var escuchasDetenidas = 0
        private set

    override fun iniciarEscucha(email: String) {
        escuchasIniciadas += email
    }

    override fun detenerEscucha() {
        escuchasDetenidas++
    }
}

/** Red simulada: el test decide cuándo "vuelve internet" con [recuperarRed]. */
class FakeConectividadLocalDataSource : ConectividadLocalDataSource {
    private val eventos = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

    override fun redDisponible(): Flow<Unit> = eventos

    suspend fun recuperarRed() = eventos.emit(Unit)
}

/** API de cursos en memoria: guarda las solicitudes y responde o falla según se configure. */
class FakeCursoApi : CursoApi {
    var error: Exception? = null
    val creados = mutableListOf<CursoCreateRequest>()
    val eventosCreados = mutableListOf<Pair<Long, EventoRequest>>()

    override suspend fun listar(): List<ProyectoDto> {
        error?.let { throw it }
        return creados.mapIndexed { i, c -> c.aDto(i + 1L) }
    }

    override suspend fun crear(request: CursoCreateRequest): ProyectoDto {
        error?.let { throw it }
        creados += request
        return request.aDto(creados.size.toLong())
    }

    override suspend fun crearEvento(cursoId: Long, request: EventoRequest): EventoDto {
        error?.let { throw it }
        eventosCreados += cursoId to request
        return EventoDto(
            id = eventosCreados.size.toLong(),
            proyectoId = cursoId,
            nombre = request.nombre,
            fechaHora = request.fechaHora,
            cuposMaximos = request.cuposMaximos,
            quorumMinimo = request.quorumMinimo,
            recinto = request.recinto,
            direccion = request.direccion,
            latitud = request.latitud,
            longitud = request.longitud,
            radioMetros = request.radioMetros
        )
    }

    private fun CursoCreateRequest.aDto(id: Long) = ProyectoDto(
        id = id,
        titulo = titulo,
        descripcion = descripcion.orEmpty(),
        areaTematica = areaTematica,
        unidadVecinal = unidadVecinal,
        fechaInicio = fechaInicio,
        fechaTermino = fechaTermino,
        estado = estado
    )
}
