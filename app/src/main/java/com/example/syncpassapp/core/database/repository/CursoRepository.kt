package com.example.syncpassapp.core.database.repository

import com.example.syncpassapp.core.datasource.remote.CursoRemoteDataSource
import com.example.syncpassapp.core.network.remote.model.CursoCreateRequest
import com.example.syncpassapp.core.network.remote.model.EventoRequest
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repositorio de cursos del backend (`/api/cursos`). Arma el DTO que espera a partir
 * de los datos del formulario, incluyendo la creación del evento inicial con ubicación.
 */
@Singleton
class CursoRepository @Inject constructor(
    private val remote: CursoRemoteDataSource
) {

    /** Crea el curso en el backend y su evento inicial con ubicación. */
    suspend fun crearCurso(
        titulo: String,
        descripcion: String?,
        areaTematica: String,
        unidadVecinal: String,
        fechaInicio: String,
        fechaTermino: String,
        estado: String,
        eventoNombre: String,
        fechaHora: Long,
        cuposMaximos: Int,
        quorumMinimo: Int,
        recinto: String,
        direccion: String,
        latitud: Double,
        longitud: Double,
        radioMetros: Int
    ): Result<Unit> {
        return try {
            val curso = remote.crear(
                CursoCreateRequest(
                    titulo = titulo,
                    descripcion = descripcion,
                    areaTematica = areaTematica,
                    unidadVecinal = unidadVecinal,
                    fechaInicio = fechaInicio,
                    fechaTermino = fechaTermino,
                    estado = estado
                )
            )
            remote.crearEvento(
                curso.id,
                EventoRequest(
                    nombre = eventoNombre,
                    fechaHora = fechaHora,
                    cuposMaximos = cuposMaximos,
                    quorumMinimo = quorumMinimo,
                    recinto = recinto,
                    direccion = direccion,
                    latitud = latitud,
                    longitud = longitud,
                    radioMetros = radioMetros
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
