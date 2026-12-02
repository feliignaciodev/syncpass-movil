package com.example.syncpassapp.core.database.repository

import com.example.syncpassapp.core.datasource.remote.CursoRemoteDataSource
import com.example.syncpassapp.core.network.remote.model.CursoCreateRequest
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repositorio de cursos del backend (`/api/cursos`). Arma el DTO que espera la API a partir
 * de los datos del formulario, para que el ViewModel no conozca Retrofit ni los DTO.
 */
@Singleton
class CursoRepository @Inject constructor(
    private val remote: CursoRemoteDataSource
) {

    /** Crea el curso en el backend; el error (sin red, 400, 403…) se devuelve como fallo. */
    suspend fun crearCurso(
        titulo: String,
        descripcion: String?,
        areaTematica: String,
        unidadVecinal: String,
        fechaInicio: String,
        fechaTermino: String,
        estado: String
    ): Result<Unit> {
        return try {
            remote.crear(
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
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
